package io.github.emilshain.ettle.ui.expenses

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.toTextFieldBuffer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.SplitMode
import io.github.emilshain.ettle.domain.ExpenseFormDraft
import io.github.emilshain.ettle.domain.ParticipantShare
import io.github.emilshain.ettle.ui.FakeSpliitServer
import io.github.emilshain.ettle.ui.seedGroups
import io.github.emilshain.ettle.ui.theme.SpliitTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.Locale

/**
 * The expense form: it refuses a save the server would reject, and the split picker decides what
 * the shares mean on the wire.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ExpenseFormSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val group = Group(
        id = "g1",
        name = "Flat",
        currency = "€",
        currencyCode = "EUR",
        createdAt = Instant.parse("2026-01-05T10:00:00Z"),
        participants = listOf(
            Participant("p1", "Ana"),
            Participant("p2", "Bruno"),
        ),
    )

    @Test
    fun anExpenseWithNoAmount_isRefusedBeforeAnythingIsSent() {
        val server = FakeSpliitServer()
        val container = server.container()
        var saved = false

        show(
            server = server,
            draft = ExpenseFormDraft.creatingIn(group),
            onSaved = { saved = true },
        )

        compose.onNode(hasText("Save") or hasText("Create")).performClick()

        compose.onNodeWithText("You must enter an amount.").assertIsDisplayed()
        assertFalse(saved)
        assertTrue(server.callsTo("groups.expenses.create") == 0)
    }

    @Test
    fun choosingPercent_makesTheSplitAddUpToAHundred() {
        val server = FakeSpliitServer()
        var saved = false

        show(
            server = server,
            draft = ExpenseFormDraft.creatingIn(group).copy(amountText = "30.00"),
            onSaved = { saved = true },
        )

        // The mode is a segmented picker: one tap changes what every field means.
        compose.onNodeWithText("Percent").performClick()
        compose.onNode(hasText("Save") or hasText("Create")).performClick()

        compose.onNodeWithText("Sum of percentages must equal 100.").assertIsDisplayed()
        assertFalse(saved)
        assertTrue(server.callsTo("groups.expenses.create") == 0)
    }

    @Test
    fun aValidPercentageSplit_isSentWithSpreadByAThousand() {
        val server = FakeSpliitServer()
        server.answer("groups.expenses.create", """{"expenseId":"e1"}""")
        var saved = false

        val draft = ExpenseFormDraft.creatingIn(group)
            .copy(
                title = "Dinner",
                amountText = "30.00",
                splitMode = SplitMode.BY_PERCENTAGE,
                participants = listOf(
                    ParticipantShare("p1", "Ana", isIncluded = true, valueText = "60"),
                    ParticipantShare("p2", "Bruno", isIncluded = true, valueText = "40"),
                ),
            )

        show(server = server, draft = draft, onSaved = { saved = true })

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Save").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("Save") or hasText("Create")).performClick()

        compose.waitUntil(TIMEOUT) { saved }

        val body = server.lastBody("groups.expenses.create").orEmpty()
        assertTrue("expected the total in the body, got $body", body.contains("\"amount\":3000"))
        assertTrue("expected percentages on the ×100 scale, got $body", body.contains("\"shares\":6000"))
        assertTrue(body.contains("\"shares\":4000"))
        assertTrue(body.contains("\"splitMode\":\"BY_PERCENTAGE\""))
        // The ID is minted before the save, so the split the form showed is the one stored.
        assertTrue(body.contains("\"expenseId\":\"exp-1\""))
        // Written to the server the group is on, not to whatever its ID happens to spell.
        assertTrue(
            "expected the group's instance, got ${server.lastUrl("groups.expenses.create")}",
            server.lastUrl("groups.expenses.create").orEmpty().startsWith("https://spliit.app/"),
        )
    }

    @Test
    fun aSettlementPrefillsThePayerAndIsMarkedAsAReimbursement() {
        val server = FakeSpliitServer()
        server.answer("groups.expenses.create", """{"expenseId":"e1"}""")
        var saved = false

        val draft = ExpenseFormDraft.settling(
            io.github.emilshain.ettle.data.model.Reimbursement(from = "p2", to = "p1", amount = 1250),
            group,
            title = "Payment from Bruno to Ana",
        )

        show(server = server, draft = draft, onSaved = { saved = true })

        compose.onNode(hasText("Save") or hasText("Create")).performClick()
        compose.waitUntil(TIMEOUT) { saved }

        val body = server.lastBody("groups.expenses.create").orEmpty()
        assertTrue(body.contains("\"isReimbursement\":true"))
        assertTrue(body.contains("\"paidBy\":\"p2\""))
    }

    @Test
    fun aNewExpenseSavedOfflineWaitsInTheOutbox() {
        val server = FakeSpliitServer()
        server.offline("groups.expenses.create")
        val container = server.container()
        var saved = false
        show(
            server = server,
            container = container,
            draft = ExpenseFormDraft.creatingIn(group).copy(title = "Coffee", amountText = "4.50"),
            onSaved = { saved = true },
        )

        compose.onNode(hasText("Save") or hasText("Create")).performClick()
        compose.waitUntil(TIMEOUT) { saved }

        val waiting = runBlocking { container.outbox.forGroup(group.id) }.single()
        assertEquals(PendingExpense.Kind.CREATE, waiting.kind)
        assertEquals("Coffee", waiting.title)
        assertEquals(450, waiting.amount)
        assertTrue(waiting.valuesJson.orEmpty().contains("Coffee"))
    }

    private fun show(
        server: FakeSpliitServer,
        draft: ExpenseFormDraft,
        onSaved: () -> Unit,
        editing: ExpenseDetails? = null,
        container: AppContainer = server.container(),
    ) {
        seedGroups(
            container.recentGroups,
            RecentGroup(groupId = "g1", groupName = "Flat", instanceURL = "https://spliit.app"),
        )

        compose.setContent {
            SpliitTheme {
                ExpenseFormSheet(
                    container = container,
                    group = group,
                    editing = editing,
                    initialDraft = draft,
                    mintedExpenseId = "exp-1",
                    categories = emptyList(),
                    instanceUrl = "https://spliit.app",
                    actorId = null,
                    onDismiss = {},
                    onSaved = onSaved,
                )
            }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Save").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * The outbox is the only record of a change the server has not accepted, so an edit made
     * offline has to leave it as it found it: a waiting create stays a create, carrying the new
     * values, rather than becoming an update for an expense the server has never heard of.
     */
    @Test
    fun anEditMadeOfflineToAWaitingExpense_staysACreate() {
        val server = FakeSpliitServer()
        server.offline("groups.expenses.update")
        val container = server.container()
        runBlocking {
            container.outbox.put(
                PendingExpense(
                    key = "w1",
                    groupId = group.id,
                    kind = PendingExpense.Kind.CREATE,
                    title = "Taxi",
                    amount = 1000,
                    paidById = "p1",
                    paidFor = listOf(PendingExpense.PaidFor("p1", 10000)),
                ),
            )
        }

        var saved = false
        show(
            server = server,
            container = container,
            editing = ExpenseDetails(
                id = "w1",
                groupId = group.id,
                title = "Taxi",
                amount = 1000,
                categoryId = 0,
                expenseDate = Instant.parse("2026-08-13T00:00:00Z"),
                createdAt = Instant.parse("2026-08-13T09:00:00Z"),
                paidById = "p1",
                paidBy = Participant("p1", "Ana"),
                isReimbursement = false,
                splitMode = SplitMode.EVENLY,
            ),
            draft = ExpenseFormDraft.creatingIn(group)
                .copy(title = "Taxi to the airport", amountText = "12.00"),
            onSaved = { saved = true },
        )

        compose.onNode(hasText("Save") or hasText("Create")).performClick()
        compose.waitUntil(TIMEOUT) { saved }

        val waiting = runBlocking { container.outbox.forGroup(group.id) }.single()
        assertEquals(PendingExpense.Kind.CREATE, waiting.kind)
        assertEquals("Taxi to the airport", waiting.title)
        assertEquals(1200, waiting.amount)
    }

    /**
     * The symbol and the figure are one statement, and that statement sits in the middle of the
     * page: a short amount is not a value pinned under a label at the left edge.
     */
    @Test
    fun theAmountSitsInTheMiddleOfItsBand() {
        show(
            server = FakeSpliitServer(),
            draft = ExpenseFormDraft.creatingIn(group),
            onSaved = {},
        )

        val page = compose.onAllNodes(isRoot())
            .fetchSemanticsNodes()
            .maxBy { it.size.width }
            .boundsInRoot
        // The figure is drawn inside the field, so it is read from the unmerged tree: merged, the
        // field's own box answers for everything in it.
        val hint = compose.onNodeWithText("0", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot

        // The symbol sits to the left of the figure, so the pair centres within half a symbol of
        // the page's middle - and a figure left against the edge is far outside that.
        assertTrue(
            "the figure sits at ${hint.center.x}px on a ${page.width}px page",
            kotlin.math.abs(hint.center.x - page.center.x) < page.width * 0.06f,
        )
    }

    /** A typed figure is drawn on the page's centre too, not under the symbol at the left edge. */
    @Test
    fun aTypedAmountSitsInTheMiddleOfItsBand() {
        show(
            server = FakeSpliitServer(),
            draft = ExpenseFormDraft.creatingIn(group).copy(amountText = "83"),
            onSaved = {},
        )

        val page = compose.onAllNodes(isRoot())
            .fetchSemanticsNodes()
            .maxBy { it.size.width }
            .boundsInRoot
        val figure = compose.onNodeWithText("83", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot

        assertTrue(
            "the figure sits at ${figure.center.x}px on a ${page.width}px page",
            kotlin.math.abs(figure.center.x - page.center.x) < page.width * 0.06f,
        )
    }

    /** The figure is written the way the region writes numbers, with its own separators. */
    @Test
    fun aLongAmountIsWrittenInTheRegionsGroups() {
        assertEquals("1,234,567", AmountGrouping(Locale.US).group("1234567"))
        assertEquals(
            "1.234.567,8",
            AmountGrouping(Locale.GERMANY).group("1234567,8"),
        )
    }

    /**
     * A decimal typed with the other separator is still a decimal.
     *
     * A keyboard and a region disagree often enough to matter, and the figure used to lose its
     * grouping the moment one appeared.
     */
    @Test
    fun eitherSeparatorEndsTheWholePart() {
        assertEquals(
            "1.234,56",
            AmountGrouping(Locale.GERMANY).group("1234.56"),
        )
        assertEquals(
            "1,234.56",
            AmountGrouping(Locale.US).group("1234,56"),
        )
    }

    /** A calculation under the caret is not a figure yet, so it is left alone. */
    @Test
    fun aCalculationIsLeftUngrouped() {
        assertEquals("12+3", AmountGrouping(Locale.US).group("12+3"))
    }

    /** The output transformation inserts only the separators the region draws. */
    @Test
    fun theOutputTransformationGroupsTheFigure() {
        val buffer = TextFieldState("1234567").toTextFieldBuffer()
        val grouping = AmountGrouping(Locale.US)
        with(grouping) { buffer.transformOutput() }
        assertEquals("1,234,567", buffer.toString())
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
