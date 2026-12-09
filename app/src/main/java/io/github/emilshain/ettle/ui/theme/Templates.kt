package io.github.emilshain.ettle.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.emilshain.ettle.data.local.AppearancePalette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

/**
 * The colour templates, drawn by Google's Material Color Utilities.
 *
 * `material-kolor` is the Kotlin port of `material-foundation/material-color-utilities`: the same
 * HCT maths the platform uses for wallpaper colour, so a template here is a real Material 3 tonal
 * scheme rather than a handful of hand-picked hexes. Every role — primary, secondary, tertiary,
 * the five surface containers, outline, error — comes out of the engine, which is what makes the
 * template survive both light and dark and keeps `on-` colours legible on their containers.
 *
 * [AppearancePalette.Default] is Ettle's own: Spliit's emerald accent and its money green and
 * red, on the black, white and grey ladder a Google app is built from. It comes first and is the
 * fallback, so it is what the app wears on a phone that cannot do wallpaper colour.
 *
 * [AppearancePalette.Spliit] is the port's own palette from the iOS app, with its exact colours.
 *
 * The rest are one seed hue each, and the engine draws the whole scheme from it.
 */
object PaletteTemplates {

    /** Seed colours, one hue per template. Expressive keeps the chroma high enough to sing. */
    fun seed(palette: AppearancePalette): Color = when (palette) {
        AppearancePalette.Default -> DefaultPalette.Seed
        AppearancePalette.Spliit -> SpliitPalette.AccentLight
        AppearancePalette.Iris -> Color(0xFF6750A4)
        AppearancePalette.Lagoon -> Color(0xFF00696D)
        AppearancePalette.Ember -> Color(0xFFB3402A)
        AppearancePalette.Meadow -> Color(0xFF386A20)
        AppearancePalette.Rose -> Color(0xFF9C3F5E)
        AppearancePalette.Gold -> Color(0xFF7A5A00)
        AppearancePalette.Ocean -> Color(0xFF1A5EA8)
        AppearancePalette.Clay -> Color(0xFF8A5334)
    }

    /** The scheme a template draws with, in the mode asked for. */
    @Composable
    fun scheme(palette: AppearancePalette, dark: Boolean): ColorScheme = when (palette) {
        AppearancePalette.Default -> DefaultPalette.scheme(dark)
        AppearancePalette.Spliit -> SpliitPalette.scheme(dark)
        else -> dynamicColorScheme(
            seedColor = seed(palette),
            isDark = dark,
            isAmoled = false,
            style = PaletteStyle.Expressive,
        )
    }
}
