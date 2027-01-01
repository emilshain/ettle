package io.github.emilshain.ettle.ui.totals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.ExpenseCategory
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.domain.CategorySpending
import io.github.emilshain.ettle.domain.MoneyFormatter
import io.github.emilshain.ettle.domain.MonthlySpending
import io.github.emilshain.ettle.domain.MonthlySpendingCategory
import io.github.emilshain.ettle.ui.group.GroupScreenModel
import io.github.emilshain.ettle.ui.group.ParticipantTotal
import io.github.emilshain.ettle.ui.group.loadCategorySpending
import io.github.emilshain.ettle.ui.group.loadStats
import io.github.emilshain.ettle.ui.group.refreshStatsNow
import io.github.emilshain.ettle.ui.theme.CategoryIcons
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.LocalSpliitColors
import io.github.emilshain.ettle.ui.theme.Money
import io.github.emilshain.ettle.ui.theme.MoneySize
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.MonogramPalette
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.stackedCardPadding
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * What the group has spent, how much of it is yours, and where it went.
 *
 * Three figures, and they are the only three the API can answer: the stats procedure sums the
 * expenses themselves, which is what makes it the one endpoint that knows what anybody actually
 * paid. The balances tab next door looks like it knows and does not — its `paid` and `paidFor`
 * come from the suggested payments, so one of the pair is always zero.
 *
 * Two of the three are a participant's, so the tab is worth one number until somebody says who
 * they are — which is why the invitation to answer sits in its own bar at the top, separate from
 * the figures and the chart it unlocks.
 */
