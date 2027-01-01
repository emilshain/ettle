package io.github.emilshain.ettle.ui.group

import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.CachedGroup
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.GroupStatsResponse
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.SplitMode
import io.github.emilshain.ettle.ui.FakeSpliitServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The model's Phase 4 behaviour: which procedure the totals are asked for, the paging sweep behind
 * the category breakdown, the debounce in front of a search, and the pull that reloads rather than
 * pages.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroupScreenModelTest {

    private fun server(): FakeSpliitServer = FakeSpliitServer().apply {
        answer(
            "groups.get",
            """{"group":{"id":"g1","name":"Flat","currency":"€","currencyCode":"EUR",
               "createdAt":"2026-01-05T10:00:00Z",
               "participants":[{"id":"p1","name":"Ana"},{"id":"p2","name":"Bruno"}]}}""",
        )
        answer("groups.balances.list", """{"balances":{},"reimbursements":[]}""")
        answer("categories.list", """{"categories":[]}""")
        answer("groups.expenses.list", """{"expenses":[],"hasMore":false,"nextCursor":0}""")
    }

    // MARK: - Totals

    /**
     * The instance most people are on has dropped `groups.stats.get`, so the overview is asked
     * first; a self-hosted image answers `NOT_FOUND` and the old name is the one that works.
     */
    @Test
    fun `the totals fall back to the old procedure name`() = runBlocking {
        val server = server()
        server.answer(
            "groups.stats.get",
            """{"totalGroupSpendings":63680,"totalParticipantSpendings":42100,
               "totalParticipantShare":17627}""",
        )

        val model = startedModel(server)
        model.loadStats("p1")

        assertEquals(63680, model.stats?.totalGroupSpendings)
        assertEquals(17627.0, model.stats?.totalParticipantShare ?: 0.0, 0.0)
        assertEquals(
            listOf("groups.stats.overview", "groups.stats.get"),
            server.calls().filter { it.contains("stats") },
        )
        assertFalse(model.statsUnavailable)
        assertNull(model.statsFailure)
    }

    @Test
    fun `an instance with the overview is asked for it, and nothing else`() = runBlocking {
        val server = server()
        server.answer("groups.stats.overview", """{"totalGroupSpendings":5000}""")

        val model = startedModel(server)
        model.loadStats(null)

        assertEquals(5000, model.stats?.totalGroupSpendings)
        assertEquals(
            listOf("groups.stats.overview"),
            server.calls().filter { it.contains("stats") },
        )
    }

    /** Neither name means no totals — which is not a failure, and is not retried. */
    @Test
    fun `an instance with either name missing reports no totals rather than an error`() =
        runBlocking {
            val server = server()

            val model = startedModel(server)
            model.loadStats("p1")

            assertTrue(model.statsUnavailable)
            assertNull(model.stats)
            assertNull(model.statsFailure)
            assertFalse(model.didFailToLoadStats)
        }

    /**
     * A server having a bad day is not a server without totals, so an ordinary failure must not
     * fall through to the other name and come back saying the feature is missing.
     */
    @Test
    fun `a failure that is not a missing procedure is not retried under the other name`() =
        runBlocking {
            val server = server()
            server.answer("groups.stats.get", """{"totalGroupSpendings":5000}""")
            server.fail("groups.stats.overview", 500)

            val model = startedModel(server)
            model.loadStats("p1")

            assertFalse(model.statsUnavailable)
            assertTrue(model.didFailToLoadStats)
            assertEquals(
                listOf("groups.stats.overview"),
                server.calls().filter { it.contains("stats") },
            )
        }

    // MARK: - The category sweep

    /** The sweep walks every page and folds it, so the breakdown can reconcile with the total. */
    @Test
    fun `the category sweep folds every page`() = runBlocking {
        val server = server()
        server.answer("groups.stats.overview", """{"totalGroupSpendings":3500}""")
        server.answerMatching("groups.expenses.list") { request ->
            val cursor = request.url.queryParameter("input").orEmpty()
            if (cursor.contains("\"cursor\":0")) {
                """{"expenses":[${expense("e1", "Market", 2000, 5, "Groceries")},
                   ${expense("e2", "Airport", 1000, 12, "Taxi")},
                   ${expense("e3", "Settling up", 900, 12, "Taxi", reimbursement = true)}],
                   "hasMore":true,"nextCursor":100}"""
            } else {
                """{"expenses":[${expense("e4", "Corner shop", 500, 5, "Groceries")}],
                   "hasMore":false,"nextCursor":200}"""
            }
        }

        val model = startedModel(server)
        model.loadStats(null)
        model.refreshCategorySpending()

        assertEquals(listOf(5, 12), model.categorySpending.map { it.categoryId })
        assertEquals(listOf(2500, 1000), model.categorySpending.map { it.total })
        assertTrue(model.categorySpendingReconciles)
    }

    /**
     * Each participant's row carries the count the web app prints: non-reimbursement expenses
     * they paid. The sweep supplies it once it has walked every page.
     */
    @Test
    fun `participant totals count the expenses each person paid`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") { request ->
            val input = request.url.queryParameter("input").orEmpty()
            if (input.contains("\"cursor\":0")) {
                """{"expenses":[${expense("e1", "Market", 2000, 5, "Groceries")},
                   ${expense("e2", "Coffee", 500, 8, "Dining Out")},
                   ${expense("e3", "Settling up", 900, 12, "Taxi", reimbursement = true)}],
                   "hasMore":false,"nextCursor":100}"""
            } else {
                """{"expenses":[],"hasMore":false,"nextCursor":100}"""
            }
        }

        val model = startedModel(server)
        model.refreshCategorySpending()

        val ana = model.participantTotals.single { it.participant.id == "p1" }
        assertEquals(2, ana.paidCount)
        val bruno = model.participantTotals.single { it.participant.id == "p2" }
        assertEquals(0, bruno.paidCount)
    }

    // MARK: - Search

    /**
     * A keystroke cancels the search the keystroke before it started, and a cancelled search must
     * never reach the server — otherwise every character typed is a request.
     */
    @Test
    fun `a keystroke cancels the search before it is sent`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") { request ->
            val input = request.url.queryParameter("input").orEmpty()
            if (input.contains("\"filter\":\"Dinner\"")) {
                """{"expenses":[${expense("e1", "Dinner", 3000, null, null)}],
                   "hasMore":false,"nextCursor":20}"""
            } else {
                """{"expenses":[],"hasMore":false,"nextCursor":0}"""
            }
        }

        val model = startedModel(server)
        val before = server.callsTo("groups.expenses.list")

        val typing = launch { model.search("Din") }
        delay(10)
        typing.cancel()
        model.search("Dinner")

        assertEquals("Dinner", model.filter)
        assertEquals(before + 1, server.callsTo("groups.expenses.list"))
        assertEquals(
            listOf("Dinner"),
            model.searchResults.map { it.title },
        )
    }

    // MARK: - Pull to refresh

    /**
     * A pull is not a page: it asks for the first page again and replaces the list, rather than
     * appending the next one.
     */
    @Test
    fun `pulling reloads the first page instead of paging`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") { request ->
            val input = request.url.queryParameter("input").orEmpty()
            if (input.contains("\"cursor\":0")) {
                """{"expenses":[${expense("e1", "Dinner", 3000, null, null)}],
                   "hasMore":true,"nextCursor":20}"""
            } else {
                """{"expenses":[${expense("e2", "Rent", 90000, null, null)}],
                   "hasMore":false,"nextCursor":40}"""
            }
        }

        val model = startedModel(server)
        await { model.expenses.size == 1 }

        model.loadNextPage()
        await { model.expenses.size == 2 }

        model.refresh()
        await { !model.isRefreshing && server.callsTo("groups.expenses.list") == 3 }

        assertEquals(listOf("Dinner"), model.expenses.map { it.title })
        assertTrue(model.hasMoreExpenses)
    }

    // MARK: - Deleting while offline

    /**
     * A delete of a row that only exists in the outbox is this phone forgetting it. Sending a
     * delete would ask the server to remove an expense it has never had, so the request would
     * fail and the waiting create would stay where it was.
     */
    @Test
    fun `deleting a waiting expense forgets it instead of deleting it on the server`() = runBlocking {
        val server = server()
        // Nothing can be sent, so the create stays in the outbox and the row is drawn from it.
        server.offline("groups.expenses.create")
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { model.sections.flatMap { it.expenses }.any { it.id == "w1" } }

        model.requestDelete(model.sections.flatMap { it.expenses }.first { it.id == "w1" })
        model.commitPendingDeletion()

        withTimeout(5_000) {
            while (container.outbox.forGroup("g1").isNotEmpty()) delay(10)
        }
        assertEquals(0, server.callsTo("groups.expenses.delete"))
    }

    /**
     * A search can find an expense the list has not loaded, and undo has to put it back where it
     * came from: the results, not a list that never held it.
     */
    @Test
    fun `undo after deleting a search result leaves the expense list alone`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") { request ->
            val input = request.url.queryParameter("input").orEmpty()
            if (input.contains("\"filter\":\"Dinner\"")) {
                """{"expenses":[${expense("e-far", "Dinner", 3000, null, null)}],
                   "hasMore":false,"nextCursor":0}"""
            } else {
                """{"expenses":[${expense("e-rent", "Rent", 90000, null, null)}],
                   "hasMore":false,"nextCursor":0}"""
            }
        }

        val model = startedModel(server)
        await { model.expenses.size == 1 }
        model.search("Dinner")
        await { model.searchResults.size == 1 }

        model.requestDelete(model.searchResults.single())
        model.undoDelete()

        assertEquals(listOf("Rent"), model.expenses.map { it.title })
        assertEquals(listOf("Dinner"), model.searchResults.map { it.title })
    }

    // MARK: - Waiting changes

    /** A waiting edit is what the card shows, and the totals count the edited figure. */
    @Test
    fun `a waiting edit is drawn and counted in the totals`() = runBlocking {
        val server = server()
        server.answer(
            "groups.stats.overview",
            """{"totalGroupSpendings":1000,"totalParticipantSpendings":1000,
               "totalParticipantShare":1000}""",
        )
        server.answerMatching("groups.expenses.list") {
            """{"expenses":[${expense("e1", "Dinner", 1000, null, null)}],
               "hasMore":false,"nextCursor":0}"""
        }
        // Keep the edit waiting while the test reads it.
        server.offline("groups.expenses.update")
        val container = server.container()
        val model = startedModel(server, container)
        await { model.expenses.size == 1 }

        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = "g1",
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"New dinner","amount":2000}""",
                title = "New dinner",
                amount = 2000,
                expenseDateEpochMillis = 1_786_000_000_000L,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                base = PendingExpense.Base(
                    title = "Dinner",
                    amount = 1000,
                    paidById = "p1",
                    paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                ),
            ),
        )
        model.refreshPending()

        val row = model.displayExpenses.single { it.id == "e1" }
        assertEquals("New dinner", row.title)
        assertEquals(2000, row.amount)

        model.loadStats("p1")
        assertEquals(2000, model.stats?.totalGroupSpendings)
        assertEquals(2000, model.stats?.totalParticipantSpendings)
        assertEquals(2000.0, model.stats?.totalParticipantShare ?: 0.0, 0.0)
        model.pendingSyncJob?.cancel()
        Unit
    }

    /** Opening a waiting edit shows its new data and receipts, not the server's old copy. */
    @Test
    fun `a waiting edit supplies its detail over the server copy`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") {
            """{"expenses":[${expense("e1", "Dinner", 1000, null, null)}],
               "hasMore":false,"nextCursor":0}"""
        }
        server.answer(
            "groups.expenses.get",
            """{"expense":{"id":"e1","groupId":"g1","title":"Dinner","amount":1000,
               "categoryId":0,"expenseDate":"2026-08-13T00:00:00Z",
               "createdAt":"2026-08-13T09:00:00Z","paidById":"p1",
               "paidBy":{"id":"p1","name":"Ana"},"paidFor":[],
               "isReimbursement":false,"splitMode":"EVENLY","documents":[]}}""",
        )
        server.offline("groups.expenses.update")
        val container = server.container()
        val model = startedModel(server, container)
        await { model.expenses.size == 1 }

        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = "g1",
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"New dinner","amount":2000}""",
                title = "New dinner",
                amount = 2000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                documents = listOf(ExpenseDocument("d2", "https://example.test/d2.jpg", 10, 10)),
            ),
        )

        val detail = model.expense("e1")
        assertEquals("New dinner", detail?.title)
        assertEquals(listOf("d2"), detail?.documents?.map { it.id })
        model.pendingSyncJob?.cancel()
        Unit
    }

    /** A server error does not drop a waiting change; the queue retries and sends it. */
    @Test
    fun `a waiting change survives a server error and is sent on retry`() = runBlocking {
        val server = server()
        server.fail("groups.expenses.create", 500)
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { server.callsTo("groups.expenses.create") >= 1 }
        assertEquals(1, container.outbox.forGroup("g1").size)

        server.answer("groups.expenses.create", """{"expenseId":"w1"}""")
        server.stopFailing("groups.expenses.create")
        withTimeout(10_000) {
            while (container.outbox.forGroup("g1").isNotEmpty()) delay(50)
        }
        assertTrue(server.callsTo("groups.expenses.create") >= 2)
    }

    // MARK: - Travel: no signal, bad signal, and collisions

    @Test
    fun `a cached group opens offline and shows its waiting expense`() = runBlocking {
        val server = server()
        server.offline("groups.get")
        server.offline("groups.expenses.list")
        server.offline("groups.balances.list")
        server.offline("categories.list")
        server.offline("groups.expenses.create")
        val container = server.container()
        container.groupCache.save(
            CachedGroup(
                group = Group(
                    id = "g1",
                    name = "Trip",
                    currency = "€",
                    currencyCode = "EUR",
                    createdAt = Instant.parse("2026-01-05T10:00:00Z"),
                    participants = listOf(Participant("p1", "Ana"), Participant("p2", "Bruno")),
                ),
                expenses = listOf(
                    ExpenseListItem(
                        id = "e1",
                        title = "Hotel",
                        amount = 9000,
                        createdAt = Instant.parse("2026-08-13T09:00:00Z"),
                        expenseDate = Instant.parse("2026-08-13T00:00:00Z"),
                        isReimbursement = false,
                        splitMode = SplitMode.EVENLY,
                        paidBy = Participant("p1", "Ana"),
                    ),
                ),
                savedAtEpochMillis = 1_786_000_000_000L,
            ),
        )
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { model.displayExpenses.size == 2 }

        assertTrue(model.isOffline)
        assertEquals("Trip", model.group?.name)
        assertEquals(setOf("w1", "e1"), model.displayExpenses.map { it.id }.toSet())
        assertEquals(9000, model.expenses.single().amount)
        model.pendingSyncJob?.cancel()
        Unit
    }

    @Test
    fun `waiting create, edit and delete adjust totals and category breakdown`() = runBlocking {
        val server = server()
        server.answer(
            "groups.stats.overview",
            """{"totalGroupSpendings":3000,"totalParticipantSpendings":3000,
               "totalParticipantShare":3000}""",
        )
        val rows = listOf(
            expense("e1", "Dinner", 1000, 5, "Groceries"),
            expense("e2", "Taxi", 2000, 12, "Taxi"),
        ).joinToString(",")
        server.answer("groups.expenses.list", """{"expenses":[$rows],"hasMore":false,"nextCursor":0}""")
        server.offline("groups.expenses.create")
        server.offline("groups.expenses.update")
        server.offline("groups.expenses.delete")
        val container = server.container()
        val model = startedModel(server, container)
        await { model.expenses.size == 2 }
        val shares = listOf(PendingExpense.PaidFor("p1", 100))
        val base = PendingExpense.Base(
            title = "Dinner",
            amount = 1000,
            categoryId = 5,
            categoryName = "Groceries",
            categoryGrouping = "Uncategorised",
            paidById = "p1",
            paidFor = shares,
        )

        container.outbox.put(
            PendingExpense(
                key = "w1",
                groupId = "g1",
                kind = PendingExpense.Kind.CREATE,
                valuesJson = """{"title":"Market","amount":500}""",
                title = "Market",
                amount = 500,
                expenseDateEpochMillis = 1_786_000_000_000L,
                categoryId = 5,
                categoryName = "Groceries",
                categoryGrouping = "Uncategorised",
                paidById = "p1",
                paidFor = shares,
                splitMode = SplitMode.EVENLY,
            ),
        )
        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = "g1",
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"Dinner out","amount":1500}""",
                title = "Dinner out",
                amount = 1500,
                expenseDateEpochMillis = 1_786_000_000_000L,
                categoryId = 5,
                categoryName = "Groceries",
                categoryGrouping = "Uncategorised",
                paidById = "p1",
                paidFor = shares,
                splitMode = SplitMode.EVENLY,
                base = base,
            ),
        )
        container.outbox.put(
            PendingExpense(
                key = "e2",
                groupId = "g1",
                kind = PendingExpense.Kind.DELETE,
                title = "Taxi",
                amount = 2000,
                expenseDateEpochMillis = 1_786_000_000_000L,
                categoryId = 12,
                categoryName = "Taxi",
                categoryGrouping = "Uncategorised",
                paidById = "p1",
                paidFor = shares,
                splitMode = SplitMode.EVENLY,
            ),
        )
        model.refreshPending()
        await { model.displayExpenses.size == 2 }

        model.loadStats("p1")
        assertEquals(2000, model.stats?.totalGroupSpendings)
        assertEquals(2000, model.stats?.totalParticipantSpendings)
        assertEquals(2000.0, model.stats?.totalParticipantShare ?: 0.0, 0.0)

        model.refreshCategorySpending()
        assertEquals(listOf(5), model.categorySpending.map { it.categoryId })
        assertEquals(listOf(2000), model.categorySpending.map { it.total })
        assertTrue(model.categorySpendingReconciles)
        model.pendingSyncJob?.cancel()
        Unit
    }

    @Test
    fun `online search shows a waiting create that matches the words`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") { request ->
            val input = request.url.queryParameter("input").orEmpty()
            if (input.contains("\"filter\":\"Dinner\"") || !input.contains("filter")) {
                """{"expenses":[${expense("e1", "Dinner", 1000, null, null)}],
                   "hasMore":false,"nextCursor":0}"""
            } else {
                """{"expenses":[],"hasMore":false,"nextCursor":0}"""
            }
        }
        server.offline("groups.expenses.create")
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Dinner by the sea"))
        val model = startedModel(server, container)
        await { model.expenses.size == 1 }

        model.search("Dinner")
        await { model.searchResults.any { it.id == "w1" } }

        assertEquals(setOf("w1", "e1"), model.searchResults.map { it.id }.toSet())
        model.pendingSyncJob?.cancel()
        Unit
    }

    @Test
    fun `a taken create id is sent again under a fresh id`() = runBlocking {
        val server = server()
        var attempts = 0
        server.failMatching("groups.expenses.create") {
            if (attempts++ == 0) 409 else null
        }
        server.answer("groups.expenses.create", """{"expenseId":"fresh"}""")
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { server.callsTo("groups.expenses.create") >= 1 }
        awaitSyncDone(model)

        assertEquals(0, container.outbox.forGroup("g1").size)
        assertEquals(2, server.callsTo("groups.expenses.create"))
        assertEquals(1, server.callsTo("groups.expenses.get"))
        val bodies = server.bodiesTo("groups.expenses.create")
        assertTrue(bodies[0].orEmpty().contains("w1"))
        assertFalse(bodies[1].orEmpty().contains("w1"))
    }

    @Test
    fun `a timeout that already created the row is not sent twice`() = runBlocking {
        val server = server()
        var attempts = 0
        server.failMatching("groups.expenses.create") {
            when (attempts++) {
                0 -> 500
                1 -> 409
                else -> null
            }
        }
        server.answer("groups.expenses.create", """{"expenseId":"w1"}""")
        server.answer(
            "groups.expenses.get",
            """{"expense":{"id":"w1","groupId":"g1","title":"Taxi","amount":1000,
               "categoryId":0,"expenseDate":"2026-08-13T00:00:00Z",
               "createdAt":"2026-08-13T09:00:00Z","paidById":"p1",
               "paidBy":{"id":"p1","name":"Ana"},"paidFor":[],
               "isReimbursement":false,"splitMode":"EVENLY","documents":[]}}""",
        )
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { server.callsTo("groups.expenses.create") >= 1 }
        awaitSyncDone(model)

        assertEquals(0, container.outbox.forGroup("g1").size)
        assertEquals(2, server.callsTo("groups.expenses.create"))
        assertEquals(1, server.callsTo("groups.expenses.get"))
        val bodies = server.bodiesTo("groups.expenses.create")
        assertTrue(bodies[0].orEmpty().contains("w1"))
        assertTrue(bodies[1].orEmpty().contains("w1"))
    }

    @Test
    fun `an edit saved before a retry conflict becomes an update, not a second row`() = runBlocking {
        val server = server()
        var attempts = 0
        server.failMatching("groups.expenses.create") {
            when (attempts++) {
                0 -> 500
                1 -> 409
                else -> null
            }
        }
        server.answer("groups.expenses.create", """{"expenseId":"w1"}""")
        server.answer("groups.expenses.update", """{"expenseId":"w1"}""")
        server.answer(
            "groups.expenses.get",
            """{"expense":{"id":"w1","groupId":"g1","title":"Taxi","amount":1000,
               "categoryId":0,"expenseDate":"2026-08-13T00:00:00Z",
               "createdAt":"2026-08-13T09:00:00Z","paidById":"p1",
               "paidBy":{"id":"p1","name":"Ana"},"paidFor":[],
               "isReimbursement":false,"splitMode":"EVENLY","documents":[]}}""",
        )
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        await { server.callsTo("groups.expenses.create") >= 1 }
        container.outbox.put(
            PendingExpense(
                key = "w1",
                groupId = "g1",
                kind = PendingExpense.Kind.CREATE,
                valuesJson = """{"title":"Taxi to airport","amount":1200}""",
                title = "Taxi to airport",
                amount = 1200,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                queuedAtEpochMillis = System.currentTimeMillis(),
            ),
        )
        awaitSyncDone(model)

        assertEquals(0, container.outbox.forGroup("g1").size)
        assertEquals(2, server.callsTo("groups.expenses.create"))
        assertEquals(1, server.callsTo("groups.expenses.get"))
        assertEquals(1, server.callsTo("groups.expenses.update"))
        assertTrue(server.lastBody("groups.expenses.update").orEmpty().contains("Taxi to airport"))
    }

    @Test
    fun `an edit saved while a create is in flight is sent as an update`() = runBlocking {
        val server = server()
        server.answer("groups.expenses.create", """{"expenseId":"w1"}""")
        server.answer("groups.expenses.update", """{"expenseId":"w1"}""")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val first = AtomicBoolean(true)
        server.beforeAnswer = { procedure, _ ->
            if (procedure == "groups.expenses.create" && first.compareAndSet(true, false)) {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        awaitLatch(entered)
        container.outbox.put(
            PendingExpense(
                key = "w1",
                groupId = "g1",
                kind = PendingExpense.Kind.CREATE,
                valuesJson = """{"title":"Taxi to airport","amount":1200}""",
                title = "Taxi to airport",
                amount = 1200,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                queuedAtEpochMillis = System.currentTimeMillis(),
            ),
        )
        release.countDown()
        awaitSyncDone(model)

        assertEquals(0, container.outbox.forGroup("g1").size)
        assertEquals(1, server.callsTo("groups.expenses.create"))
        assertEquals(1, server.callsTo("groups.expenses.update"))
        assertTrue(server.lastBody("groups.expenses.update").orEmpty().contains("Taxi to airport"))
    }

    @Test
    fun `a delete while a create is in flight deletes the row after it lands`() = runBlocking {
        val server = server()
        server.answer("groups.expenses.create", """{"expenseId":"w1"}""")
        server.answer("groups.expenses.delete", "null")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val first = AtomicBoolean(true)
        server.beforeAnswer = { procedure, _ ->
            if (procedure == "groups.expenses.create" && first.compareAndSet(true, false)) {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        val container = server.container()
        container.outbox.put(pendingCreate("w1", "Taxi"))

        val model = startedModel(server, container)
        awaitLatch(entered)
        await { model.displayExpenses.any { it.id == "w1" } }
        model.requestDelete(model.displayExpenses.single { it.id == "w1" })
        model.commitPendingDeletion()
        release.countDown()
        awaitSyncDone(model)

        assertEquals(0, container.outbox.forGroup("g1").size)
        assertEquals(1, server.callsTo("groups.expenses.create"))
        assertEquals(1, server.callsTo("groups.expenses.delete"))
        assertTrue(model.displayExpenses.none { it.id == "w1" })
    }

    @Test
    fun `an offline delete of a waiting edit keeps its base row`() = runBlocking {
        val server = server()
        server.answerMatching("groups.expenses.list") {
            """{"expenses":[${expense("e1", "Dinner", 1000, null, null)}],
               "hasMore":false,"nextCursor":0}"""
        }
        server.offline("groups.expenses.update")
        server.offline("groups.expenses.delete")
        val container = server.container()
        val model = startedModel(server, container)
        await { model.expenses.size == 1 }
        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = "g1",
                kind = PendingExpense.Kind.UPDATE,
                valuesJson = """{"title":"Dinner out","amount":2000}""",
                title = "Dinner out",
                amount = 2000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                base = PendingExpense.Base(
                    title = "Dinner",
                    amount = 1000,
                    paidById = "p1",
                    paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                ),
            ),
        )
        model.refreshPending()

        model.requestDelete(model.displayExpenses.single { it.id == "e1" })
        model.commitPendingDeletion()
        withTimeout(5_000) {
            while (container.outbox.forGroup("g1").none { it.kind == PendingExpense.Kind.DELETE }) delay(10)
        }

        val waiting = container.outbox.forGroup("g1").single()
        assertEquals(PendingExpense.Kind.DELETE, waiting.kind)
        assertEquals(2000, waiting.amount)
        assertEquals(1000, waiting.base?.amount)
        model.pendingSyncJob?.cancel()
        Unit
    }

    @Test
    fun `a waiting delete counts its saved base when the server row is not loaded`() = runBlocking {
        val server = server()
        server.answer(
            "groups.stats.overview",
            """{"totalGroupSpendings":1000,"totalParticipantSpendings":1000,
               "totalParticipantShare":1000}""",
        )
        server.offline("groups.expenses.delete")
        val container = server.container()
        val model = startedModel(server, container)
        container.outbox.put(
            PendingExpense(
                key = "e-far",
                groupId = "g1",
                kind = PendingExpense.Kind.DELETE,
                title = "Dinner",
                amount = 2000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                base = PendingExpense.Base(
                    title = "Dinner",
                    amount = 1000,
                    paidById = "p1",
                    paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                ),
            ),
        )
        model.refreshPending()

        model.loadStats("p1")

        assertEquals(0, model.stats?.totalGroupSpendings)
        assertEquals(0, model.stats?.totalParticipantSpendings)
        model.pendingSyncJob?.cancel()
        Unit
    }

    // MARK: - Balances with waiting changes

    @Test
    fun `waiting creates change balances and suggested payments, and a settlement clears them`() = runBlocking {
        val server = server()
        server.answer(
            "groups.balances.list",
            """{"balances":{"p1":{"paid":0,"paidFor":0,"total":0},
               "p2":{"paid":0,"paidFor":0,"total":0}},"reimbursements":[]}""",
        )
        server.offline("groups.expenses.create")
        val container = server.container()
        container.outbox.put(
            PendingExpense(
                key = "w1",
                groupId = "g1",
                kind = PendingExpense.Kind.CREATE,
                valuesJson = """{"title":"Taxi","amount":1000}""",
                title = "Taxi",
                amount = 1000,
                paidById = "p1",
                paidFor = listOf(PendingExpense.PaidFor("p2", 100)),
                splitMode = SplitMode.EVENLY,
            ),
        )

        val model = startedModel(server, container)
        await { model.displayReimbursements.isNotEmpty() }

        assertEquals(1000, model.displayBalances["p1"]?.total)
        assertEquals(-1000, model.displayBalances["p2"]?.total)
        assertEquals(
            listOf(Triple("p2", "p1", 1000)),
            model.displayReimbursements.map { Triple(it.from, it.to, it.amount) },
        )

        // Recording that payment offline settles the group in the balances tab at once.
        container.outbox.put(
            PendingExpense(
                key = "w2",
                groupId = "g1",
                kind = PendingExpense.Kind.CREATE,
                valuesJson = """{"title":"Payment","amount":1000}""",
                title = "Payment",
                amount = 1000,
                paidById = "p2",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                isReimbursement = true,
                splitMode = SplitMode.EVENLY,
            ),
        )
        model.refreshPending()
        await { model.displayReimbursements.isEmpty() }

        assertEquals(0, model.displayBalances["p1"]?.total)
        assertEquals(0, model.displayBalances["p2"]?.total)
        model.pendingSyncJob?.cancel()
        Unit
    }

    @Test
    fun `waiting edit and delete change balances and suggested payments`() = runBlocking {
        val server = server()
        server.answer(
            "groups.balances.list",
            """{"balances":{"p1":{"paid":500,"paidFor":0,"total":500},
               "p2":{"paid":0,"paidFor":500,"total":-500}},
               "reimbursements":[{"from":"p2","to":"p1","amount":500}]}""",
        )
        val e1 = balanceExpense("e1", "Dinner", 1000, "p1", "Ana", listOf("p2" to "Bruno"))
        val e2 = balanceExpense("e2", "Taxi", 500, "p2", "Bruno", listOf("p1" to "Ana"))
        server.answer("groups.expenses.list", """{"expenses":[$e1,$e2],"hasMore":false,"nextCursor":0}""")
        server.offline("groups.expenses.update")
        server.offline("groups.expenses.delete")
        val container = server.container()
        container.outbox.put(
            PendingExpense(
                key = "e1",
                groupId = "g1",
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

        val model = startedModel(server, container)
        await { model.expenses.size == 2 && model.displayBalances["p1"]?.total == 1500 }

        assertEquals(-1500, model.displayBalances["p2"]?.total)
        assertEquals(1500, model.displayReimbursements.single().amount)
        assertEquals("p2", model.displayReimbursements.single().from)

        container.outbox.put(
            PendingExpense(
                key = "e2",
                groupId = "g1",
                kind = PendingExpense.Kind.DELETE,
                title = "Taxi",
                amount = 500,
                paidById = "p2",
                paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
                splitMode = SplitMode.EVENLY,
            ),
        )
        model.refreshPending()
        await { model.displayBalances["p1"]?.total == 2000 }

        assertEquals(-2000, model.displayBalances["p2"]?.total)
        assertEquals(2000, model.displayReimbursements.single().amount)
        model.pendingSyncJob?.cancel()
        Unit
    }

    // MARK: - Helpers

    private fun balanceExpense(
        id: String,
        title: String,
        amount: Int,
        paidById: String,
        paidByName: String,
        paidFor: List<Pair<String, String>>,
    ): String {
        val shares = paidFor.joinToString(",") { (participantId, name) ->
            """{"participant":{"id":"$participantId","name":"$name"},"shares":100}"""
        }
        return """
            {"id":"$id","title":"$title","amount":$amount,
             "createdAt":"2026-08-13T09:00:00Z","expenseDate":"2026-08-13T00:00:00Z",
             "isReimbursement":false,"splitMode":"EVENLY","category":null,
             "paidBy":{"id":"$paidById","name":"$paidByName"},
             "paidFor":[$shares]}
        """.trimIndent()
    }

    private suspend fun awaitSyncDone(model: GroupScreenModel) {
        withTimeout(15_000) {
            while (model.pendingSyncJob != null) delay(20)
        }
        delay(50)
    }

    private suspend fun awaitLatch(latch: CountDownLatch) {
        withTimeout(5_000) {
            while (latch.count > 0) delay(10)
        }
    }

    private suspend fun CoroutineScope.startedModel(
        server: FakeSpliitServer,
        container: AppContainer = server.container(),
    ): GroupScreenModel {
        val model = GroupScreenModel(
            container = container,
            groupId = "g1",
            scope = this,
            searchDebounceMillis = 40,
        )
        model.start()
        await { model.group != null }
        return model
    }

    /**
     * A change that could not be sent, as the outbox holds it.
     *
     * It carries the request it would send, as a real one does: without it the model would drop
     * the row as unusable rather than try to send it, which is a different path.
     */
    private fun pendingCreate(id: String, title: String) = PendingExpense(
        key = id,
        groupId = "g1",
        kind = PendingExpense.Kind.CREATE,
        valuesJson = """{"title":"$title","amount":1000}""",
        title = title,
        amount = 1000,
        paidById = "p1",
        paidFor = listOf(PendingExpense.PaidFor("p1", 10000)),
        queuedAtEpochMillis = System.currentTimeMillis(),
    )

    private suspend fun await(condition: () -> Boolean) {
        withTimeout(5_000) {
            while (!condition()) delay(10)
        }
    }

    private fun expense(
        id: String,
        title: String,
        amount: Int,
        categoryId: Int?,
        categoryName: String?,
        reimbursement: Boolean = false,
    ): String {
        val category = if (categoryId != null && categoryName != null) {
            """{"id":$categoryId,"grouping":"Uncategorised","name":"$categoryName"}"""
        } else {
            "null"
        }
        return """
            {"id":"$id","title":"$title","amount":$amount,
             "createdAt":"2026-08-13T09:00:00Z","expenseDate":"2026-08-13T00:00:00Z",
             "isReimbursement":$reimbursement,"splitMode":"EVENLY",
             "category":$category,
             "paidBy":{"id":"p1","name":"Ana"},
             "paidFor":[{"participant":{"id":"p1","name":"Ana"},"shares":100}]}
        """.trimIndent()
    }
}
