package io.github.emilshain.ettle.ui.group

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.ActiveParticipant
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Reimbursement
import io.github.emilshain.ettle.data.remote.DeleteGroupInput
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.domain.ExpenseFormDraft
import io.github.emilshain.ettle.domain.Failures
import io.github.emilshain.ettle.domain.GroupExport
import io.github.emilshain.ettle.domain.GroupFormDraft
import io.github.emilshain.ettle.domain.GroupLink
import io.github.emilshain.ettle.domain.ParticipantDraft
import io.github.emilshain.ettle.domain.ServerInstance
import io.github.emilshain.ettle.domain.SplitwiseCsv
import io.github.emilshain.ettle.domain.dateLabel
import io.github.emilshain.ettle.ui.activity.ActivityTab
import io.github.emilshain.ettle.ui.balances.BalancesTab
import io.github.emilshain.ettle.ui.expenses.ExpenseDetailScreen
import io.github.emilshain.ettle.ui.expenses.ExpenseFormSheet
import io.github.emilshain.ettle.ui.expenses.ExpenseListTab
import io.github.emilshain.ettle.ui.groups.ActiveUserPickerSheet
import io.github.emilshain.ettle.ui.groups.CurrencyPickerDialog
import io.github.emilshain.ettle.ui.search.ExpenseSearchTab
import io.github.emilshain.ettle.ui.settlements.SettlementsScreen
import io.github.emilshain.ettle.ui.theme.flexibleTopBarScrollBehavior
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveMenu
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.ParticipantDot
import io.github.emilshain.ettle.ui.theme.SelectionState
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonLine
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.topBarExit
import io.github.emilshain.ettle.ui.totals.TotalsTab
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The four pages, each with the icon the dock gave it. */
private data class GroupTab(val title: String, val icon: ImageVector)

private val GroupTabs = listOf(
    GroupTab("Expenses", Symbols.ReceiptLong),
    GroupTab("Balances", Symbols.Balance),
    GroupTab("Totals", Symbols.BarChart),
    GroupTab("Activity", Symbols.History),
)

/** Where the group screen is, when it isn't showing a tab. */
private enum class GroupDestination { TABS, SEARCH, SETTINGS, DETAIL, SETTLEMENTS }

/** The page the group screen is on, as far as the screen-to-screen transition is concerned. */
private enum class GroupPage { MAIN, SETTINGS, DETAIL, SETTLEMENTS }


