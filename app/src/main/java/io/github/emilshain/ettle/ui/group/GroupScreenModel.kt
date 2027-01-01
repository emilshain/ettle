package io.github.emilshain.ettle.ui.group

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.Activity
import io.github.emilshain.ettle.data.model.Balance
import io.github.emilshain.ettle.data.model.ExpenseCategory
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.GroupStatsResponse
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.Reimbursement
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.data.remote.TrpcClient
import io.github.emilshain.ettle.domain.CategorySpending
import io.github.emilshain.ettle.domain.ExpenseShares
import io.github.emilshain.ettle.domain.Failures
import io.github.emilshain.ettle.domain.MoneyFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.LocalDate
import java.time.ZoneId

/**
 * Everything one group's screens need, loaded once and shared by the tabs, so adding an expense
 * updates the balances without either tab knowing about the other.
 *
 * A port of the reference's `GroupDetailModel`: the expenses, balances and identity of Phase 3,
 * and the totals, the category sweep, the activity log and the search of Phase 4.
 *
 * The class is the screen's whole view of a group, and the state it holds lives here; what is
 * done with that state is kept one concern per file beside it — loading and snapshots, the
 * group's own settings and exports, the figures, the activity log, search, and deleting. Screens
 * see one object either way.
 */
@Stable
/** How many searches the page offers back. */
private const val RECENT_SEARCH_LIMIT = 8

