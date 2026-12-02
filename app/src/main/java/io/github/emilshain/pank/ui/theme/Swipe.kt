package io.github.emilshain.pank.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * An action a row offers when it is swiped.
 *
 * [collapses] separates the two kinds. An action that takes the row with it — delete, or an
 * archive that leaves the list — needs the card to leave before it lands. A toggle — star,
 * archive to another section — keeps the row in the list, but not where it was: it leaves the
 * list by height and grows back in at its new place.
 */
data class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val containerColor: Color,
    val contentColor: Color,
    val collapses: Boolean = false,
    val onAction: () -> Unit,
)

/**
 * A row you can swipe either way, in the shape Gmail's list has: one edge is an action that
 * keeps the row, the other is an action that takes it.
 *
 * The physics are Material 3's own `SwipeToDismissBox` — the anchored draggable from the
 * Compose Material 3 swipe-to-dismiss sample, with its positional threshold, its velocity
 * hand-off and its settle to the nearest anchor — rather than a hand-rolled drag. That is the
 * part that makes a short flick and a long drag both feel like the same gesture: the list
 * decides at the same distance, and the row travels to its anchor on the framework's spring,
 * whether the thumb let go fast, slowly, or without moving at all.
 *
 * A swipe that is not decided comes back on that spring with nothing else happening. A swipe
 * that is decided first resets the box, so the row is not left parked at an edge, and then the
 * action lands.
 *
 * Two things can follow, and they leave the list differently:
 *
 * - An action that takes the row animates the card out first, with ArchiveTune's entrance run
 *   backwards — it shrinks to 94%, drops a little and fades — and the card comes back with that
 *   entrance if the row is still there afterwards.
 * - An action that keeps the row still moves it, to another section of the same list. A row
 *   cannot be in two places at once, so the list draws two of it for the length of the move: the
 *   copy it left behind, shrinking away where it stood, and the row itself, growing in where the
 *   action put it. That is the list's business, not this one's — a row is told its [presence],
 *   from 1 while it is at home in the list to 0 while it is not in it at all, and it draws itself
 *   at exactly that size. What the swipe uncovered — the pill with the action's icon — is inside
 *   the row, so it goes out with it rather than being left standing on its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSwipe(
    modifier: Modifier = Modifier,
    /** 1 while the row is at home in the list, 0 while it is not in it at all. */
    presence: Float = 1f,
    startToEnd: SwipeAction? = null,
    endToStart: SwipeAction? = null,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = rememberSwipeToDismissBoxState(
        // The sample's threshold, not a fraction of our own: the distance a swipe has to travel
        // before the list keeps it is the one Material settled on, so the gesture agrees with
        // every other swipe in the system.
        positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold,
    )

    // 1 while the card is settled in the list, 0 while it is on its way out or back. The card
    // is drawn from this rather than from an AnimatedVisibility so the exit and the entrance
    // run on the row's own layer, without the list taking a new measurement between them.
    val reveal = remember { Animatable(1f) }
    val revealOffset = with(LocalDensity.current) { RevealOffset.toPx() }

    SwipeToDismissBox(
        state = state,
        modifier = modifier.heightFraction { presence },
        enableDismissFromStartToEnd = startToEnd != null,
        enableDismissFromEndToStart = endToStart != null,
        backgroundContent = {
            run {
                // The action is chosen from where the card actually is, not from the box's
                // target. The box calls itself settled the instant a swipe is released and heads
                // back — the card is still a card's width away from home at that point — and
                // reading the target made the pill vanish under the moving card instead of
                // travelling back with it.
                val offset = runCatching { state.requireOffset() }.getOrDefault(0f)
                SwipeBackground(
                    action = when {
                        offset > 0f -> startToEnd
                        offset < 0f -> endToStart
                        else -> null
                    },
                    leading = offset > 0f,
                    // How far the card has actually travelled: the action grows behind it, so
                    // it is never wider than the card has uncovered.
                    offset = offset,
                )
            }
        },
        onDismiss = { value ->
            val action = when (value) {
                SwipeToDismissBoxValue.StartToEnd -> startToEnd
                SwipeToDismissBoxValue.EndToStart -> endToStart
                SwipeToDismissBoxValue.Settled -> null
            }
            if (action == null) {
                scope.launch { state.reset() }
                return@SwipeToDismissBox
            }

            scope.launch {
                if (action.collapses) {
                    // Out first: the card leaves before the list is told it is gone, so the
                    // change behind it never happens under a card that is still visible.
                    reveal.animateTo(0f, SpliitMotion.spatialDefault())
                    action.onAction()
                    // Back to the resting position before anything else: the box remembers the
                    // edge it was dragged to, and the next frame must not start from there.
                    state.reset()
                    reveal.snapTo(0f)
                    reveal.animateTo(1f, SpliitMotion.spatialDefault())
                } else {
                    // A swipe that keeps the row hands it over. The card is brought back into the
                    // list first — it was flung out of the frame, and a row that jumps home from
                    // off the edge reads as a glitch — and then the list is told. It draws the
                    // copy that is leaving while this row grows in where it landed; see
                    // [presence].
                    state.reset()
                    action.onAction()
                }
            }
        },
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                // A row leaves and arrives by shrinking as a card, not by being cut off from the
                // bottom: at every moment it is drawn at exactly the height the row is given, so
                // nothing is masked, and it shrinks towards its own top edge where the list is
                // closing up.
                val size = presence.coerceIn(0f, 1f)
                scaleX = size
                scaleY = size
                transformOrigin = TransformOrigin(0.5f, 0f)

                val value = reveal.value.coerceIn(0f, 1f)
                alpha = value
                val scale = RevealStartScale + (1f - RevealStartScale) * value
                scaleX *= scale
                scaleY *= scale
                // It rises into place on the way in, and drops away on the way out.
                translationY = (1f - value) * revealOffset
            },
        ) {
            content()
        }
    }
}