/**
 * A group: its expenses, its balances, what it has spent, its notes, and who the person holding
 * the phone is in it.
 *
 * The tabs share one model, which is what lets an expense added on the first update the others
 * without any of them knowing about each other.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun GroupScreen(
    container: AppContainer,
    groupId: String,
    /** Opened straight onto the group's settings, for an edit from the home list. */
    openSettings: Boolean = false,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val model = remember(container, groupId) { GroupScreenModel(container, groupId, scope) }
    // One pager for the four tabs: tapping and swiping move the same state, so the pill has one
    // position to follow rather than two that could disagree.
    val pagerState = rememberPagerState(pageCount = { GroupTabs.size })
    // The group's header leaves as the pages scroll down and comes back on the way up.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var destination by remember {
        mutableStateOf(if (openSettings) GroupDestination.SETTINGS else GroupDestination.TABS)
    }
    var query by remember { mutableStateOf("") }
    var sheet by remember { mutableStateOf<ExpenseFormPresentation?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }
    var shareOpen by remember { mutableStateOf(false) }
    var confirmDeleteGroup by remember { mutableStateOf(false) }
    var isDeletingGroup by remember { mutableStateOf(false) }
    var deleteGroupFailure by remember { mutableStateOf<String?>(null) }
    var detailId by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<ExpenseDetails?>(null) }
    var detailFailure by remember { mutableStateOf<String?>(null) }
    var isLoadingDetail by remember { mutableStateOf(false) }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var searchCollapsed by remember { mutableStateOf(false) }
    // What a selection is looking for, typed into the field over the list itself. It is kept apart
    // from the search page's `query`: the page searches the server for the whole group, and this
    // one narrows the cards the selection is being made from.
    var inlineQuery by remember { mutableStateOf("") }
    // How many rows the last bulk delete took away. The list reads it to decide whether to animate
    // the change row by row or as one movement of the page.
    var bulkDeleteCount by remember { mutableStateOf(0) }

    /**
     * The expenses picked out by a long press.
     *
     * Only the expenses page has one: leaving the page, or the tab, ends it, so an action can
     * never be applied to something that is no longer on screen.
     */
    val expenseSelection = remember { SelectionState() }
    var confirmDeleteExpenses by remember { mutableStateOf(false) }
    val selectingExpenses =
        expenseSelection.active &&
            (destination == GroupDestination.SEARCH ||
                (destination == GroupDestination.TABS && pagerState.currentPage == 0))

    // Picking rows is about the header's actions, so the header must not leave: a scroll while
    // selecting brings it back and keeps it there, and the bar stops following the list until
    // the selection ends. The scroll behaviour given to the bar was only half of that — the bar
    // shows the header's name, but the band behind it, the tab strip and the room under them all
    // read the same offset, so they went on collapsing under a selection. The connection itself
    // is what is taken away, so the offset never moves while rows are picked.
    LaunchedEffect(selectingExpenses) {
        if (selectingExpenses) scrollBehavior.state.heightOffset = 0f
    }
    // A bulk change is over once the page has settled; until then the list knows not to animate
    // it row by row.
    LaunchedEffect(bulkDeleteCount) {
        if (bulkDeleteCount > 0) {
            delay(700)
            bulkDeleteCount = 0
        }
    }
    // A selection's field belongs to the selection: leaving it puts the field away, and the list
    // is the whole list again when the next one starts.
    LaunchedEffect(expenseSelection.active) {
        if (!expenseSelection.active) inlineQuery = ""
    }

    /** The expenses the list is showing, so "select all" picks what is actually there. */
    var visibleExpenseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    /** The search results on screen, so "select all" picks what is actually there. */
    var visibleSearchIds by remember { mutableStateOf<List<String>>(emptyList()) }
    /** What "select all" acts on: the page in front of the person. */
    val selectAllVisibleIds =
        if (destination == GroupDestination.SEARCH) visibleSearchIds else visibleExpenseIds

    // Import and export used to live on the settings screen; they are things done to the group,
    // so they belong in the group's own menu. The state sits here for the same reason.
    val groupContext = LocalContext.current
    var isExporting by remember { mutableStateOf(false) }
    var exportFailure by remember { mutableStateOf<String?>(null) }
    var pendingCsv by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    var importProgress by remember { mutableStateOf(0) }
    var importTotal by remember { mutableStateOf(0) }
    var pendingImport by remember { mutableStateOf<List<SplitwiseCsv.Row>?>(null) }
    var importFailure by remember { mutableStateOf<String?>(null) }
    var importSummary by remember { mutableStateOf<String?>(null) }

    val createCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val csv = pendingCsv
        pendingCsv = null
        if (uri == null || csv == null) return@rememberLauncherForActivityResult
        runCatching {
            groupContext.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("The chosen file could not be opened.")
        }.onFailure { error ->
            exportFailure = Failures.message(error, "Couldn’t write the file.")
        }
    }

    val openCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            groupContext.contentResolver.openInputStream(uri)?.use { stream ->
                SplitwiseCsv.parse(stream.readBytes().toString(Charsets.UTF_8))
            } ?: error("The chosen file could not be opened.")
        }.onSuccess { rows ->
            if (rows.isEmpty()) {
                importFailure = "No expenses were found in that file."
            } else {
                pendingImport = rows
            }
        }.onFailure { error ->
            importFailure = Failures.message(error, "That file is not an expense CSV.")
        }
    }

    fun importExpenses(rows: List<SplitwiseCsv.Row>) {
        pendingImport = null
        if (isImporting) return
        isImporting = true
        importTotal = rows.size
        importProgress = 0
        scope.launch {
            try {
                val outcome = model.importExpenses(rows) { done -> importProgress = done }
                importSummary = when {
                    outcome.created == 0 -> "Nothing was imported. ${outcome.firstFailure.orEmpty()}"
                    outcome.failed == 0 -> "${outcome.created} expenses imported."
                    else -> "${outcome.created} imported, ${outcome.failed} skipped. " +
                        outcome.firstFailure.orEmpty()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                importFailure = Failures.message(error, "The import did not finish.")
            } finally {
                isImporting = false
            }
        }
    }

    fun exportCsv() {
        if (isExporting) return
        isExporting = true
        scope.launch {
            try {
                val csv = model.exportSplitwiseCsv()
                pendingCsv = csv
                createCsv.launch(GroupExport.fileName(model.group?.name.orEmpty()))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                exportFailure = Failures.message(error, "Couldn’t export the expenses.")
            } finally {
                isExporting = false
            }
        }
    }

    LaunchedEffect(model) { model.start() }

    // Coming back into signal is the moment the backlog can go; it must not wait for the screen
    // to be reopened. Every reading that says a network is there is worth acting on: the model
    // does nothing when there is nothing waiting, and a missed change of state - the phone
    // reporting a network before it is usable, or two callbacks in a row - must not strand a
    // change on disk.
    LaunchedEffect(model) {
        container.connectivity.online.collect { online ->
            if (online) model.retryWhenBackOnline()
        }
    }
    // A delete the user has already asked for must not be lost to leaving the screen.
    DisposableEffect(model) { onDispose { model.flushPendingDeletion() } }
    // Restarting on every keystroke cancels the run before it, which is what makes the wait
    // inside `search` a debounce rather than a delay.
    LaunchedEffect(query) { model.search(query) }
    // The search icon belongs to the expenses page; any other tab takes it away.
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 0) searchCollapsed = false
    }
    // Search is still the expenses page: a selection started in the list narrows the list in
    // place, and a selection started in the search page comes back here with its words.
    LaunchedEffect(pagerState.currentPage, destination) {
        val onExpenses =
            destination == GroupDestination.TABS && pagerState.currentPage == 0
        if (!onExpenses && destination != GroupDestination.SEARCH) {
            expenseSelection.clear()
        }
    }
    // Back leaves the selection first: it is the last thing opened and the least to lose.
    BackHandler(enabled = selectingExpenses) { expenseSelection.clear() }

    // Back leaves the page this screen opened, not the group: search, an expense and the group's
    // settings are all pages of this screen, and closing the group from one of them loses the
    // place the person was working in.
    BackHandler(enabled = destination != GroupDestination.TABS) {
        query = ""
        destination = GroupDestination.TABS
    }

    val recentGroups by container.recentGroups.groups.collectAsState(initial = emptyList())
    val stored = recentGroups.firstOrNull { it.groupId == groupId }
    val group = model.group
    // Who the person holding the phone is. The screens that read one side of the ledger need it.
    val identity = group?.let { identityOf(stored, it) }

    // Asked on the way in, once, because nothing on the screen can answer "am I owed?" until it
    // is answered. It is not a toll gate: the sheet's own "Nobody" and a swipe down both leave the
    // person on the expenses they came for, and the group's settings can ask again at any time.
    // `asked` keeps a dismissal from reopening it while this visit lasts.
    var identityAsked by remember(groupId) { mutableStateOf(false) }
    LaunchedEffect(group?.id, stored, identity) {
        val loaded = group ?: return@LaunchedEffect
        // A group the list has not registered yet has nowhere to keep the answer.
        if (stored == null || identityAsked) return@LaunchedEffect
        if (loaded.participants.isEmpty()) return@LaunchedEffect
        // "Nobody" is an answer — a shared phone — so only a missing or stale one asks.
        if (identity != null || stored.activeParticipant == ActiveParticipant.Nobody) {
            return@LaunchedEffect
        }
        identityAsked = true
        pickerOpen = true
    }

    val openExpense: (String) -> Unit = { expenseId ->
        scope.launch {
            val expense = model.expense(expenseId) ?: return@launch
            sheet = ExpenseFormPresentation(
                draft = ExpenseFormDraft.editing(expense, group ?: return@launch),
                editing = expense,
                mintedId = expense.id,
            )
        }
    }

    // A tap on a row asks what it is before it asks how to change it, so the form is one step
    // further in than it used to be and the screen it opens onto can be read without editing.
    fun loadDetail(id: String) {
        isLoadingDetail = true
        detailFailure = null
        scope.launch {
            val loaded = model.expense(id)
            detail = loaded
            // Offline, an expense that was never opened has nothing to be drawn from; saying it
            // may have been deleted would blame the server for the phone's connection.
            detailFailure = when {
                loaded != null -> null
                model.isOffline -> "This expense isn’t saved on this phone. It needs a connection to open."
                else -> "This expense couldn’t be loaded. It may have been deleted."
            }
            isLoadingDetail = false
        }
    }

    val openDetail: (String) -> Unit = { id ->
        detailId = id
        detail = null
        destination = GroupDestination.DETAIL
        loadDetail(id)
    }

    /**
     * Opens the form on one selected expense, for the header's edit action: the same form the
     * expense's own page opens, so editing from a selection and editing from the row land in
     * the same place.
     */
    fun editExpense(id: String) {
        expenseSelection.clear()
        scope.launch {
            val expense = model.expense(id) ?: return@launch
            val current = group ?: return@launch
            sheet = ExpenseFormPresentation(
                draft = ExpenseFormDraft.editing(expense, current),
                editing = expense,
                mintedId = expense.id,
            )
        }
    }

    // The tabs and the search page are one page here: search grows out of the search bar
    // rather than arriving as a new screen. Settings, an expense and the settlements are pages
    // of their own, and push in from the trailing edge the way a stack does in SwiftUI.
    val page = when (destination) {
        GroupDestination.SETTINGS -> GroupPage.SETTINGS
        GroupDestination.DETAIL -> GroupPage.DETAIL
        GroupDestination.SETTLEMENTS -> GroupPage.SETTLEMENTS
        else -> GroupPage.MAIN
    }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState != GroupPage.MAIN
            // Slides only, the way SwiftUI pushes: nothing fades, so no frame shows the page
            // behind through a half-transparent screen — and the transform carries which of the
            // two is in front, which on the way back is the page being left.
            SpliitMotion.pageTransform(forward)
        },
        label = "group page",
    ) { page ->
    if (page == GroupPage.SETTINGS) {
        EditGroupScreen(
            group = group,
            model = model,
            stored = stored,
            onBack = { destination = GroupDestination.TABS },
            onIdentify = { pickerOpen = true },
        )
    } else if (page == GroupPage.DETAIL) {
        ExpenseDetailScreen(
            expense = detail,
            isLoading = isLoadingDetail,
            failure = detailFailure,
            formatter = model.moneyFormatter,
            actorId = model.actorId,
            participants = group?.participants.orEmpty(),
            onBack = { destination = GroupDestination.TABS },
            onRetry = { detailId?.let { loadDetail(it) } },
            onEdit = {
                val editing = detail
                val current = group
                if (editing != null && current != null) {
                    sheet = ExpenseFormPresentation(
                        draft = ExpenseFormDraft.editing(editing, current),
                        editing = editing,
                        mintedId = editing.id,
                    )
                }
            },
            // Deleting from here is the list's delete: the row leaves the list and the undo
            // window it already had is the way back.
            onDelete = {
                detailId?.let { model.requestDelete(it) }
                destination = GroupDestination.TABS
            },
        )
    } else if (page == GroupPage.SETTLEMENTS) {
        SettlementsScreen(
            model = model,
            identity = identity,
            identityKnown = stored != null,
            onBack = { destination = GroupDestination.TABS },
            onSettle = { reimbursement ->
                val current = group
                if (current != null) sheet = settlePresentation(reimbursement, current, model)
            },
        )
    } else {
        // A pushed page carries its own bar. The group's bar gets out of its way — it fades as
        // the page rises into the strip it leaves — so a push never stacks one bar over the
        // arriving page's own.
        val subPage = page != GroupPage.MAIN
        val headerAlpha by animateFloatAsState(
            targetValue = if (subPage) 0f else 1f,
            animationSpec = SpliitMotion.effectsDefault(),
            label = "group header alpha",
        )
        // How far the tabs come down once the header has left the screen: the page's own side
        // margin, so a bar pinned at the top floats off the edge instead of growing out of it.
        val pinnedGap = with(LocalDensity.current) { SpliitDimens.ScreenGutter.toPx() }

        val headerScroll = if (selectingExpenses) NoHeaderScroll else scrollBehavior.nestedScrollConnection
        Scaffold(
            modifier = if (destination == GroupDestination.SEARCH) {
                Modifier.nestedScroll(headerScroll)
            } else {
                Modifier
            },
            topBar = {
                // The bar is part of the header, not a thing floating over the pages: nothing
                // scrolls under it, so the first card can start where the header ends.
                //
                // The fill stops short of the strip's own block, though: it runs solid down to
                // where the tabs begin, then thins to nothing across the strip and the gap under
                // it, so the header ends in the page instead of on an edge. The strip itself is
                // left whole — it is a control, not part of the fill.
                val headerFill = MaterialTheme.colorScheme.background
                val stripShown = !selectingExpenses && destination != GroupDestination.SEARCH
                var stripBlock by remember { mutableStateOf(0) }
                Column(
                    modifier = Modifier
                        // The bar sits in the Scaffold's own top-bar slot, which already draws
                        // it above the pages. Raising it further put it over the pages while
                        // they slide in and out, so the transition played underneath it.
                        .drawBehind {
                            // The band ends where it always does relative to the bar — the bar
                            // plus the gap under it — so it has to travel with the bar when the
                            // bar is pinned away from the header. That makes the band the whole
                            // page from the top down once the header has gone, which is what
                            // the cards are fading into there.
                            val limit = scrollBehavior.state.heightOffsetLimit
                            val gone = if (limit == 0f) {
                                0f
                            } else {
                                (scrollBehavior.state.heightOffset / limit).coerceIn(0f, 1f)
                            }
                            val end = size.height + gone * pinnedGap
                            val band = if (stripShown) stripBlock.toFloat() else 0f
                            val start = (size.height - band).coerceIn(0f, size.height)
                            if (start > 0f) {
                                drawRect(color = headerFill, size = Size(size.width, start))
                            }
                            if (band > 0f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(headerFill, headerFill.copy(alpha = 0f)),
                                        startY = start,
                                        endY = end,
                                    ),
                                    topLeft = Offset(0f, start),
                                    size = Size(size.width, end - start),
                                )
                            }
                        },
                ) {
                // The bar's slots all leave the same way: the back arrow, the name and its
                // subtitle, and the actions ride up and out through the bar's top edge as it
                // collapses, instead of its bottom edge cutting them off one by one.
                val leavingTheBar = Modifier.topBarExit { scrollBehavior.state.heightOffset }
                CenterAlignedTopAppBar(
                // The header above already fills this area; the bar drawing its own block
                // would put a hard edge back across the bottom of the fade.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
                // A selection holds the bar open: its actions are the whole point of it, and
                // scrolling the list must not take them off the screen.
                scrollBehavior = if (selectingExpenses) null else scrollBehavior,
                    title = {
                        Column(modifier = leavingTheBar) {
                        if (selectingExpenses) {
                            // Left, like the home page's: the count is what the bar is saying, and
                            // the actions it applies to are on the right. Unbolded and in the
                            // highlight's tone, so it states the selection rather than announcing
                            // it over the group's name.
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = expenseSelection.count.toString(),
                                    style = SpliitType.RowTitle,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val current = group
                            if (destination == GroupDestination.SEARCH) {
                                Text(
                                    text = "Search",
                                    style = SpliitType.RowTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (current != null) {
                                Text(
                                    text = current.name,
                                    style = SpliitType.RowTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                // The bar keeps the name's place while the group is on its way,
                                // rather than emptying itself: a bar with nothing in it reads as
                                // a group that lost its name, not as one about to be named. A
                                // group read before answers from its cache, so this line is only
                                // ever the first visit.
                                SkeletonLine(modifier = Modifier.width(132.dp), height = 18.dp)
                            }
                            // What the group is, where the screen's own tabs can't say it.
                            // Shrunk rather than removed, so opening search does not make the
                            // whole page jump up by a line. It leaves for search, where the
                            // field takes the bar's whole height, and stays for a page pushed
                            // over the header: that page covers the line, it does not replace it.
                            AnimatedVisibility(
                                visible = destination != GroupDestination.SEARCH && group != null,
                                enter = expandVertically(SpliitMotion.spatialDefault()) +
                                    fadeIn(SpliitMotion.effectsFast()),
                                exit = shrinkVertically(SpliitMotion.spatialFast()) +
                                    fadeOut(SpliitMotion.effectsFast()),
                            ) {
                                group?.let { GroupSubtitle(group = it, model = model) }
                            }
                        }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            modifier = leavingTheBar,
                            onClick = {
                                when {
                                    selectingExpenses -> expenseSelection.clear()

                                    destination == GroupDestination.SEARCH -> {
                                        destination = GroupDestination.TABS
                                        query = ""
                                    }

                                    else -> onBack()
                                }
                            },
                        ) {
                            Icon(
                                when {
                                    selectingExpenses -> Symbols.Close
                                    destination == GroupDestination.SEARCH -> Symbols.Close
                                    else -> Symbols.ArrowBack
                                },
                                contentDescription = when {
                                    selectingExpenses -> "Stop selecting"
                                    destination == GroupDestination.SEARCH -> "Close search"
                                    else -> "Back"
                                },
                                tint = if (selectingExpenses) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    LocalContentColor.current
                                },
                            )
                        }
                    },
                    actions = {
                        if (selectingExpenses) {
                            // Edit is a one-at-a-time action, so it is only there for one row.
                            if (expenseSelection.count == 1) {
                                IconButton(
                                    modifier = leavingTheBar,
                                    onClick = { expenseSelection.ids.firstOrNull()?.let(::editExpense) },
                                ) {
                                    Icon(
                                        Symbols.Edit,
                                        contentDescription = "Edit expense",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(
                                modifier = leavingTheBar,
                                onClick = {
                                    if (expenseSelection.containsAll(selectAllVisibleIds)) {
                                        expenseSelection.clear()
                                    } else {
                                        expenseSelection.selectAll(selectAllVisibleIds)
                                    }
                                },
                            ) {
                                Icon(
                                    Symbols.SelectAll,
                                    contentDescription = "Select all",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                modifier = leavingTheBar,
                                onClick = { confirmDeleteExpenses = true },
                            ) {
                                Icon(
                                    Symbols.DeleteOutline,
                                    contentDescription = "Delete expenses",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else if (destination == GroupDestination.TABS && group != null) {
                            // The search bar scrolls under the header, so the header carries a
                            // small search of its own once it does.
                            if (searchCollapsed && pagerState.currentPage == 0) {
                                IconButton(
                                    modifier = leavingTheBar,
                                    onClick = { destination = GroupDestination.SEARCH },
                                ) {
                                    Icon(
                                        Symbols.Search,
                                        contentDescription = "Search expenses",
                                    )
                                }
                            }
                            // Everything done to the group rather than inside it, in one menu:
                            // handing it on, changing what it is, moving its expenses in and out,
                            // and getting rid of it.
                            Box(modifier = leavingTheBar) {
                                IconButton(onClick = { groupMenuOpen = true }) {
                                    Icon(
                                        Symbols.MoreVert,
                                        contentDescription = "Group actions",
                                    )
                                }
                                ExpressiveMenu(
                                    expanded = groupMenuOpen,
                                    onDismissRequest = { groupMenuOpen = false },
                                ) {
                                    ExpressiveMenuItem(
                                        text = "Share",
                                        leadingIcon = Symbols.Share,
                                        onClick = {
                                            groupMenuOpen = false
                                            shareOpen = true
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = "Edit group",
                                        leadingIcon = Symbols.Edit,
                                        onClick = {
                                            groupMenuOpen = false
                                            destination = GroupDestination.SETTINGS
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = if (isImporting) {
                                            "Importing $importProgress of $importTotal…"
                                        } else {
                                            "Import from CSV"
                                        },
                                        leadingIcon = Symbols.UploadFile,
                                        onClick = {
                                            groupMenuOpen = false
                                            openCsv.launch(
                                                arrayOf(
                                                    "text/csv",
                                                    "text/comma-separated-values",
                                                    "text/plain",
                                                ),
                                            )
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = if (isExporting) "Preparing the file…" else "Export as CSV",
                                        leadingIcon = Symbols.FileDownload,
                                        onClick = {
                                            groupMenuOpen = false
                                            exportCsv()
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = "Delete group",
                                        leadingIcon = Symbols.DeleteForever,
                                        destructive = true,
                                        onClick = {
                                            groupMenuOpen = false
                                            confirmDeleteGroup = true
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
                // The four pages, in the header and under the name: the same pill the group had
                // before the dock. It is a row of the header, not part of the bar — the bar is
                // the group's name and it leaves when the page is read, while the tabs are how
                // the page is chosen and stay where the thumb left them.
                AnimatedVisibility(
                    // Only the strip the tabs sit in fades as a page is pushed over it. The bar
                    // above it is the group's real heading: it stays at full strength until the
                    // arriving page covers it, because a heading that fades while it is still
                    // the only thing on screen reads as the group leaving before the page has
                    // arrived. The fade stops where the heading begins.
                    modifier = Modifier
                        .graphicsLayer { alpha = headerAlpha }
                        // The bar is pinned: as the header leaves, the tabs stop at the top of
                        // the page with the side margin above them. At rest the offset is
                        // nothing, so the gap under the header stays exactly what it was.
                        .offset {
                            val limit = scrollBehavior.state.heightOffsetLimit
                            val gone = if (limit == 0f) {
                                0f
                            } else {
                                (scrollBehavior.state.heightOffset / limit).coerceIn(0f, 1f)
                            }
                            IntOffset(0, (gone * pinnedGap).roundToInt())
                        }
                        .onSizeChanged { stripBlock = it.height },
                    // The tabs stay for every page this one pushes — an expense, the settlements,
                    // the group's settings — and leave only for a selection, which is about the
                    // page it was started on, and for search, which grows over the page.
                    visible = !selectingExpenses && destination != GroupDestination.SEARCH,
                    // Grown and shrunk rather than added and removed: opening search must not
                    // move everything below the header in a single frame.
                    enter = expandVertically(SpliitMotion.spatialDefault()) +
                        fadeIn(SpliitMotion.effectsDefault()),
                    exit = shrinkVertically(SpliitMotion.spatialFast()) +
                        fadeOut(SpliitMotion.effectsFast()),
                ) {
                    GroupPillTabs(
                        selected = pagerState.currentPage,
                        onSelect = { page ->
                            scope.launch { pagerState.animateScrollToPage(page) }
                        },
                    )
                }
                }
            },
        ) { padding ->
            // The pages run under the header. The header's fill is what a card disappears
            // into as it scrolls up — it is opaque at the top and thins to nothing across the
            // tab strip's band — so the pages must be behind it, and each page opens with the
            // header's height as its own top padding: the first card starts where the header
            // ends, and every card after it scrolls up into the fade.
            val headerInset = padding.calculateTopPadding()
            val layoutDirection = LocalLayoutDirection.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    // Everything the header covers is left to the header: its own top inset,
                    // then the pages, which take the same height back as content padding.
                    .padding(
                        start = padding.calculateStartPadding(layoutDirection),
                        end = padding.calculateEndPadding(layoutDirection),
                        bottom = padding.calculateBottomPadding(),
                    )
                    .consumeWindowInsets(padding),
            ) {
                when {
                    group == null && model.isLoadingGroup ->
                        GroupPageSkeleton(topInset = headerInset)

                    group == null && model.didFailToLoad -> EmptyState(
                        art = EmptyStateArt.Icon(Symbols.Warning, EmptyArtShape.Sunny),
                        title = "Couldn’t load the group",
                        description = model.loadFailure,
                    ) {
                        Button(onClick = { model.retry() }) { Text("Try again") }
                    }

                    // Search is the same page as the tabs, with the bar grown into a field.
                    group != null -> SharedTransitionLayout {
                        AnimatedContent(
                            targetState = destination,
                            transitionSpec = {
                                // Opening search crossfades under the field that grew into it.
                                // Closing it fades both ways on the fast spring: the search
                                // page's backdrop used to hang over the list until the incoming
                                // page had finished arriving.
                                if (targetState == GroupDestination.SEARCH) {
                                    fadeIn(SpliitMotion.effectsDefault()) togetherWith
                                        ExitTransition.None
                                } else {
                                    fadeIn(SpliitMotion.effectsFast()) togetherWith
                                        fadeOut(SpliitMotion.effectsFast())
                                }
                            },
                            label = "group destination",
                        ) { target ->
                            // Both AnimatedContents here are the same scope type, so take this
                            // one's before stepping into the shared-transition scope below.
                            val visibility = this
                            val morph = with(this@SharedTransitionLayout) {
                                Modifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState("group-search"),
                                    animatedVisibilityScope = visibility,
                                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                    enter = fadeIn(SpliitMotion.effectsDefault()),
                                    exit = fadeOut(SpliitMotion.effectsFast()),
                                )
                            }
                            if (target == GroupDestination.SEARCH) {
                                ExpenseSearchTab(
                                    model = model,
                                    query = query,
                                    onQueryChange = { query = it },
                                    selection = expenseSelection,
                                    onVisibleExpenses = { visibleSearchIds = it },
                                    // Picking a result is picking from the list it came from:
                                    // the page hands over to the tab, carrying the words with it,
                                    // so the cards being added to are the ones on screen.
                                    onStartSelection = { id ->
                                        inlineQuery = query
                                        query = ""
                                        destination = GroupDestination.TABS
                                        expenseSelection.start(id)
                                    },
                                    onEdit = openDetail,
                                    fieldMorph = morph,
                                    topInset = headerInset,
                                    recentSearches = model.recentSearches,
                                    onPickRecent = { query = it },
                                    onSubmitted = model::rememberSearch,
                                )
                            } else {
                            // A pull anywhere on the group reloads it: the four pages are one
                            // subject, and a gesture that only worked on the first of them (and
                            // not on an empty list) read as broken.
                            val refreshState = rememberPullToRefreshState()
                            PullToRefreshBox(
                                isRefreshing = model.isRefreshing,
                                onRefresh = { model.refresh() },
                                state = refreshState,
                                indicator = {
                                    PullToRefreshDefaults.LoadingIndicator(
                                        state = refreshState,
                                        isRefreshing = model.isRefreshing,
                                        // PullToRefreshDefaults draws its 48dp circle at the
                                        // bottom of an 80dp slot, so the header inset alone
                                        // leaves it over the first card. Lift the slot by the
                                        // 32dp above the circle plus the tab gap, less 4dp,
                                        // so the circle rests just below the tab bar.
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(
                                                y = headerInset - SpliitDimens.TabBarGap - 28.dp,
                                            ),
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                // The pages themselves are the gesture: a swipe moves one page
                                // across, and the pill in the header answers before they settle.
                                HorizontalPager(
                                    state = pagerState,
                                    // PullToRefreshBox must retract an active pull before the header
                                    // can consume the upward drag.
                                    modifier = Modifier.fillMaxSize().nestedScroll(headerScroll),
                                ) { page ->
                                    when (page) {
                                        0 -> ExpenseListTab(
                                            model = model,
                                            selection = expenseSelection,
                                            onVisibleExpenses = { visibleExpenseIds = it },
                                            searchBarMorph = morph,
                                            onAdd = {
                                                sheet = createPresentation(group, model, stored)
                                            },
                                            onEdit = openDetail,
                                            onOpenSettlements = {
                                                destination = GroupDestination.SETTLEMENTS
                                            },
                                            // While rows are picked, the field belongs to
                                            // this list; the page is only opened from a list
                                            // that is not in the middle of a selection.
                                            onSearch = {
                                                if (!expenseSelection.active) {
                                                    destination = GroupDestination.SEARCH
                                                }
                                            },
                                            query = inlineQuery,
                                            onQueryChange = { inlineQuery = it },
                                            inlineSearch = expenseSelection.active,
                                            bulkChange = bulkDeleteCount,
                                            onSearchCollapsed = { searchCollapsed = it },
                                            topInset = headerInset,
                                        )

                                        1 -> BalancesTab(
                                            model = model,
                                            identity = identity,
                                            identityIsNobody = stored?.activeParticipant ==
                                                ActiveParticipant.Nobody,
                                            onIdentify = { pickerOpen = true },
                                            onOpenSettlements = {
                                                destination = GroupDestination.SETTLEMENTS
                                            },
                                            onSettle = { reimbursement ->
                                                sheet = settlePresentation(
                                                    reimbursement,
                                                    group,
                                                    model,
                                                )
                                            },
                                            topInset = headerInset,
                                        )

                                        2 -> TotalsTab(
                                            model = model,
                                            identity = identity,
                                            identityIsNobody = stored?.activeParticipant ==
                                                ActiveParticipant.Nobody,
                                            onIdentify = { pickerOpen = true },
                                            topInset = headerInset,
                                        )

                                        else -> ActivityTab(
                                            model = model,
                                            onEdit = openExpense,
                                            topInset = headerInset,
                                        )
                                    }
                                }
                            }
                        }
                            }
                        }
                    }
                }
            }
        }
    }

    sheet?.let { presentation ->
        val current = model.group ?: return@let
        ExpenseFormSheet(
            container = container,
            group = current,
            editing = presentation.editing,
            initialDraft = presentation.draft,
            mintedExpenseId = presentation.mintedId,
            categories = model.categories,
            receiptsEnabled = model.receiptsSupported,
            instanceUrl = model.instanceUrl ?: ServerInstance.DEFAULT_BASE_URL,
            actorId = model.actorId,
            // The page has already learnt that this instance is not answering. That is what
            // saving must go on — not a fresh attempt that waits out the timeout again.
            readsFailed = model.expensesFailure != null || model.isOffline,
            onDismiss = { sheet = null },
            onSaved = {
                sheet = null
                model.reloadAfterExpenseChange()
                // An edit from the detail screen has to come back to it, so the screen behind the
                // form isn't the version before the change.
                detailId?.let { loadDetail(it) }
            },
        )
    }

    if (confirmDeleteGroup && group != null) {
        val current = group
        AlertDialog(
            onDismissRequest = { if (!isDeletingGroup) confirmDeleteGroup = false },
            // Deleting a group is the one deletion with nothing behind it, so it carries the
            // mark that says so rather than the bin an expense's own delete uses.
            icon = { Icon(Symbols.DeleteForever, contentDescription = null) },
            title = { Text("Delete this group?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        // The link keeps working through the grace period — the group is only
                        // given a deletion date — so this must not promise that access ends now.
                        "“${current.name}” and its expenses will be scheduled for deletion. " +
                            "Until then, its link still works.",
                    )
                    // The server's own rule, said where the decision is made: `groups.delete`
                    // only sets a deletion date, and a purge deletes what is left after it.
                    Text(
                        "Deleting a group starts a 30-day deactivation period. After that, all " +
                            "of its data is permanently deleted and unrecoverable.",
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingGroup,
                    onClick = {
                        isDeletingGroup = true
                        scope.launch {
                            try {
                                container.clientForGroup(groupId).call(
                                    SpliitApi.deleteGroup(
                                        DeleteGroupInput(
                                            groupId = groupId,
                                            groupName = current.name,
                                            participantId = model.actorId,
                                        ),
                                    ),
                                )
                                container.recentGroups.forget(groupId)
                                container.recentSearches.clear(groupId)
                                container.groupCache.forget(groupId)
                                confirmDeleteGroup = false
                                onBack()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                deleteGroupFailure =
                                    Failures.message(error, "Couldn’t delete the group.")
                            } finally {
                                isDeletingGroup = false
                            }
                        }
                    },
                ) {
                    Text(
                        text = if (isDeletingGroup) "Deleting…" else "Delete",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingGroup,
                    onClick = { confirmDeleteGroup = false },
                ) { Text("Cancel") }
            },
        )
    }

    deleteGroupFailure?.let { message ->
        AlertDialog(
            onDismissRequest = { deleteGroupFailure = null },
            title = { Text("Couldn’t delete the group") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { deleteGroupFailure = null }) { Text("OK") }
            },
        )
    }

    if (confirmDeleteExpenses) {
        AlertDialog(
            onDismissRequest = { confirmDeleteExpenses = false },
            title = {
                Text(
                    if (expenseSelection.count == 1) {
                        "Delete this expense?"
                    } else {
                        "Delete ${expenseSelection.count} expenses?"
                    },
                )
            },
            text = {
                Text(
                    if (expenseSelection.count == 1) {
                        "It is removed from the group for everyone."
                    } else {
                        "They are removed from the group for everyone."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ids = expenseSelection.ids
                        expenseSelection.clear()
                        confirmDeleteExpenses = false
                        // Said before the rows go, so the list draws the change as one
                        // movement from the first frame rather than switching halfway.
                        bulkDeleteCount = ids.size
                        model.deleteExpenses(ids)
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteExpenses = false }) { Text("Cancel") }
            },
        )
    }

    if (shareOpen && group != null) {
        GroupShareSheet(
            groupName = group.name,
            url = GroupLink.shareUrl(
                groupId = groupId,
                instanceUrl = model.instanceUrl ?: ServerInstance.DEFAULT_BASE_URL,
            ),
            onDismiss = { shareOpen = false },
        )
    }

    if (pickerOpen && group != null) {
        ActiveUserPickerSheet(
            group = group,
            selection = stored?.activeParticipant,
            onSelect = { participant ->
                scope.launch {
                    container.recentGroups.setActiveParticipant(participant, groupId)
                    model.refreshActor()
                }
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }

    pendingImport?.let { rows ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import ${rows.size} expenses?") },
            text = {
                Text(
                    "They are added to this group as new expenses, with the people and the " +
                        "split the file states. Importing twice duplicates them.",
                )
            },
            confirmButton = { TextButton(onClick = { importExpenses(rows) }) { Text("Import") } },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }

    importSummary?.let { message ->
        MessageDialog(
            title = "Imported",
            message = message,
            onDismiss = { importSummary = null },
        )
    }

    importFailure?.let { message ->
        MessageDialog(
            title = "Couldn’t import the expenses",
            message = message,
            onDismiss = { importFailure = null },
        )
    }

    exportFailure?.let { message ->
        MessageDialog(
            title = "Couldn’t export the expenses",
            message = message,
            onDismiss = { exportFailure = null },
        )
    }
}

/** A scroll connection that consumes nothing: the header stays where it is. */
private val NoHeaderScroll = object : NestedScrollConnection {}

/**
 * The tabs as one pill, with the selection riding inside it.
 *
 * A stock TabRow draws the selection as an underline, which reads as "page". A pill in a track
 * reads as "choice", and the change of page is something the thumb sees before the content lands.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GroupPillTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The tabs are as wide as their own names, and the chosen one is wider still by the icon it
    // carries. Their widths are measured rather than assumed, so the pill can be slid to the
    // chosen tab and stretched to its size — the travel the dock's indicator used to have.
    val textWidths = remember {
        mutableStateListOf<Int>().apply { repeat(GroupTabs.size) { add(0) } }
    }
    val density = LocalDensity.current
    val iconBlock = with(density) { (TabIconSize + SpliitDimens.Space75).toPx() }
    val sides = with(density) { TabSidePadding.toPx() * 2f }
    val widths = GroupTabs.indices.map { textWidths[it] + sides }
    val measured = textWidths.all { it > 0 }
    // The Material motion scheme gives the pill the same expressive springs as the framework's
    // controls, and Reduce motion snaps them through the theme.
    val motion = MaterialTheme.motionScheme
    val slide by animateDpAsState(
        targetValue = with(density) { widths.take(selected).sum().toDp() },
        animationSpec = motion.defaultSpatialSpec(),
        label = "tab pill slide",
    )
    val stretch by animateDpAsState(
        targetValue = with(density) { (widths[selected] + iconBlock).toDp() },
        animationSpec = motion.defaultSpatialSpec(),
        label = "tab pill width",
    )

    // No scrim and no fade: the bar sits on its own row of the header, with nothing passing
    // behind it to hide.
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            // As wide as the tabs it holds rather than as wide as the page: the chosen tab grows
            // by an icon, so a fixed quarter of the screen would either clip the pill or leave
            // the bar padded out with nothing.
            modifier = Modifier.padding(horizontal = SpliitDimens.ScreenGutter),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            // 48dp: a tab is a touch target before it is a pill.
            Box(modifier = Modifier.padding(4.dp).height(40.dp)) {
                if (measured) {
                    Box(
                        modifier = Modifier
                            .offset(x = slide)
                            .width(stretch)
                            .fillMaxHeight()
                            .background(
                                MaterialTheme.colorScheme.secondaryContainer,
                                RoundedCornerShape(50),
                            ),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GroupTabs.forEachIndexed { index, tab ->
                        GroupPillTab(
                            tab = tab,
                            selected = index == selected,
                            onClick = { onSelect(index) },
                            onLabelMeasured = { textWidths[index] = it },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(SpliitDimens.TabBarGap))
    }
}

/** How much room a tab's name keeps on each side, and how big the icon in the pill is. */
private val TabSidePadding = 12.dp
private val TabIconSize = 16.dp

/**
 * One page's tab: its name, and — inside the highlight, only while it is the chosen one — the
 * icon the dock gave that page.
 *
 * The name is measured as it is drawn, so the pill behind it knows where the tab is and how wide
 * it is without the bar having to assume a quarter of the screen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GroupPillTab(
    tab: GroupTab,
    selected: Boolean,
    onClick: () -> Unit,
    onLabelMeasured: (Int) -> Unit,
) {
    // A tab is a choice in a contained track, not a button: the ripple washing over the pill read
    // as a press on glass. It dips instead.
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) { onClick() }
            .pressScale(interaction, pressedScale = 0.94f)
            .padding(horizontal = TabSidePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val motion = MaterialTheme.motionScheme
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(motion.fastSpatialSpec()) +
                fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkHorizontally(motion.fastSpatialSpec()) +
                fadeOut(motion.fastEffectsSpec()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    modifier = Modifier.size(TabIconSize),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.width(SpliitDimens.Space75))
            }
        }
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.onSizeChanged { onLabelMeasured(it.width) },
        )
    }
}

/**
 * How many people are in the group, and whether this is a copy.
 *
 * The count is the one fact the header can give about a group, and it is as true offline as the
 * snapshot it came from; the word beside it says how fresh that snapshot is.
 */
@Composable
private fun GroupSubtitle(group: Group, model: GroupScreenModel) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            Symbols.People,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The count is the point: it is as true offline as the snapshot it came from, so it is
        // shown whether or not the server answered, with a word when it did not.
        Text(
            text = group.participants.size.toString(),
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (model.readFailed) {
            Text(
                text = "· offline",
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the form is being opened for: a new expense, an edit, or a settlement. */
private data class ExpenseFormPresentation(
    val draft: ExpenseFormDraft,
    val editing: io.github.emilshain.ettle.data.model.ExpenseDetails?,
    val mintedId: String,
)

private fun createPresentation(
    group: Group,
    model: GroupScreenModel,
    stored: RecentGroup?,
): ExpenseFormPresentation = ExpenseFormPresentation(
    draft = ExpenseFormDraft.creatingIn(
        group = group,
        paidBy = model.actorId,
        defaultSplit = stored?.defaultSplit,
    ),
    editing = null,
    mintedId = model.mintExpenseId(),
)

private fun settlePresentation(
    reimbursement: Reimbursement,
    group: Group,
    model: GroupScreenModel,
): ExpenseFormPresentation {
    val from = model.participant(reimbursement.from)?.name ?: "someone"
    val to = model.participant(reimbursement.to)?.name ?: "someone"
    return ExpenseFormPresentation(
        draft = ExpenseFormDraft.settling(
            reimbursement = reimbursement,
            group = group,
            title = "Payment from $from to $to",
        ),
        editing = null,
        mintedId = model.mintExpenseId(),
    )
}

/** The person holding the phone, when the store says somebody the group still has. */
private fun identityOf(
    stored: RecentGroup?,
    group: Group,
): io.github.emilshain.ettle.data.model.Participant? =
    (ActiveParticipant.resolve(stored?.activeParticipant, group.participants)
        as? ActiveParticipant.Participant)
        ?.let { answer -> group.participants.firstOrNull { it.id == answer.id } }

/** The group's own facts, one step in from the gear in the toolbar. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditGroupScreen(
    group: Group?,
    model: GroupScreenModel,
    stored: RecentGroup?,
    onBack: () -> Unit,
    onIdentify: () -> Unit,
) {
    val scrollBehavior = flexibleTopBarScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Edit group") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Symbols.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            if (group == null) {
                SettingsSkeleton()
            } else {
                SettingsTab(
                    group = group,
                    model = model,
                    stored = stored,
                    onIdentify = onIdentify,
                )
            }
        }
    }
}

/**
 * The group's own facts, the identity a new expense starts from, and the two things that change
 * the group itself rather than anything in it.
 */
@Composable
private fun SettingsTab(
    group: Group,
    model: GroupScreenModel,
    stored: RecentGroup?,
    onIdentify: () -> Unit,
) {
    val identity = identityOf(stored, group)
    val scope = rememberCoroutineScope()

    // The group's own facts, edited where they are read: the fields are the screen. The form it
    // started from is kept rather than rebuilt for the comparison: a participant row carries an
    // id of its own, so asking the group for its form twice never gives the same object, and
    // every untouched page used to look edited.
    var pristine by remember(group.id) { mutableStateOf(GroupFormDraft.editing(group)) }
    var draft by remember(group.id) { mutableStateOf(pristine) }
    var hasAttemptedSave by remember(group.id) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailure by remember { mutableStateOf<String?>(null) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    val isDirty = draft != pristine

    fun save() {
        hasAttemptedSave = true
        if (!draft.isValid || !isDirty || isSaving) return
        isSaving = true
        saveFailure = null
        scope.launch {
            try {
                model.updateGroup(draft.formValues)
                pristine = GroupFormDraft.editing(model.group ?: group)
                draft = pristine
                hasAttemptedSave = false
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                saveFailure = Failures.message(error, "Couldn’t save the group.")
            } finally {
                isSaving = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        // Every card is a side of the one above or below it, so the page reads as one grouped
        // list rather than a scattering of tiles.
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Card(first = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Group", style = SpliitType.SectionHeader)
                        Spacer(Modifier.weight(1f))
                        // Nothing to save is not a dead button to press: it is a page that
                        // has been saved, and it says so quietly until something is typed in
                        // it again.
                        if (isSaving) {
                            Button(onClick = {}, enabled = false) { Text("Saving…") }
                        } else if (isDirty) {
                            TextButton(
                                onClick = {
                                    draft = pristine
                                    hasAttemptedSave = false
                                },
                            ) { Text("Reset") }
                            Button(onClick = { save() }) { Text("Save") }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space100),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Symbols.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Saved",
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { draft = draft.copy(name = it) },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (hasAttemptedSave) {
                        draft.problems.firstOrNull {
                            it is GroupFormDraft.Problem.NameTooShort ||
                                it is GroupFormDraft.Problem.NameTooLong
                        }?.let { FieldProblem(it.message) }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCurrencyPicker = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Currency", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = settingsCurrencySummary(draft),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            Symbols.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (draft.usesCustomSymbol) {
                        OutlinedTextField(
                            value = draft.currency,
                            onValueChange = { draft = draft.copy(currency = it) },
                            label = { Text("Currency symbol") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (hasAttemptedSave) {
                            draft.problems.firstOrNull {
                                it is GroupFormDraft.Problem.CurrencyMissing ||
                                    it is GroupFormDraft.Problem.CurrencyTooLong
                            }?.let { FieldProblem(it.message) }
                        }
                    }
                    if (
                        hasAttemptedSave &&
                        draft.problems.contains(GroupFormDraft.Problem.CurrencyCodeInvalid)
                    ) {
                        FieldProblem(GroupFormDraft.Problem.CurrencyCodeInvalid.message)
                    }

                    OutlinedTextField(
                        value = draft.information,
                        onValueChange = { draft = draft.copy(information = it) },
                        label = { Text("Notes") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Participants", style = SpliitType.SectionHeader)
                    draft.participants.forEachIndexed { index, participant ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ParticipantDot(position = index, size = 9.dp)
                                OutlinedTextField(
                                    value = participant.name,
                                    onValueChange = { newName ->
                                        draft = draft.copy(
                                            participants = draft.participants.map {
                                                if (it.id == participant.id) {
                                                    it.copy(name = newName)
                                                } else {
                                                    it
                                                }
                                            },
                                        )
                                    },
                                    label = { Text("Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        draft = draft.copy(
                                            participants = draft.participants.filterNot {
                                                it.id == participant.id
                                            },
                                        )
                                    },
                                ) {
                                    Icon(
                                        Symbols.PersonRemove,
                                        contentDescription = "Remove participant",
                                    )
                                }
                            }
                            if (hasAttemptedSave) {
                                draft.problemsForParticipant(participant.id).firstOrNull()
                                    ?.let { FieldProblem(it.message) }
                            }
                        }
                    }
                    if (hasAttemptedSave &&
                        draft.problems.contains(GroupFormDraft.Problem.NoParticipants)
                    ) {
                        FieldProblem(GroupFormDraft.Problem.NoParticipants.message)
                    }
                    TextButton(
                        onClick = {
                            draft = draft.copy(
                                participants = draft.participants + ParticipantDraft(),
                            )
                        },
                    ) {
                        Icon(Symbols.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add participant")
                    }
                }
            }

        // Who the person holding the phone is in this group: the identity a new expense starts
        // from, and the only thing the app needs to answer "am I owed?".
        Card {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onIdentify),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Who are you?", style = SpliitType.RowTitle)
                    Text(
                        text = when {
                            identity != null -> identity.name
                            stored?.activeParticipant == ActiveParticipant.Nobody -> "Nobody"
                            else -> "Not answered yet"
                        },
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Symbols.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // The group's own history, last: it is read once, not changed here.
        Card(last = true) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Fact("Created", dateLabel(group.createdAt))
                model.instanceUrl?.let { Fact("Server", ServerInstance.displayName(it)) }
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedCode = draft.currencyCode,
            onPick = { currency ->
                draft = if (currency == null) draft.useCustomSymbol() else draft.use(currency)
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false },
        )
    }

    saveFailure?.let { message ->
        MessageDialog(
            title = "Couldn’t save the group",
            message = message,
            onDismiss = { saveFailure = null },
        )
    }

}

@Composable
private fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        },
    )
}

/** A problem with one field, under it and only after a save was attempted. */
@Composable
private fun FieldProblem(text: String) {
    Text(
        text = text,
        style = SpliitType.Secondary,
        color = MaterialTheme.colorScheme.error,
    )
}

/** What the currency row shows on the right: the name and symbol, or the symbol alone. */
private fun settingsCurrencySummary(draft: GroupFormDraft): String {
    val currency = draft.selectedCurrency()
    return when {
        currency != null -> "${currency.name} (${currency.symbol})"
        !draft.currencyCode.isNullOrEmpty() -> draft.currencyCode
        else -> draft.currency
    }
}

@Composable
private fun Card(
    first: Boolean = false,
    last: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(
            topStart = if (first) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
            topEnd = if (first) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
            bottomStart = if (last) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
            bottomEnd = if (last) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
        ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Box(modifier = Modifier.padding(SpliitDimens.CardPadding)) { content() }
    }
}


@Composable
private fun Fact(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(text = value)
    }
}

/**
 * The group page before its group arrives: the first rows, under the bar's own loading line.
 *
 * [topInset] is the header's height, which every real page takes as its own top padding. Without
 * it the placeholders were drawn from the top of the window — behind the bar and the tabs — so a
 * page that had not loaded yet looked like one already scrolled down. The bar and the tabs are
 * drawn over this page, so the skeleton does not draw them again.
 */
@Composable
private fun GroupPageSkeleton(topInset: Dp = 0.dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = topInset,
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(5) { SkeletonRow() }
    }
}

/** The settings form before the group arrives. */
@Composable
private fun SettingsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SkeletonSection(modifier = Modifier.padding(bottom = 8.dp))
        SkeletonCard(height = 180.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
        SkeletonCard(height = 56.dp, shape = RoundedCornerShape(SpliitDimens.AdjacentCorner))
        SkeletonCard(height = 76.dp, shape = RoundedCornerShape(SpliitDimens.AdjacentCorner))
        SkeletonCard(height = 56.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
    }
}
