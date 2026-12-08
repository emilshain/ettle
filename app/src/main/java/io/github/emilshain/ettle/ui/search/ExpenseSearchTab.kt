package io.github.emilshain.ettle.ui.search

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.domain.ExpenseSearchMatch
import io.github.emilshain.ettle.ui.expenses.ExpenseRow
import io.github.emilshain.ettle.ui.expenses.ExpenseUndoBar
import io.github.emilshain.ettle.ui.group.ExpenseSection
import io.github.emilshain.ettle.ui.group.GroupScreenModel
import io.github.emilshain.ettle.ui.group.loadNextSearchPage
import io.github.emilshain.ettle.ui.theme.DateBucketHeader
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveMenu
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.SearchPill
import io.github.emilshain.ettle.ui.theme.SelectionState
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType

/**
 * What the search screen shows: the field, the payer filter, and whatever the server matched.
 *
 * The results are their own list rather than a filtered view of the expenses tab. Both are alive
 * at once, and narrowing the shared list would empty the list sitting behind the search field.
 *
 * The server does the matching — `groups.expenses.list` takes a `filter`, matching titles and,
 * since spliit#660, notes — so a search covers the whole group, not just the pages paged in.
 *
 * The page arrives as one thing. It used to be transparent, so the list behind it showed through
 * the field and the empty state for the length of the fade and then vanished in a single frame:
 * the prompt read as arriving before the page it belongs to, and the backdrop as snapping in.
 * Now the backdrop is part of the page and fades with it, and the contents wait until it is
 * mostly there.
 */
