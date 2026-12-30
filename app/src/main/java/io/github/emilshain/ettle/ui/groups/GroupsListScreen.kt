package io.github.emilshain.ettle.ui.groups

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.R
import io.github.emilshain.ettle.data.local.ActiveParticipant
import io.github.emilshain.ettle.data.local.AppearancePalette
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.data.local.ThemeChoice
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.GroupSummary
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.ui.group.pendingParticipantBalanceDelta
import io.github.emilshain.ettle.domain.DateHeading
import io.github.emilshain.ettle.domain.Failures
import io.github.emilshain.ettle.domain.ServerInstance
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveSwipe
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.MonogramPalette
import io.github.emilshain.ettle.ui.theme.PaletteTemplates
import io.github.emilshain.ettle.ui.theme.SearchPill
import io.github.emilshain.ettle.ui.theme.SelectionCircle
import io.github.emilshain.ettle.ui.theme.SelectionState
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitElevation
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitPalette
import io.github.emilshain.ettle.ui.theme.SpliitTranslucency
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.SwipeAction
import io.github.emilshain.ettle.ui.theme.SwipeSide
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.m3eShadow
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.stackedCardPadding
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import io.github.emilshain.ettle.ui.theme.topBarExit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The home screen: the groups this device remembers, with participant counts and dates fetched
 * from the instance.
 *
 * The list itself is local — Spliit has no accounts — so it renders immediately and the server
 * details fill in. A server that can't be reached costs detail, not the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsListScreen(
    container: AppContainer,
    onOpenGroup: (String) -> Unit,
    /** Opens a group on its settings page, for the edit action of a one-row selection. */
    onEditGroup: (String) -> Unit,
    /** Opens the app's settings, from the dock below the list. */
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val model = remember(container) { GroupsListModel(container, scope) }
    var sheet by remember { mutableStateOf<GroupsSheet>(GroupsSheet.None) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // Archived groups are set aside rather than listed: a group is archived to get it off the
    // page, so the section starts shut every time the list is drawn, and opening it is the
    // reader's move. Deliberately not remembered across visits — leaving the page and coming back
    // puts the archive away again, which is what "archived" is for.
    var archivedOpen by remember { mutableStateOf(false) }
    // The list scrolls itself so the header can follow it: down hides the title and the search,
    // up brings them straight back, which is what gives the cards the whole screen to travel in.
    val listState = rememberScrollState()
    // Removing a group is only a forgetting, so it is offered back for a moment: the row is put
    // back by the same store change that took it away.
    val undoHost = remember { SnackbarHostState() }
    // Long-press selection: while it is open the header holds the actions and a tap picks
    // rather than opens, the way a file list on Drive behaves.
    val selection = remember { SelectionState() }
    LaunchedEffect(model) { model.start() }

    // A newer release found by the daily check is offered once on this screen's own bar. The
    // release page opens in the browser; installing it stays F-Droid's job or the phone's.
    val availableUpdate by container.availableUpdate.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(availableUpdate) {
        val update = availableUpdate ?: return@LaunchedEffect
        val result = undoHost.showSnackbar(
            message = "Ettle ${update.version} is available",
            actionLabel = "See release",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.pageUrl)))
            }
        }
        container.dismissAvailableUpdate()
    }

    // A search narrows the list a selection is made from, so the two run together: picking some
    // groups and then typing to find one more is one job, not two. The query is only dropped when
    // the field itself is gone, so nothing is left filtered behind a bar that is no longer there.
    LaunchedEffect(selection.active, searching) {
        if (!selection.active && !searching) query = ""
    }

    // A group that has left the list cannot stay picked.
    LaunchedEffect(model.groups, selection.ids) {
        selection.retain(model.groups.mapTo(HashSet()) { it.groupId })
    }

    // Back closes what is open here before it leaves the screen: first a selection, which is a
    // job about the list, then the search field, which is a mode over it.
    BackHandler(enabled = selection.active || searching) {
        when {
            selection.active -> selection.clear()
            else -> {
                searching = false
                query = ""
            }
        }
    }

    fun starSelection() {
        val chosen = model.groups.filter { it.groupId in selection.ids }
        if (chosen.isEmpty()) return
        // Every one becomes starred unless every one already is, so the action always does
        // something rather than silently doing nothing to half the set.
        val star = chosen.any { !it.isStarred }
        selection.clear()
        scope.launch { chosen.forEach { container.recentGroups.setStarred(star, it.groupId) } }
    }

    fun archiveSelection() {
        val chosen = model.groups.filter { it.groupId in selection.ids }
        if (chosen.isEmpty()) return
        val archive = chosen.any { !it.isArchived }
        selection.clear()
        scope.launch { chosen.forEach { container.recentGroups.setArchived(archive, it.groupId) } }
    }

    fun removeSelection() {
        val chosen = model.groups.filter { it.groupId in selection.ids }
        if (chosen.isEmpty()) return
        selection.clear()
        scope.launch {
            chosen.forEach {
                container.recentGroups.forget(it.groupId)
                container.recentSearches.clear(it.groupId)
            }
            val label = if (chosen.size == 1) {
                "“${chosen.first().groupName}” removed"
            } else {
                "${chosen.size} groups removed"
            }
            // The bar belongs to this removal alone: a second one replaces it, and the first
            // list is then simply gone, which is what the window ran out on saying.
            val result = undoHost.showSnackbar(
                message = label,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                container.recentGroups.restore(chosen)
            }
        }
    }

    // A start with nothing on disk reads in a frame or two, and drawing a splash for it would be
    // slower than the wait it hides. The mark appears only if the read is genuinely slow.
    var slowStart by remember { mutableStateOf(false) }
    LaunchedEffect(model.hasLoadedGroups) {
        if (model.hasLoadedGroups) return@LaunchedEffect
        delay(240)
        slowStart = true
    }

    // What the list is showing: the remembered groups, narrowed by the search field when one is
    // open. The header needs it for "select all", so it is worked out above the bars.
    val matches = remember(model.groups, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            model.groups
        } else {
            model.groups.filter { it.groupName.contains(needle, ignoreCase = true) }
        }
    }

    // What the selection's actions would do, as a set rather than per row: every chosen group
    // starred means the star would take the star away, and the icon has to say that. It is the
    // same rule the rows' own swipe uses, so the header and the gesture cannot disagree.
    val chosenGroups = model.groups.filter { it.groupId in selection.ids }
    val everyChosenStarred = chosenGroups.isNotEmpty() && chosenGroups.all { it.isStarred }
    val everyChosenArchived = chosenGroups.isNotEmpty() && chosenGroups.all { it.isArchived }
    // Archive and unarchive are one action pointing two ways. With both kinds picked at once
    // there is no single thing the button would do, so it is not offered at all rather than
    // standing for one of the two and quietly applying to only half of what is picked.
    val archiveTarget: Boolean? = when {
        chosenGroups.isEmpty() -> null
        everyChosenArchived -> true
        chosenGroups.none { it.isArchived } -> false
        else -> null
    }
    // Starring marks a group. With starred and unstarred groups picked together there is no
    // single thing the star would do, so it is not offered at all — the same rule the archive
    // action follows.
    val starTarget: Boolean? = when {
        chosenGroups.isEmpty() -> null
        everyChosenStarred -> true
        chosenGroups.none { it.isStarred } -> false
        else -> null
    }
    // What a "select all" would pick: the list as it is shown, search field included — and a
    // shut archive is not shown, so a selection cannot take what nobody can see.
    val shownGroupIds = matches
        .filter { !it.isArchived || archivedOpen }
        .map { it.groupId }
    val everyShownChosen = selection.containsAll(shownGroupIds)

    // The header is a Material 3 top bar with a scroll behaviour of its own — the way the
    // reference app hides its headers: the bar leaves as the list goes down and is back the
    // moment it goes up, and it is the list's own scroll that decides, so a drag anywhere on
    // the page moves it.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    // The bar's contents leave through its top edge as it collapses, rather than being cut off by
    // its bottom edge: see [topBarExit].
    val leavingTheBar = Modifier.topBarExit { scrollBehavior.state.heightOffset }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(undoHost) },
        topBar = {
            if (selection.active) {
                // The app's name and its settings are not things to do to a group, so the
                // selection replaces them with the things that are — in the page's own colour,
                // so selecting does not repaint the top of the screen.
                Surface(color = MaterialTheme.colorScheme.background) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selection.clear() }) {
                            Icon(
                                Symbols.Close,
                                contentDescription = "Stop selecting",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        // Row-sized rather than the page title's size: the bar has to hold the
                        // count and up to four actions on a phone.
                        Text(
                            text = selection.count.toString(),
                            style = SpliitType.RowTitle,
                            // The count is a label, not a heading: unbolded, in the highlight's
                            // own tone, so the bar states the selection instead of shouting it.
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        // Editing changes one group, so it is only offered for one.
                        if (selection.count == 1) {
                            IconButton(
                                onClick = {
                                    val id = selection.ids.firstOrNull() ?: return@IconButton
                                    selection.clear()
                                    onEditGroup(id)
                                },
                            ) {
                                Icon(
                                    Symbols.Edit,
                                    contentDescription = "Edit group",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (starTarget != null) {
                            IconButton(onClick = { starSelection() }) {
                                Icon(
                                    // Unstarring is the hollow star, so the icon is the state
                                    // the set is heading for rather than the one it is in.
                                    if (starTarget) Symbols.StarBorder else Symbols.StarFilled,
                                    contentDescription = if (starTarget) "Unstar" else "Star",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (archiveTarget != null) {
                            IconButton(onClick = { archiveSelection() }) {
                                Icon(
                                    if (archiveTarget) Symbols.Unarchive else Symbols.Archive,
                                    contentDescription = if (archiveTarget) "Unarchive" else "Archive",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        // Everything the list is showing, in one tap — the same control the
                        // group page's selection bar carries, in the same place.
                        IconButton(
                            onClick = {
                                if (everyShownChosen) selection.clear() else selection.selectAll(shownGroupIds)
                            },
                        ) {
                            Icon(
                                Symbols.SelectAll,
                                contentDescription = if (everyShownChosen) {
                                    "Clear selection"
                                } else {
                                    "Select all"
                                },
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        // Removing only forgets this device's copy, which is why it is not in
                        // the error colour: the group and its link stay on the server. It sits
                        // last because it is the one action here with no way back.
                        IconButton(onClick = { removeSelection() }) {
                            Icon(
                                Symbols.PlaylistRemove,
                                contentDescription = "Remove from this phone",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            } else {
                // The app's own name, once: the list below is plainly the groups, and a heading
                // saying so would be a label on the obvious. Search sits beside it, because a
                // group you already have is something you look for rather than something you add.
                TopAppBar(
                    title = {
                        Row(
                            modifier = leavingTheBar,
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // The mark is taller than it is wide (46.89 by 66), so its height
                            // sets the size and its width follows, level with the title's x-height.
                            Image(
                                painter = painterResource(R.drawable.ic_mark),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.size(width = 18.dp, height = 26.dp),
                            )
                            Text(text = "Ettle", style = SpliitType.Title)
                        }
                    },
                    actions = {
                        IconButton(
                            modifier = leavingTheBar,
                            onClick = {
                                searching = !searching
                                if (!searching) query = ""
                            },
                        ) {
                            Icon(
                                imageVector = if (searching) {
                                    Symbols.Close
                                } else {
                                    Symbols.Search
                                },
                                contentDescription = if (searching) {
                                    "Close search"
                                } else {
                                    "Search groups"
                                },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Settings lives beside search, both being things about the app
                        // rather than about a group.
                        IconButton(
                            modifier = leavingTheBar,
                            onClick = onOpenSettings,
                        ) {
                            Icon(
                                imageVector = Symbols.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        // The bar keeps the page's own colour in every state: no tint when it
                        // is scrolled, no tonal switch when it comes back.
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        floatingActionButton = {
            // Adding is not one of the things a selection is for. Everything else keeps it: it
            // belongs to the list, not to the header it happens to share the screen with.
            AnimatedVisibility(
                visible = !selection.active && !searching,
                // SwiftUI's `.move(edge: .bottom).combined(with: .opacity)`: the button is
                // pushed off the bottom by the selection and springs back when it ends, with a
                // little scale so it reads as leaving rather than sliding under something. The
                // move is spatial and the opacity an effect, so they run on their own specs
                // rather than one spring doing both at the speed of the slower kind.
                enter = slideInVertically(SpliitMotion.spatialDefault()) { height -> height } +
                    scaleIn(SpliitMotion.spatialDefault(), initialScale = 0.9f) +
                    fadeIn(SpliitMotion.effectsDefault()),
                exit = slideOutVertically(SpliitMotion.spatialFast()) { height -> height } +
                    scaleOut(SpliitMotion.spatialFast(), targetScale = 0.9f) +
                    fadeOut(SpliitMotion.effectsFast()),
            ) {
                AddGroupButton(
                    onCreate = { sheet = GroupsSheet.Create },
                    onAddByLink = { sheet = GroupsSheet.AddByLink },
                )
            }
        },
    ) { padding ->
        // The keyboard takes the bottom of the page: what is left is what the list and the
        // empty states are centred in, instead of being hidden behind it.
        Column(modifier = Modifier.fillMaxSize().padding(padding).imePadding()) {
            // The search field lives with the content, not in the header: the header leaves as
            // the list scrolls, and a field that left with it would take the typing target off
            // the screen mid-search. It stays through a selection too, so the list can be
            // narrowed while groups are being picked.
            AnimatedVisibility(
                visible = searching || selection.active,
                enter = expandVertically(SpliitMotion.spatialDefault()) +
                    fadeIn(SpliitMotion.effectsDefault()),
                exit = shrinkVertically(SpliitMotion.spatialFast()) +
                    fadeOut(SpliitMotion.effectsFast()),
            ) {
                SearchPill(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search groups",
                    // The tap that opens search asked for the keyboard; the selection did not.
                    requestFocus = searching,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
            if (!model.hasLoadedGroups) {
                StartupMark(visible = slowStart)
            } else if (model.groups.isEmpty()) {
                EmptyState(
                    art = EmptyStateArt.Logo,
                    title = "Welcome to Ettle",
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // The one thing most people opening this screen are here to do, at a size
                        // that says so: full width, above the pair below it.
                        Button(
                            onClick = { sheet = GroupsSheet.Create },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Create group", style = SpliitType.RowTitle)
                        }
                        OutlinedButton(
                            onClick = { sheet = GroupsSheet.AddByLink },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Add by link")
                        }
                    }
                }
            } else if (matches.isEmpty()) {
                EmptyState(
                    art = EmptyStateArt.Icon(Symbols.Search, EmptyArtShape.Cookie9Sided),
                    title = "No groups match “${query.trim()}”",
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = model.isRefreshing,
                    onRefresh = { model.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    GroupsList(
                        model = model,
                        groups = matches,
                        selection = selection,
                        listState = listState,
                        archivedOpen = archivedOpen,
                        onToggleArchived = { archivedOpen = !archivedOpen },
                        // The field is for finding a group, and a selection is a job about
                        // particular groups; a figure about all of them is neither.
                        showOutstanding = !searching && !selection.active,
                        onOpenGroup = onOpenGroup,
                    )
                }
            }
            }
        }
    }

    when (sheet) {
        GroupsSheet.None -> Unit
        GroupsSheet.Create -> {
            val defaultInstance by container.defaultInstanceUrl.collectAsState(
                initial = ServerInstance.DEFAULT_BASE_URL,
            )
            CreateGroupSheet(
                container = container,
                defaultInstanceUrl = defaultInstance,
                onDismiss = { sheet = GroupsSheet.None },
                onSaved = { group ->
                    sheet = GroupsSheet.None
                    onOpenGroup(group.groupId)
                },
            )
        }

        GroupsSheet.AddByLink -> AddGroupLinkSheet(
            container = container,
            onDismiss = { sheet = GroupsSheet.None },
            onAdded = { sheet = GroupsSheet.None },
        )
    }
}

private enum class GroupsSheet { None, Create, AddByLink }

/** The mark alone, on the page background, for a start that is taking a moment. */
@Composable
private fun StartupMark(visible: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(SpliitMotion.effectsDefault()),
            exit = fadeOut(SpliitMotion.effectsFast()),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_mark),
                contentDescription = null,
                // The mark is transparent artwork: on the page background it needs a role to
                // stand on, or it disappears into a light theme.
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(84.dp),
            )
        }
    }
}


/**
 * The one way in to a new group, at the bottom right where an add belongs.
 *
 * Tapping it unfolds the two kinds of adding — making one, or pasting a link to one — as pills
 * that rise out of the button, staggered from the one nearest it upwards. The plus turns into a
 * close, and the same button folds them away again.
 */
@Composable
private fun AddGroupButton(onCreate: () -> Unit, onAddByLink: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(emptyList<Int>()) }
    val fabInteraction = remember { MutableInteractionSource() }

    val actions = remember(onCreate, onAddByLink) {
        listOf(
            FabAction("Create group", Symbols.Add, onCreate),
            FabAction("Add by link", Symbols.Link, onAddByLink),
        )
    }

    // Revealed from the button upwards, one per beat: the stack unfolds instead of appearing
    // all at once. Closing clears them together, because a stagger on the way out reads as lag.
    LaunchedEffect(open) {
        if (!open) {
            revealed = emptyList()
            return@LaunchedEffect
        }
        for (index in actions.indices.reversed()) {
            revealed = revealed + index
            delay(50)
        }
    }

    val rotation by animateFloatAsState(
        targetValue = if (open) 45f else 0f,
        animationSpec = SpliitMotion.spatialDefault(),
        label = "add button rotation",
    )
    // The plus folds into a close by turning, and the button comes with it: the squarish FAB
    // rounds out to a circle while it is open, so the X sits in a shape that says "close" rather
    // than a rotated plus in a square. 56dp tall, so half of it is a circle.
    // The same spring as the turn and the pills, so the button's own morph is one movement.
    val corner by animateDpAsState(
        targetValue = if (open) 28.dp else SpliitDimens.FabCorner,
        animationSpec = SpliitMotion.spatialDefault(),
        label = "add button corner",
    )
    val containerColor by animateColorAsState(
        targetValue = if (open) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = SpliitMotion.effectsDefault(),
        label = "add button container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (open) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = SpliitMotion.effectsDefault(),
        label = "add button content",
    )

    // The Scaffold puts its button 16dp off the edges; 4 more on both sides lands it at the
    // same 20dp the expense page's add button keeps, so the two sit in the same place on screen
    // and the thumb finds them at the same reach.
    Column(
        modifier = Modifier.padding(end = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        actions.forEachIndexed { index, action ->
            AnimatedVisibility(
                visible = index in revealed,
                // Only the fade and the appear/disappear are the transition's: the pill scales
                // and casts its shadow on one layer of its own, see [FabActionPill]. A fade is an
                // effect, so it does not wait for the pill's spring to come round.
                enter = fadeIn(SpliitMotion.effectsDefault()),
                exit = fadeOut(SpliitMotion.effectsFast()),
            ) {
                FabActionPill(
                    action = action,
                    onClick = {
                        open = false
                        action.onClick()
                    },
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }

        FloatingActionButton(
            onClick = { open = !open },
            interactionSource = fabInteraction,
            modifier = Modifier
                .m3eShadow(RoundedCornerShape(corner))
                .pressScale(fabInteraction),
            shape = RoundedCornerShape(corner),
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            Icon(
                imageVector = Symbols.Add,
                contentDescription = if (open) "Close" else "Add group",
                modifier = Modifier.rotate(rotation),
            )
        }
    }
}

/**
 * One of the action pills that unfolds from the add button.
 *
 * The arrival is a single `graphicsLayer`: the scale that grows the pill out of the button's
 * corner and the elevation that draws its shadow are on the same render node, so the shadow is
 * drawn in the same pass as the shape it belongs to. With `scaleIn` and `Modifier.shadow` those
 * sat on two layers and the render thread recomputed the shadow a frame behind the pill.
 */
@Composable
private fun FabActionPill(
    action: FabAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    val scale = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, SpliitMotion.spatialDefault()) }

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            transformOrigin = TransformOrigin(1f, 1f)
            shadowElevation = SpliitElevation.FloatingAction.toPx()
            this.shape = shape
            clip = false
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(action.label, style = SpliitType.RowTitle)
        }
    }
}

private data class FabAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/** The three places a group can sit in the list. */
private enum class Section { Starred, Recent, Archived }

/** The section a remembered group belongs in, as the list sorts it. */
private fun RecentGroup.section(): Section = when {
    isArchived -> Section.Archived
    isStarred -> Section.Starred
    else -> Section.Recent
}

/**
 * A row a swipe has taken out of one section and is putting into another.
 *
 * Where the row *was* is remembered — its section, its index, its corners — because the list goes
 * on drawing a copy of it there for the length of the handover, while the row itself is already
 * wherever the action put it.
 */
private data class Handover(
    val token: Long,
    val group: RecentGroup,
    val section: Section,
    val index: Int,
    val first: Boolean,
    val last: Boolean,
    /** The edge it was swiped from, so the copy can hold the panel that swipe uncovered. */
    val side: SwipeSide,
)

/** One line of the list: a section header, a group, or the copy of a group on its way out. */
private sealed interface ListRow {
    val key: Any

    data class Header(
        val text: String,
        val presence: Float = 1f,
        /** The groups the section holds, for its own checkbox. */
        val ids: List<String> = emptyList(),
        /** The mark the section wears, when it has one. */
        val icon: ImageVector? = null,
        /** Whether the section folds, and whether it is open. */
        val expandable: Boolean = false,
        val expanded: Boolean = true,
        /** What a shut section is holding, said on its heading. */
        val count: Int = 0,
    ) : ListRow {
        override val key: Any get() = "header:$text"
    }

    data class Entry(
        val group: RecentGroup,
        val section: Section,
        val index: Int,
        val first: Boolean,
        val last: Boolean,
    ) : ListRow {
        override val key: Any get() = group.groupId
    }

    data class Leaving(val handover: Handover) : ListRow {
        override val key: Any get() = "leaving:${handover.token}"
    }
}

@Composable
private fun GroupsList(
    model: GroupsListModel,
    groups: List<RecentGroup>,
    selection: SelectionState,
    listState: ScrollState,
    showOutstanding: Boolean,
    /** Whether the archived section is open; it starts shut, and the screen keeps the answer. */
    archivedOpen: Boolean = false,
    onToggleArchived: () -> Unit = {},
    onOpenGroup: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val starred = groups.filter { it.isStarred && !it.isArchived }
    val recent = groups.filter { !it.isStarred && !it.isArchived }
    val archived = groups.filter { it.isArchived }
    val container = model.container

    // The row a swipe has just moved. One row cannot be in two places at once, so the list draws
    // two of it for the length of the move: the copy it left behind, still where it stood, and
    // the row itself, now where the action put it. A single progress drives both — the copy
    // shrinks away at exactly the rate the row grows in — so the place it leaves closes as fast
    // as the place it lands opens, rather than the two taking turns with the list.
    var handover by remember { mutableStateOf<Handover?>(null) }
    val handoverProgress = remember { Animatable(1f) }
    // How tall a card is at rest, as the list last measured one. Both rows of a handover are
    // given a height from the first frame — the copy at its own, the card arriving at none — so
    // neither is drawn whole for the frame it takes to find out how tall it is. Without this the
    // card that had just moved was a full card for a frame and then nothing, which read as the
    // whole page bouncing before the handover had even started.
    //
    // Held outside the snapshot on purpose. It is written from the layout pass, when a row first
    // finds out how tall it is, and only ever read to give a height to a row that is being handed
    // over — and a handover recomposes the list on every step of its progress anyway. As state,
    // that first write invalidated the whole list while it was being measured: every row
    // recomposed and the page was measured a second time, on the very frame it appears, which is
    // the frame a pop back to this list is judged on.
    val restHeight = remember { intArrayOf(0) }
    // The same for a section header, which takes up room a handover has to give back too.
    val headerHeight = remember { intArrayOf(0) }

    LaunchedEffect(handover) {
        val moving = handover ?: return@LaunchedEffect
        // Whatever the last handover left the progress at, this one starts from a whole row.
        handoverProgress.snapTo(1f)
        // The action is a write to the store, and the row only moves when the list reads it back.
        // The handover's clock waits for that: started at the swipe, the copy would be a third of
        // the way gone by the time the row arrived, and the card would come in at its new place
        // already part-grown and finish growing there — two movements where there should be one.
        // Until the row moves, the copy simply holds the panel where the row stood.
        withTimeoutOrNull(2000) {
            snapshotFlow { model.groups }.first { groups ->
                groups.none { it.groupId == moving.group.groupId && it.section() == moving.section }
            }
        }
        handoverProgress.animateTo(0f, SpliitMotion.resize())
        handover = null
        handoverProgress.snapTo(1f)
    }

    fun leaving(
        group: RecentGroup,
        section: Section,
        index: Int,
        first: Boolean,
        last: Boolean,
        side: SwipeSide,
    ) {
        handover = Handover(
            token = (handover?.token ?: 0L) + 1L,
            group = group,
            section = section,
            index = index,
            first = first,
            last = last,
            side = side,
        )
    }

    // The list, in one place: three sections, each absent until it has something in it, so a list
    // with nothing starred or archived looks exactly as it did before either existed.
    val rows = buildList {
        fun section(
            title: String,
            section: Section,
            members: List<RecentGroup>,
            icon: ImageVector? = null,
            /** Whether this section folds at all — only the archive does. */
            foldable: Boolean = false,
            collapsed: Boolean = false,
        ) {
            val leavingHere = handover?.takeIf { it.section == section }
            if (members.isEmpty() && leavingHere == null) return
            // A header is part of the room its section takes up, so it moves with the rows: the
            // one above the section the row has just left closes as the panel closes, and the one
            // above the section it has arrived in opens as the card does. The two are the same
            // height, so the list below them does not move at all while the handover runs.
            //
            // Left until the handover had ended, the first was taken away in one go and
            // everything below it sprang up to fill the gap: the page moving after the animation
            // had finished.
            val headerPresence = when {
                leavingHere != null && members.isEmpty() -> handoverProgress.value
                leavingHere == null && members.size == 1 &&
                    members[0].groupId == handover?.group?.groupId -> 1f - handoverProgress.value
                else -> 1f
            }
            add(
                ListRow.Header(
                    title,
                    headerPresence,
                    members.map { it.groupId },
                    icon,
                    // A fold stays a fold once it is open: a heading that was only clickable
                    // while shut could be opened and then never closed again.
                    expandable = foldable,
                    expanded = !collapsed,
                    count = if (collapsed) members.size else 0,
                ),
            )

            // A shut section is a heading and nothing else: its rows are not laid out, so a long
            // archive costs the page nothing until it is opened.
            if (collapsed) return

            // The copy takes the slot of the row it came from. Once the action has moved that row
            // out of this section, the slot is taken from the index it used to have, clamped to
            // what is left of the section.
            val rowStillHere = leavingHere != null && members.any { it.groupId == leavingHere.group.groupId }
            var placed = false

            members.forEachIndexed { index, group ->
                if (leavingHere != null && !rowStillHere && !placed && index >= leavingHere.index) {
                    add(ListRow.Leaving(leavingHere))
                    placed = true
                }
                if (leavingHere?.group?.groupId == group.groupId) {
                    add(ListRow.Leaving(leavingHere))
                    placed = true
                } else {
                    add(
                        ListRow.Entry(
                            group = group,
                            section = section,
                            index = index,
                            first = index == 0,
                            last = index == members.lastIndex,
                        ),
                    )
                }
            }
            if (leavingHere != null && !placed) add(ListRow.Leaving(leavingHere))
        }

        section("Starred", Section.Starred, starred, Symbols.StarBorder)
        section("Recent groups", Section.Recent, recent)
        section(
            "Archived",
            Section.Archived,
            archived,
            Symbols.Archive,
            foldable = true,
            collapsed = !archivedOpen,
        )
    }

    // The sections are laid out as a column rather than as a lazy list. A lazy list keeps the row
    // you are looking at still, and the way it does that is to move the scroll itself whenever
    // something above that row changes height — so a handover, which changes the height of the
    // row that left and the row that arrived, sent the whole page moving. In a column a row is
    // simply shorter, and everything below it moves with it, exactly once and by exactly that
    // much.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(listState),
    ) {
        val outstanding = model.outstanding
        // The one thing that takes it away is the search field: the card is the page's own
        // figure, and the field is a question about the list under it.
        if (showOutstanding) {
            OutstandingCard(
                outstanding = outstanding,
                loading = outstanding == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = SpliitDimens.ScreenGutter,
                        end = SpliitDimens.ScreenGutter,
                        top = SpliitDimens.Space100,
                        bottom = SpliitDimens.Space25,
                    ),
            )
        }

        model.errorMessage?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Symbols.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = message,
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        rows.forEach { row ->
            // Keyed, so a row's state — its swipe, its measured height, its press —
            // follows the row rather than the place it happens to sit in.
            key(row.key) {
                when (row) {
                    is ListRow.Header -> SectionHeader(
                        text = row.text,
                        icon = row.icon,
                        presence = row.presence,
                        restHeight = headerHeight[0],
                        onMeasured = { headerHeight[0] = it },
                        expandable = row.expandable,
                        expanded = row.expanded,
                        count = row.count,
                        onExpand = onToggleArchived,
                        selecting = selection.active && row.ids.isNotEmpty(),
                        selected = row.ids.isNotEmpty() &&
                            row.ids.all { it in selection },
                        // An all-or-nothing pick, like the swipe and the header's own actions:
                        // a section that is fully picked is unpicked by the same tap.
                        onToggle = {
                            val all = row.ids.isNotEmpty() && row.ids.all { it in selection }
                            if (all) {
                                row.ids.forEach { selection.toggle(it) }
                            } else {
                                selection.selectAll(selection.ids + row.ids)
                            }
                        },
                    )

                    // A copy of the row that is leaving, drawn as the swipe left it: the
                    // card is already out of the frame, so what gives up its height here
                    // is the panel the action uncovered.
                    is ListRow.Leaving -> GroupRow(
                        group = row.handover.group,
                        summary = model.summaries[row.handover.group.groupId],
                        first = row.handover.first,
                        last = row.handover.last,
                        selectionActive = false,
                        selected = false,
                        interactive = false,
                        leavingSide = row.handover.side,
                        presence = handoverProgress.value,
                        restHeight = restHeight[0],
                        onClick = {},
                        onToggle = {},
                        onLongPress = {},
                        onStar = {},
                        onArchive = {},
                        onRemove = {},
                    )

                    is ListRow.Entry -> GroupRow(
                        group = row.group,
                        summary = model.summaries[row.group.groupId],
                        first = row.first,
                        last = row.last,
                        selectionActive = selection.active,
                        selected = row.group.groupId in selection,
                        // The row that has just landed is drawn from the same progress as
                        // the copy that is leaving: as that one shrinks away, this one
                        // grows in.
                        presence = if (handover?.group?.groupId == row.group.groupId) {
                            1f - handoverProgress.value
                        } else {
                            1f
                        },
                        restHeight = restHeight[0],
                        // The height the list hands to a row that is moving.
                        onMeasured = { if (it > 0) restHeight[0] = it },
                        onClick = {
                            if (selection.active) selection.toggle(row.group.groupId)
                            else onOpenGroup(row.group.groupId)
                        },
                        onToggle = { selection.toggle(row.group.groupId) },
                        onLongPress = { selection.start(row.group.groupId) },
                        // A toggle keeps the row, so the list is told where it is
                        // leaving from before the action moves it: that is the place the
                        // copy is drawn in.
                        onStar = {
                            leaving(
                                row.group,
                                row.section,
                                row.index,
                                row.first,
                                row.last,
                                SwipeSide.StartToEnd,
                            )
                            scope.launch {
                                container.recentGroups.setStarred(
                                    !row.group.isStarred,
                                    row.group.groupId,
                                )
                            }
                        },
                        onArchive = {
                            leaving(
                                row.group,
                                row.section,
                                row.index,
                                row.first,
                                row.last,
                                SwipeSide.EndToStart,
                            )
                            scope.launch {
                                container.recentGroups.setArchived(
                                    !row.group.isArchived,
                                    row.group.groupId,
                                )
                            }
                        },
                        onRemove = {
                            scope.launch {
                                container.recentGroups.forget(row.group.groupId)
                                container.recentSearches.clear(row.group.groupId)
                            }
                        },
                    )
                }
            }
        }
    // Room for the add button to float over the last card rather than cut it off.
    Spacer(modifier = Modifier.height(96.dp))
    }
}

/**
 * A section's title, and the room it takes up above its rows.
 *
 * [presence] is for a header on its way out or in with a handover: it is given a height the way a
 * row is, measured whole and cut off at its edge, so the section it belongs to opens or closes as
 * one run of pixels rather than the title being taken away from under the rows.
 */
@Composable
private fun SectionHeader(
    text: String,
    icon: ImageVector? = null,
    presence: Float = 1f,
    /** The height of a header at rest, for one that is being given a height; 0 while unknown. */
    restHeight: Int = 0,
    onMeasured: (Int) -> Unit = {},
    /** A selection is open, so the section offers to pick or unpick all of itself. */
    selecting: Boolean = false,
    selected: Boolean = false,
    onToggle: () -> Unit = {},
    /** A section that folds, and whether it is open; only a shut one says how much it holds. */
    expandable: Boolean = false,
    expanded: Boolean = true,
    count: Int = 0,
    onExpand: () -> Unit = {},
) {
    val ownHeight = remember { intArrayOf(0) }
    val density = LocalDensity.current
    val countedHeight = if (restHeight > 0) restHeight else ownHeight[0]
    val height = if (presence < 1f && countedHeight > 0) {
        with(density) { (countedHeight * presence.coerceIn(0f, 1f)).toDp() }
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier)
            .drawWithContent { clipRect { this@drawWithContent.drawContent() } }
            .onSizeChanged {
                if (presence >= 1f) {
                    ownHeight[0] = it.height
                    onMeasured(it.height)
                }
            },
    ) {
        // The label's own inset is the row's, so the mark and the words are laid on the same
        // line: padding the text on its own left the icon centred against a taller box and sat
        // it a step above the heading it belongs to.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // A fold is a control: the whole heading is the target, not just its chevron,
                // because a section title is a small thing to have to aim at.
                .clickable(enabled = expandable) { onExpand() }
                .padding(
                    start = SpliitDimens.SectionHeaderStart,
                    top = SpliitDimens.SectionHeaderTop,
                    bottom = SpliitDimens.SectionHeaderBottom,
                )
                // At rest the heading is only as tall as its text. In a selection it keeps the
                // band the circle needs, and the change between the two is animated.
                .heightIn(min = if (selecting) SpliitDimens.SectionHeaderHeight else 0.dp)
                .animateContentSize(animationSpec = SpliitMotion.snappy()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(SpliitDimens.Space100))
            }
            Text(
                text = text,
                style = SpliitType.SectionHeader,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = SpliitDimens.Space100),
            )
            if (expandable) {
                // The count is only there while the section is shut: open, the rows say how
                // many there are, and a number beside a title would be telling it twice.
                if (!expanded && count > 0) {
                    Text(
                        text = count.toString(),
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = SpliitDimens.Space50),
                    )
                }
                val turn by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = SpliitMotion.spatialFast(),
                    label = "section fold",
                )
                Icon(
                    imageVector = Symbols.ExpandMore,
                    contentDescription = if (expanded) "Hide $text" else "Show $text",
                    modifier = Modifier
                        .padding(end = SpliitDimens.RowPaddingHorizontal - SpliitDimens.Space50)
                        .size(20.dp)
                        .rotate(turn),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Picking a section is picking what is in it: a whole section in one tap, where
            // the header's select-all used to do the lot. It is the section's own mark rather
            // than a row's, so it sits at the section's edge, above the cards it picks.
            if (selecting) {
                Box(
                    modifier = Modifier
                        // On the rows' own axis: the screen gutter, the card's side padding,
                        // and half the mark less half the hit box, so the section's circle sits
                        // directly above the circles of the cards it picks.
                        .padding(
                            end = SpliitDimens.ScreenGutter +
                                SpliitDimens.RowPaddingHorizontal + 11.dp -
                                SpliitDimens.SectionHeaderHeight / 2f,
                        )
                        .size(SpliitDimens.SectionHeaderHeight)
                        .clip(CircleShape)
                        .clickable { onToggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    SelectionCircle(
                        selected = selected,
                        contentDescription = if (selected) {
                            "Unpick $text"
                        } else {
                            "Pick all of $text"
                        },
                    )
                }
            }
        }
    }
}

/**
 * A group, and the three things that can be done to it.
 *
 * Star and archive sit on opposite edges because they are opposite acts, and a full swipe from
 * the trailing edge archives rather than removes: removing is the one thing here with no way back
 * but the original link. A long press picks the group instead of opening a menu on it — the same
 * three actions move up into the header, where they apply to everything selected at once.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(
    group: RecentGroup,
    summary: GroupSummary?,
    first: Boolean,
    last: Boolean,
    selectionActive: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onStar: () -> Unit,
    onArchive: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    /** 1 while the row is at home in the list, 0 while it is not in it at all. */
    presence: Float = 1f,
    /** The height of a card at rest, for a row that is being given one; 0 while none is known. */
    restHeight: Int = 0,
    /** Told this row's height at rest, so the list can give it to a row that is moving. */
    onMeasured: (Int) -> Unit = {},
    /** False for the copy a handover draws: it is a picture of the row, not the row. */
    interactive: Boolean = true,
    /** The side a swipe came from, for that copy: it is drawn as the panel left behind. */
    leavingSide: SwipeSide? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // Cards that touch are one group: the sides they share take the small corner and the sides
    // facing air keep the large one, so a section reads as a stack rather than a pile of tiles.
    // Pressed, the card claims all four corners — the group opens up around the one being
    // touched — and settles back into the stack when the finger leaves.
    // Picked, a card is its own thing rather than a pane of a stack: it takes all four
    // corners, so the sides it shares with its neighbours no longer decide its shape.
    val shape = stackedCardShape(
        first = first,
        last = last,
        pressed = (pressed && interactive) || selected,
        presence = presence,
    )

    // The card's own height, so a row arriving or leaving can be a genuinely shorter card — its
    // corners and its bottom edge moving with it. What the card holds is not resized to match:
    // the row keeps the layout it was given and the card's shape cuts it off, so nothing in it is
    // squeezed thinner on the way out.
    val cardHeight = remember { intArrayOf(0) }
    val density = LocalDensity.current
    // The height to count from: this row's own while it is at rest, or the height the list last
    // saw a card at rest. A row that has just moved has no height of its own yet, and being given
    // none of it is what drew it whole for a frame before the handover began.
    val countedHeight = if (restHeight > 0) restHeight else cardHeight[0]
    val height = if (presence < 1f) {
        with(density) { (countedHeight * presence.coerceIn(0f, 1f)).toDp() }
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // The gap above the card goes with it: a row that is leaving gives up the whole of
            // the space it held, so nothing in the list has to move once it is gone.
            .stackedCardPadding(first, presence),
    ) {
        ExpressiveSwipe(
            modifier = Modifier.fillMaxWidth(),
            presence = presence,
            panelOnly = leavingSide,
            startToEnd = SwipeAction(
                // The mark says what the action does: a hollow star for a group that is already
                // kept (this swipe takes the star away), a filled one for a group that is not.
                icon = if (group.isStarred) Symbols.StarBorder else Symbols.StarFilled,
                label = if (group.isStarred) "Unstar" else "Star",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onAction = onStar,
            ),
            endToStart = SwipeAction(
                icon = if (group.isArchived) Symbols.Unarchive else Symbols.Archive,
                label = if (group.isArchived) "Unarchive" else "Archive",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onAction = onArchive,
            ),
        ) {
            // A card rather than a bare row: the list is a set of things, and each one is
            // something you open.
            Surface(
                // The card dips as a whole — surface, corners and content together — and
                // settles back on the spring. Scaling only what is drawn inside left the card
                // itself sitting still while its text shrank.
                modifier = Modifier
                    .fillMaxWidth()
                    // A card that is arriving or leaving is genuinely shorter: the height is the
                    // card's own, so its corners and its bottom edge move with it and the list
                    // below it moves with those. The height is the one the card measured at rest
                    // scaled by how much of the row is there.
                    .then(if (height != null) Modifier.height(height) else Modifier)
                    // The card's edge, not the row's: the row is laid out at its own height and
                    // whatever of it a short card cannot hold is cut off at the card's edge. A
                    // canvas clip rather than a layer, so the row's own layer is clipped too.
                    .drawWithContent {
                        clipRect { this@drawWithContent.drawContent() }
                    }
                    // Only a card at rest measures itself: one that is being given a height would
                    // keep measuring the height it is being given and never grow back. This is
                    // the height a handover's other half counts from.
                    .onSizeChanged {
                        if (presence >= 1f) {
                            cardHeight[0] = it.height
                            onMeasured(it.height)
                        }
                    }
                    .pressScale(interaction, pressedScale = 0.96f),
                shape = shape,
                // A picked card is the accent laid thinly over the card's own tone — translucent,
                // so the card still reads as a card and its ink stays the ink it was measured
                // with.
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = SpliitTranslucency.Selection)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Measured at its own height whatever the card is doing, and from its
                        // own top: a short card shows the top of the row and cuts the rest off,
                        // rather than pressing the avatar and the two lines of text into the
                        // space it has left or squeezing them into the middle of it.
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        // Clipped to the card before it is made clickable, so the ripple is
                        // the card's rather than a rectangle across the row.
                        .clip(shape)
                        .then(
                            if (interactive) {
                                Modifier.combinedClickable(
                                    interactionSource = interaction,
                                    indication = LocalIndication.current,
                                    onClick = { if (selectionActive) onToggle() else onClick() },
                                    onLongClick = onLongPress,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(
                            horizontal = SpliitDimens.RowPaddingHorizontal,
                            vertical = SpliitDimens.RowPaddingVertical,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Seeding on the ID rather than the name keeps a group's colour across a rename.
                    Monogram(
                        name = group.groupName,
                        colorIndex = MonogramPalette.indexFor(group.groupId),
                        size = 42.dp,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = group.groupName,
                            style = SpliitType.RowTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        GroupMeta(summary)
                    }

                    // The trailing slot says what a tap would do: open the group, or pick it.
                    // The circle takes the chevron's place rather than sitting beside it, so the
                    // row's own width does not change when a selection opens.
                    AnimatedContent(
                        targetState = selectionActive,
                        transitionSpec = {
                            fadeIn(SpliitMotion.effectsFast()) togetherWith
                                fadeOut(SpliitMotion.effectsFast())
                        },
                        label = "group trailing",
                    ) { selecting ->
                        if (selecting) {
                            SelectionCircle(selected)
                        } else {
                            Icon(
                                Symbols.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The date and the number of people, with the people drawn as the glyph the web app uses.
 *
 * The count comes from the snapshot when an instance cannot be reached, so a group that was read
 * once keeps saying how many people are in it instead of losing the line to an apology.
 */
@Composable
private fun GroupMeta(summary: GroupSummary?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = summary?.let { DateHeading.short(it.createdAt) } ?: "…",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = "·",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            Symbols.People,
            contentDescription = "Participants",
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = summary?.participantCount?.toString() ?: "…",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** How long a group's total is trusted before the next automatic refresh asks again. */
private const val TOTAL_TTL_MS = 120_000L

/**
 * What the list knows, and what the servers told it.
 *
 * Fetches every instance's groups at once and keeps whatever comes back. A server that is down
 * costs its own groups their detail and nothing else.
 */
@Stable
class GroupsListModel(
    val container: AppContainer,
    private val scope: CoroutineScope,
) {
    var groups by mutableStateOf<List<RecentGroup>>(emptyList())
        private set

    /**
     * The remembered list has been read at least once.
     *
     * Until then an empty list means "not read yet", not "no groups", and drawing the welcome
     * screen for it is the flash this exists to stop.
     */
    var hasLoadedGroups by mutableStateOf(false)
        private set
    // A visit's own counts, so coming back to the list shows them while the servers answer
    // again rather than a row of "…". The copy on disk is read in [start], off the main thread;
    // reading it here would make constructing the screen a file read on the first frame.
    var summaries by mutableStateOf(container.lastGroupSummaries)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var isRefreshing by mutableStateOf(false)
        private set

    /**
     * What the groups this phone knows the reader in add up to, or null when no group has an
     * answer to "who are you" — a figure about nobody would be a figure about nothing.
     */
    var outstanding by mutableStateOf(rememberedOutstanding)
        private set

    /**
     * The latest figures are still on their way. The card keeps its place while they are, so the
     * list does not jump up under the thumb and then down again when they land.
     */
    var outstandingLoading by mutableStateOf(false)
        private set

    private var refreshJob: Job? = null

    /**
     * The last figure read from each group's balances, with what it was read for.
     *
     * A refresh runs on every emission of the remembered list — starring, archiving, opening a
     * group — and asking every instance for every answered group each time was a request per
     * group per tap. A total is reused while its group still answers as the same person and was
     * read within [TOTAL_TTL_MS]; a pull asks again regardless.
     */
    private class GroupTotal(
        val identity: String,
        val currency: String,
        /** The server's own answer, before waiting changes are applied. */
        val total: Int,
        val readAt: Long,
        /** What was waiting when that answer was read. */
        val pending: List<PendingExpense> = emptyList(),
    )

    private data class ReadTotal(
        val groupId: String,
        val total: GroupTotal,
        val oldRows: Map<String, ExpenseListItem> = emptyMap(),
    )

    /**
     * Every figure this app has read, kept for the life of the process.
     *
     * The screen is built again every time the home list is opened, so a cache owned by the
     * screen was a cache that started empty on every visit: the card went back to placeholders
     * and every group's balances were asked for again, even though nothing had changed since the
     * last look. Held here, a revisit draws the figure it drew before in the first frame, and the
     * refresh behind it is invisible — which is what the card is for. Stale by [TOTAL_TTL_MS] the
     * entry is asked for again, on the same key, so a change is still picked up shortly after it
     * happens.
     */
    private companion object {
        var rememberedOutstanding: Outstanding? = null
        val rememberedTotals = mutableMapOf<String, GroupTotal>()
    }

    private val totals = rememberedTotals

    /** Reloads whenever the remembered groups change, as the iOS list does. */
    fun start() {
        scope.launch {
            // The last visit's counts, if this launch has not read them yet.
            if (summaries.isEmpty()) {
                val remembered = container.groupCache.loadSummaries()
                if (summaries.isEmpty() && remembered.isNotEmpty()) summaries = remembered
            }
        }
        scope.launch {
            container.recentGroups.groups.collect { remembered ->
                groups = remembered
                hasLoadedGroups = true
                // Nobody asked for this one: the list on screen is already the answer, so the
                // details behind it are fetched without a spinner over them.
                refresh(showIndicator = false)
            }
        }
    }

    /**
     * Asks every instance again. [showIndicator] is for the pull, which the person started and
     * therefore has to see an answer to; an automatic refresh says nothing.
     */
    fun refresh(showIndicator: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            if (showIndicator) isRefreshing = true
            try {
                // The pull is the person asking again, so nothing cached is good enough for it.
                load(force = showIndicator)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                errorMessage = Failures.message(error)
            } finally {
                isRefreshing = false
            }
        }
    }

    private suspend fun load(force: Boolean) {
        val remembered = container.recentGroups.snapshot()
        if (remembered.isEmpty()) {
            summaries = emptyMap()
            errorMessage = null
            return
        }

        val fallback = container.defaultInstance()
        val byInstance = remembered.groupBy { it.instanceURL ?: fallback }
        val found = mutableMapOf<String, GroupSummary>()
        val unreachable = mutableListOf<String>()

        coroutineScope {
            byInstance.entries
                .map { (instance, rows) ->
                    async {
                        val response = try {
                            container.client(instance).call(SpliitApi.groups(rows.map { it.groupId }))
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            null
                        }
                        instance to response
                    }
                }
                .awaitAll()
                .forEach { (instance, response) ->
                    if (response == null) {
                        unreachable += ServerInstance.displayName(instance)
                    } else {
                        response.groups.forEach { found[it.id] = it }
                    }
                }
        }

        // What was read before, plus what was just read: an instance that could not be reached
        // keeps its last-known counts instead of losing them to this refresh.
        val merged = container.groupCache.loadSummaries() + found
        summaries = merged
        container.lastGroupSummaries = merged
        // On disk too: dates and participant counts are the two facts the list can still give
        // when no instance answers, and losing them would leave every row saying "…".
        container.groupCache.saveSummaries(merged)
        loadOutstanding(remembered, merged, force)
        // A server that cannot be reached costs freshness, not the list: the names, dates and
        // participant counts are all stored here, so the rows stay exactly as readable as they
        // were. Nothing is said about it, because there is nothing the reader has to do.
        errorMessage = null
    }

    /**
     * Adds up what every group with a known identity leaves the reader owed or owing.
     *
     * A group answers from its own balances endpoint, so this costs one request per answered
     * group and is asked in parallel. Groups in another currency than the majority are left out:
     * two monies cannot be added, and one figure has to pick one of them. A group that cannot be
     * reached contributes nothing this time rather than zero — the last total the list had is
     * kept when nothing at all answers.
     */
    private suspend fun loadOutstanding(
        remembered: List<RecentGroup>,
        summaries: Map<String, GroupSummary>,
        force: Boolean,
    ) {
        val answered = remembered.filter { it.activeParticipant is ActiveParticipant.Participant }

        // A group that leaves the list takes its figure with it. A group that merely stops
        // answering for somebody keeps its total: it is one person's answer, and picking who you
        // are again should not cost the card its number.
        val knownIds = remembered.mapTo(HashSet()) { it.groupId }
        totals.keys.retainAll(knownIds)
        // Say nothing in the currency the list already knows, so the card can sit at zero
        // rather than vanish while no group has answered for anybody.
        val fallbackCurrency = remembered
            .firstNotNullOfOrNull { summaries[it.groupId]?.currency }
            .orEmpty()
        if (answered.isEmpty()) {
            outstanding = Outstanding(fallbackCurrency, owedToYou = 0, youOwe = 0)
            outstandingLoading = false
            return
        }

        val now = System.currentTimeMillis()
        val pendingByGroup = container.outbox.all().groupBy { it.groupId }
        // Old rows for waiting edits and deletes: the group's saved page often has them, and a
        // waiting edit carries its own base row when the page does not.
        val oldRowsByGroup = HashMap<String, Map<String, ExpenseListItem>>()
        for ((groupId, waiting) in pendingByGroup) {
            if (groupId !in knownIds) continue
            if (waiting.none {
                    it.kind == PendingExpense.Kind.UPDATE ||
                        it.kind == PendingExpense.Kind.DELETE
                }
            ) {
                continue
            }
            val cached = container.groupCache.load(groupId) ?: continue
            oldRowsByGroup[groupId] = cached.expenses.associateBy { it.id }
        }
        val stale = answered.filter { group ->
            val identity = group.activeParticipant?.participantId ?: return@filter false
            val currency = summaries[group.groupId]?.currency ?: return@filter false
            val cached = totals[group.groupId]
            val waiting = pendingByGroup[group.groupId].orEmpty()
            force || cached == null || cached.identity != identity ||
                cached.currency != currency || cached.pending != waiting ||
                now - cached.readAt > TOTAL_TTL_MS
        }

        if (stale.isNotEmpty()) {
            // Only when there is nothing to show: a figure already on screen stays while the
            // newer one is asked for, so the card never blinks back to placeholders.
            if (outstanding == null) outstandingLoading = true
            val fallback = container.defaultInstance()
            val read = coroutineScope {
                stale.map { group ->
                    async {
                        val participantId = group.activeParticipant?.participantId ?: return@async null
                        val currency = summaries[group.groupId]?.currency ?: return@async null
                        val waiting = pendingByGroup[group.groupId].orEmpty()
                        val client = container.client(group.instanceURL ?: fallback)
                        val response = try {
                            client.call(SpliitApi.balances(group.groupId))
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            null
                        }
                        if (response == null) {
                            // No server answer: a saved group snapshot still gives a baseline
                            // for waiting changes, marked old so the next refresh asks again.
                            val snapshot = container.groupCache.load(group.groupId)
                                ?: return@async null
                            val cachedTotal = snapshot.balances[participantId]?.total ?: 0
                            return@async ReadTotal(
                                groupId = group.groupId,
                                total = GroupTotal(participantId, currency, cachedTotal, 0L, waiting),
                                oldRows = snapshot.expenses.associateBy { it.id },
                            )
                        }
                        // A participant with no row yet is at zero, which is what a waiting
                        // create on an empty group starts from.
                        val total = response.balances[participantId]?.total ?: 0
                        val knownOld = oldRowsByGroup[group.groupId].orEmpty()
                        val extra = mutableMapOf<String, ExpenseListItem>()
                        for (change in waiting) {
                            if (change.kind == PendingExpense.Kind.UPDATE &&
                                knownOld[change.key] == null &&
                                change.baseRow(null) == null
                            ) {
                                val details = try {
                                    client.call(SpliitApi.expense(group.groupId, change.key)).expense
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    null
                                }
                                if (details != null) extra[change.key] = details.asListRow()
                            }
                        }
                        ReadTotal(
                            groupId = group.groupId,
                            total = GroupTotal(participantId, currency, total, now, waiting),
                            oldRows = extra,
                        )
                    }
                }.awaitAll().filterNotNull()
            }
            read.forEach { result ->
                totals[result.groupId] = result.total
                if (result.oldRows.isNotEmpty()) {
                    oldRowsByGroup[result.groupId] =
                        oldRowsByGroup[result.groupId].orEmpty() + result.oldRows
                }
            }
            if (stale.size == answered.size) outstandingLoading = false
        }

        val known = answered.mapNotNull { group ->
            val cached = totals[group.groupId] ?: return@mapNotNull null
            val waiting = pendingByGroup[group.groupId].orEmpty()
            val total = cached.total + pendingParticipantBalanceDelta(
                cached.identity,
                waiting,
                oldRowsByGroup[group.groupId].orEmpty(),
            )
            GroupTotal(cached.identity, cached.currency, total, cached.readAt, cached.pending)
        }
        if (known.isEmpty()) {
            // Nothing came back and nothing is remembered: the card keeps its place at zero.
            if (outstanding == null) {
                outstanding = Outstanding(fallbackCurrency, owedToYou = 0, youOwe = 0)
            }
            outstandingLoading = false
            return
        }

        // The currency the most groups are in, so the one figure speaks for as many of them as
        // one currency can.
        val currency = known.groupingBy { it.currency }.eachCount().maxByOrNull { it.value }!!.key
        val figures = known.filter { it.currency == currency }.map { it.total }
        val next = Outstanding(
            currencySymbol = currency,
            owedToYou = figures.filter { it > 0 }.sum(),
            youOwe = -figures.filter { it < 0 }.sum(),
        )
        if (next != outstanding) outstanding = next
        // Copied out for the next visit: this screen's state is about to be thrown away.
        rememberedOutstanding = next
        outstandingLoading = false
    }
}

/** A server expense detail as the list row shape the shared balance rule reads. */
private fun ExpenseDetails.asListRow(): ExpenseListItem = ExpenseListItem(
    id = id,
    title = title,
    amount = amount,
    createdAt = createdAt,
    expenseDate = expenseDate,
    isReimbursement = isReimbursement,
    splitMode = splitMode,
    recurrenceRule = recurrenceRule,
    category = category,
    paidBy = paidBy,
    paidFor = paidFor.map { share ->
        ExpenseListItem.PaidFor(Participant(share.participantId, ""), share.shares)
    },
)
