package io.github.emilshain.ettle.ui.groups

import io.github.emilshain.ettle.data.local.ActiveParticipant
import io.github.emilshain.ettle.data.local.CachedGroup
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.data.model.Balance
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.SplitMode
import io.github.emilshain.ettle.ui.FakeSpliitServer
import io.github.emilshain.ettle.ui.seedGroups
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroupsListOutstandingTest {

    private fun summary(id: String): String =
        """{"groups":[{"id":"$id","name":"Trip","currency":"€","createdAt":"2026-01-05T10:00:00Z",
           "_count":{"participants":2}}]}"""

    private fun recent(id: String) = RecentGroup(
        groupId = id,
        groupName = "Trip",
        instanceURL = "https://spliit.app",
        activeParticipant = ActiveParticipant.Participant("p1"),
    )

    private suspend fun awaitOutstanding(model: GroupsListModel, expected: Outstanding) {
        withTimeout(5_000) {
            while (model.outstanding != expected) delay(20)
        }
    }

    private fun create(key: String, groupId: String, title: String, amount: Int) = PendingExpense(
        key = key,
        groupId = groupId,
        kind = PendingExpense.Kind.CREATE,
        valuesJson = """{"title":"$title","amount":$amount}""",
        title = title,
        amount = amount,
        paidById = "p2",
        paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
        splitMode = SplitMode.EVENLY,
        queuedAtEpochMillis = 1_786_000_000_000L,
    )

    @Test
    fun `a waiting create changes the total outstanding shown on the home list`() = runBlocking {
        val groupId = "home-pending-create"
        val server = FakeSpliitServer()
        server.answer("groups.list", summary(groupId))
        server.answer("groups.balances.list", """{"balances":{},"reimbursements":[]}""")
        val container = server.container()
        seedGroups(container.recentGroups, recent(groupId))
        container.outbox.put(create("w1", groupId, "Taxi", 1000))

        val scopeJob = Job()
        val model = GroupsListModel(container, CoroutineScope(coroutineContext + scopeJob))
        model.start()
        awaitOutstanding(model, Outstanding("€", owedToYou = 0, youOwe = 1000))

        scopeJob.cancel()
    }

    @Test
    fun `a waiting edit and delete change the total outstanding shown on the home list`() = runBlocking {
        val groupId = "home-pending-edit-delete"
        val server = FakeSpliitServer()
        server.answer("groups.list", summary(groupId))
        server.answer(
            "groups.balances.list",
            """{"balances":{"p1":{"paid":500,"paidFor":0,"total":500},"p2":{"paid":0,"paidFor":500,"total":-500}},
               "reimbursements":[{"from":"p2","to":"p1","amount":500}]}""",
        )
        val container = server.container()
        seedGroups(container.recentGroups, recent(groupId))
        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = groupId,
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"Dinner out","amount":2000}""",
                title = "Dinner out",
                amount = 2000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p2", 100)),
                splitMode = SplitMode.EVENLY,
                base = PendingExpense.Base(
                    title = "Dinner",
                    amount = 1000,
                    paidById = "p1",
                    paidFor = listOf(PendingExpense.PaidFor("p2", 100)),
                    splitMode = SplitMode.EVENLY,
                ),
            ),
        )
        container.outbox.put(
            PendingExpense(
                key = "e2",
                groupId = groupId,
                kind = PendingExpense.Kind.DELETE,
                title = "Taxi",
                amount = 300,
                paidById = "p2",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                splitMode = SplitMode.EVENLY,
            ),
        )

        val scopeJob = Job()
        val model = GroupsListModel(container, CoroutineScope(coroutineContext + scopeJob))
        model.start()
        awaitOutstanding(model, Outstanding("€", owedToYou = 1800, youOwe = 0))

        scopeJob.cancel()
    }

    @Test
    fun `with no server answer the home list uses the saved group balance and waiting edit`() = runBlocking {
        val groupId = "home-pending-offline"
        val server = FakeSpliitServer()
        server.answer("groups.list", summary(groupId))
        server.offline("groups.balances.list")
        val container = server.container()
        seedGroups(container.recentGroups, recent(groupId))
        container.groupCache.save(
            CachedGroup(
                group = Group(
                    id = groupId,
                    name = "Trip",
                    currency = "€",
                    createdAt = Instant.parse("2026-01-05T10:00:00Z"),
                    participants = listOf(Participant("p1", "Ana"), Participant("p2", "Bruno")),
                ),
                expenses = listOf(
                    ExpenseListItem(
                        id = "e1",
                        title = "Dinner",
                        amount = 1000,
                        createdAt = Instant.parse("2026-08-13T09:00:00Z"),
                        expenseDate = Instant.parse("2026-08-13T00:00:00Z"),
                        isReimbursement = false,
                        splitMode = SplitMode.EVENLY,
                        paidBy = Participant("p1", "Ana"),
                        paidFor = listOf(ExpenseListItem.PaidFor(Participant("p2", "Bruno"), 100)),
                    ),
                ),
                balances = mapOf("p1" to Balance(paid = 500, paidFor = 0, total = 500)),
            ),
        )
        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = groupId,
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"Dinner out","amount":2000}""",
                title = "Dinner out",
                amount = 2000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p2", 100)),
                splitMode = SplitMode.EVENLY,
            ),
        )

        val scopeJob = Job()
        val model = GroupsListModel(container, CoroutineScope(coroutineContext + scopeJob))
        model.start()
        awaitOutstanding(model, Outstanding("€", owedToYou = 1500, youOwe = 0))

        assertEquals(1500, model.outstanding?.owedToYou)
        scopeJob.cancel()
    }
}
