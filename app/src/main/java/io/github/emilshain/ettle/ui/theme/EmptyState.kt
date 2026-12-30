package io.github.emilshain.ettle.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.R

/**
 * The shape the mark sits on, from the reference app's own set.
 *
 * One shape per kind of page, so a page with nothing yet, a page that failed and a page asking
 * a question do not all wear the same backdrop.
 */
enum class EmptyArtShape { SoftBurst, Flower, Sunny, Cookie9Sided, Cookie4Sided }

/** The art above an empty state's title. */
sealed interface EmptyStateArt {
    /** The brand mark, for welcome and first-run — the places where naming the app is the point. */
    data object Logo : EmptyStateArt

    /** A glyph for what is missing: a search that matched nothing, a page with no rows. */
    data class Icon(
        val vector: ImageVector,
        val shape: EmptyArtShape = EmptyArtShape.SoftBurst,
    ) : EmptyStateArt
}

/**
 * The screen with nothing on it.
 *
 * The illustration is the reference app's: one soft disc of the accent colour at six percent,
 * with the glyph inside it tinted at half strength, so the empty state reads as a quiet mark on
 * the page rather than a picture placed on it. The title follows the same idea — a medium-weight
 * line in the muted text colour, not the page's heading.
 *
 * The page does not scroll. An empty page is a page with nothing to move through, and a drag
 * that shifted it made the screen look like a list that had failed to load; it stays still, with
 * the art, the sentence and the one action centred where they landed.
 */
@Composable
fun EmptyState(
    art: EmptyStateArt,
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Artwork(art)

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
                if (description != null) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp),
                    )
                }
            }

            Box(modifier = Modifier.padding(top = 4.dp)) { actions() }
        }
    }
}

/**
 * The mark in the reference app's background shape: one Material expressive shape — a soft
 * burst — filled with the accent at wash strength, with the glyph sitting inside it at roughly
 * half its height. A single shape, not a pile of them: it is the mark's backdrop, and anything
 * more would compete with the glyph rather than hold it.
 *
 * The wash is stronger than a literal six percent would be on this palette — over a near-black
 * background that wash is invisible, and a shape nobody can see is not an illustration, just a
 * floating glyph. The glyph stays at just over half strength so the title underneath is still
 * the sentence and the picture is still the mark.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Artwork(art: EmptyStateArt) {
    val accent = MaterialTheme.colorScheme.primary
    // The brand mark is the transparent artwork (docs/art/ettle_alpha.svg), so it is drawn as itself,
    // tinted: no backdrop shape. The glyphs that stand for something missing keep theirs, since
    // it is the shape that says which kind of page this is.
    if (art is EmptyStateArt.Logo) {
        Image(
            painter = painterResource(R.drawable.ic_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(accent),
            modifier = Modifier.size(96.dp),
        )
        return
    }

    // Only a glyph reaches this point, so its shape and its mark are all there is to draw.
    art as EmptyStateArt.Icon
    val shape = when (art.shape) {
        EmptyArtShape.SoftBurst -> MaterialShapes.SoftBurst
        EmptyArtShape.Flower -> MaterialShapes.Flower
        EmptyArtShape.Sunny -> MaterialShapes.Sunny
        EmptyArtShape.Cookie9Sided -> MaterialShapes.Cookie9Sided
        EmptyArtShape.Cookie4Sided -> MaterialShapes.Cookie4Sided
    }

    Box(
        modifier = Modifier
            .size(104.dp)
            .background(accent.copy(alpha = 0.14f), shape.toShape()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = art.vector,
            contentDescription = null,
            tint = accent.copy(alpha = 0.65f),
            modifier = Modifier.size(40.dp),
        )
    }
}
