package io.github.emilshain.ettle.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The "delete" symbol from fonts.google.com/icons (Material Symbols, Outlined).
 *
 * This is the drawing the app should have had all along: a bin with two lines standing inside
 * it. The library icon the app was using (`Icons.Outlined.Delete`) draws the same bin without
 * those lines, which is why every bin in the app read as a plain outline and none of them
 * matched the symbol picked in the icon catalogue.
 *
 * The path is that symbol's own outline, traced point for point: down the left side, across
 * the lid, down the right side, and back along the bottom, then the two inner lines as two
 * more subpaths. [PathFillType.EvenOdd] is what makes those lines stay empty: anything inside
 * a second subpath is cut out of the first, so the bin is filled and the lines are gaps in the
 * fill — exactly how the symbol itself is drawn.
 */
val DeleteSymbol: ImageVector by lazy {
    ImageVector.Builder(
        name = "DeleteSymbol",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        ) {
            // The bin: up the lid, down the sides, along the bottom.
            moveTo(7f, 21f)
            quadTo(6.175f, 21f, 5.588f, 20.413f)
            quadTo(5.001f, 19.826f, 5f, 19f)
            lineTo(5f, 6f)
            lineTo(4f, 6f)
            lineTo(4f, 4f)
            lineTo(9f, 4f)
            lineTo(9f, 3f)
            lineTo(15f, 3f)
            lineTo(15f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 6f)
            lineTo(19f, 6f)
            lineTo(19f, 19f)
            quadTo(19f, 19.825f, 18.413f, 20.413f)
            quadTo(17.826f, 21.001f, 17f, 21f)
            lineTo(7f, 21f)
            close()
            // The two lines inside the bin.
            moveTo(9f, 17f)
            lineTo(11f, 17f)
            lineTo(11f, 8f)
            lineTo(9f, 8f)
            lineTo(9f, 17f)
            close()
            moveTo(13f, 17f)
            lineTo(15f, 17f)
            lineTo(15f, 8f)
            lineTo(13f, 8f)
            lineTo(13f, 17f)
            close()
        }
    }.build()
}
