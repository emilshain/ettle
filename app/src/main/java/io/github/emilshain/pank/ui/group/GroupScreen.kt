package io.github.emilshain.pank.ui.group

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.pank.AppContainer
import io.github.emilshain.pank.data.local.ActiveParticipant
import io.github.emilshain.pank.data.local.RecentGroup
import io.github.emilshain.pank.data.model.ExpenseDetails
import io.github.emilshain.pank.data.model.Group
import io.github.emilshain.pank.data.model.Reimbursement
import io.github.emilshain.pank.data.remote.DeleteGroupInput
import io.github.emilshain.pank.data.remote.SpliitApi
import io.github.emilshain.pank.domain.dateLabel
import io.github.emilshain.pank.domain.Failures
import io.github.emilshain.pank.domain.ExpenseFormDraft
import io.github.emilshain.pank.domain.GroupExport
import io.github.emilshain.pank.domain.GroupFormDraft
import io.github.emilshain.pank.domain.GroupLink
import io.github.emilshain.pank.domain.SplitwiseCsv
import io.github.emilshain.pank.domain.ParticipantDraft
import io.github.emilshain.pank.domain.ServerInstance
import io.github.emilshain.pank.ui.activity.ActivityTab
import io.github.emilshain.pank.ui.balances.BalancesTab
import io.github.emilshain.pank.ui.expenses.ExpenseDetailScreen
import io.github.emilshain.pank.ui.expenses.ExpenseFormSheet
import io.github.emilshain.pank.ui.expenses.ExpenseListTab
import io.github.emilshain.pank.ui.groups.ActiveUserPickerSheet
import io.github.emilshain.pank.ui.groups.CurrencyPickerDialog
import io.github.emilshain.pank.ui.search.ExpenseSearchTab
import io.github.emilshain.pank.ui.settlements.SettlementsScreen
import io.github.emilshain.pank.ui.theme.EmptyState
import io.github.emilshain.pank.ui.theme.EmptyArtShape
import io.github.emilshain.pank.ui.theme.EmptyStateArt
import io.github.emilshain.pank.ui.theme.ExpressiveMenu
import io.github.emilshain.pank.ui.theme.ExpressiveMenuItem
import io.github.emilshain.pank.ui.theme.ParticipantDot
import io.github.emilshain.pank.ui.theme.SkeletonBox
import io.github.emilshain.pank.ui.theme.SkeletonCard
import io.github.emilshain.pank.ui.theme.SkeletonLine
import io.github.emilshain.pank.ui.theme.SkeletonRow
import io.github.emilshain.pank.ui.theme.SkeletonSection
import io.github.emilshain.pank.ui.theme.SpliitDimens
import io.github.emilshain.pank.ui.theme.SpliitMotion
import io.github.emilshain.pank.ui.theme.pressScale
import io.github.emilshain.pank.ui.theme.SelectionState
import io.github.emilshain.pank.ui.theme.SpliitType
import io.github.emilshain.pank.ui.theme.topBarExit
import io.github.emilshain.pank.ui.totals.TotalsTab
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The four pages, each with the icon spliit.web gives it in its tab bar. */
private data class GroupTab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val GroupTabs = listOf(
    GroupTab("Expenses", Icons.Outlined.ReceiptLong),
    GroupTab("Balances", Icons.Outlined.Balance),
    GroupTab("Totals", Icons.Outlined.BarChart),
    GroupTab("Activity", Icons.Outlined.History),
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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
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
    // The group's header leaves as any of the four pages is scrolled down and comes back on the
    // way up, the same behaviour the home header has. It is the nested scroll on the Scaffold
    // that lets the pager's lists drive it.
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

    /**
     * The expenses picked out by a long press.
     *
     * Only the expenses page has one: leaving the page, or the tab, ends it, so an action can
     * never be applied to something that is no longer on screen.
     */
    val expenseSelection = remember { SelectionState() }
    var confirmDeleteExpenses by remember { mutableStateOf(false) }
    val selectingExpenses =
        expenseSelection.active && destination == GroupDestination.TABS && pagerState.currentPage == 0

    /** The expenses the list is showing, so "select all" picks what is actually there. */
    var visibleExpenseIds by remember { mutableStateOf<List<String>>(emptyList()) }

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
    LaunchedEffect(pagerState.currentPage, destination) {
        if (pagerState.currentPage != 0 || destination != GroupDestination.TABS) {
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
            // behind through a half-transparent screen. Timed, not sprung: a page-sized spring
            // overshoots its own edge, which reads as a bounce rather than a push.
            SpliitMotion.pageEnter(forward) togetherWith SpliitMotion.pageExit(forward)
        },
        label = "group page",
    ) { page ->
    if (page == GroupPage.SETTINGS) {
        EditGroupScreen(
            modifier = Modifier.zIndex(1f),
            group = group,
            model = model,
            stored = stored,
            onBack = { destination = GroupDestination.TABS },
            onIdentify = { pickerOpen = true },
        )
    } else if (page == GroupPage.DETAIL) {
        ExpenseDetailScreen(
            modifier = Modifier.zIndex(1f),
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
            modifier = Modifier.zIndex(1f),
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

        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                // The bar is part of the header, not a thing floating over the pages: nothing
                // scrolls under it, so the first card can start where the header ends.
                Column(
                    modifier = Modifier
                        .graphicsLayer { alpha = headerAlpha }
                        // The bar sits in the Scaffold's own top-bar slot, which already draws
                        // it above the pages. Raising it further put it over the pages while
                        // they slide in and out, so the transition played underneath it.
                        .background(MaterialTheme.colorScheme.background),
                ) {
                // The bar's slots all leave the same way: the back arrow, the name and its
                // subtitle, and the actions ride up and out through the bar's top edge as it
                // collapses, instead of its bottom edge cutting them off one by one.
                val leavingTheBar = Modifier.topBarExit { scrollBehavior.state.heightOffset }
                CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scrollBehavior,
                    title = {
                        Column(modifier = leavingTheBar) {
                        if (selectingExpenses) {
                            // Left, like the home page's: the count is what the bar is saying, and
                            // the actions it applies to are on the right. Unbolded and in the
                            // highlight's tone, so it states the selection rather than announcing
                            // it over the group's name.
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (expenseSelection.count == 1) {
                                        "1 selected"
                                    } else {
                                        "${expenseSelection.count} selected"
                                    },
                                    style = SpliitType.RowTitle,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (destination == GroupDestination.SEARCH) {
                                    "Search"
                                } else {
                                    group?.name.orEmpty()
                                },
                                style = SpliitType.RowTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            // What the group is, where the screen's own tabs can't say it.
                            // Shrunk rather than removed, so opening search does not make the
                            // whole page jump up by a line.
                            AnimatedVisibility(
                                visible = destination == GroupDestination.TABS && group != null,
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
                                    selectingExpenses -> Icons.Outlined.Close
                                    destination == GroupDestination.SEARCH -> Icons.Outlined.Close
                                    else -> Icons.AutoMirrored.Outlined.ArrowBack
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
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit expense",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(
                                modifier = leavingTheBar,
                                onClick = {
                                    if (expenseSelection.containsAll(visibleExpenseIds)) {
                                        expenseSelection.clear()
                                    } else {
                                        expenseSelection.selectAll(visibleExpenseIds)
                                    }
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.SelectAll,
                                    contentDescription = "Select all",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                modifier = leavingTheBar,
                                onClick = { confirmDeleteExpenses = true },
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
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
                                        Icons.Outlined.Search,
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
                                        Icons.Outlined.MoreVert,
                                        contentDescription = "Group actions",
                                    )
                                }
                                ExpressiveMenu(
                                    expanded = groupMenuOpen,
                                    onDismissRequest = { groupMenuOpen = false },
                                ) {
                                    ExpressiveMenuItem(
                                        text = "Share",
                                        leadingIcon = Icons.Outlined.Share,
                                        onClick = {
                                            groupMenuOpen = false
                                            shareOpen = true
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = "Edit group",
                                        leadingIcon = Icons.Outlined.Edit,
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
                                        leadingIcon = Icons.Outlined.UploadFile,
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
                                        leadingIcon = Icons.Outlined.FileDownload,
                                        onClick = {
                                            groupMenuOpen = false
                                            exportCsv()
                                        },
                                    )
                                    ExpressiveMenuItem(
                                        text = "Delete group",
                                        leadingIcon = Icons.Outlined.Delete,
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
                }
            },
        ) { padding ->
            // How far the page has climbed into the bar's strip: none while the tabs are the
            // page, the bar's whole height while a pushed page is. Animated, so the page rises
            // into the strip as it slides in rather than appearing to jump — on the push's own
            // spring, not a looser one: a page that rises on a curve of its own arrives at the
            // strip at a different moment from the slide it belongs to, and a bouncy spring on
            // top of that carries the page past the top of the screen and back.
            val lift by animateDpAsState(
                targetValue = if (subPage) padding.calculateTopPadding() else 0.dp,
                animationSpec = SpliitMotion.pageSlide(),
                label = "group header lift",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
                    .offset(y = -lift)
                    // The pages draw over the bar while they slide, not under it: a page push
                    // is one page arriving, and the bar belongs to the page that is leaving.
                    .zIndex(1f),
            ) {
                when {
                    group == null && model.isLoadingGroup -> GroupPageSkeleton()

                    group == null && model.didFailToLoad -> EmptyState(
                        art = EmptyStateArt.Icon(Icons.Outlined.Warning, EmptyArtShape.Sunny),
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
                                    onEdit = openDetail,
                                    fieldMorph = morph,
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
                                    PullToRefreshDefaults.Indicator(
                                        state = refreshState,
                                        isRefreshing = model.isRefreshing,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                // The pages themselves are the gesture: a swipe moves one page
                                // across, and the pill in the header answers before they settle.
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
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
                                            onSearch = {
                                                destination = GroupDestination.SEARCH
                                            },
                                            onSearchCollapsed = { searchCollapsed = it },
                                            // The add button leaves with the header and comes
                                            // back with it: a page being read needs neither.
                                            headerCollapsed = scrollBehavior.state.heightOffset < 0f,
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
                                        )

                                        2 -> TotalsTab(
                                            model = model,
                                            identity = identity,
                                            identityIsNobody = stored?.activeParticipant ==
                                                ActiveParticipant.Nobody,
                                            onIdentify = { pickerOpen = true },
                                        )

                                        else -> ActivityTab(
                                            model = model,
                                            onEdit = openExpense,
                                        )
                                    }
                                }

                                // The dock is the pages' own control, so it floats over them:
                                // the cards travel underneath the pill and can still be seen
                                // below it, which is what makes the four pages read as one
                                // screen rather than four stacked panels.
                                AnimatedVisibility(
                                    visible = !selectingExpenses &&
                                        destination == GroupDestination.TABS,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    enter = slideInVertically(SpliitMotion.snappy()) { it } +
                                        fadeIn(SpliitMotion.effectsDefault()),
                                    exit = slideOutVertically(SpliitMotion.spatialFast()) { it } +
                                        fadeOut(SpliitMotion.effectsFast()),
                                ) {
                                    GroupDock(
                                        selected = pagerState.currentPage,
                                        onSelect = { page ->
                                            scope.launch { pagerState.animateScrollToPage(page) }
                                        },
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

/**
 * The group's four pages as a dock: a floating pill at the bottom with an icon over each name.
 *
 * It lives below the pages rather than above them. The header is about the group — its name, who
 * is in it, what can be done to it — while moving between Expenses, Balances, Totals and Activity
 * is what a thumb reaches for without looking, and a bottom bar is where that thumb already is.
 */
@Composable
private fun GroupDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        // A pill: fully round on every side, and as wide as the page allows, so the four items
        // are four equal quarters of one bar rather than four buttons in a box.
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // Flat on the page: no tonal lift and no shadow, in any state.
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        BoxWithConstraints(
            // The bar's own inset: thin, so the pill's edge and the bar's edge are two lines
            // close enough to read as one bar.
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            val itemWidth = maxWidth / GroupTabs.size
            // One indicator, not four: the pill that marks the chosen page travels to it, the
            // way a segmented control does on iOS. A spring carries it, so a quick pass through
            // the middle tabs does not stop it there.
            val travel by animateDpAsState(
                targetValue = itemWidth * selected,
                animationSpec = SpliitMotion.spatialDefault(),
                label = "dock indicator",
            )

            Box(modifier = Modifier.fillMaxWidth().height(DockItemHeight)) {
                Box(
                    modifier = Modifier
                        .offset(x = travel)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .padding(2.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    GroupTabs.forEachIndexed { index, tab ->
                        GroupDockItem(
                            tab = tab,
                            selected = index == selected,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(index) },
                        )
                    }
                }
            }
        }
    }
}

/** How tall one page button is: the icon, its name and the room a thumb needs. */
private val DockItemHeight = 58.dp

@Composable
private fun GroupDockItem(
    tab: GroupTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    // The colour changes as the pill arrives under the item, rather than the item carrying a
    // pill of its own: there is only ever one indicator on the bar.
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = SpliitMotion.effectsDefault(),
        label = "dock item content",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            // A choice, not a button: it dips under the thumb instead of rippling like glass.
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pressScale(interaction, pressedScale = 0.94f),
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            softWrap = false,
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
            Icons.Outlined.People,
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
        if (model.isOffline) {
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
    val editing: io.github.emilshain.pank.data.model.ExpenseDetails?,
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
    mintedId = mintExpenseId(),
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
        mintedId = mintExpenseId(),
    )
}

/** The person holding the phone, when the store says somebody the group still has. */
private fun identityOf(
    stored: RecentGroup?,
    group: Group,
): io.github.emilshain.pank.data.model.Participant? =
    (ActiveParticipant.resolve(stored?.activeParticipant, group.participants)
        as? ActiveParticipant.Participant)
        ?.let { answer -> group.participants.firstOrNull { it.id == answer.id } }

/** The group's own facts, one step in from the gear in the toolbar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditGroupScreen(
    modifier: Modifier = Modifier,
    group: Group?,
    model: GroupScreenModel,
    stored: RecentGroup?,
    onBack: () -> Unit,
    onIdentify: () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = { Text("Edit group", style = SpliitType.Title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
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

    // The group's own facts, edited where they are read: the fields are the screen.
    var draft by remember(group.id) { mutableStateOf(GroupFormDraft.editing(group)) }
    var hasAttemptedSave by remember(group.id) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailure by remember { mutableStateOf<String?>(null) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    val isDirty = draft != GroupFormDraft.editing(group)

    fun save() {
        hasAttemptedSave = true
        if (!draft.isValid || !isDirty || isSaving) return
        isSaving = true
        saveFailure = null
        scope.launch {
            try {
                model.updateGroup(draft.formValues)
                draft = GroupFormDraft.editing(model.group ?: group)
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
                        if (isDirty) {
                            TextButton(
                                enabled = !isSaving,
                                onClick = {
                                    draft = GroupFormDraft.editing(group)
                                    hasAttemptedSave = false
                                },
                            ) { Text("Reset") }
                        }
                        Button(onClick = { save() }, enabled = isDirty && !isSaving) {
                            Text(if (isSaving) "Saving…" else "Save")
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
                            Icons.Outlined.ExpandMore,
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
                                        Icons.Outlined.Delete,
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
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null)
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
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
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
        !draft.currencyCode.isNullOrEmpty() -> draft.currencyCode!!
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
 * A fresh expense ID, minted before saving so the split the form previews is the one the expense
 * is saved with: the ID decides who is offered the leftover minor unit.
 */
private fun mintExpenseId(): String {
    val alphabet = "useandom-26T198340PX75pxJACKVERYMINDBUSHWOLF_GQZbfghjklqvwyzrict"
    return (0 until 21).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
}

/** The group page before its group arrives: title, tab track, first rows. */
@Composable
private fun GroupPageSkeleton() {
    Column(modifier = Modifier.fillMaxSize()) {
        SkeletonLine(
            modifier = Modifier.padding(start = 20.dp, top = 20.dp),
            widthFraction = 0.45f,
            height = 26.dp,
        )
        SkeletonBox(
            modifier = Modifier
                .padding(
                    start = SpliitDimens.ScreenGutter,
                    end = SpliitDimens.ScreenGutter,
                    top = SpliitDimens.CardPadding + SpliitDimens.CardSpacing / 2,
                )
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(50),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(5) { SkeletonRow() }
        }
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
