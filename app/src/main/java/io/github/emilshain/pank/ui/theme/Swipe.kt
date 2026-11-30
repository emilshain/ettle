package io.github.emilshain.pank.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * An action a row offers when it is swiped.
 *
 * [collapses] separates the two kinds. An action that takes the row with it — delete, or an
 * archive that leaves the list — needs the card to leave before it lands. A toggle — star,
 * archive to another section — leaves the row in the list, so the card comes back instead.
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
 * action lands. An action that takes the row animates the card out first, with ArchiveTune's
 * entrance run backwards — it shrinks to 94%, drops a little and fades — and the card comes
 * back with that entrance if the row is still there afterwards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSwipe(
    modifier: Modifier = Modifier,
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
        modifier = modifier,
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
                }
                action.onAction()
                // Back to the resting position before anything else: the box remembers the
                // edge it was dragged to, and the next frame must not start from there.
                state.reset()
                if (action.collapses) {
                    reveal.snapTo(0f)
                    reveal.animateTo(1f, SpliitMotion.spatialDefault())
                }
            }
        },
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val value = reveal.value.coerceIn(0f, 1f)
                alpha = value
                val scale = RevealStartScale + (1f - RevealStartScale) * value
                scaleX = scale
                scaleY = scale
                // It rises into place on the way in, and drops away on the way out.
                translationY = (1f - value) * revealOffset
            },
        ) {
            content()
        }
    }
}

/**
 * What a swipe uncovers: one pill of the action's colour that grows out from the edge the card
 * is being taken from, as wide as the card has moved and no wider, at a fixed height and fully
 * round on every side — so the action reads as a shape emerging from under the card rather than
 * a panel the card slides over. Only the icon is in it: the gesture is already saying what it
 * does, and a word arriving halfway through a swipe is noise.
 *
 * At rest there is nothing: the pill has no width, and its colour fades out with it, so the list
 * keeps its own background until a row is actually being moved.
 */
@Composable
private fun SwipeBackground(
    action: SwipeAction?,
    leading: Boolean,
    offset: Float,
) {
    val container by animateColorAsState(
        targetValue = action?.containerColor ?: Color.Transparent,
        animationSpec = SpliitMotion.effectsDefault(),
        label = "swipe background",
    )
    val revealed = with(LocalDensity.current) { abs(offset).toDp() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (leading) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        if (action != null && revealed > 0.dp) {
            Box(
                modifier = Modifier
                    .width(revealed)
                    // The card's own height, whatever the card is: the action is the card's
                    // other side, not a badge behind it.
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = action.contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** How far the card travels while it appears or disappears. ArchiveTune's reveal offset. */
private val RevealOffset = 28.dp

/** The size the card starts and ends at: 94% of itself. ArchiveTune's reveal scale. */
private const val RevealStartScale = 0.94f