@Composable
fun TotalsTab(
    model: GroupScreenModel,
    identity: Participant?,
    identityIsNobody: Boolean,
    onIdentify: () -> Unit,
    /** How much of the screen the header covers: the list starts below it, and scrolls under it. */
    topInset: Dp = 0.dp,
) {
    // Lazy, and keyed on who is asking: the tab's request is another one on a screen that already
    // makes several, and two of the three numbers are the participant's.
    LaunchedEffect(model.group?.id, identity?.id) {
        if (model.group == null) return@LaunchedEffect
        model.loadStats(identity?.id)
    }
    // Its own effect, keyed on the group alone: what the group spent on food does not change with
    // who is asking, so this must not be re-swept every time somebody answers the picker.
    LaunchedEffect(model.group?.id) {
        if (model.group == null) return@LaunchedEffect
        model.loadCategorySpending()
    }

    when {
        model.statsUnavailable -> EmptyState(
            art = EmptyStateArt.Icon(Symbols.BarChart, EmptyArtShape.Cookie9Sided),
            modifier = Modifier.padding(top = topInset),
            title = "No totals on this server",
            description = "This Spliit instance doesn’t offer them.",
        )

        model.stats == null && (model.isLoadingGroup || !model.didFailToLoadStats) ->
            TotalsSkeleton(topInset)

        model.didFailToLoad || model.didFailToLoadStats -> EmptyState(
            art = EmptyStateArt.Icon(Symbols.WifiOff, EmptyArtShape.SoftBurst),
            modifier = Modifier.padding(top = topInset),
            title = if (model.didFailToLoad) {
                "Couldn’t load this group"
            } else {
                "Couldn’t load the totals"
            },
            description = model.statsFailure ?: model.loadFailure ?: "The server didn’t respond.",
        ) {
            // Whichever one failed is the one to try again.
            Button(
                onClick = {
                    if (model.didFailToLoad) {
                        model.retry()
                    } else {
                        model.refreshStatsNow(identity?.id)
                    }
                },
            ) {
                Text("Try again")
            }
        }

        else -> TotalsContent(
            model = model,
            identity = identity,
            identityIsNobody = identityIsNobody,
            onIdentify = onIdentify,
            topInset = topInset,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TotalsContent(
    model: GroupScreenModel,
    identity: Participant?,
    identityIsNobody: Boolean,
    onIdentify: () -> Unit,
    topInset: Dp = 0.dp,
) {
    val stats = model.stats ?: return
    var monthlyGrouping by remember { mutableStateOf(MonthlySpending.Grouping.CategoryGroup) }
    var monthlyColumns by remember { mutableStateOf(true) }
    val identityPosition = model.group?.participants
        ?.indexOfFirst { it.id == identity?.id }
        ?.takeIf { it >= 0 } ?: 0
    // One colour per category, shared by the month chart and the By category rows. The category
    // list is already sorted by spend, so its index is the chart slot; a group takes the slot of
    // its biggest category, so a group bar and its top category row wear the same colour.
    val categoryColorIndex = remember(model.categorySpending) {
        model.categorySpending.mapIndexed { index, spending -> spending.categoryId to index }.toMap()
    }
    val groupColorIndex = remember(model.categorySpending) {
        val groups = LinkedHashMap<String, Int>()
        model.categorySpending.forEachIndexed { index, spending ->
            if (spending.grouping !in groups) groups[spending.grouping] = index
        }
        groups
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topInset),
    ) {
            item(key = "group") {
                SectionHeader("The group")
                TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                    TotalFigure(
                        label = if (stats.totalGroupSpendings < 0) {
                            "Total group earnings"
                        } else {
                            "Total group spending"
                        },
                        minorUnits = stats.totalGroupSpendings,
                        size = MoneySize.HERO,
                        formatter = model.moneyFormatter,
                    )
                }
            }

            val spendings = stats.totalParticipantSpendings
            val share = stats.totalParticipantShare?.takeIf { it.isFinite() }?.roundToInt()
            val hasFigures = identity != null && (spendings != null || share != null)
            item(key = "you") {
                Column {
                    SectionHeader("You")
                    if (hasFigures) {
                        TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (spendings != null) {
                                    TotalFigure(
                                        label = if (spendings < 0) "Your earnings" else "Your spending",
                                        minorUnits = spendings,
                                        size = MoneySize.LEAD,
                                        formatter = model.moneyFormatter,
                                        fraction = groupSlice(spendings, stats.totalGroupSpendings),
                                    )
                                }
                                if (share != null) {
                                    TotalFigure(
                                        label = "Your share",
                                        minorUnits = share,
                                        size = MoneySize.LEAD,
                                        formatter = model.moneyFormatter,
                                        fraction = groupSlice(share, stats.totalGroupSpendings),
                                    )
                                }
                            }
                        }
                    }
                    IdentityCard(
                        identity = identity,
                        identityIsNobody = identityIsNobody,
                        colorIndex = identityPosition,
                        first = !hasFigures,
                        onIdentify = onIdentify,
                    )
                }
            }

            // The month-by-month chart the web app shows, drawn only once spending lands in
            // more than one month: a single month has nothing to compare against.
            if (model.monthlySpending.hasMultipleMonths && model.categorySpendingReconciles) {
                item(key = "monthly-header") { SectionHeader("By month") }
                item(key = "monthly-chart") {
                    TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                        MonthlySpendingChart(
                            spending = model.monthlySpending,
                            categories = model.categories,
                            formatter = model.moneyFormatter,
                            grouping = monthlyGrouping,
                            onGroupingChange = { monthlyGrouping = it },
                            columns = monthlyColumns,
                            onColumnsChange = { monthlyColumns = it },
                            categoryColorIndex = categoryColorIndex,
                            groupColorIndex = groupColorIndex,
                        )
                    }
                }
            }

            // Who paid what: the same fold the web app's totals page shows, one row a person,
            // the bar measured against the group's own total so the rows compare down the page.
            val people = model.participantTotals
            if (people.isNotEmpty()) {
                item(key = "participants") {
                    Column {
                        SectionHeader("By participant")
                        TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                people.forEachIndexed { index, total ->
                                    if (index > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                    ParticipantRow(
                                        total = total,
                                        groupTotal = stats.totalGroupSpendings,
                                        formatter = model.moneyFormatter,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (model.categorySpendingReconciles) {
                item(key = "categories") {
                    Column {
                        SectionHeader("By category")
                        TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                            if (model.categorySpending.isEmpty()) {
                                Text(
                                    text = "No spending yet.",
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    model.categorySpending.forEachIndexed { index, spending ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                        CategoryRow(
                                            spending = spending,
                                            groupTotal = stats.totalGroupSpendings,
                                            colorIndex = index,
                                            formatter = model.moneyFormatter,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (model.isLoadingCategorySpending) {
                // A placeholder rather than nothing: this sweep reads every expense in the group,
                // so it can land after the three figures above, and a section appearing
                // unannounced moves the page under a thumb already on it.
                item(key = "categories-loading") {
                    Column {
                        SectionHeader("By category")
                        TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            } else if (model.categorySpendingFailure != null) {
                item(key = "categories-failure") {
                    Column {
                        SectionHeader("By category")
                        TotalsCard(shape = RoundedCornerShape(SpliitDimens.CardCorner)) {
                            Text(
                                text = model.categorySpendingFailure.orEmpty(),
                                style = SpliitType.Secondary,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "bottom") { Spacer(Modifier.height(96.dp)) }
    }
}

/** One block of figures, on a card like the expenses and the balances use. */
@Composable
private fun TotalsCard(
    shape: Shape,
    first: Boolean = true,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .stackedCardPadding(first),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(modifier = Modifier.padding(SpliitDimens.CardPadding)) { content() }
    }
}


@Composable
private fun TotalFigure(
    label: String,
    minorUnits: Int,
    size: MoneySize,
    formatter: io.github.emilshain.ettle.domain.MoneyFormatter,
    fraction: Double? = null,
) {
    // Unsigned, like the balance headline next door and for the same reason: the caption above
    // already says which way it goes, and "Total group earnings −$40.00" says it twice while
    // contradicting itself.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Money(value = formatter.string(abs(minorUnits)), size = size)
        if (fraction != null) {
            val percent = (fraction * 100).roundToInt()
            SliceBar(fraction.toFloat())
            Text(
                text = "$percent% of the group",
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The identity selector, a separate card below the You figures in the same section.
 *
 * It stays out of the figures card so the two amounts and their bars are only about money, and
 * the control that changes who the reader is reads as its own thing. The secondary container
 * marks it as a control, not one more total.
 */
@Composable
private fun IdentityCard(
    identity: Participant?,
    identityIsNobody: Boolean,
    colorIndex: Int,
    first: Boolean,
    onIdentify: () -> Unit,
) {
    val name = when {
        identity != null -> identity.name
        identityIsNobody -> "Nobody"
        else -> "Say who you are"
    }
    Surface(
        onClick = onIdentify,
        modifier = Modifier
            .fillMaxWidth()
            .stackedCardPadding(first = first),
        shape = RoundedCornerShape(SpliitDimens.CardCorner),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = SpliitDimens.Space150,
                vertical = SpliitDimens.Space100,
            ),
            horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space150),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (identity != null) {
                Monogram(
                    name = identity.name,
                    colorIndex = MonogramPalette.indexAtPosition(colorIndex),
                    size = 36.dp,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Symbols.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "You are",
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = name,
                    style = SpliitType.RowTitle,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Icon(
                imageVector = Symbols.Edit,
                contentDescription = "Change who you are",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * One person's row: what they paid, and what they carry of the group's spending.
 *
 * The amount on the right is what they put in; the line below is their share of what was spent,
 * which is the other half of the same fact and the number the balances tab charges them. Their
 * colour comes from where they sit in the group, the same colour the monogram has everywhere.
 */
@Composable
private fun ParticipantRow(
    total: ParticipantTotal,
    groupTotal: Int,
    formatter: MoneyFormatter,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(
            name = total.participant.name,
            colorIndex = MonogramPalette.indexAtPosition(total.position),
            size = 34.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = total.participant.name,
                    style = SpliitType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(text = formatter.string(abs(total.paid)), style = SpliitType.RowTitle)
            }
            groupSlice(total.paid, groupTotal)?.let { SliceBar(it.toFloat()) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Share ${formatter.string(abs(total.share))}",
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (total.paidCount == 1) {
                        "1 expense"
                    } else {
                        "${total.paidCount} expenses"
                    },
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One category, its spend, and how much of the group that is. */
@Composable
private fun CategoryRow(
    spending: CategorySpending,
    groupTotal: Int,
    colorIndex: Int,
    formatter: io.github.emilshain.ettle.domain.MoneyFormatter,
) {
    val palette = LocalSpliitColors.current
    // A square plate: the row's height changes with its bar, and the tile must not stretch
    // into a tall rectangle when it does.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    RoundedCornerShape(8.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                CategoryIcons.icon(
                    io.github.emilshain.ettle.data.model.ExpenseCategory(
                        id = spending.categoryId,
                        grouping = spending.grouping,
                        name = spending.name,
                    ),
                ),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = spending.name,
                    style = SpliitType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                // Signed, unlike the three figures above: nothing here says which way a category
                // went, so the minus has to.
                Text(
                    text = formatter.string(spending.total),
                    style = SpliitType.RowTitle,
                )
            }
            groupSlice(spending.total, groupTotal)?.let {
                SliceBar(it.toFloat(), color = palette.chartFill(colorIndex))
            }
        }
    }
}

/**
 * A slice of the group's spending.
 *
 * One denominator on this screen: the two personal figures and every category bar are all a
 * slice of the group's total, which is what lets their lengths be compared straight down the
 * page. Clamped, because neither end is impossible — a group whose expenses net out below what
 * one person paid would put a bar past its own track, and a category that came to a refund would
 * put one behind the start of it.
 */
@Composable
private fun SliceBar(
    fraction: Float,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    // The bar grows to its length instead of appearing at it: the figures above are read first,
    // and a bar that arrives with them reads as the same fact told twice rather than a second one.
    val target = fraction.coerceIn(0f, 1f)
    val grown by animateFloatAsState(
        targetValue = target,
        animationSpec = SpliitMotion.spatialFast(),
        label = "slice",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
    ) {
        if (grown > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(grown)
                    .height(6.dp)
                    .background(color, RoundedCornerShape(50)),
            )
        }
    }
}

/** How much of the group a figure is; null when the question has no answer. */
private fun groupSlice(value: Int, groupTotal: Int): Double? {
    if (groupTotal <= 0) return null
    return (value.toDouble() / groupTotal).coerceIn(0.0, 1.0)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MonthlySpendingChart(
    spending: MonthlySpending,
    categories: List<ExpenseCategory>,
    formatter: MoneyFormatter,
    grouping: MonthlySpending.Grouping,
    onGroupingChange: (MonthlySpending.Grouping) -> Unit,
    columns: Boolean,
    onColumnsChange: (Boolean) -> Unit,
    categoryColorIndex: Map<Int, Int>,
    groupColorIndex: Map<String, Int>,
) {
    val visible = remember(spending, grouping) { spending.groupedBy(grouping) }
    val legend = remember(visible, grouping) {
        val totals = LinkedHashMap<String, Pair<MonthlySpendingCategory, Int>>()
        for (month in visible.months) {
            for (category in month.categories) {
                if (category.expenseAmount <= 0) continue
                val key = category.chartKey(grouping)
                val existing = totals[key]
                totals[key] = if (existing == null) {
                    category to category.expenseAmount
                } else {
                    existing.first to existing.second + category.expenseAmount
                }
            }
        }
        totals.values
            .sortedWith(
                compareByDescending<Pair<MonthlySpendingCategory, Int>> { it.second }
                    .thenBy { it.first.name },
            )
            .map { it.first }
    }
    val colorIndex = remember(legend, grouping, categoryColorIndex, groupColorIndex) {
        legend.mapIndexed { legendIndex, category ->
            val key = category.chartKey(grouping)
            val index = if (grouping == MonthlySpending.Grouping.CategoryGroup) {
                groupColorIndex[category.grouping] ?: legendIndex
            } else {
                categoryColorIndex[category.categoryId] ?: legendIndex
            }
            key to index
        }.toMap()
    }
    val palette = LocalSpliitColors.current
    val locale = Locale.getDefault()
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }
    val shortMonthFormat = remember(locale) { DateTimeFormatter.ofPattern("MMM", locale) }
    val max = visible.maxExpenseAmount.coerceAtLeast(1)
    val groupShapes = optionShapes(2)
    val chartShapes = optionShapes(2)

    Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space150)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space100),
        ) {
            ButtonGroup(
                overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(
                    ButtonGroupDefaults.ConnectedSpaceBetween,
                ),
            ) {
                chartOption(
                    label = "Groups",
                    checked = grouping == MonthlySpending.Grouping.CategoryGroup,
                    shapes = groupShapes[0],
                    onSelect = { onGroupingChange(MonthlySpending.Grouping.CategoryGroup) },
                )
                chartOption(
                    label = "Detailed",
                    checked = grouping == MonthlySpending.Grouping.Category,
                    shapes = groupShapes[1],
                    onSelect = { onGroupingChange(MonthlySpending.Grouping.Category) },
                )
            }
            ButtonGroup(
                overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(
                    ButtonGroupDefaults.ConnectedSpaceBetween,
                ),
            ) {
                chartOption(
                    label = "Bars",
                    checked = !columns,
                    shapes = chartShapes[0],
                    onSelect = { onColumnsChange(false) },
                )
                chartOption(
                    label = "Columns",
                    checked = columns,
                    shapes = chartShapes[1],
                    onSelect = { onColumnsChange(true) },
                )
            }
        }
        if (columns) {
            MonthlyColumns(
                spending = visible,
                colorIndex = colorIndex,
                grouping = grouping,
                categories = categories,
                formatter = formatter,
                locale = locale,
                shortMonthFormat = shortMonthFormat,
            )
        } else {
            MonthlyBars(
                spending = visible,
                colorIndex = colorIndex,
                grouping = grouping,
                categories = categories,
                formatter = formatter,
                locale = locale,
                monthFormat = monthFormat,
                max = max,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space100),
            verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space50),
        ) {
            legend.forEachIndexed { legendIndex, category ->
                val index = colorIndex[category.chartKey(grouping)] ?: legendIndex
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    palette.chartFill(index),
                                    RoundedCornerShape(50),
                                ),
                        )
                        Icon(
                            imageVector = category.chartIcon(grouping, categories),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(category.name, style = SpliitType.Secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyBars(
    spending: MonthlySpending,
    colorIndex: Map<String, Int>,
    grouping: MonthlySpending.Grouping,
    categories: List<ExpenseCategory>,
    formatter: MoneyFormatter,
    locale: Locale,
    monthFormat: DateTimeFormatter,
    max: Int,
) {
    val palette = LocalSpliitColors.current
    val segmentGap = SpliitDimens.Space25
    Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space150)) {
        spending.months.forEach { month ->
            val positive = month.categories.filter { it.expenseAmount > 0 }
            val monthTotal = positive.sumOf { it.expenseAmount }.coerceAtLeast(1)
            val fraction = if (month.expenseAmount > 0) {
                (month.expenseAmount.toFloat() / max).coerceIn(0.03f, 1f)
            } else {
                0f
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = monthLabel(month.month, monthFormat, locale),
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatter.string(abs(month.expenseAmount)),
                        style = SpliitType.RowTitle,
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            RoundedCornerShape(50),
                        ),
                ) {
                    val barWidth = maxWidth * fraction
                    val gap = if (positive.size <= 1) {
                        0.dp
                    } else {
                        minOf(segmentGap, barWidth / (positive.size * 2f))
                    }
                    val usableBarWidth = (barWidth - gap * (positive.size - 1).toFloat())
                        .coerceAtLeast(0.dp)
                    val iconSize = 14.dp
                    val iconSpace = iconSize + SpliitDimens.Space50
                    if (fraction > 0f) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            positive.forEach { category ->
                                val share = category.expenseAmount.toFloat() / monthTotal
                                val index = colorIndex[category.chartKey(grouping)] ?: 0
                                Box(
                                    modifier = Modifier
                                        .weight(share.coerceAtLeast(0.001f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(palette.chartFill(index)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (usableBarWidth * share >= iconSpace) {
                                        Icon(
                                            imageVector = category.chartIcon(grouping, categories),
                                            contentDescription = null,
                                            modifier = Modifier.size(iconSize),
                                            tint = palette.chartOn(index),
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

@Composable
private fun MonthlyColumns(
    spending: MonthlySpending,
    colorIndex: Map<String, Int>,
    grouping: MonthlySpending.Grouping,
    categories: List<ExpenseCategory>,
    formatter: MoneyFormatter,
    locale: Locale,
    shortMonthFormat: DateTimeFormatter,
) {
    val palette = LocalSpliitColors.current
    val firstYear = spending.months.firstOrNull()?.let { YearMonth.parse(it.month).year }
    val lastYear = spending.months.lastOrNull()?.let { YearMonth.parse(it.month).year }
    val includeYear = firstYear != null && firstYear != lastYear
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val columnWidth = 58.dp
    val columnGap = SpliitDimens.Space150
    val baseHeight = 160.dp
    val segmentGap = SpliitDimens.Space25
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val visibleRange = visibleMonthRange(
            scrollOffsetPx = scrollState.value,
            viewportWidthPx = with(density) { maxWidth.toPx() },
            columnWidthPx = with(density) { columnWidth.toPx() },
            gapPx = with(density) { columnGap.toPx() },
            count = spending.months.size,
        )
        // Only the months on screen set the scale: a tall month waiting offscreen must not flatten
        // the bars the reader is looking at. As a different month scrolls in, the new scale eases
        // in on the theme's spatial spring instead of snapping.
        val visibleMax = remember(spending, visibleRange) {
            if (visibleRange.isEmpty()) {
                1
            } else {
                spending.months.subList(visibleRange.first, visibleRange.last + 1)
                    .maxOfOrNull { it.expenseAmount }
                    ?.coerceAtLeast(1) ?: 1
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(columnGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            spending.months.forEach { month ->
                val positive = month.categories.filter { it.expenseAmount > 0 }
                val monthTotal = positive.sumOf { it.expenseAmount }.coerceAtLeast(1)
                val targetFraction = if (month.expenseAmount > 0) {
                    (month.expenseAmount.toFloat() / visibleMax).coerceIn(0.03f, 1f)
                } else {
                    0f
                }
                val heightFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = SpliitMotion.spatialFast(),
                    label = "column height",
                )
                val yearMonth = YearMonth.parse(month.month)
                Column(
                    modifier = Modifier.width(columnWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatter.string(abs(month.expenseAmount)),
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(SpliitDimens.Space50))
                    Box(
                        modifier = Modifier
                            .height(baseHeight)
                            .width(36.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                RoundedCornerShape(50),
                            ),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (heightFraction > 0f) {
                            val columnHeight = baseHeight * heightFraction
                            val gap = if (positive.size <= 1) {
                                0.dp
                            } else {
                                minOf(segmentGap, columnHeight / (positive.size * 2f))
                            }
                            val usableHeight = (
                                columnHeight - gap * (positive.size - 1).toFloat()
                                ).coerceAtLeast(0.dp)
                            val iconSize = 12.dp
                            val iconSpace = iconSize + SpliitDimens.Space50
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(heightFraction),
                                verticalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                positive.reversed().forEach { category ->
                                    val share = category.expenseAmount.toFloat() / monthTotal
                                    val index = colorIndex[category.chartKey(grouping)] ?: 0
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(share.coerceAtLeast(0.001f))
                                            .clip(RoundedCornerShape(50))
                                            .background(palette.chartFill(index)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (usableHeight * share >= iconSpace) {
                                            Icon(
                                                imageVector = category.chartIcon(grouping, categories),
                                                contentDescription = null,
                                                modifier = Modifier.size(iconSize),
                                                tint = palette.chartOn(index),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(SpliitDimens.Space50))
                    Text(
                        text = monthLabel(month.month, shortMonthFormat, locale),
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (includeYear) {
                        Text(
                            text = yearMonth.year.toString(),
                            style = SpliitType.Secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun ButtonGroupScope.chartOption(
    label: String,
    checked: Boolean,
    shapes: ToggleButtonShapes,
    onSelect: () -> Unit,
) {
    val itemModifier = Modifier.weight(1f)
    customItem(
        buttonGroupContent = {
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect() },
                modifier = itemModifier,
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = SpliitDimens.Space100),
            ) {
                Text(label, maxLines = 1, softWrap = false)
            }
        },
        menuContent = { state ->
            ExpressiveMenuItem(
                text = label,
                selected = checked,
                onClick = {
                    state.dismiss()
                    onSelect()
                },
            )
        },
    )
}

@Composable
private fun optionShapes(count: Int): List<ToggleButtonShapes> =
    List(count) { index ->
        when {
            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
    }

private fun MonthlySpendingCategory.chartKey(grouping: MonthlySpending.Grouping): String =
    if (grouping == MonthlySpending.Grouping.CategoryGroup) {
        "group:${this.grouping}"
    } else {
        "category:$categoryId"
    }

private fun MonthlySpendingCategory.chartIcon(
    grouping: MonthlySpending.Grouping,
    categories: List<ExpenseCategory>,
): ImageVector = if (grouping == MonthlySpending.Grouping.CategoryGroup) {
    CategoryIcons.groupIcon(this.grouping)
} else {
    CategoryIcons.icon(
        categories.firstOrNull { it.id == categoryId }
            ?: ExpenseCategory(
                id = categoryId.coerceAtLeast(0),
                grouping = this.grouping,
                name = name,
            ),
    )
}

/** The months whose columns intersect the viewport, including partially visible ones. */
private fun visibleMonthRange(
    scrollOffsetPx: Int,
    viewportWidthPx: Float,
    columnWidthPx: Float,
    gapPx: Float,
    count: Int,
): IntRange {
    if (count <= 0) return IntRange.EMPTY
    val stride = columnWidthPx + gapPx
    val start = scrollOffsetPx.toFloat()
    val end = start + viewportWidthPx
    var first = floor(start / stride).toInt().coerceIn(0, count - 1)
    if (first * stride + columnWidthPx <= start) {
        first = (first + 1).coerceAtMost(count - 1)
    }
    var last = floor((end - 1f).coerceAtLeast(0f) / stride).toInt().coerceIn(0, count - 1)
    if (last < first) last = first
    return first..last
}

private fun monthLabel(
    month: String,
    format: DateTimeFormatter,
    locale: Locale,
): String {
    val text = YearMonth.parse(month).atDay(1).format(format)
    return text.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(locale) else char.toString()
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = SpliitType.SectionHeader,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = SpliitDimens.SectionHeaderStart,
            end = 20.dp,
            top = SpliitDimens.SectionHeaderTop,
            bottom = SpliitDimens.SectionHeaderBottom,
        ),
    )
}

/** The two figures the tab leads with, before the stats come back. */
@Composable
private fun TotalsSkeleton(topInset: Dp = 0.dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = topInset),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonSection()
        SkeletonCard(height = 118.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
        SkeletonSection(modifier = Modifier.padding(top = 10.dp))
        SkeletonCard(height = 150.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
    }
}
