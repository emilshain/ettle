package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The app's default template: the mark's own black and white, with the colours that read.
 *
 * The surfaces are the logo — a paper page and near-black ink in light mode, the plate itself and
 * white ink in dark mode — and every container is a step on that one neutral ladder, so M3
 * Expressive's tone-first elevation still works: a card, the tab track and the page stay three
 * levels apart without a shadow.
 *
 * It is not black-and-white-and-nothing: three kinds of colour stay, because each is a reading
 * rather than a decoration.
 *
 * - **The accent.** `primary` is the app's emerald, so the add button, the picked pill, the name
 *   in the header and the mark are recognisably Ettle rather than grey. On a phone that cannot do
 *   wallpaper colour, this is what the app looks like out of the box.
 * - **Money.** Owed and owing are green and red on every template (see `semanticTint` in
 *   `Palette.kt`), and the numbers a ledger exists for keep that direction here too.
 * - **Error.** Destructive actions stay red for the same reason.
 *
 * The eight monogram tones are deliberately spread — two greens, greys from near-white to
 * near-black, and the error container — so participants stay apart within one group instead of
 * all wearing the same grey.
 *
 * The seed is the ink, which is what the palette swatch shows.
 */
object MonoPalette {

    /** The swatch in the template grid: the mark's plate, at the ink's tone. */
    val Seed = Color(0xFF1F1F1F)

    private val Light = lightColorScheme(
        // The app's own emerald: the one colour that means "this is Ettle and this is the thing
        // to press". Everything structural around it is neutral.
        primary = Color(0xFF04664F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFCDEEE1),
        onPrimaryContainer = Color(0xFF04352A),
        secondary = Color(0xFF4F5B57),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCDD4D0),
        onSecondaryContainer = Color(0xFF161C1A),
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
        surfaceTint = Color(0xFF04664F),
    )

    private val Dark = darkColorScheme(
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF00382A),
        primaryContainer = Color(0xFF12352A),
        onPrimaryContainer = Color(0xFF9FEBCB),
        secondary = Color(0xFFB7C4BF),
        onSecondary = Color(0xFF22302B),
        secondaryContainer = Color(0xFF3B4743),
        onSecondaryContainer = Color(0xFFE4ECE8),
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
        surfaceTint = Color(0xFF10B981),
    )

    @Composable
    fun scheme(dark: Boolean = isSystemInDarkTheme()): ColorScheme = if (dark) Dark else Light
}
