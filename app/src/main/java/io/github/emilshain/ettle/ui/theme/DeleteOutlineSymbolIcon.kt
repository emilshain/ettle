package io.github.emilshain.ettle.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The "delete_outline" symbol from fonts.google.com/icons (Material Symbols, Outlined).
 *
 * This is an outline bin with two lines inside it. The library icon
 * (`Icons.Outlined.DeleteOutline`) is drawn without those two lines, so it is not this symbol.
 * The path below is the symbol's own path data from Google, copied point for point: the
 * outside of the bin, the inside of the bin, then the two lines inside it.
 */
val DeleteOutlineSymbol: ImageVector by lazy {
    ImageVector.Builder(
        name = "DeleteOutlineSymbol",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // The outside of the bin.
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
            quadTo(18.413f, 21.001f, 17f, 21f)
            close()
            // The inside of the bin.
            moveTo(17f, 6f)
            lineTo(7f, 6f)
            lineTo(7f, 19f)
            lineTo(17f, 19f)
            close()
            // The two lines inside the bin.
            moveTo(9f, 17f)
            lineTo(11f, 17f)
            lineTo(11f, 8f)
            lineTo(9f, 8f)
            close()
            moveTo(13f, 17f)
            lineTo(15f, 17f)
            lineTo(15f, 8f)
            lineTo(13f, 8f)
            close()
        }
    }.build()
}
