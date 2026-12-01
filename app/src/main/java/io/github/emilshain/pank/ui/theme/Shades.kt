package io.github.emilshain.pank.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct

/**
 * One colour, and the shades drawn from it.
 *
 * "A shade of" is meant literally: the dock is a step of the card's own colour, and a glyph sits
 * on a thin wash of the colour it is drawn in. Hue and chroma always come from the colour named,
 * so no shade drifts into a hue the palette did not choose, and a generated template keeps its
 * own neutral ramp instead of borrowing Spliit's.
 */
object SpliitShades {

    /** [base] at another tone, keeping its hue and its chroma exactly. */
    fun Color.atTone(tone: Double): Color {
        val hct = Hct.fromInt(toArgb())
        return Color(Hct.from(hct.hue, hct.chroma, tone.coerceIn(0.0, 100.0)).toInt())
    }

    /**
     * The surface a step above [base]: a lighter tone in a dark theme, a darker one in a light
     * theme, which is the direction the container roles already step.
     */
    fun raised(base: Color, tones: Double = 7.5): Color {
        val hct = Hct.fromInt(base.toArgb())
        val step = if (base.luminance() > 0.5f) -tones else tones
        return base.atTone(hct.tone + step)
    }

    /**
     * The tile a glyph of [ink] sits on: the ink's own hue, at the tone its card's background
     * family lives on — deep behind light ink, pale behind dark ink.
     *
     * A shade, not a translucent copy of the ink: compositing the ink down to a tint pulls its
     * chroma towards the background and a pink chip turns brown. Keeping the hue and dropping the
     * tone gives the same family at two depths, which is what the glyph is meant to read as.
     */
    fun tile(ink: Color): Color {
        val hct = Hct.fromInt(ink.toArgb())
        val tone = if (hct.tone > 55.0) 28.0 else 90.0
        // Enough colour to be recognisable, capped so a loud accent does not paint the card.
        val chroma = hct.chroma.coerceAtMost(28.0)
        return Color(Hct.from(hct.hue, chroma, tone).toInt())
    }
}
