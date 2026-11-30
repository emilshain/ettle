package io.github.emilshain.pank.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import io.github.emilshain.pank.R

/** The art above an empty state's title. */
sealed interface EmptyStateArt {
    /** The brand mark, for welcome and first-run — the places where naming the app is the point. */
    data object Logo : EmptyStateArt

    /** A glyph for what is missing: a search that matched nothing, a page with no rows. */
    data class Icon(val vector: ImageVector) : EmptyStateArt
}

/**
 * The screen with nothing on it.
 *
 * The illustration is the reference app's: one soft disc of the accent colour at six percent,
 * with the glyph inside it tinted at half strength, so the empty state reads as a quiet mark on
 * the page rather than a picture placed on it. The title follows the same idea — a medium-weight
 * line in the muted text colour, not the page's heading.
 *
 * Centred when it fits, scrollable when it doesn't: at the largest text sizes a title, a
 * description and a stack of buttons are taller than the screen, and an empty state whose only
 * action has fallen off the bottom is worse than no empty state at all.
 */
@Composable
fun EmptyState(
    art: EmptyStateArt,
    title: String,
    description: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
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
 * The mark in its disc, the way the reference app draws an empty page: a big soft circle of the
 * accent colour with the glyph sitting well inside it, at roughly half the disc's height.
 *
 * The wash is stronger than a literal six percent would be on this palette — over a near-black
 * background that wash is invisible, and a circle nobody can see is not an illustration, just a
 * floating glyph. The glyph stays at just over half strength so the title underneath is still
 * the sentence and the picture is still the mark.
 */
@Composable
private fun Artwork(art: EmptyStateArt) {
    val accent = MaterialTheme.colorScheme.primary
    val colors = MaterialTheme.colorScheme

    // The illustration is a little composition rather than one disc: a big softened square
    // turned on its side, a petal of the tertiary tone and a pill of the secondary one, all at
    // wash strength and overlapping, with the mark on its own disc in front so it never melts
    // into them. It is the same idea as the reference app's placeholders — shapes in the
    // page's own colours, not an icon in a circle.
    Box(
        modifier = Modifier.size(148.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset(x = 8.dp, y = 10.dp)
                .size(104.dp)
                .graphicsLayer { rotationZ = -14f }
                .clip(
                    RoundedCornerShape(
                        topStart = 52.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 52.dp,
                    ),
                )
                .background(colors.primary.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier
                .offset(x = 48.dp, y = (-38).dp)
                .size(46.dp)
                .graphicsLayer { rotationZ = 26f }
                .clip(
                    RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 4.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 24.dp,
                    ),
                )
                .background(colors.tertiary.copy(alpha = 0.16f)),
        )
        Box(
            modifier = Modifier
                .offset(x = (-52).dp, y = 36.dp)
                .size(width = 44.dp, height = 22.dp)
                .graphicsLayer { rotationZ = -18f }
                .clip(RoundedCornerShape(percent = 50))
                .background(colors.secondary.copy(alpha = 0.18f)),
        )

        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
        when (art) {
            // The brand mark belongs to the app, so it is drawn at full strength and larger
            // than a status glyph: the welcome page is the one place it is the illustration.
            EmptyStateArt.Logo -> Image(
                painter = painterResource(R.drawable.ic_mark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(accent),
                modifier = Modifier.size(48.dp),
            )

            is EmptyStateArt.Icon -> Icon(
                imageVector = art.vector,
                contentDescription = null,
                tint = accent.copy(alpha = 0.65f),
                modifier = Modifier.size(40.dp),
            )
        }
        }
    }
}
