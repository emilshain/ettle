package io.github.emilshain.ettle.ui.balances

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.Balance
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.Reimbursement
import io.github.emilshain.ettle.ui.group.GroupScreenModel
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpandChevron
import io.github.emilshain.ettle.ui.theme.LocalSpliitColors
import io.github.emilshain.ettle.ui.theme.Money
import io.github.emilshain.ettle.ui.theme.MoneySign
import io.github.emilshain.ettle.ui.theme.MoneySize
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.stackedCardPadding
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Who is up and who is down, and the shortest set of payments that settles it.
 *
 * One card per person and one per payment, opening on the reader's own balance: that is the
 * figure they came for, and it leads to the page that says who it is with.
 */
@Composable
fun BalancesTab(
    model: GroupScreenModel,
    identity: Participant?,
    identityIsNobody: Boolean,
    onIdentify: () -> Unit,
    onSettle: (Reimbursement) -> Unit,
    onOpenSettlements: () -> Unit,
    /** How much of the screen the header covers: the list starts below it, and scrolls under it. */
    topInset: Dp = 0.dp,
) {
    val group = model.group

    when {
        model.isLoadingGroup || model.isLoadingBalances -> BalancesSkeleton(topInset)

        model.didFailToLoad || model.didFailToLoadBalances -> EmptyState(
            art = EmptyStateArt.Icon(Symbols.WifiOff, EmptyArtShape.SoftBurst),
            modifier = Modifier.padding(top = topInset),
            title = if (model.didFailToLoad) {
                "Couldn’t load this group"
            } else {
                "Couldn’t load the balances"
            },
            description = model.loadFailure ?: "The server didn’t respond.",
        ) {
            Button(onClick = { model.retry() }) { Text("Try again") }
        }

        group == null -> Unit

        else -> BalancesContent(
            model = model,
            group = group,
            identity = identity,
            identityIsNobody = identityIsNobody,
            onIdentify = onIdentify,
            onSettle = onSettle,
            onOpenSettlements = onOpenSettlements,
            topInset = topInset,
        )
    }
}

@Composable
private fun BalancesContent(
    model: GroupScreenModel,
    group: Group,
    identity: Participant?,
    identityIsNobody: Boolean,
    onIdentify: () -> Unit,
    onSettle: (Reimbursement) -> Unit,
    onOpenSettlements: () -> Unit,
    topInset: Dp = 0.dp,
) {
    val largest = maxOf(model.balances.values.maxOfOrNull { abs(it.total) } ?: 0, 1)
    var suggestedOpen by remember { mutableStateOf(false) }

    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset),
        ) {
        item(key = "you-header") { SectionHeader("You") }
        item(key = "you-card") {
            YouCard(
                balance = identity?.let { model.balances[it.id] } ?: Balance(0, 0, 0),
                hasIdentity = identity != null,
                model = model,
                onClick = if (identity != null) onOpenSettlements else onIdentify,
            )
        }
        item(key = "balances-header") { SectionHeader("Balances") }
        // One card per person, stacked like the home list: a shared side takes the small
        // corner, so a section reads as one group of cards instead of a ledger of hairlines.
        itemsIndexed(
            items = group.participants,
            key = { _, participant -> "balance-${participant.id}" },
        ) { index, participant ->
            BalanceCard(
                participant = participant,
                position = index,
                balance = model.balances[participant.id] ?: Balance(0, 0, 0),
                largest = largest,
                isYou = identity?.id == participant.id,
                formatter = model.moneyFormatter,
                first = index == 0,
                last = index == group.participants.lastIndex,
            )
        }
        // One card, header and rows together: the button and what it opens are the same
        // container, so the list it unfolds cannot read as a separate section that happens to
        // start where the button ends.
        item(key = "suggested") {
            SuggestedPaymentsCard(
                expanded = suggestedOpen,
                remaining = model.reimbursements.size,
                onToggle = { suggestedOpen = !suggestedOpen },
                model = model,
                group = group,
                onSettle = onSettle,
            )
        }

        // The dock's height plus its margin: the last card ends where the dock begins.
        item(key = "bottom") { Spacer(Modifier.height(96.dp)) }
    }
}

/**
 * "Suggested payments" and the payments it suggests, in one card.
 *
 * The header is the card's first row and the payments are its body, so opening it grows the card
 * instead of appending cards that merely sit near it. The rows inside take the card's own width
 * minus a small inset, which is the grouped-list shape the sections above already use.
 */
