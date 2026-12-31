package io.github.emilshain.ettle.ui.expenses

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.ui.group.ExpenseSection
import io.github.emilshain.ettle.ui.group.GroupScreenModel
import io.github.emilshain.ettle.ui.group.loadNextPage
import io.github.emilshain.ettle.ui.theme.DateBucketHeader
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveMenu
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.LocalSpliitColors
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.MonogramPalette
import io.github.emilshain.ettle.ui.theme.SearchPill
import io.github.emilshain.ettle.ui.theme.SelectionState
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.m3eShadow
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import java.util.Locale
import kotlin.math.abs

/**
 * A group's expenses, newest first, under the day each one happened.
 *
 * The screen opens on the answer most people came for — what this group leaves them owed or
 * owing — and the list follows it, behind one long search field and a filter for whose expenses
 * to show. Adding is a button over the list rather than a toolbar action, because it belongs to
 * the expenses rather than to the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListTab(
    model: GroupScreenModel,
    /** Which expenses are picked out, when the pager's header has turned into actions. */
    selection: SelectionState,
    /** The rows on screen, so the header's "select all" picks what is visible. */
    onVisibleExpenses: (List<String>) -> Unit = {},
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenSettlements: () -> Unit = {},
    onSearch: () -> Unit,
    /** What a selection is searching for, when the field is the list's own rather than a page. */
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    /**
     * A selection turns the search bar into a field over this list.
     *
     * The search page is a place of its own with its own results, and opening it from a selection
     * lost the list the selection was made in — and, on the way back, the query with it. While
     * rows are being picked the same field narrows them in place, as the home list's does.
     */
    inlineSearch: Boolean = false,
    /** How many rows the last bulk action took away, so a large one is not animated row by row. */
    bulkChange: Int = 0,
    searchBarMorph: Modifier = Modifier,
    /** True while the search bar has scrolled up under the header. */
    onSearchCollapsed: (Boolean) -> Unit = {},
    /** How much of the screen the header covers: the list starts below it, and scrolls under it. */
    topInset: Dp = 0.dp,
) {
    var payerFilter by remember { mutableStateOf<String?>(null) }
    val participants = model.group?.participants.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            model.isLoadingExpenses -> ExpenseListSkeleton(topInset)

            model.didFailToLoad || model.didFailToLoadExpenses -> EmptyState(
                art = EmptyStateArt.Icon(Symbols.WifiOff, EmptyArtShape.SoftBurst),
                modifier = Modifier.padding(top = topInset),
                title = if (model.didFailToLoad) {
                    "Couldn’t load this group"
                } else {
                    "Couldn’t load the expenses"
                },
                description = model.loadFailure ?: "The server didn’t respond.",
            ) {
                Button(onClick = { model.retry() }) { Text("Try again") }
            }

            model.expenses.isEmpty() -> EmptyState(
                art = EmptyStateArt.Icon(Symbols.List, EmptyArtShape.Cookie4Sided),
                modifier = Modifier.padding(top = topInset),
                title = "No expenses yet",
            ) {
                Button(onClick = onAdd) { Text("Add expense") }
            }

            else -> {
                val filterName = participants.firstOrNull { it.id == payerFilter }?.name
                val sections = narrowed(filtered(model.sections, payerFilter), query)
                val needle = query.trim()
                // A bulk change is one movement of the page rather than a spring per row: past a
                // handful of rows the per-row animation is what costs frames, and the dip is both
                // cheaper and easier to read than a dozen cards leaving at slightly different
                // times. It is on the reduced-motion switch too — see [SpliitMotion.bulkSettle].
                val bulk = bulkChange > SpliitMotion.BULK_ROWS
                val settle = remember { Animatable(1f) }
                LaunchedEffect(bulkChange) {
                    if (!bulk) return@LaunchedEffect
                    settle.snapTo(0.55f)
                    settle.animateTo(1f, SpliitMotion.bulkSettle())
                }

                // What "select all" may pick: the rows this tab is showing, filter included.
                LaunchedEffect(sections) {
                    onVisibleExpenses(
                        sections.flatMap { section -> section.expenses.map { it.id } },
                    )
                }

                // A filter is a question about the whole group, so while one is on the pages
                // behind the list are fetched without waiting to be scrolled to.
                LaunchedEffect(payerFilter, model.expenses.size, model.hasMoreExpenses) {
                    if (payerFilter != null && model.hasMoreExpenses) model.loadNextPage()
                }

                // The search bar is the second row; once it is gone under the header the header
                // takes over as a small search button, so searching never scrolls out of reach.
                val listState = rememberLazyListState()
                val searchCollapsed by remember {
                    derivedStateOf {
                        val first = listState.firstVisibleItemIndex
                        first > 1 || (first == 1 && listState.firstVisibleItemScrollOffset > 16)
                    }
                }
                LaunchedEffect(searchCollapsed) { onSearchCollapsed(searchCollapsed) }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        // One layer for the whole page's settle, instead of one animation per row.
                        .graphicsLayer { alpha = settle.value },
                    contentPadding = PaddingValues(top = topInset),
                ) {
                        // The balance is the page's own figure, about the whole group; a
                        // selection is a question about the rows. It steps aside while one is
                        // open, so the rows have the room to be picked.
                        item(key = "summary") {
                            AnimatedVisibility(
                                visible = !selection.active,
                                enter = expandVertically(SpliitMotion.spatialDefault()) +
                                    fadeIn(SpliitMotion.effectsDefault()),
                                exit = shrinkVertically(SpliitMotion.spatialFast()) +
                                    fadeOut(SpliitMotion.effectsFast()),
                            ) {
                                BalanceSummaryCard(model = model, onClick = onOpenSettlements)
                            }
                        }

                        item(key = "search") {
                            ExpensesToolbar(
                                participants = participants,
                                payerFilter = payerFilter,
                                onFilterChange = { payerFilter = it },
                                onSearch = onSearch,
                                query = query,
                                onQueryChange = onQueryChange,
                                inlineSearch = inlineSearch,
                                searchBarMorph = searchBarMorph,
                            )
                        }

                        if (filterName != null) {
                            item(key = "filter-caption") {
                                Text(
                                    text = "Showing only what $filterName paid for",
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = SpliitDimens.SectionLabelStart,
                                        end = SpliitDimens.SectionLabelStart,
                                        top = SpliitDimens.SectionLabelBottom,
                                        bottom = SpliitDimens.CardGap,
                                    ),
                                )
                            }
                        }

                        model.expensesFailure?.let { failure ->
                            item(key = "failure") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Symbols.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.padding(2.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = failure,
                                        style = SpliitType.Secondary,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // A search that matched nothing says so where the rows would have
                        // been, rather than falling back to the empty page or the recent
                        // searches a separate search screen would show.
                        if (sections.isEmpty() && needle.isNotEmpty()) {
                            item(key = "no-search-results") {
                                Text(
                                    text = "No expenses match “$needle”.",
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                                )
                            }
                        }

                        if (sections.isEmpty() && needle.isEmpty() && filterName != null && !model.hasMoreExpenses) {
                            item(key = "no-filter-results") {
                                Text(
                                    text = "Nothing here was paid by $filterName.",
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                                )
                            }
                        }

                        sections.forEach { section ->
                            item(key = "header-${section.date}") {
                                // A date is a set of expenses, so a selection can take the whole
                                // of it in one tap — the same control a section header has on the
                                // home list, in the same place, and only while a selection is open.
                                val dayIds = section.expenses.map { it.id }
                                val dayChosen = selection.containsAll(dayIds)
                                DateBucketHeader(
                                    text = section.title,
                                    selecting = selection.active && dayIds.isNotEmpty(),
                                    selected = dayChosen,
                                    onToggle = {
                                        if (dayChosen) {
                                            dayIds.forEach { id ->
                                                if (id in selection) selection.toggle(id)
                                            }
                                        } else {
                                            selection.selectAll(selection.ids + dayIds)
                                        }
                                    },
                                )
                            }
                            itemsIndexed(
                                items = section.expenses,
                                key = { _, expense -> expense.id },
                            ) { index, expense ->
                                // A tap opens the expense; a long press picks it, and from then
                                // on a tap picks instead. Deleting alone lives on the expense's
                                // own page; several at once is what the selection is for.
                                // A picked card is not part of its stack while it is picked:
                                // its own four corners say so, where the grouped ones would
                                // still join it to the card above and below.
                                val shape = if (expense.id in selection) {
                                    RoundedCornerShape(SpliitDimens.CardCorner)
                                } else {
                                    stackedCardShape(
                                        first = index == 0,
                                        last = index == section.expenses.lastIndex,
                                    )
                                }
                                // The ripple belongs to the card, not to the row's full width:
                                // the tap is passed into the card, so it is clipped to its own
                                // shape and does not run from edge to edge.
                                // A card that arrives or leaves settles on the fast spatial
                                // spring. The list's default one is the search page's: slower
                                // on purpose, because results stream in there and a card that
                                // lands instantly over a half-typed word reads as a jump. Here
                                // the rows are already known, so the wait is just lag.
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (index == 0) SpliitDimens.Space0 else SpliitDimens.CardGap)
                                        .animateItem(
                                            // Nothing at all for a bulk change: the page's own
                                            // settle says what happened, and a list that has just
                                            // lost a third of itself has no rows left to move
                                            // around that would read as anything but lag.
                                            placementSpec = if (bulk) null else SpliitMotion.spatialFast<IntOffset>(),
                                            fadeInSpec = if (bulk) null else SpliitMotion.effectsDefault(),
                                            fadeOutSpec = if (bulk) null else SpliitMotion.effectsFast(),
                                        ),
                                ) {
                                    ExpenseRow(
                                        onClick = {
                                            if (selection.active) {
                                                selection.toggle(expense.id)
                                            } else {
                                                onEdit(expense.id)
                                            }
                                        },
                                        onLongClick = { selection.start(expense.id) },
                                        expense = expense,
                                        payerPosition = model.participantPosition(expense.paidBy.id),
                                        formatter = model.moneyFormatter,
                                        activeParticipantId = model.actorId,
                                        shape = shape,
                                        pending = model.isPending(expense.id),
                                        selectionActive = selection.active,
                                        selected = expense.id in selection,
                                    )
                                }
                            }
                        }

                        if (model.hasMoreExpenses) {
                            item(key = "more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                }
                                // The footer being composed is the request for the next page.
                                LaunchedEffect(model.expenses.size) { model.loadNextPage() }
                            }
                        }

                        // The dock's own height plus its margin, so the last card can sit above
                        // it without a band of empty page under it.
                        item(key = "bottom") { Spacer(Modifier.padding(bottom = 96.dp)) }
                    }
            }
        }

        val addInteraction = remember { MutableInteractionSource() }

        // Adding belongs to the list, so only a selection takes it away: the header scrolling
        // out of the way is not a reason to lose the one thing the page is for. The button
        // leaves downwards and comes back the same way, on the theme's own springs, rather than
        // appearing and disappearing between frames.
        AnimatedVisibility(
            visible = !selection.active,
            // SwiftUI's `.move(edge: .bottom).combined(with: .opacity)`, with a touch of scale:
            // the button is pushed off the bottom when a selection opens and springs back when it
            // ends. The move is spatial and the opacity an effect, so they run on their own specs
            // rather than one spring doing both at the speed of the slower kind.
            enter = slideInVertically(SpliitMotion.spatialDefault()) { height -> height } +
                scaleIn(SpliitMotion.spatialDefault(), initialScale = 0.9f) +
                fadeIn(SpliitMotion.effectsDefault()),
            exit = slideOutVertically(SpliitMotion.spatialFast()) { height -> height } +
                scaleOut(SpliitMotion.spatialFast(), targetScale = 0.9f) +
                fadeOut(SpliitMotion.effectsFast()),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Material 3 Expressive keeps a button 16dp from the page edges, the same
                // margin the home screen's add button keeps.
                .padding(end = SpliitDimens.ScreenGutter, bottom = SpliitDimens.ScreenGutter),
        ) {
            FloatingActionButton(
                onClick = onAdd,
                // The M3 Expressive shadow, and the same 16dp margin the home add button keeps
                // from the edges of its page.
                modifier = Modifier
                    .m3eShadow(RoundedCornerShape(SpliitDimens.FabCorner))
                    .pressScale(addInteraction),
                interactionSource = addInteraction,
                shape = RoundedCornerShape(SpliitDimens.FabCorner),
                // Same roles as the home screen's ToggleFloatingActionButton in its closed
                // state, so both add buttons wear the framework's expressive colours.
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(Symbols.Add, contentDescription = "Add expense")
            }
        }

        ExpenseUndoBar(
            model = model,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * The list cut down to what a selection has typed into the field over it.
 *
 * Matched against the title and the name of whoever paid, which are the two things a row states:
 * a query that hits neither is a row the reader cannot see a reason for.
 */
private fun narrowed(sections: List<ExpenseSection>, query: String): List<ExpenseSection> {
    val needle = query.trim()
    if (needle.isEmpty()) return sections
    return sections
        .mapNotNull { section ->
            val matched = section.expenses.filter { expense ->
                expense.title.contains(needle, ignoreCase = true) ||
                    expense.paidBy.name.contains(needle, ignoreCase = true)
            }
            if (matched.isEmpty()) null else section.copy(expenses = matched)
        }
}

/** The list cut down to one person's expenses, in the order the list already had. */
private fun filtered(sections: List<ExpenseSection>, payerId: String?): List<ExpenseSection> {
    if (payerId == null) return sections
    return sections
        .map { section ->
            section.copy(expenses = section.expenses.filter { it.paidBy.id == payerId })
        }
        .filter { it.expenses.isNotEmpty() }
}

/**
 * A search field that is a doorway, and the filter for whose expenses are shown.
 *
 * The field itself is not editable here: tapping it opens the search screen, where the keyboard,
 * the results and the list that is being searched all have room. The button beside it narrows
 * the list on the spot, by whoever paid.
 */
@Composable
private fun ExpensesToolbar(
    participants: List<Participant>,
    payerFilter: String?,
    onFilterChange: (String?) -> Unit,
    onSearch: () -> Unit,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    inlineSearch: Boolean = false,
    searchBarMorph: Modifier = Modifier,
) {
    val active = payerFilter != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inlineSearch) {
            // While rows are being picked the field is the list's own: typing narrows the cards
            // in front of you, and the clear button puts the whole list back — which is the
            // thing a selection needs from a search, without leaving the page it started on.
            SearchPill(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Search expenses",
                modifier = Modifier.weight(1f),
            )
        } else {
            Surface(
                onClick = onSearch,
                // The search page's field grows out of this pill, so the transition has one bar to
                // morph rather than two to cross-fade.
                modifier = Modifier.weight(1f).height(46.dp).then(searchBarMorph),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Symbols.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Search expenses",
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Box {
            var open by remember { mutableStateOf(false) }

            Surface(
                onClick = { open = true },
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(50),
                // The search bar's own tone, so the two read as one bar rather than a field
                // with a button beside it.
                color = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Symbols.FilterList,
                        contentDescription = "Filter expenses",
                        modifier = Modifier.size(20.dp),
                        tint = if (active) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            ExpressiveMenu(
                expanded = open,
                onDismissRequest = { open = false },
            ) {
                ExpressiveMenuItem(
                    text = "Anyone",
                    selected = payerFilter == null,
                    onClick = {
                        open = false
                        onFilterChange(null)
                    },
                )
                participants.forEach { participant ->
                    ExpressiveMenuItem(
                        text = "Paid by ${participant.name}",
                        selected = payerFilter == participant.id,
                        onClick = {
                            open = false
                            onFilterChange(participant.id)
                        },
                    )
                }
            }
        }
    }
}

/**
 * What this group leaves the person holding the phone with, and who is in it.
 *
 * Drawn only once the app knows who they are: a balance under nobody's name would be a number
 * about a stranger, and the balances tab is where the whole picture lives.
 */
@Composable
private fun BalanceSummaryCard(model: GroupScreenModel, onClick: () -> Unit) {
    val actor = model.actorId ?: return
    val balance = model.displayBalances[actor]?.total ?: return
    val participants = model.group?.participants.orEmpty()

    val label = when {
        balance > 0 -> "You are owed"
        balance < 0 -> "You owe"
        else -> "Settled up"
    }
    val amountColor = when {
        balance > 0 -> LocalSpliitColors.current.moneyPositive
        balance < 0 -> LocalSpliitColors.current.moneyNegative
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SpliitDimens.ScreenGutter, vertical = 8.dp),
        shape = RoundedCornerShape(SpliitDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(SpliitDimens.CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                style = SpliitType.Overline,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = model.moneyFormatter.string(abs(balance)),
                style = SpliitType.Display,
                color = amountColor,
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (participants.isEmpty()) {
                Text(
                    text = "No participants yet",
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // A handful is enough to say who is here; the information tab lists them all.
                    participants.take(SHOWN_PARTICIPANTS).forEachIndexed { position, participant ->
                        Monogram(
                            name = participant.name,
                            colorIndex = MonogramPalette.indexAtPosition(position),
                            size = 30.dp,
                        )
                    }
                    if (participants.size > SHOWN_PARTICIPANTS) {
                        Text(
                            text = "+${participants.size - SHOWN_PARTICIPANTS}",
                            style = SpliitType.Secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private const val SHOWN_PARTICIPANTS = 6

/**
 * The list before the expenses arrive: the summary card, then the rows in the shape they will
 * take. Drawn instead of a spinner so the page does not jump when the data lands.
 */
@Composable
private fun ExpenseListSkeleton(topInset: Dp = 0.dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topInset),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            SkeletonCard(
                height = 92.dp,
                shape = RoundedCornerShape(SpliitDimens.CardCorner),
                modifier = Modifier.padding(horizontal = SpliitDimens.ScreenGutter, vertical = 6.dp),
            )
        }
        items(6) {
            SkeletonRow(modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}
