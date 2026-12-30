package io.github.emilshain.ettle.ui.balances

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.emilshain.ettle.data.local.ActiveParticipant
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.SplitMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.ui.FakeSpliitServer
import io.github.emilshain.ettle.ui.group.GroupScreen
import io.github.emilshain.ettle.ui.seedGroups
import io.github.emilshain.ettle.ui.theme.SpliitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The balances tab, read from where the person holding the phone stands: their own position
 * first, then the group, then the payments that would settle it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BalancesTabTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTabLeadsWithYourOwnBalanceAndOffersTheSettlement() {
        val server = FakeSpliitServer()
        server.answer(
            "groups.get",
            """{"group":{"id":"g1","name":"Flat","currency":"€","currencyCode":"EUR",
               "createdAt":"2026-01-05T10:00:00Z",
               "participants":[{"id":"p1","name":"Ana"},{"id":"p2","name":"Bruno"}]}}""",
        )
        server.answer("groups.expenses.list", """{"expenses":[],"hasMore":false,"nextCursor":20}""")
        server.answer("categories.list", """{"categories":[]}""")
        server.answer(
            "groups.balances.list",
            """{"balances":{
                 "p1":{"paid":0,"paidFor":2500,"total":-2500},
                 "p2":{"paid":2500,"paidFor":0,"total":2500}},
               "reimbursements":[{"from":"p1","to":"p2","amount":2500}]}""",
        )

        val container = server.container()
        seedGroups(
            container.recentGroups,
            RecentGroup(
                groupId = "g1",
                groupName = "Flat",
                instanceURL = "https://spliit.app",
                activeParticipant = ActiveParticipant.Participant("p1"),
            ),
        )

        compose.setContent {
            SpliitTheme { GroupScreen(container = container, groupId = "g1", onBack = {}) }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Balances").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Balances").performClick()

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("You owe").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("You owe").assertIsDisplayed()
        // The payments start folded away; open them to read the suggestion.
        compose.onNodeWithText("Suggested payments").performClick()
        // The hero amount and the suggested payment are the same €25.00.
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("€25.00").fetchSemanticsNodes().size >= 2
        }
        compose.onNodeWithText("Ana owes Bruno").assertIsDisplayed()
        compose.onNodeWithText("Mark as paid").assertIsDisplayed()
        // The card already says whose balance this is, so Ana appears once: her own row.
        assertEquals(1, compose.onAllNodesWithText("Ana").fetchSemanticsNodes().size)
    }

    @Test
    fun waitingExpenseChangesTheBalancesAndSuggestedPaymentShown() {
        val server = FakeSpliitServer()
        server.answer(
            "groups.get",
            """{"group":{"id":"g1","name":"Flat","currency":"€","currencyCode":"EUR",
               "createdAt":"2026-01-05T10:00:00Z",
               "participants":[{"id":"p1","name":"Ana"},{"id":"p2","name":"Bruno"}]}}""",
        )
        server.answer("groups.expenses.list", """{"expenses":[],"hasMore":false,"nextCursor":20}""")
        server.answer("categories.list", """{"categories":[]}""")
        server.answer(
            "groups.balances.list",
            """{"balances":{"p1":{"paid":0,"paidFor":0,"total":0},
               "p2":{"paid":0,"paidFor":0,"total":0}},"reimbursements":[]}""",
        )
        server.offline("groups.expenses.create")

        val container = server.container()
        runBlocking {
            container.outbox.put(
                PendingExpense(
                    key = "w1",
                    groupId = "g1",
                    kind = PendingExpense.Kind.CREATE,
                    valuesJson = """{"title":"Taxi","amount":1000}""",
                    title = "Taxi",
                    amount = 1000,
                    paidById = "p2",
                    paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                    splitMode = SplitMode.EVENLY,
                ),
            )
        }
        seedGroups(
            container.recentGroups,
            RecentGroup(
                groupId = "g1",
                groupName = "Flat",
                instanceURL = "https://spliit.app",
                activeParticipant = ActiveParticipant.Participant("p1"),
            ),
        )

        compose.setContent {
            SpliitTheme { GroupScreen(container = container, groupId = "g1", onBack = {}) }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Balances").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Balances").performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("You owe").fetchSemanticsNodes().isNotEmpty()
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("€10.00").fetchSemanticsNodes().size >= 2
        }
        compose.onNodeWithText("Suggested payments").performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Ana owes Bruno").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Ana owes Bruno").assertIsDisplayed()
        compose.onNodeWithText("Mark as paid").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