@Composable
private fun SuggestedPaymentsCard(
    expanded: Boolean,
    remaining: Int,
    onToggle: () -> Unit,
    model: GroupScreenModel,
    group: Group,
    onSettle: (Reimbursement) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SpliitDimens.ScreenGutter)
            // A card of its own after the balances stack, not another row of it: the balances
            // end where the stack ends, and the suggestions are a separate thing to act on.
            .padding(top = SpliitDimens.Space200),
        shape = RoundedCornerShape(SpliitDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(
                        horizontal = SpliitDimens.CardPadding,
                        vertical = SpliitDimens.RowPaddingVertical,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Suggested payments", style = SpliitType.RowTitle)
                    Text(
                        text = if (remaining == 0) {
                            "Nothing left to pay"
                        } else if (remaining == 1) {
                            "1 payment would settle everyone"
                        } else {
                            "$remaining payments would settle everyone"
                        },
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpandChevron(expanded = expanded)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(SpliitMotion.spatialDefault()) +
                    fadeIn(SpliitMotion.effectsDefault()),
                exit = shrinkVertically(SpliitMotion.spatialDefault()) +
                    fadeOut(SpliitMotion.effectsFast()),
            ) {
                Column(
                    modifier = Modifier
                        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(SpliitDimens.CardGap),
                ) {
                    if (model.reimbursements.isEmpty()) {
                        Text(
                            text = "Everyone is settled up.",
                            style = SpliitType.Secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                    model.reimbursements.forEachIndexed { index, reimbursement ->
                        ReimbursementCard(
                            reimbursement = reimbursement,
                            from = model.participant(reimbursement.from),
                            fromPosition = model.participantPosition(reimbursement.from),
                            to = model.participant(reimbursement.to),
                            toPosition = model.participantPosition(reimbursement.to),
                            amount = model.moneyFormatter.string(reimbursement.amount),
                            shape = stackedCardShape(
                                first = index == 0,
                                last = index == model.reimbursements.lastIndex,
                            ),
                            first = index == 0,
                            horizontalPadding = 0.dp,
                            onSettle = { onSettle(reimbursement) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The reader's own balance, and the way into the payments that would settle it.
 *
 * The chevron is the promise the card makes: there is a page behind it, one payment per card,
 * which is where acting on this number actually happens.
 */
@Composable
private fun YouCard(
    balance: Balance,
    hasIdentity: Boolean,
    model: GroupScreenModel,
    onClick: () -> Unit,
) {
    val direction = when {
        !hasIdentity -> "Your balance"
        balance.total > 0 -> "You are owed"
        balance.total < 0 -> "You owe"
        else -> "You’re settled up"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SpliitDimens.ScreenGutter),
        shape = RoundedCornerShape(SpliitDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(SpliitDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = direction,
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasIdentity) {
                    Money(
                        value = model.moneyFormatter.string(abs(balance.total)),
                        size = MoneySize.HERO,
                        sign = MoneySign.of(balance.total),
                    )
                    Text(
                        text = if (balance.total == 0) {
                            "Nothing left to settle"
                        } else {
                            "See your settlements"
                        },
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Say who you are to see it",
                        style = SpliitType.RowTitle,
                    )
                }
            }
            Icon(
                Symbols.KeyboardArrowRight,
                contentDescription = "My settlements",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One person's card: their line in the balances, on a surface of their own. */
@Composable
private fun BalanceCard(
    participant: Participant,
    position: Int,
    balance: Balance,
    largest: Int,
    isYou: Boolean,
    formatter: io.github.emilshain.ettle.domain.MoneyFormatter,
    first: Boolean,
    last: Boolean,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .stackedCardPadding(first),
        shape = stackedCardShape(first = first, last = last),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        BalanceRow(
            participant = participant,
            position = position,
            balance = balance,
            largest = largest,
            isYou = isYou,
            formatter = formatter,
        )
    }
}

/**
 * One person's line in the balances card: name and amount on one line, the diverging bar below
 * it — owed to the right of centre, owing to the left.
 *
 * The amount sits on the top line, on the side the bar is on, anchored to the end of the bar:
 * its outer edge sits at the bar's tip, and where the bar is too short for that the amount is
 * pinned before the middle line instead of crossing it. The name takes the other side, with
 * "You" outboard of it. The whole name-and-amount line is centred on the card's full height,
 * bar included, so the labels sit in the middle of the card rather than above the bar. A
 * card with no name label in it — nobody is marked "you" — still centres the same way, so no
 * card sits higher or lower than the others. A balance of zero reads as owed, so by default
 * the name is left and the amount and bar run right.
 */
@Composable
private fun BalanceRow(
    participant: Participant,
    position: Int,
    balance: Balance,
    largest: Int,
    isYou: Boolean,
    formatter: io.github.emilshain.ettle.domain.MoneyFormatter,
) {
    val toTheRight = balance.total >= 0
    val fraction = (abs(balance.total).toFloat() / largest).coerceIn(0f, 1f)
    val density = LocalDensity.current

    // One measured box for the whole line. The bar is placed at its foot and the Spacer above
    // it reserves exactly the labels' band, so the box is as tall as chip + gap + bar. The
    // name row fills the box and is centred in it: its centre is the card's centre, which is
    // why the band above the bar and the bar below the band leave the labels in the middle.
    // An empty Layout child cannot do this: with zero height it would let the box shrink to
    // the bar, and the row would centre itself on the bar instead.
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SpliitDimens.RowPaddingHorizontal,
                vertical = SpliitDimens.RowPaddingVertical,
            ),
        content = {
            DivergingBar(fraction = fraction, total = balance.total)
            BalanceNameRow(
                name = participant.name,
                position = position,
                isYou = isYou,
                toTheRight = toTheRight,
                fraction = fraction,
                total = balance.total,
                formatter = formatter,
            )
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val bar = measurables[0].measure(Constraints.fixedWidth(width))
        val labelsHeight = with(density) { (chipHeightDp + 6.dp).roundToPx() }
        val labels = measurables[1].measure(
            Constraints.fixed(width, labelsHeight + bar.height),
        )
        val height = labelsHeight + bar.height

        layout(width, height) {
            bar.placeRelative(x = 0, y = height - bar.height)
            labels.placeRelative(x = 0, y = 0)
        }
    }
}

@Composable
private fun BalanceNameRow(
    name: String,
    position: Int,
    isYou: Boolean,
    toTheRight: Boolean,
    fraction: Float,
    total: Int,
    formatter: io.github.emilshain.ettle.domain.MoneyFormatter,
) {
    // Two equal halves. The name sits in the half the bar is not on, nearest the middle;
    // the amount sits in the bar's half, anchored to the bar's end. A bar running right
    // therefore reads name (left) then amount (right), and a bar running left reads amount
    // (left) then name (right). The row fills the measured box, so centring in it centres
    // on the card. The amount is a measured child of the row: placed at the top of the
    // centred box by the row, it stays on the labels' line instead of pulling the row up.
    val amount: @Composable () -> Unit = {
        Money(
            value = formatter.string(total),
            sign = MoneySign.of(total),
        )
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (toTheRight) {
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                NameLabel(
                    name = name,
                    position = position,
                    isYou = isYou,
                    barToTheRight = true,
                )
            }
            AmountAtBarEnd(
                fraction = fraction,
                toTheRight = true,
                modifier = Modifier.weight(1f),
                content = amount,
            )
        } else {
            AmountAtBarEnd(
                fraction = fraction,
                toTheRight = false,
                modifier = Modifier.weight(1f),
                content = amount,
            )
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                NameLabel(
                    name = name,
                    position = position,
                    isYou = isYou,
                    barToTheRight = false,
                )
            }
        }
    }
}

/** The height the name labels are drawn at, wherever they are placed. */
private val chipHeightDp = 36.dp

/**
 * A person's name as a coloured label in their own colour, instead of a monogram beside it.
 *
 * The label sits on the side the bar is not on, and the "You" label sits on the far side of the
 * name, away from the bar, so the two never compete for the same edge.
 */
@Composable
private fun NameLabel(
    name: String,
    position: Int,
    isYou: Boolean,
    barToTheRight: Boolean,
    modifier: Modifier = Modifier,
) {
    // The name label is fixed-height with its text centred. The "You" tag keeps its old
    // shape: a small pill sized to its own text, with no fixed height of its own, centred
    // against the name label beside it.
    val youChip: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Text(
                text = "You",
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
    val nameChip: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(50),
            color = LocalSpliitColors.current.monogramFill(position),
            contentColor = LocalSpliitColors.current.monogramOn(position),
            modifier = Modifier.height(chipHeightDp),
        ) {
            Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(
                    text = name,
                    style = SpliitType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
        }
    }

    // "You" is the outboard label, on the far side of the name from the bar: with the bar
    // running right the name is left and "You" reads first; with the bar running left the name
    // is right and "You" is at the far (right) edge. In both cases the name is the nearer
    // label to the bar.
    Row(
        modifier = modifier.height(chipHeightDp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (barToTheRight) {
            if (isYou) {
                youChip()
                Spacer(Modifier.width(6.dp))
            }
            nameChip()
        } else {
            nameChip()
            if (isYou) {
                Spacer(Modifier.width(6.dp))
                youChip()
            }
        }
    }
}

/**
 * The amount on the top line, anchored to the end of the bar below it.
 *
 * For a bar running right the amount's right edge sits at the bar's tip; for a bar running left
 * its left edge sits at the tip. When the bar is too short for that, the amount is pinned just
 * before the middle line instead of crossing it: flush with the centre at its inner edge, so a
 * short bar still reads as a small balance at the edge of its own half.
 */
@Composable
private fun AmountAtBarEnd(
    fraction: Float,
    toTheRight: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val half = constraints.maxWidth
        val label = measurables.single().measure(Constraints(maxWidth = half))
        val tip = (half * fraction.coerceIn(0f, 1f)).roundToInt()
        val maxX = (half - label.width).coerceAtLeast(0)
        val x = if (toTheRight) {
            // Right edge at the tip, but never left of the middle line.
            (tip - label.width).coerceIn(0, maxX)
        } else {
            // Left edge at the tip, but never past the middle line.
            (half - tip).coerceIn(0, maxX)
        }
        layout(half, label.height) {
            label.placeRelative(x = x, y = 0)
        }
    }
}

/**
 * The balance, as a bar that grows out of the centre rule: owed to the right, owing to the left.
 *
 * Rounded at the outer end and at the middle, and the round end at the middle is allowed to
 * overflow past the middle line, so the bar is not cut flat where it meets the centre. 8dp
 * thick, the thickness it had before the pill. At zero there is no bar at all, and the small
 * 1dp centre line that was always there is what shows; where there is a bar it is drawn under
 * the bar, so the round cap covers it instead of being cut by it.
 * The web draws the same thing in `balances-list.tsx`, with the bar pinned to the centre of a
 * two-column row.
 */
@Composable
private fun DivergingBar(fraction: Float, total: Int) {
    val tint = when {
        total > 0 -> LocalSpliitColors.current.moneyPositive
        total < 0 -> LocalSpliitColors.current.moneyNegative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    // Fully rounded, so the end at the middle is a cap rather than a cut. The cap is drawn
    // past the middle line into the other half by the height of the curve itself: the whole
    // rounded end crosses the centre, so the tip still sits exactly one bar-length from the
    // middle (which is what the amount above is anchored to).
    val shape = CircleShape
    val density = LocalDensity.current
    val barHeightPx = with(density) { 8.dp.roundToPx() }
    // How far the round end reaches past the middle: half the bar's thickness, so the entire
    // curve is on the far side of the line.
    val overflowPx = barHeightPx / 2
    val axisPx = with(density) { 1.dp.roundToPx() }

    Layout(
        modifier = Modifier.fillMaxWidth().height(8.dp),
        content = {
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Box(Modifier.background(tint, shape))
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val centre = width / 2
        val half = width - centre
        val axis = measurables[0].measure(Constraints.fixed(axisPx, barHeightPx))
        val travelled = (half * fraction.coerceIn(0.02f, 1f)).roundToInt()
        val barWidth: Int
        val barX: Int
        if (total > 0) {
            barWidth = travelled + overflowPx
            barX = centre - overflowPx
        } else if (total < 0) {
            barWidth = travelled + overflowPx
            barX = centre - travelled
        } else {
            // No bar at zero: the centre line below is the whole of it, as it was before.
            barWidth = 0
            barX = centre
        }
        val bar = measurables[1].measure(Constraints.fixed(barWidth, barHeightPx))

        layout(width, barHeightPx) {
            // The centre line is drawn first, under the bar. It is the only mark at zero,
            // where there is no bar to cover it; where there is a bar, the rounded cap
            // crosses it and covers it, so no dark line cuts through the cap.
            axis.placeRelative(x = centre - axisPx / 2, y = 0)
            bar.placeRelative(x = barX, y = 0)
        }
    }
}

@Composable
private fun ReimbursementCard(
    reimbursement: Reimbursement,
    from: Participant?,
    fromPosition: Int,
    to: Participant?,
    toPosition: Int,
    amount: String,
    shape: RoundedCornerShape,
    first: Boolean = true,
    horizontalPadding: Dp = SpliitDimens.ScreenGutter,
    onSettle: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = if (first) SpliitDimens.Space0 else SpliitDimens.CardGap),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Monogram(name = from?.name.orEmpty(), colorIndex = fromPosition, size = 24.dp)
                Icon(
                    Symbols.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.padding(horizontal = 4.dp).size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Monogram(name = to?.name.orEmpty(), colorIndex = toPosition, size = 24.dp)

                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${from?.name ?: "—"} owes ${to?.name ?: "—"}",
                    modifier = Modifier.weight(1f),
                )
                Money(value = amount, size = MoneySize.LEAD)
            }

            OutlinedButton(onClick = onSettle) { Text("Mark as paid") }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = SpliitType.SectionHeader,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
    )
}


/** Your balance card, then the ledger, in the shape they will have. */
@Composable
private fun BalancesSkeleton(topInset: Dp = 0.dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = topInset + 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonCard(height = 132.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
        SkeletonSection(modifier = Modifier.padding(top = 10.dp))
        repeat(3) {
            SkeletonRow(trailingWidth = 64.dp)
        }
    }
}
