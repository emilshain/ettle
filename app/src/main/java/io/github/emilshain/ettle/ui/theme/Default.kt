package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The app's default template: Spliit's green accent on Material's neutral tone ladder.
 *
 * The surfaces are the greys a Google app is built from, and they are Material's own tones, not
 * hand-picked hexes: background and surface at N-98 (light) and N-6 (dark), the five containers
 * at N-100/96/94/92/90 and N-4/10/12/17/22, the text at N-10 and N-90. That is the ladder M3
 * expects, so a card, the tab track and the page stay three levels apart without a shadow.
 *
 * The accent, the containers it is paired with and the second and third accents keep the hue of
 * the Spliit seed, so the app is green rather than grey: `primary` is the palette's emerald,
 * `secondaryContainer` is the selected pill, and the emerald container is the tile a monogram or
 * an empty-state icon sits on. The money green and red and the eight monogram colours are the
 * Spliit palette's own, set in `SpliitTheme` — people and groups stay colourful.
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
        primaryContainer = Color(0xFFA4F2D5),
        onPrimaryContainer = Color(0xFF00513E),
        secondary = Color(0xFF4C635A),
        onSecondary = Color(0xFFFFFFFF),
        // The emerald container, not a muted green-grey: this is the highlight of the tab track,
        // the selected menu row and the picked card, so it has to read as the accent's family.
        secondaryContainer = Color(0xFFA4F2D5),
        onSecondaryContainer = Color(0xFF00513E),
        tertiary = Color(0xFF406375),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFC3E8FE),
        onTertiaryContainer = Color(0xFF274B5D),
        // N-98 through N-90, and N-10 text: the neutral half of a Material scheme.
        background = Color(0xFFF9F9F9),
        onBackground = Color(0xFF1B1B1B),
        surface = Color(0xFFF9F9F9),
        onSurface = Color(0xFF1B1B1B),
        surfaceVariant = Color(0xFFE2E2E2),
        onSurfaceVariant = Color(0xFF474747),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F3F3),
        surfaceContainer = Color(0xFFEEEEEE),
        surfaceContainerHigh = Color(0xFFE8E8E8),
        surfaceContainerHighest = Color(0xFFE2E2E2),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        outline = Color(0xFF777777),
        outlineVariant = Color(0xFFC6C6C6),
        inverseSurface = Color(0xFF303030),
        inverseOnSurface = Color(0xFFF9F9F9),
        surfaceTint = AccentLight,
    )

    private val Dark = darkColorScheme(
        primary = SpliitPalette.AccentDark,
        onPrimary = Color(0xFF00281B),
        primaryContainer = Color(0xFF00513E),
        onPrimaryContainer = Color(0xFFA4F2D5),
        secondary = Color(0xFFB2CCC0),
        onSecondary = Color(0xFF22302B),
        secondaryContainer = Color(0xFF00513E),
        onSecondaryContainer = Color(0xFFA4F2D5),
        tertiary = Color(0xFFA7CCE1),
        onTertiary = Color(0xFF10262F),
        tertiaryContainer = Color(0xFF274B5D),
        onTertiaryContainer = Color(0xFFC3E8FE),
        // N-6 through N-22, and N-90 text.
        background = Color(0xFF131313),
        onBackground = Color(0xFFE2E2E2),
        surface = Color(0xFF131313),
        onSurface = Color(0xFFE2E2E2),
        surfaceVariant = Color(0xFF2A2A2A),
        onSurfaceVariant = Color(0xFFC6C6C6),
        surfaceContainerLowest = Color(0xFF0E0E0E),
        surfaceContainerLow = Color(0xFF1B1B1B),
        surfaceContainer = Color(0xFF1F1F1F),
        surfaceContainerHigh = Color(0xFF2A2A2A),
        surfaceContainerHighest = Color(0xFF353535),
        error = Color(0xFFFF8A9B),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF919191),
        outlineVariant = Color(0xFF474747),
        inverseSurface = Color(0xFFE2E2E2),
        inverseOnSurface = Color(0xFF303030),
        surfaceTint = SpliitPalette.AccentDark,
    )

    @Composable
    fun scheme(dark: Boolean = isSystemInDarkTheme()): ColorScheme = if (dark) Dark else Light
}
