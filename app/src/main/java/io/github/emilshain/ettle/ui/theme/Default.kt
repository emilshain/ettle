package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The app's default template: Spliit's green on the neutrals a Google app is built from.
 *
 * The accent is the one the port uses — the emerald, at the tone its own palette picked — and the
 * surfaces are black, white and grey: a paper page and a white card in light mode, the plate and
 * a grey card in dark mode. Every container is a step on that one neutral ladder, so M3
 * Expressive's tone-first elevation still works: a card, the tab track and the page stay three
 * levels apart without a shadow.
 *
 * Only what carries a reading keeps its colour, and it is copied from the Spliit palette rather
 * than mixed here:
 *
 * - **The accent.** The add button, the picked pill, the mark and the name in the header are
 *   Spliit's emerald, and the emerald container is the tile its glyphs sit on.
 * - **Money.** Owed and owing are the palette's own green and red (see [SpliitPalette]), set in
 *   `SpliitTheme`, so an amount reads the same as it does on the Spliit template.
 * - **Error.** Destructive actions are the palette's red too.
 *
 * The eight monogram tones are deliberately spread — the accent container, the two neutral
 * containers, the accent and the greys, and the error container — so participants stay apart
 * within one group instead of all wearing the same grey.
 *
 * The seed is the accent, which is what the palette swatch shows.
 */
object DefaultPalette {

    /**
     * Spliit's emerald, one step deeper for light mode: it is the colour of the mark, the header
     * name and a glyph tinted on its own wash, and at the raw swatch's tone that tint measures
     * 4.34:1 instead of AA's 4.5:1.
     */
    val AccentLight = Color(0xFF04664F)

    /** The swatch in the template grid: the brand emerald. */
    val Seed = AccentLight

    private val Light = lightColorScheme(
        primary = AccentLight,
        onPrimary = Color(0xFFFFFFFF),
        // Spliit's emerald container, so the empty-state tile and initials sit on brand colour.
        primaryContainer = Color(0xFFD1FAE5),
        onPrimaryContainer = Color(0xFF064E3B),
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
        error = SpliitPalette.MoneyNegativeLight,
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        outline = Color(0xFF8A8A8A),
        outlineVariant = Color(0xFFDDDDDD),
        inverseSurface = Color(0xFF1F1F1F),
        inverseOnSurface = Color(0xFFF5F5F5),
        surfaceTint = AccentLight,
    )

    private val Dark = darkColorScheme(
        primary = SpliitPalette.AccentDark,
        onPrimary = Color(0xFF00281B),
        primaryContainer = Color(0xFF0B3B2E),
        onPrimaryContainer = Color(0xFFA7F3D0),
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
        error = SpliitPalette.MoneyNegativeDark,
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8C8885),
        outlineVariant = Color(0xFF3A3634),
        inverseSurface = Color(0xFFF2F1F0),
        inverseOnSurface = Color(0xFF1C1B1A),
        surfaceTint = SpliitPalette.AccentDark,
    )

    @Composable
    fun scheme(dark: Boolean = isSystemInDarkTheme()): ColorScheme = if (dark) Dark else Light
}
