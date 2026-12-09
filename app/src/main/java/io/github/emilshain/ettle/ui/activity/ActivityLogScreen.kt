package io.github.emilshain.ettle.ui.activity

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.Activity
import io.github.emilshain.ettle.data.model.ActivityType
import io.github.emilshain.ettle.ui.group.ActivitySection
import io.github.emilshain.ettle.ui.group.GroupScreenModel
import io.github.emilshain.ettle.ui.group.loadActivitiesIfNeeded
import io.github.emilshain.ettle.ui.group.loadNextActivityPage
import io.github.emilshain.ettle.ui.group.retryActivities
import io.github.emilshain.ettle.ui.theme.DateBucketHeader
import androidx.compose.material.icons.outlined.DeleteOutline
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.stackedCardPadding
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.SpliitType
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * What has happened to a group and when: expenses created, edited and deleted, and the times the
 * group's own settings changed.
 *
 * The only screen that reads history rather than state, and so the only one that shows lines about
 * things which no longer exist. A deleted expense keeps its row, under the title it had at the
 * time, and simply has nowhere to lead — which is the whole reason to keep a log.
 *
 * Pushed from the information tab rather than being a tab of its own: of the group's screens this
 * is the one you consult rather than work in.
 */
@Composable
fun ActivityTab(
    model: GroupScreenModel,
    onEdit: (String) -> Unit,
    /** How much of the screen the header covers: the list starts below it, and scrolls under it. */
    topInset: Dp = 0.dp,
) {
    LaunchedEffect(model) { model.loadActivitiesIfNeeded() }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
            val sections = model.activitySections

            when {
                model.isLoadingActivities -> ActivitySkeleton(topInset)

                model.didFailToLoad || model.didFailToLoadActivities -> EmptyState(
                    art = EmptyStateArt.Icon(Icons.Outlined.WifiOff, EmptyArtShape.Sunny),
                    modifier = Modifier.padding(top = topInset),
                    title = if (model.didFailToLoad) {
                        "Couldn’t load this group"
                    } else {
                        "Couldn’t load the activity"
                    },
                    description = model.activitiesFailure
                        ?: model.loadFailure
                        ?: "The server didn’t respond.",
                ) {
                    Button(onClick = { scope.launch { model.retryActivities() } }) {
                        Text("Try again")
                    }
                }

                // The sections rather than the raw list: a log made entirely of entries this
                // version cannot describe has nothing to draw.
                sections.isEmpty() -> EmptyState(
                    art = EmptyStateArt.Icon(Icons.Outlined.History, EmptyArtShape.Cookie9Sided),
                    modifier = Modifier.padding(top = topInset),
                    title = "No activity yet",
                )

                else -> ActivityList(
                    model = model,
                    sections = sections,
                    onEdit = onEdit,
                    topInset = topInset,
                )
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityList(
    model: GroupScreenModel,
    sections: List<ActivitySection>,
    onEdit: (String) -> Unit,
    topInset: Dp = 0.dp,
) {
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Room for the dock to float over the last card rather than cut it off.
            contentPadding = PaddingValues(top = topInset, bottom = 96.dp),
        ) {
            sections.forEach { section ->
                item(key = "header-${section.date}") {
                    DateBucketHeader(section.title)
                }
                // A day's entries are one stack: shared sides take the small corner, so the
                // log reads as cards under a date rather than a wall of text.
                itemsIndexed(
                    items = section.activities,
                    key = { _, activity -> activity.id },
                ) { index, activity ->
                    ActivityRow(
                        activity = activity,
                        participantName = activity.participantId?.let { model.participant(it)?.name },
                        showsDate = false,
                        opensExpense = activity.expenseStillExists,
                        first = index == 0,
                        shape = stackedCardShape(
                            first = index == 0,
                            last = index == section.activities.lastIndex,
                        ),
                        onOpen = { activity.expenseId?.let(onEdit) },
                    )
                }
            }

            if (model.hasMoreActivities) {
                item(key = "more") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    }
                    LaunchedEffect(model.activities.size) { model.loadNextActivityPage() }
                }
            }
    }
}

/**
 * A row leads to its expense when there is still one to lead to. Rows about a deleted expense,
 * and about the group's own settings, are text and stay text — an inert row is better than one
 * that opens an editor for something that is gone.
 */
@Composable
private fun ActivityRow(
    activity: Activity,
    participantName: String?,
    showsDate: Boolean,
    opensExpense: Boolean,
    first: Boolean,
    shape: Shape,
    onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .stackedCardPadding(first)
            .then(
                if (opensExpense) {
                    Modifier
                        // Clipped to the card before it is made clickable: the ripple belongs
                        // to the card, not to the full-width slot it sits in.
                        .clip(shape)
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            onClick = onOpen,
                        )
                        .pressScale(interaction, pressedScale = 0.98f)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = SpliitDimens.RowPaddingHorizontal,
                vertical = SpliitDimens.RowPaddingVertical,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // A fixed column, so the sentences line up down the list rather than shifting with
            // the width of each glyph.
            Icon(
                imageVector = symbol(activity.activityType),
                contentDescription = null,
                modifier = Modifier.width(16.dp).padding(top = 2.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = summary(activity, participantName),
                    style = SpliitType.RowTitle,
                )
                Text(
                    text = timestamp(activity.time, showsDate),
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The same glyphs the app uses for these actions elsewhere. */
private fun symbol(type: ActivityType): ImageVector = when (type) {
    ActivityType.CreateExpense -> Icons.Outlined.Add
    ActivityType.UpdateExpense -> Icons.Outlined.Edit
    ActivityType.DeleteExpense -> Icons.Outlined.DeleteOutline
    ActivityType.UpdateGroup -> Icons.Outlined.Settings
    is ActivityType.Unknown -> Icons.AutoMirrored.Outlined.HelpOutline
}

/**
 * The whole sentence.
 *
 * The title is the one recorded with the activity, which is the point — renaming an expense
 * leaves the old name on the line describing its creation.
 */
private fun summary(activity: Activity, participantName: String?): String {
    val who = participantName ?: "Someone"
    val what = activity.title.orEmpty()
    return when (activity.activityType) {
        ActivityType.CreateExpense -> "$who added “$what”."
        ActivityType.UpdateExpense -> "$who updated “$what”."
        ActivityType.DeleteExpense -> "$who deleted “$what”."
        ActivityType.UpdateGroup -> "$who changed the group settings."
        is ActivityType.Unknown -> ""
    }
}

/**
 * The time, plus the date when the heading above has not already given it. Both are left to the
 * platform, which knows how the reader's locale writes them.
 */
private fun timestamp(time: Instant, showsDate: Boolean): String {
    val formatter = if (showsDate) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    } else {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    }
    return formatter
        .withLocale(Locale.getDefault())
        .format(time.atZone(ZoneId.systemDefault()))
}


/** The log before it arrives: a couple of days, each with its entries. */
@Composable
private fun ActivitySkeleton(topInset: Dp = 0.dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = topInset + 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SkeletonSection()
        repeat(3) { SkeletonRow() }
        SkeletonSection(modifier = Modifier.padding(top = 12.dp))
        repeat(3) { SkeletonRow() }
    }
}
