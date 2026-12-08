package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The app's default template: the mark's own black and white, with the few colours that carry a
 * meaning.
 *
 * The logo is a white ticket on a near-black plate, so that is the whole surface ladder here — a
 * paper page and near-black ink in light mode, the plate itself and white ink in dark mode. Every
 * role is a step on that one neutral ramp, which is what makes the app look like the mark and
 * what keeps M3 Expressive's tone-first elevation working: containers still rise by getting
 * lighter (dark) or greyer (light), so a card, the tab track and the page stay three levels with
 * no shadows at all.
 *
 * It is not paint-the-screen-grey, though. Three things keep a colour, because each one is a
 * reading rather than a decoration:
 *
 * - **Money.** Owed and owing are green and red on every template (see `semanticTint` in
 *   `Palette.kt`), and this one does not make them an exception: a monochrome ledger is a ledger
 *   you cannot read at a glance.
 * - **Error.** Destructive actions stay red for the same reason.
 * - **The accent.** `primary` is neutral on purpose, so the app reads as the logo; the green
 *   arrives where it means something instead of everywhere.
 *
 * The eight monogram tones are deliberately spread across the ramp — near-white through mid grey
 * to near-black — so participants stay apart within one group instead of all wearing the same
 * grey.
 *
 * The seed is the ink, which is what the palette swatch shows.
 */
object MonoPalette {

    /** The swatch in the template grid: the mark's plate, at the ink's tone. */
    val Seed = Color(0xFF1F1F1F)

    private val Light = lightColorScheme(
        primary = Color(0xFF1F1F1F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE8E8E8),
        onPrimaryContainer = Color(0xFF131313),
        secondary = Color(0xFF4F4F4F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCDCDCD),
        onSecondaryContainer = Color(0xFF161616),
        tertiary = Color(0xFF5C5C5C),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFB0B0B0),
        onTertiaryContainer = Color(0xFF101010),
        background = Color(0xFFF8F8F8),
        onBackground = Color(0xFF191919),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF191919),
        surfaceVariant = Color(0xFFE5E5E5),
        onSurfaceVariant = Color(0xFF4C4C4C),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFF3F3F3),
        surfaceContainerHigh = Color(0xFFECECEC),
        surfaceContainerHighest = Color(0xFFE5E5E5),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        outline = Color(0xFF8A8A8A),
        outlineVariant = Color(0xFFDDDDDD),
        inverseSurface = Color(0xFF1F1F1F),
        inverseOnSurface = Color(0xFFF5F5F5),
        surfaceTint = Color(0xFF1F1F1F),
    )

    private val Dark = darkColorScheme(
        primary = Color(0xFFF5F4F2),
        onPrimary = Color(0xFF14120F),
        primaryContainer = Color(0xFF3A3735),
        onPrimaryContainer = Color(0xFFF2F0ED),
        secondary = Color(0xFFC9C6C3),
        onSecondary = Color(0xFF1A1817),
        secondaryContainer = Color(0xFF4E4A47),
        onSecondaryContainer = Color(0xFFEFECE9),
        tertiary = Color(0xFFA9A5A1),
        onTertiary = Color(0xFF171513),
        tertiaryContainer = Color(0xFF625D59),
        onTertiaryContainer = Color(0xFFF6F3F0),
        // The plate: the app's background is the square the mark sits on.
        background = Color(0xFF0C0A09),
        onBackground = Color(0xFFF2F1F0),
        surface = Color(0xFF141312),
        onSurface = Color(0xFFF2F1F0),
        surfaceVariant = Color(0xFF2B2827),
        onSurfaceVariant = Color(0xFFB4B1AE),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF131211),
        surfaceContainer = Color(0xFF1A1918),
        surfaceContainerHigh = Color(0xFF221F1E),
        surfaceContainerHighest = Color(0xFF2B2827),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8C8885),
        outlineVariant = Color(0xFF3A3634),
        inverseSurface = Color(0xFFF2F1F0),
        inverseOnSurface = Color(0xFF1C1B1A),
        surfaceTint = Color(0xFFF5F4F2),
    )

    @Composable
    fun scheme(dark: Boolean = isSystemInDarkTheme()): ColorScheme = if (dark) Dark else Light
}
