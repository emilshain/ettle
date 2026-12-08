package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * Lets a top bar's contents leave through the *top* of the bar as it collapses.
 *
 * A hiding top bar is just a bar that gets shorter, and Material centres each of its slots — the
 * navigation icon, the title, the actions — in whatever height is left. The bar's own bottom edge
 * therefore sweeps down through them: the header is masked away from below, its lines converge,
 * and nothing ever goes off the top. That is the wrong edge to lose it on — a header that hides
 * should slide out upwards.
 *
 * Applied to every slot, this lifts them by half the height the bar has lost. At rest the shift is
 * zero, so the bar is laid out exactly as Material lays it out and the title keeps the alignment
 * it was given with its icons. While the bar collapses the whole of its content rides up together,
 * the bar's bottom edge staying just beneath it, and the last of it is clipped by the top edge
 * instead. Every element leaves the same way, by the same amount, so no part of the header is cut
 * off while another is still on screen.
 *
 * The shift is read in the layout pass, so a scroll moves the header without recomposing it.
 *
 * [heightOffset] is the `TopAppBarState.heightOffset` the bar itself collapses on: 0 while it is
 * whole, negative as it goes.
 */
fun Modifier.topBarExit(heightOffset: () -> Float): Modifier = offset {
    IntOffset(x = 0, y = (heightOffset() / 2f).roundToInt())
}
