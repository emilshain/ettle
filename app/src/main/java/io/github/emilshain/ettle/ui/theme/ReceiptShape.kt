package io.github.emilshain.ettle.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A card with a torn bottom edge, like a receipt pulled off the roll.
 *
 * The tear is the point of it: the bottom corners are not rounded, and the edge runs as a row of
 * points instead — a stamp's perforation rather than a cut. Naming the shape rather than drawing an image keeps it sharp at any width, and
 * lets it follow the card's own colour in either theme.
 */
class TornReceiptShape(
    private val topCorner: Dp = 24.dp,
    private val toothWidth: Dp = 14.dp,
    private val toothDepth: Dp = 7.dp,
) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val corner = with(density) { topCorner.toPx() }
        val tooth = with(density) { toothWidth.toPx() }
        val depth = with(density) { toothDepth.toPx() }
        val bottom = size.height - depth

        val path = Path().apply {
            moveTo(0f, corner)
            quadraticTo(0f, 0f, corner, 0f)
            lineTo(size.width - corner, 0f)
            quadraticTo(size.width, 0f, size.width, corner)
            lineTo(size.width, bottom)

            // A saw blade along the bottom: every tooth is a triangle rising to a point on the
            // card's own edge and coming straight back down. The rise and the fall are the same
            // length, so the point is a right angle and the edge reads as a blade's teeth rather
            // than as a row of notches. The path is at (width, bottom) here.
            val teeth = (size.width / tooth).roundToInt().coerceAtLeast(1)
            val step = size.width / teeth
            var x = size.width
            repeat(teeth) {
                lineTo(x - step / 2f, size.height)
                lineTo(x - step, bottom)
                x -= step
            }

            lineTo(0f, bottom)
            close()
        }
        return Outline.Generic(path)
    }
}