/**
 * A row at [fraction] of its own height.
 *
 * The content is measured at its real height and keeps it, and only the space the row takes in
 * the list changes, so a row on its way out takes the list's gap with it and the rows below close
 * up smoothly instead of jumping. The card drawn inside is scaled to the same fraction, so what
 * is in that space is the whole card shrunk, not the top of a card with the rest cut away.
 */
private fun Modifier.heightFraction(fraction: () -> Float): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        // A height has a floor, whatever the animation is doing: a row is never less than gone,
        // and never taller than itself.
        val height = (placeable.height * fraction().coerceIn(0f, 1f)).roundToInt()
        layout(placeable.width, height) { placeable.place(0, 0) }
    }

/**
 * What a swipe uncovers: one pill of the action's colour that grows out from the edge the card
 * is being taken from, as wide as the card has moved and no wider, at a fixed height and fully
 * round on every side — so the action reads as a shape emerging from under the card rather than
 * a panel the card slides over. Only the icon is in it: the gesture is already saying what it
 * does, and a word arriving halfway through a swipe is noise.
 *
 * At rest there is nothing: the pill has no width, and it is drawn only while a row is actually
 * being moved — no fade, so the first pixel of the swipe is already the action's own colour.
 *
 * The icon does not grow with the pill. It keeps [SwipeIconInset] from the edge the swipe comes
 * from, so it is either clear of that edge or wholly under the card, and only once the strip is
 * wide enough for the centre to be further in than that inset does it settle into the middle.
 */
@Composable
private fun SwipeBackground(
    action: SwipeAction?,
    leading: Boolean,
    offset: Float,
) {
    val revealed = with(LocalDensity.current) { abs(offset).toDp() }
    if (action == null || revealed <= 0.dp) return

    // The icon's distance from the swiped edge: the strip's own centre, but never closer to the
    // edge than the inset. Squeezed from either end, it is clamped rather than shrunk.
    val centred = (revealed - SwipeIconSize) / 2
    val inset = centred.coerceAtLeast(SwipeIconInset)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (leading) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .width(revealed)
                // The card's own height, whatever the card is: the action is the card's other
                // side, not a badge behind it.
                .fillMaxHeight()
                .clip(RoundedCornerShape(percent = 50))
                .background(action.containerColor),
        )
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = action.contentColor,
            modifier = Modifier
                .size(SwipeIconSize)
                .offset(x = if (leading) inset else -inset),
        )
    }
}

/** The glyph the action shows: one size, at rest and mid-swipe alike. */
private val SwipeIconSize = 22.dp

/** How far the glyph stays from the edge it comes in from, until the strip centres it. */
private val SwipeIconInset = 20.dp

/** How far the card travels while it appears or disappears. ArchiveTune's reveal offset. */
private val RevealOffset = 28.dp

/** The size the card starts and ends at: 94% of itself. ArchiveTune's reveal scale. */
private const val RevealStartScale = 0.94f
