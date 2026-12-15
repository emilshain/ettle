package io.github.emilshain.ettle.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The spacing and corner scale the screens share.
 *
 * The numbers are Material 3's spacing tokens rather than values picked per screen: the system is
 * an 8dp scale where `space100` is 8dp, with a handful of nested units (2, 4, 6, 10, 14) that
 * Material also defines. Naming them after the tokens is what keeps a gap on one page the same
 * gap on every other one — the value comes from the scale, not from what looked right once.
 *
 * The screens used to pad cards themselves, so a stack of cards had a 2dp gap on the expenses and
 * activities, 4dp on the balances and 6dp on the totals. A stack is now built with
 * [stackedCardShape] for the corners and [stackedCardPadding] for the gap, and every stack in the
 * app uses those two: adjacent cards are exactly [CardGap] apart, everywhere.
 */
object SpliitDimens {

    // Material's system spacing tokens. `Space100` is the base unit, 8dp.

    val Space0 = 0.dp
    val Space25 = 2.dp
    val Space50 = 4.dp
    val Space75 = 6.dp
    val Space100 = 8.dp
    val Space150 = 12.dp
    val Space175 = 14.dp
    val Space200 = 16.dp
    val Space250 = 20.dp
    val Space300 = 24.dp
    val Space400 = 32.dp

    /**
     * The two corners a card owns, and the two it shares with the card beside it.
     *
     * 28 takes Material's expressive "extra large" corner, which is what every settings card
     * uses, so a card reads as the same object wherever it is. The shared corner is a quarter of it:
     * the join between two cards is a fold, not a cut.
     */
    val CardCorner = 20.dp
    val AdjacentCorner = 4.dp

    /**
     * The gap between two cards in a stack. Material's segmented list measures it for us: 2dp,
     * the same hairline every expressive segmented list in the system uses.
     */
    val CardGap = 2.dp

    /** The horizontal inset of any card from the screen edge. */
    val ScreenGutter = Space200

    /** The padding inside a card. */
    val CardPadding = Space200

    /** A tile inside a card: the plate behind a category glyph, a receipt thumbnail. */
    val TileCorner = Space175

    /** A label-sized tag, such as the chips that sit under an expense's title. */
    val ChipCorner = Space100

    /** The inset of a card's contents. Every list row in the app uses these two. */
    val RowPaddingHorizontal = Space200
    // The same as the sides: a card's content sits in an even frame, so no card looks like it is
    // leaning towards one edge.
    val RowPaddingVertical = Space200

    /** The gap between two cards that are separate things, rather than one stack. */
    val CardSpacing = Space150

    /** The corner of the floating add button, until it rounds out into a close. */
    val FabCorner = Space200

    /** The margin under the tab bar, between the pill and the top of a tab's content. */
    val TabBarGap = Space150

    /** A section title above its cards, aligned to the card's own text rather than its edge. */
    val SectionLabelStart = Space250
    val SectionLabelTop = Space250
    val SectionLabelBottom = Space50

    /**
     * The band a section heading sits in, and its air on either side.
     *
     * The height is the same whether or not a selection is open: the heading's own mark — a
     * section, or a day, taken as a whole — then grows inside the band instead of making the
     * heading taller, so nothing on the page moves when a selection starts and the gap above a
     * group of cards is the gap it had a moment before.
     */
    val SectionHeaderHeight = 40.dp
    val SectionHeaderTop = Space100
    /** The left inset of a heading: the card's own inset, plus a card corner's worth of air. */
    val SectionHeaderStart = SectionLabelStart + CardCorner
    val SectionHeaderBottom = SectionHeaderTop
}

/**
 * The corner a card takes from its place in a stack.
 *
 * The sides facing air keep the large corner; the sides it shares with its neighbours take the
 * small one, which is what makes two cards read as one grouped list instead of two tiles that
 * happen to be near each other.
 */
fun stackedCardShape(first: Boolean, last: Boolean): RoundedCornerShape = RoundedCornerShape(
    topStart = if (first) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
    topEnd = if (first) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
    bottomStart = if (last) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
    bottomEnd = if (last) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
)

/**
 * Any stacked card, pressed: every corner rounds out to the large one while it is held.
 *
 * The lists build their cards from [stackedCardShape] and hand the result on to a row that owns
 * the touch; this reads the corners back out of that shape so the row can round them out itself.
 */
