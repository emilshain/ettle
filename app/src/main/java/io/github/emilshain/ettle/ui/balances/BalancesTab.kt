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
 * One person's line in the balances card: a diverging bar, owed to the right of centre and owing
 * to the left.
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
    // Two halves, the way the web's row splits: the name on the side the bar is not on, nearest
    // the middle, and the bar growing out of the middle towards its own edge. A balance of zero
    // reads as owed, so by default names sit left and amounts run right.
    val toTheRight = balance.total >= 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SpliitDimens.RowPaddingHorizontal,
                vertical = SpliitDimens.RowPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (toTheRight) {
            Box(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                NameLabel(name = participant.name, position = position, isYou = isYou, alignEnd = true)
            }
            BalanceBar(
                fraction = abs(balance.total).toFloat() / largest,
                total = balance.total,
                amount = formatter.string(balance.total),
                toTheRight = true,
                modifier = Modifier.weight(1f),
            )
        } else {
            BalanceBar(
                fraction = abs(balance.total).toFloat() / largest,
                total = balance.total,
                amount = formatter.string(balance.total),
                toTheRight = false,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                NameLabel(name = participant.name, position = position, isYou = isYou, alignEnd = false)
            }
        }
    }
}

/**
 * A person's name as a coloured label in their own colour, instead of a monogram beside it.
 *
 * The bar is what the row is for, so the name is written rather than shortened to initials: the
 * label carries the person's colour that the monogram used to, and the row no longer spends a
 * circle of space saying what the text already says.
 */
@Composable
private fun NameLabel(name: String, position: Int, isYou: Boolean, alignEnd: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = LocalSpliitColors.current.monogramFill(position),
            contentColor = LocalSpliitColors.current.monogramOn(position),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Text(
                text = name,
                style = SpliitType.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        if (isYou) {
            Spacer(Modifier.width(6.dp))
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
    }
}

/**
 * The balance, as a pill that grows out of the middle: owed to the right, owing to the left.
 *
 * The web draws the same bar in `balances-list.tsx`, pinned to the centre of a two-column row. The
 * pill is round at both ends and reaches a few dp past the middle, so the end that meets the
 * centre is a cap rather than a cut. The amount rides just beyond the tip, which is what makes a
 * short bar read as a short balance; a bar that has grown to the edge keeps its amount inside the
 * half instead of letting it cross the middle line.
 */
@Composable
private fun BalanceBar(
    fraction: Float,
    total: Int,
    amount: String,
    toTheRight: Boolean,
    modifier: Modifier = Modifier,
) {
    val tint = when {
        total > 0 -> LocalSpliitColors.current.moneyPositive
        total < 0 -> LocalSpliitColors.current.moneyNegative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val sign = MoneySign.of(total)
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    // How far the round end reaches past the middle, so the cap is not cut by the row's seam.
    val cap = with(density) { 4.dp.roundToPx() }
    val smallest = with(density) { 6.dp.roundToPx() }

    Layout(
        modifier = modifier.height(28.dp),
        content = {
            Box(Modifier.fillMaxHeight().background(tint, CircleShape))
            Money(value = amount, sign = sign)
        },
    ) { measurables, constraints ->
        val height = constraints.maxHeight
        val label = measurables[1].measure(Constraints(maxHeight = height))
        // The amount's room comes out of the bar's budget, so the two can never overlap.
        val free = (constraints.maxWidth - label.width - gap).coerceAtLeast(0)
        val length = (free * fraction.coerceIn(0f, 1f)).roundToInt()
        val barWidth = if (total == 0) 0 else (length + cap).coerceAtLeast(cap + smallest)
        val bar = measurables[0].measure(Constraints.fixed(barWidth, height))

        layout(constraints.maxWidth, height) {
            if (toTheRight) {
                bar.placeRelative(x = -cap, y = 0)
                label.placeRelative(
                    x = (barWidth + gap - cap).coerceAtMost(constraints.maxWidth - label.width),
                    y = (height - label.height) / 2,
                )
            } else {
                bar.placeRelative(x = constraints.maxWidth - barWidth + cap, y = 0)
                label.placeRelative(
                    x = (constraints.maxWidth - barWidth + cap - gap - label.width).coerceAtLeast(0),
                    y = (height - label.height) / 2,
                )
            }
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
            // The sentence already says who pays whom, so there is no circle to say it again.
            Row(verticalAlignment = Alignment.CenterVertically) {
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
