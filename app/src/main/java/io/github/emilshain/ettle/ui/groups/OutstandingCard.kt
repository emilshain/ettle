package io.github.emilshain.ettle.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.domain.MoneyFormatter
import io.github.emilshain.ettle.ui.theme.LocalSpliitColors
import io.github.emilshain.ettle.ui.theme.Money
import io.github.emilshain.ettle.ui.theme.MoneySize
import io.github.emilshain.ettle.ui.theme.SkeletonLine
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitType
import java.util.Locale
import kotlin.math.abs

/**
 * What every group this phone knows the reader in adds up to.
 *
 * Only groups that have an answer to "who are you" can say anything here, and only groups in the
 * same currency as the rest can be added together: one figure cannot be two monies. The symbol is
 * the one the largest share of those groups uses, and the figures are that currency's.
 *
 * [net] is the two halves cancelled: what is left when what the reader owes is taken off what
 * they are owed.
 */
data class Outstanding(
    val currencySymbol: String,
    /** Minor units, never negative. */
    val owedToYou: Int,
    /** Minor units, never negative. */
    val youOwe: Int,
) {
    val net: Int get() = owedToYou - youOwe
}

/**
 * The home screen's one figure about money: the net, with the two halves it came from.
 *
 * It is a filled card on the page and a pair of higher containers inside it — the emphasis goes
 * up, not down, as M3's container roles do — so neither the card nor the tiles inside it are a
 * different kind of surface from the group cards around them. While the latest figures are on
 * their way the numbers keep their places as placeholders rather than the card disappearing and
 * the list jumping up under the thumb.
 */
@Composable
fun OutstandingCard(
    outstanding: Outstanding?,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val symbol = outstanding?.currencySymbol.orEmpty()
    val formatter = remember(symbol) { MoneyFormatter(symbol) }
    val colors = LocalSpliitColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpliitDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(SpliitDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space150),
        ) {
            Text(
                text = "Total outstanding".uppercase(),
                style = SpliitType.Overline,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loading || outstanding == null) {
                SkeletonLine(widthFraction = 0.5f, height = 34.dp)
            } else {
                TotalAmount(outstanding = outstanding, formatter = formatter)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space100)) {
                Share(
                    label = "Owed to you",
                    amount = outstanding?.owedToYou,
                    loading = loading,
                    icon = Icons.Outlined.ArrowOutward,
                    // The same arrow as the row below, turned around: money coming in, and money
                    // going out, are one gesture pointing two ways — Google's `arrow_outward`
                    // rather than two icons that were drawn apart from each other.
                    rotate = 180f,
                    tint = colors.moneyPositive,
                    formatter = formatter,
                    modifier = Modifier.weight(1f),
                )
                Share(
                    label = "You owe",
                    amount = outstanding?.youOwe,
                    loading = loading,
                    icon = Icons.Outlined.ArrowOutward,
                    tint = colors.moneyNegative,
                    formatter = formatter,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * The net, with the symbol and the cents a size down: the figure a person reads at a glance is
 * the whole units, and the fraction is there for the ones who look.
 */
@Composable
private fun TotalAmount(outstanding: Outstanding, formatter: MoneyFormatter) {
    val text = formatter.plainString(abs(outstanding.net))
    val separator = MoneyFormatter.decimalSeparator(Locale.getDefault())
    val whole = text.substringBefore(separator).ifEmpty { "0" }
    val fraction = text.substringAfter(separator, "")

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = outstanding.currencySymbol,
            style = SpliitType.RowTitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(modifier = Modifier.width(SpliitDimens.Space75))
        Money(
            value = whole,
            size = MoneySize.HERO,
            modifier = Modifier.alignByBaseline(),
        )
        if (fraction.isNotEmpty()) {
            Money(
                value = separator + fraction,
                size = MoneySize.LEAD,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

/** One half of the net: an arrow saying which way the money goes, its label, and its amount. */
@Composable
private fun Share(
    label: String,
    amount: Int?,
    loading: Boolean,
    icon: ImageVector,
    /** Turned on its head, for the half of the net that points the other way. */
    rotate: Float = 0f,
    tint: Color,
    formatter: MoneyFormatter,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(SpliitDimens.TileCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(SpliitDimens.Space150),
            verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space75),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space50),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp).rotate(rotate),
                )
                Text(
                    text = label.uppercase(),
                    style = SpliitType.Overline,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (loading || amount == null) {
                SkeletonLine(widthFraction = 0.75f, height = 20.dp)
            } else {
                Text(
                    text = formatter.string(amount),
                    style = SpliitType.RowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