@Composable
fun ExpenseSearchTab(
    model: GroupScreenModel,
    query: String,
    onQueryChange: (String) -> Unit,
    /** The expenses tab's selection, kept through search: a result can be picked too. */
    selection: SelectionState,
    /** The results on screen, so the header's "select all" picks what is visible. */
    onVisibleExpenses: (List<String>) -> Unit = {},
    /**
     * A long press on a result, which starts a selection.
     *
     * A selection is a job about the list, and the list is the tab behind this page: the screen
     * takes the press, carries the words that found the result over to the tab's own field, and
     * puts the reader back in front of every card they can now pick.
     */
    onStartSelection: (String) -> Unit = { selection.start(it) },
    onEdit: (String) -> Unit,
    fieldMorph: Modifier = Modifier,
    /** How much of the screen the header covers: the field starts below it, as it always did. */
    topInset: Dp = 0.dp,
    /** What was looked for here before, newest first. */
    recentSearches: List<String> = emptyList(),
    /** Fills the field with a search that was looked for before. */
    onPickRecent: (String) -> Unit = {},
    /** A search worth remembering: the keyboard's search key, or opening one of the results. */
    onSubmitted: (String) -> Unit = {},
) {
    val trimmed = query.trim()
    var payerFilter by remember { mutableStateOf<String?>(null) }
    val participants = model.group?.participants.orEmpty()

    // The backdrop leads, the contents follow: 0 to 1 for the page, and nothing below the field
    // until the page is more than half there.
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, SpliitMotion.reveal()) }
    val bodyAlpha = ((reveal.value - 0.4f) / 0.6f).coerceIn(0f, 1f)

    val visibleSections = filteredSearchSections(model.searchSections, payerFilter)
    val filterName = participants.firstOrNull { it.id == payerFilter }?.name

    // What "select all" may pick while searching: the results on screen, filter included.
    LaunchedEffect(visibleSections) {
        onVisibleExpenses(
            visibleSections.flatMap { section -> section.expenses.map { it.id } },
        )
    }
    val filterHidesEverything =
        payerFilter != null && visibleSections.isEmpty() && model.searchResults.isNotEmpty()

    // A filter is a question about the whole group, so while one is on the pages behind the
    // results are fetched without waiting to be scrolled to.
    LaunchedEffect(payerFilter, model.searchResults.size, model.hasMoreSearchResults) {
        if (payerFilter != null && model.hasMoreSearchResults) model.loadNextSearchPage()
    }

    // Read where it is drawn: `Modifier.background(color.copy(alpha = reveal.value))` reads the
    // animation during composition, so the entire page — field, results, empty state — was
    // recomposed on every frame of its arrival. The backdrop belongs to the draw phase, and only
    // it should change per frame.
    val backdrop = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(backdrop, alpha = reveal.value) }
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = topInset)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The same pill as the one on the expenses tab, so the page's bar is that bar
                // grown rather than a second one arriving.
                SearchPill(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = "Search expenses",
                    requestFocus = true,
                    modifier = Modifier
                        .weight(1f)
                        .then(fieldMorph),
                    onSearch = { onSubmitted(query) },
                )
                SearchFilterButton(
                    participants = participants,
                    payerFilter = payerFilter,
                    onFilterChange = { payerFilter = it },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer { alpha = bodyAlpha },
            ) {
                // Driven by what is in the field, not by what the model has searched for: the two
                // disagree for the length of the debounce, and deciding on the model alone put the
                // prompt back on screen between characters.
                when {
                    // A prompt is what a page with nothing behind it can say; once there is
                    // something to go back to, the words themselves are worth more than advice.
                    trimmed.isEmpty() -> if (recentSearches.isEmpty()) {
                        EmptyState(
                            art = EmptyStateArt.Icon(Icons.Outlined.Search, EmptyArtShape.Flower),
                            title = "Search this group",
                            description = "Type a word from the expense you’re looking for.",
                        )
                    } else {
                        RecentSearchList(
                            searches = recentSearches,
                            onPick = onPickRecent,
                        )
                    }

                    // Only once the answer on screen belongs to the words in the field: during
                    // the debounce the previous query's verdict must not stand in for this one's.
                    model.didFailToSearch && model.filter == trimmed -> EmptyState(
                        art = EmptyStateArt.Icon(Icons.Outlined.WifiOff, EmptyArtShape.Sunny),
                        title = "Couldn’t search",
                        description = model.searchFailure ?: "The server didn’t respond.",
                    )

                    model.hasNoMatches && model.filter == trimmed -> EmptyState(
                        art = EmptyStateArt.Icon(Icons.Outlined.Search, EmptyArtShape.Cookie9Sided),
                        title = "No matching expenses",
                        description = "No expense here matches “${model.filter.orEmpty()}”.",
                    )

                    // Typed, but nothing has come back yet — the debounce is still running or
                    // the request is in flight. Narrowing an existing search keeps the previous
                    // results up until the new ones replace them.
                    model.searchResults.isEmpty() -> SearchSkeleton()

                    // The server matched something and the filter took it all away: say which
                    // filter did that, rather than claiming the group has no such expense.
                    filterHidesEverything -> EmptyState(
                        art = EmptyStateArt.Icon(Icons.Outlined.Search, EmptyArtShape.Cookie4Sided),
                        title = "No matching expenses",
                        description = "Nothing paid by ${filterName ?: "that person"} matches " +
                            "“${model.filter.orEmpty()}”.",
                    )

                    else -> Results(
                        sections = visibleSections,
                        filter = model.filter,
                        model = model,
                        selection = selection,
                        onStartSelection = onStartSelection,
                        // Opening a result is the search succeeding, which is what makes it
                        // worth offering back later.
                        onEdit = { id ->
                            onSubmitted(trimmed)
                            onEdit(id)
                        },
                    )
                }
            }
        }

        ExpenseUndoBar(model = model, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * The filter for whose expenses are shown, drawn exactly as the expenses tab draws it: a pill
 * that fills with the accent while a person is chosen.
 */
@Composable
private fun SearchFilterButton(
    participants: List<Participant>,
    payerFilter: String?,
    onFilterChange: (String?) -> Unit,
) {
    val active = payerFilter != null
    Box {
        var open by remember { mutableStateOf(false) }

        Surface(
            onClick = { open = true },
            modifier = Modifier.size(46.dp),
            shape = RoundedCornerShape(50),
            // The search bar's own tone, so the two read as one bar rather than a field with
            // a button beside it.
            color = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.FilterList,
                    contentDescription = "Filter results",
                    modifier = Modifier.size(20.dp),
                    tint = if (active) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        ExpressiveMenu(expanded = open, onDismissRequest = { open = false }) {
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

@Composable
private fun Results(
    sections: List<ExpenseSection>,
    filter: String?,
    model: GroupScreenModel,
    selection: SelectionState,
    onEdit: (String) -> Unit,
    onStartSelection: (String) -> Unit = { selection.start(it) },
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        sections.forEach { section ->
            item(key = "header-${section.date}") {
                // A day is a set of results, so a selection can take the whole of it in one tap,
                // exactly as the expenses list does.
                val dayIds = section.expenses.map { it.id }
                val dayChosen = selection.containsAll(dayIds)
                DateBucketHeader(
                    text = section.title,
                    selecting = selection.active && dayIds.isNotEmpty(),
                    selected = dayChosen,
                    onToggle = {
                        if (dayChosen) {
                            dayIds.forEach { id -> if (id in selection) selection.toggle(id) }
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
                // Results open on tap, like the list they came from: deleting lives on the
                // expense itself. With a selection open a tap picks instead, and a picked card
                // claims its four corners rather than following the stack around it.
                val selected = expense.id in selection
                val shape = if (selected) {
                    RoundedCornerShape(SpliitDimens.CardCorner)
                } else {
                    stackedCardShape(
                        first = index == 0,
                        last = index == section.expenses.lastIndex,
                    )
                }
                // The card is the button: its own ripple, clipped to its own corners, rather
                // than a full-width rectangle behind it.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (index == 0) SpliitDimens.Space0 else SpliitDimens.CardGap)
                        .animateItem(),
                ) {
                    Column {
                        ExpenseRow(
                            onClick = {
                                if (selection.active) {
                                    selection.toggle(expense.id)
                                } else {
                                    onEdit(expense.id)
                                }
                            },
                            expense = expense,
                            payerPosition = model.participantPosition(expense.paidBy.id),
                            formatter = model.moneyFormatter,
                            activeParticipantId = model.actorId,
                            shape = shape,
                            pending = model.isPending(expense.id),
                            selectionActive = selection.active,
                            selected = selected,
                            onLongClick = { onStartSelection(expense.id) },
                        )
                        if (matchedInNotes(expense, filter)) {
                            Text(
                                text = "Matched in notes",
                                style = SpliitType.Secondary,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 78.dp, end = 16.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        if (model.hasMoreSearchResults) {
            item(key = "more") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
                LaunchedEffect(model.searchResults.size) { model.loadNextSearchPage() }
            }
        }

        item(key = "bottom") { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}

/**
 * What was looked for in this group before, each with the mark of a past search.
 *
 * It takes the place of the prompt rather than sitting under it: a page that has both advice and
 * history is a page saying two things at once.
 */
@Composable
private fun RecentSearchList(
    searches: List<String>,
    onPick: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
    ) {
        item(key = "title") {
            Text(
                text = "Recent searches",
                style = SpliitType.SectionHeader,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
        items(searches, key = { it }) { search ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(search) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = search,
                    style = SpliitType.RowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The results cut down to one person's expenses, in the day sections they already had. */
private fun filteredSearchSections(
    sections: List<ExpenseSection>,
    payerId: String?,
): List<ExpenseSection> {
    if (payerId == null) return sections
    return sections
        .map { section -> section.copy(expenses = section.expenses.filter { it.paidBy.id == payerId }) }
        .filter { it.expenses.isNotEmpty() }
}

/**
 * Against the filter the results answer to, not the field: during the debounce the field is
 * already a character ahead of them.
 */
private fun matchedInNotes(expense: ExpenseListItem, filter: String?): Boolean {
    val query = filter ?: return false
    return ExpenseSearchMatch.of(expense.title, query) == ExpenseSearchMatch.NOTES
}

/** Rows in the shape of the results that are on their way back. */
@Composable
private fun SearchSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(6) { SkeletonRow() }
    }
}