@Composable
fun equalCornersOnPress(shape: Shape, pressed: Boolean): Shape {
    if (shape !is RoundedCornerShape) return shape
    val density = LocalDensity.current
    fun androidx.compose.foundation.shape.CornerSize.dp(): Dp =
        with(density) {
            toPx(
                shapeSize = androidx.compose.ui.geometry.Size.Zero,
                density = this,
            ).toDp()
        }

    val spec: androidx.compose.animation.core.FiniteAnimationSpec<Dp> = SpliitMotion.spatialFast()
    val topStart = animateDpAsState(
        targetValue = if (pressed) SpliitDimens.CardCorner else shape.topStart.dp(),
        animationSpec = spec,
        label = "card top start",
    )
    val topEnd = animateDpAsState(
        targetValue = if (pressed) SpliitDimens.CardCorner else shape.topEnd.dp(),
        animationSpec = spec,
        label = "card top end",
    )
    val bottomStart = animateDpAsState(
        targetValue = if (pressed) SpliitDimens.CardCorner else shape.bottomStart.dp(),
        animationSpec = spec,
        label = "card bottom start",
    )
    val bottomEnd = animateDpAsState(
        targetValue = if (pressed) SpliitDimens.CardCorner else shape.bottomEnd.dp(),
        animationSpec = spec,
        label = "card bottom end",
    )
    return RoundedCornerShape(
        topStart = topStart.value,
        topEnd = topEnd.value,
        bottomStart = bottomStart.value,
        bottomEnd = bottomEnd.value,
    )
}

/**
 * The same card, picked: every corner rounds out to the large one while the card is pressed.
 *
 * This is the move the settings cards make. In a stack a card shares small corners with
 * its neighbours, so it reads as part of a group rather than a tile; the moment it is touched it
 * claims all four corners back, which says "this one" before the screen behind it has changed.
 * The corners are animated, not snapped, so letting go puts the card back into the stack on the
 * same spring it left on.
 */
@Composable
fun stackedCardShape(
    first: Boolean,
    last: Boolean,
    pressed: Boolean,
    presence: Float = 1f,
): RoundedCornerShape {
    // A row that is arriving or leaving is already moving as a whole, and the corners it will
    // end up with are the ones it has while it does: a spring of their own here would be a second
    // animation of the same row, the radius settling while the height was still opening. It takes
    // its corners at once, and its height gives them up or takes them on as it grows.
    val spec: androidx.compose.animation.core.FiniteAnimationSpec<Dp> =
        if (presence >= 1f) SpliitMotion.spatialFast() else snap()
    val top = animateDpAsState(
        targetValue = if (pressed || first) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
        animationSpec = spec,
        label = "cardTopCorner",
    )
    val bottom = animateDpAsState(
        targetValue = if (pressed || last) SpliitDimens.CardCorner else SpliitDimens.AdjacentCorner,
        animationSpec = spec,
        label = "cardBottomCorner",
    )
    // A card that is leaving or arriving gives its corners up as it goes: at half its size it
    // is not a small card, it is a card that is nearly gone, and rounded corners at that size
    // read as a badge rather than a card.
    val corners = presence.coerceIn(0f, 1f)
    return RoundedCornerShape(
        topStart = top.value * corners,
        topEnd = top.value * corners,
        bottomStart = bottom.value * corners,
        bottomEnd = bottom.value * corners,
    )
}

/**
 * The outer inset of one card in a vertical stack.
 *
 * The screen gutter on both sides, and exactly [SpliitDimens.CardGap] between this card and the
 * one above it — no card in a stack pads its own bottom, so the gap is the same number however
 * many cards the stack has, on every page.
 *
 * [presence] is for a row that is arriving or leaving: the gap it holds above itself closes and
 * opens with the row's own height, so the list closes up at the rate the card shrinks and the
 * space is gone, rather than the gap being left behind for a frame when the row is taken away.
 */
fun Modifier.stackedCardPadding(first: Boolean, presence: Float = 1f): Modifier = this
    .padding(horizontal = SpliitDimens.ScreenGutter)
    .padding(
        top = if (first) {
            SpliitDimens.Space0
        } else {
            SpliitDimens.CardGap * presence.coerceIn(0f, 1f)
        },
    )
