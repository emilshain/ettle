package io.github.emilshain.pank.ui.theme

/**
 * The two things the app draws as a translucent role rather than an opaque one.
 *
 * Material 3 expressive states a picked row with a tint of the accent laid over the surface it
 * already sits on, not with a container of its own: the card keeps its tone and reads as lit,
 * and every word on it keeps the ink it was measured with. An icon's tile works the same way —
 * its own colour at low strength, so the glyph and the tile are one colour at two depths.
 *
 * Both are the role's own value at an alpha, so no colour is invented: lighten one and the tint
 * follows the palette.
 */
object SpliitTranslucency {

    /** A picked card in the groups list or the expenses list. */
    const val Selection = 0.14f

    /** The tile an icon sits in, in the expense list. */
    const val IconTile = 0.14f
}