class GroupScreenModel(
    val container: AppContainer,
    val groupId: String,
    internal val scope: CoroutineScope,
    /** How long a pause in typing counts as "done typing". Shortened by tests. */
    internal val searchDebounceMillis: Long = SEARCH_DEBOUNCE,
) {

    var group by mutableStateOf<Group?>(null)
        internal set
    var expenses by mutableStateOf<List<ExpenseListItem>>(emptyList())
        internal set

    /**
     * Changes still waiting to reach the server, read back from the outbox on disk.
     *
     * They are part of the list, not a separate section: a person who saved an expense expects
     * to see it where every other expense is, with a mark saying it has not been sent yet.
     */
    var pendingExpenses by mutableStateOf<List<PendingExpense>>(emptyList())
        internal set

    /** Why the last attempt to send waiting changes failed, while they are still waiting. */
    var pendingSyncFailure by mutableStateOf<String?>(null)
        internal set

    internal val flushMutex = Mutex()
    internal var pendingSyncJob: Job? = null
    var balances by mutableStateOf<Map<String, Balance>>(emptyMap())
        internal set
    var reimbursements by mutableStateOf<List<Reimbursement>>(emptyList())
        internal set
    var categories by mutableStateOf<List<ExpenseCategory>>(emptyList())
        internal set

    var hasMoreExpenses by mutableStateOf(false)
        internal set
    var isLoadingMore by mutableStateOf(false)
        internal set

    /** A pull on the list, which reloads rather than pages. */
    var isRefreshing by mutableStateOf(false)
        internal set

    /** One per request, because they run concurrently and finish in any order. */
    var groupFailure by mutableStateOf<String?>(null)
        internal set
    var expensesFailure by mutableStateOf<String?>(null)
        internal set
    var balancesFailure by mutableStateOf<String?>(null)
        internal set

    /**
     * Showing a snapshot rather than the server's answer.
     *
     * Set when a load failed and the cache had the group, cleared by the next load that reaches
     * the server. The screen says so beside the group's status: what is on it is true as of
     * [cachedAt], and nothing new has been read.
     */
    var isOffline by mutableStateOf(false)

    /**
     * True once a read in this visit has actually failed to reach the instance.
     *
     * [isOffline] also means "this copy came from the disk", which is true for the moment a
     * snapshot is put up while the network is asked — that is not news. This is: the header
     * saying the group is offline before anything has gone wrong was simply wrong.
     */
    var readFailed by mutableStateOf(false)
        internal set

    /** When the snapshot on screen was taken, when [isOffline]. */
    var cachedAt by mutableStateOf<java.time.Instant?>(null)
        internal set

    // Compose state, not plain fields: an empty first page changes nothing else the screens
    // watch, so a plain flag would leave a new group's skeleton on screen for good.
    internal var didLoadExpenses by mutableStateOf(false)
    internal var didLoadBalances by mutableStateOf(false)
    internal var nextCursor = 0
    internal var client: TrpcClient? = null

    /** Who the local store says the person holding this phone is in this group. */
    var actorId by mutableStateOf<String?>(null)
        internal set

    /**
     * What has been looked for in this group before, newest first.
     *
     * Read once when the screen starts and kept in step with what is written, so the search page
     * can offer it back without reading the store on every frame.
     */
    var recentSearches by mutableStateOf<List<String>>(emptyList())
        private set

    /**
     * Records a search: at most once per spelling, newest first, and only the handful worth
     * offering. The store is the same rule, so the two cannot disagree.
     */
    fun rememberSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        if (recentSearches.firstOrNull().equals(trimmed, ignoreCase = true)) return
        recentSearches = (listOf(trimmed) + recentSearches.filterNot { it.equals(trimmed, true) })
            .take(RECENT_SEARCH_LIMIT)
        scope.launch { container.recentSearches.remember(groupId, trimmed) }
    }

    private suspend fun loadRecentSearches() {
        recentSearches = container.recentSearches.of(groupId)
    }

    /** The instance this group is on, once the screen knows. */
    var instanceUrl by mutableStateOf<String?>(null)
        internal set

    /**
     * Whether the instance behind this group stores receipt photographs.
     *
     * Spliit makes expense documents opt-in, and an instance without an S3 bucket simply refuses
     * the upload. Rather than offering a button that can only fail, the form is told before it is
     * opened; until the instance has answered the feature stays as it was, so a slow probe never
     * removes something the person was about to use.
     */
    var receiptsSupported by mutableStateOf(true)
        internal set

    /** What went wrong most recently, preferring the failure that explains the most. */
    val loadFailure: String?
        get() = groupFailure ?: expensesFailure ?: balancesFailure

    val didFailToLoad: Boolean get() = group == null && groupFailure != null

    /**
     * The first page hasn't landed, so an empty list means "not yet", not "none".
     *
     * Only the list's own read decides this. A group with no expenses is the case that made
     * that matter: a new one has nothing cached to draw, so waiting for the group as well left
     * the list on its skeleton behind an answer it already had.
     */
    val isLoadingExpenses: Boolean
        get() = expenses.isEmpty() && !didLoadExpenses

    val didFailToLoadExpenses: Boolean
        get() = expenses.isEmpty() && expensesFailure != null

    val isLoadingGroup: Boolean get() = group == null && groupFailure == null

    val isLoadingBalances: Boolean get() = !didLoadBalances

    val didFailToLoadBalances: Boolean
        get() = !didLoadBalances && balancesFailure != null

    /**
     * What each person paid and what they carry, folded from the expenses on screen.
     *
     * The server answers what the group spent and what one participant spent, but nothing that
     * puts a name on every other row. This is the same fold the web app's totals page draws its
     * participant section from: reimbursements are not spending, and a person's share is the
     * apportionment the balances tab charges them.
     */
    // Derived rather than recomputed: a fold over every expense is not something to run again
    // each time the composition reads the property, and the snapshot system can tell the reader
    // that the answer has not changed. It recomputes only when the group, its expenses or the
    // sweep's sums actually do.
    val participantTotals: List<ParticipantTotal> by derivedStateOf {
        val currentGroup = group
        if (currentGroup == null) {
            emptyList()
        } else {
            val sums = participantSums
            if (sums != null) {
                // The sweep over every page fills these; until it has, the rows on hand answer.
                currentGroup.participants
                    .mapIndexed { position, participant ->
                        ParticipantTotal(
                            participant = participant,
                            position = position,
                            paid = sums.paid[participant.id] ?: 0,
                            paidCount = sums.paidCount[participant.id] ?: 0,
                            share = sums.share[participant.id] ?: 0,
                        )
                    }
                    .sortedWith(
                        compareByDescending<ParticipantTotal> { it.paid }
                            .thenBy { it.position },
                    )
            } else {
                val counted = displayExpenses.filterNot { it.isReimbursement }
                val paid = HashMap<String, Int>()
                val paidCount = HashMap<String, Int>()
                val share = HashMap<String, Int>()
                for (expense in counted) {
                    paid[expense.paidBy.id] = (paid[expense.paidBy.id] ?: 0) + expense.amount
                    paidCount[expense.paidBy.id] = (paidCount[expense.paidBy.id] ?: 0) + 1
                    val parts = ExpenseShares.shares(
                        expense.id,
                        expense.amount,
                        expense.splitMode,
                        expense.paidFor,
                    )
                    for ((id, amount) in parts) {
                        share[id] = (share[id] ?: 0) + amount
                    }
                }
                currentGroup.participants
                    .mapIndexed { position, participant ->
                        ParticipantTotal(
                            participant = participant,
                            position = position,
                            paid = paid[participant.id] ?: 0,
                            paidCount = paidCount[participant.id] ?: 0,
                            share = share[participant.id] ?: 0,
                        )
                    }
                    .sortedWith(
                        compareByDescending<ParticipantTotal> { it.paid }
                            .thenBy { it.position },
                    )
            }
        }
    }

    /** Expenses grouped into the sections the list shows, newest bucket first. */
    val sections: List<ExpenseSection> by derivedStateOf { sectionsOf(displayExpenses) }

    /** Whether a row is a change that has not reached the server yet. */
    fun isPending(expenseId: String): Boolean = pendingExpenses.any { it.key == expenseId }

    /**
     * The server's rows with the waiting changes folded in: a queued create is drawn as itself,
     * and an expense with a queued edit or delete keeps the server's row (the newest version is
     * what will be sent).
     */
    internal val displayExpenses: List<ExpenseListItem> by derivedStateOf {
        applyPending(expenses)
    }

    private val balanceView: BalanceView by derivedStateOf { balancesWithPending() }

    /** What each person owes or is owed, with waiting changes folded in. */
    val displayBalances: Map<String, Balance> get() = balanceView.balances

    /** The payments that settle the group, with waiting changes folded in. */
    val displayReimbursements: List<Reimbursement> get() = balanceView.reimbursements

    /**
     * Draws waiting changes over server rows: creates are added, edits replace the card's
     * fields with the waiting version, and deletes hide the row.
     */
    internal fun applyPending(items: List<ExpenseListItem>): List<ExpenseListItem> {
        val queued = pendingExpenses
        if (queued.isEmpty()) return items
        val deletes = queued.filter { it.kind == PendingExpense.Kind.DELETE }
            .map { it.key }
            .toSet()
        val updates = queued.filter { it.kind == PendingExpense.Kind.UPDATE }
            .associateBy { it.key }
        val creates = queued.filter { it.kind == PendingExpense.Kind.CREATE }
            .mapNotNull { it.toListItem(group) }
        val rows = items.filterNot { it.id in deletes || it.id in creates.map { row -> row.id } }
            .map { row -> updates[row.id]?.applyTo(row, group) ?: row }
        return creates + rows
    }

    /**
     * The same overlay for a server search page: waiting creates and edits that match the
     * words are shown, and deletes are hidden. A waiting create was never on the server, so
     * the server's search cannot return it on its own.
     */
    internal fun applyPendingForSearch(
        items: List<ExpenseListItem>,
        query: String,
    ): List<ExpenseListItem> {
        val queued = pendingExpenses
        if (queued.isEmpty()) return items
        val needle = query.trim()
        val deletes = queued.filter { it.kind == PendingExpense.Kind.DELETE }
            .map { it.key }
            .toSet()
        val updates = queued.filter { it.kind == PendingExpense.Kind.UPDATE }
            .associateBy { it.key }
        val creates = queued.filter { it.kind == PendingExpense.Kind.CREATE }
            .filter { it.title.contains(needle, ignoreCase = true) }
            .map { it.toRow(group) }
        val rows = items.filterNot { it.id in deletes }
            .map { row -> updates[row.id]?.applyTo(row, group) ?: row }
        val missingUpdates = updates.values
            .filter { pending ->
                items.none { it.id == pending.key } &&
                    pending.title.contains(needle, ignoreCase = true)
            }
            .map { pending ->
                val known = displayExpenses.firstOrNull { it.id == pending.key }
                known
                    ?: pending.baseRow(group)?.let { pending.applyTo(it, group) }
                    ?: pending.toRow(group)
            }
        val known = rows.mapTo(HashSet()) { it.id } + creates.map { it.id }
        return creates + rows + missingUpdates.filterNot { it.id in known }
    }

    /** A fresh ID that no row on screen or in the outbox already uses. */
    fun mintExpenseId(): String {
        val used = HashSet<String>()
        used += expenses.map { it.id }
        used += pendingExpenses.map { it.key }
        used += searchResults.map { it.id }
        return generateSequence { io.github.emilshain.ettle.domain.ExpenseIds.mint() }
            .first { it !in used }
    }

    /** One formatter per group, not one per read: every row on screen asks for it. */
    val moneyFormatter: MoneyFormatter by derivedStateOf {
        MoneyFormatter(group?.currency.orEmpty(), group?.currencyCode)
    }

    fun participant(id: String): Participant? = group?.participants?.firstOrNull { it.id == id }

    /** Where someone sits in the group's participant list, which is what their colour comes from. */
    fun participantPosition(id: String): Int =
        group?.participants?.indexOfFirst { it.id == id }?.takeIf { it >= 0 } ?: 0

    /** Loads everything once per screen. */
    fun start() {
        if (client != null) return
        scope.launch { loadRecentSearches() }
        scope.launch {
            try {
                val instance = container.instanceForGroup(groupId)
                instanceUrl = instance
                client = container.client(instance)
                refreshActor()
                reload()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // Anything that went wrong before the network was even asked has to end the
                // skeleton too: a page that never reaches its reads is a failure, not a wait.
                if (groupFailure == null && group == null) groupFailure = Failures.message(error)
                if (!didLoadExpenses) {
                    expensesFailure = Failures.message(error)
                    didLoadExpenses = true
                }
                if (!didLoadBalances) {
                    balancesFailure = Failures.message(error)
                    didLoadBalances = true
                }
            }
            // Asked once the page has been read: the form is the only thing that needs the
            // answer, and the request it costs must not be one the list waits behind.
            scope.launch {
                val instance = instanceUrl ?: return@launch
                // Asked of every instance, spliit.app included. The web app does the same:
                // it reads the server's own flag for expense documents and shows the attach
                // card only when storage is on, so a hosted group is not blanked from its
                // address alone. An instance without storage answers with an error, and
                // only then is the row hidden.
                receiptsSupported = runCatching {
                    container.client(instance).supportsDocuments()
                }.getOrDefault(true)
            }
        }
    }

    /**
     * A network has come back: send the backlog, and re-read the group if it was showing a copy.
     *
     * Driven by the screen, not by this model's scope: an observer of a flow that never ends
     * belongs to the screen that is watching it.
     */
    fun retryWhenBackOnline() {
        if (reconnectJob?.isActive == true) return
        // The network being back does not mean the server answers on the first try: a Wi-Fi
        // handshake, a warm TLS session and a group that was being read all take a moment.
        // Keep trying for a little while rather than waiting for the person to leave and return.
        reconnectJob = scope.launch {
            // Reading the outbox is a file, so it happens in here rather than before the launch.
            refreshPending()
            if (pendingExpenses.isNotEmpty()) requestPendingSync()
            if (!isOffline && pendingExpenses.isEmpty()) return@launch
            repeat(RECONNECT_ATTEMPTS) { attempt ->
                reload()
                if (!isOffline && pendingExpenses.isEmpty()) return@launch
                if (attempt < RECONNECT_ATTEMPTS - 1) delay(RECONNECT_DELAY_MS)
            }
            // The read attempts are over, but waiting changes may still need to go out: the
            // queue keeps trying on its own while this screen is open.
            if (pendingExpenses.isNotEmpty()) requestPendingSync()
        }
    }

    suspend fun refreshActor() {
        val participants = group?.participants.orEmpty()
        actorId = if (participants.isEmpty()) {
            null
        } else {
            container.recentGroups.actorId(groupId, participants)
        }
    }

    fun retry() {
        scope.launch { reload() }
    }

    /**
     * The details in the snapshot, read once and then kept.
     *
     * They belong to another screen, so a snapshot write has to preserve them rather than
     * replace them with what this one loaded — but reading the file back on every write made
     * each save a read of the whole group as well.
     */
    internal var knownDetails: Map<String, ExpenseDetails>? = null

    /** What happened to a file full of expenses. */
    data class ImportOutcome(val created: Int, val failed: Int, val firstFailure: String?)

    var stats by mutableStateOf<GroupStatsResponse?>(null)
        internal set

    var isLoadingStats by mutableStateOf(false)
        internal set

    var statsFailure by mutableStateOf<String?>(null)
        internal set

    /**
     * This instance answers neither name the totals go by — neither `groups.stats.overview` nor
     * the `groups.stats.get` it replaced. Kept apart from a failure because there is nothing to
     * retry and nothing the user did wrong: the screen says so once and offers no button.
     */
    var statsUnavailable by mutableStateOf(false)
        internal set

    internal var statsParticipantId: String? = null
    internal var didRequestStats = false
    /** The figures on screen are this session's own fold, not an answer from the server. */
    internal var statsAreLocal = false
    /**
     * The last answer the server (or a cached one) gave, before any queued change was added.
     *
     * Kept apart from [stats] so a queued create is added once, and so an offline visit can
     * fall back to the whole group's total instead of a fold over whatever pages loaded.
     */
    internal var statsBase: GroupStatsResponse? = null
    internal var statsBaseParticipantId: String? = null

    val didFailToLoadStats: Boolean get() = stats == null && statsFailure != null && !statsUnavailable

    var categorySpending by mutableStateOf<List<CategorySpending>>(emptyList())
        internal set

    var isLoadingCategorySpending by mutableStateOf(false)
        internal set

    var categorySpendingFailure by mutableStateOf<String?>(null)
        internal set

    var monthlySpending by mutableStateOf(io.github.emilshain.ettle.domain.MonthlySpending())
        internal set

    internal var didLoadCategorySpending by mutableStateOf(false)

    /** Who paid what, summed over every page the sweep walked. Null until it has. */
    internal var participantSums: ParticipantSums? = null

    /**
     * True once every expense has been folded in and the result adds up.
     *
     * The stats endpoint and this sweep count the same expenses the same way — reimbursements out
     * of both — so the breakdown must sum to `totalGroupSpendings`. When it doesn't, the sweep was
     * cut short or the group moved underneath it, and a breakdown that doesn't add up to the total
     * printed above it is worse than no breakdown at all.
     */
    val categorySpendingReconciles: Boolean
        get() {
            val total = stats?.totalGroupSpendings ?: return false
            if (categorySpending.isEmpty()) return false
            return categorySpending.sumOf { it.total } == total
        }

    var activities by mutableStateOf<List<Activity>>(emptyList())
        internal set

    var hasMoreActivities by mutableStateOf(false)
        internal set

    var isLoadingMoreActivities by mutableStateOf(false)
        internal set

    var activitiesFailure by mutableStateOf<String?>(null)
        internal set

    internal var reconnectJob: Job? = null

    internal var didLoadActivities by mutableStateOf(false)
    internal var nextActivityCursor = 0

    val isLoadingActivities: Boolean
        get() = activities.isEmpty() && (!didLoadActivities || isLoadingGroup)

    val didFailToLoadActivities: Boolean
        get() = activities.isEmpty() && activitiesFailure != null

    /** The log in its own buckets, newest first. */
    val activitySections: List<ActivitySection>
        get() {
            // An activity of a kind this version does not know is dropped rather than drawn:
            // there is no honest sentence to put on the row.
            val describable = activities.filter { it.activityType.isRecognised }
            val days = LinkedHashMap<LocalDate, MutableList<Activity>>()
            for (activity in describable) {
                val day = activity.time.atZone(ZoneId.systemDefault()).toLocalDate()
                days.getOrPut(day) { mutableListOf() } += activity
            }
            return days.entries
                .sortedByDescending { it.key }
                .map { ActivitySection(it.key, it.value) }
        }

    /**
     * Search keeps its own results rather than narrowing [expenses], because the search screen and
     * the expenses tab are both alive — filtering the shared list would empty the list behind the
     * search field.
     */
    var searchResults by mutableStateOf<List<ExpenseListItem>>(emptyList())
        internal set

    var hasMoreSearchResults by mutableStateOf(false)
        internal set

    var isLoadingMoreSearchResults by mutableStateOf(false)
        internal set

    var isSearching by mutableStateOf(false)
        internal set

    var searchFailure by mutableStateOf<String?>(null)
        internal set

    var filter by mutableStateOf<String?>(null)
        internal set

    internal var didLoadSearch by mutableStateOf(false)
    internal var nextSearchCursor = 0

    val didFailToSearch: Boolean
        get() = searchResults.isEmpty() && searchFailure != null && !isSearching

    /** The search came back empty, which is a different sentence from "nothing typed yet". */
    val hasNoMatches: Boolean
        get() = filter != null && searchResults.isEmpty() && didLoadSearch && !isSearching

    /** Search results in the same buckets, so a result sits under the heading it would have had. */
    val searchSections: List<ExpenseSection>
        get() = sectionsOf(searchResults)

    /** An expense that has left the screen but not yet the server. */
    data class PendingDeletion(
        val expense: ExpenseListItem,
        /**
         * Where the row was, so undo puts it back where it was rather than at the top.
         *
         * Null when the row was not in the list at all — a search result is the case that
         * matters: putting it back here would add an expense to the list that the list never
         * had, under a search's name.
         */
        val index: Int?,
        /** Where the row was in the results, when the delete came from the search screen. */
        val searchIndex: Int?,
        /** Who the activity log should credit, captured when the row was swiped. */
        val actorId: String?,
    )

    var pendingDeletion by mutableStateOf<PendingDeletion?>(null)
        internal set

    internal var deletionJob: Job? = null

    internal companion object {
        const val PAGE_SIZE = 20
        const val UNDO_WINDOW = 5_000L
        const val SEARCH_DEBOUNCE = 250L

        /** How many times a group that came back into signal asks the server before giving up. */
        const val RECONNECT_ATTEMPTS = 8

        /** The pause between those attempts: long enough for a handshake, short enough to feel instant. */
        const val RECONNECT_DELAY_MS = 4_000L

        /** How many expenses one sweep page asks for, and how many pages it will walk. */
        const val SNAPSHOT_PAGE_SIZE = 100
        const val CATEGORY_PAGE_SIZE = 100
        const val CATEGORY_PAGE_LIMIT = 20
    }
}
