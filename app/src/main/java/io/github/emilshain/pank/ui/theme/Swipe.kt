package io.github.emilshain.pank.ui.theme

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * An action a row offers when it is swiped.
 *
 * [collapses] separates the two kinds. A delete takes the row with it, so once the row is out of
 * the way the action shrinks to nothing. A toggle — star, archive — leaves the row in the list, so
 * the row springs back instead.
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
 * Material 3 Expressive's swipe, the one the Clock app uses.
 *
 * Nothing is drawn behind the row at rest — the page's own background shows through — so a card
 * is a card and not a card inside a tinted slot. Swiping opens a gap between the row and its edge,
 * and the colour fills exactly that gap: it starts as a sliver behind the icon and widens with the
 * thumb, which is why the action feels attached to the gesture rather than revealed by it.
 *
 * The drag position is a plain float rather than an `Animatable` that every drag delta snaps in a
 * new coroutine — that is what used to leave the row parked halfway: two coroutines animating the
 * same value, each cancelling the other, and a gesture that ended while one of them was still
 * running. Now the drag writes the value directly, the settle is the only animation, and the
 * gesture is disabled for its duration, so there is exactly one thing moving the row at a time.
 */
@Composable
fun ExpressiveSwipe(
    modifier: Modifier = Modifier,
    startToEnd: SwipeAction? = null,
    endToStart: SwipeAction? = null,
    /**
     * Called while a swipe the list has to re-place is on its way to its new section, so the
     * list can hold its own placement animation back: two animations of the same axis would
     * cancel each other out rather than add up.
     */
    onSlideStart: () -> Unit = {},
    onSlideEnd: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableFloatStateOf(0f) }
    var shrink by remember { mutableFloatStateOf(0f) }
    // Where this row sits in the window, so its trip to another section can be animated here.
    var topY by remember { mutableFloatStateOf(0f) }
    // How far the row still has to travel vertically to reach the place the list gave it.
    var lift by remember { mutableFloatStateOf(0f) }
    // Completed by the first layout that moves this row, while a toggle is on its way home.
    var awaitingMove by remember { mutableStateOf<CompletableDeferred<Float>?>(null) }
    // How much of the action panel is still there. A delete closes it to nothing; a toggle
    // leaves it at its width and springs the row back.
    var panelOpen by remember { mutableFloatStateOf(1f) }
    // True from the moment a gesture is decided until the row has finished moving: drags and a
    // second gesture are ignored meanwhile, so nothing can race the animation.
    var settling by remember { mutableStateOf(false) }
    // The speed a drag needs to be a flick, in the person's own pixels-per-second: a
    // dp-based threshold so a dense screen does not ask for a harder swipe than a coarse one.
    val flickVelocity = with(LocalDensity.current) { FLICK_VELOCITY.toPx() }

    suspend fun glideTo(target: Float, spec: androidx.compose.animation.core.FiniteAnimationSpec<Float>) {
        animate(initialValue = offset, targetValue = target, animationSpec = spec) { value, _ ->
            offset = value
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { width = it.width.toFloat() }
            .onGloballyPositioned { coordinates ->
                val y = coordinates.positionInWindow().y
                val waiting = awaitingMove
                // Only a real move answers the wait: a relayout that leaves the row where it
                // was has nothing to animate, and completing on it would animate nothing.
                if (waiting != null && !waiting.isCompleted && abs(y - topY) > 0.5f) {
                    waiting.complete(y)
                }
                topY = y
            }
            .graphicsLayer {
                scaleY = 1f - shrink
                translationY = lift
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            },
    ) {
        val trailingReveal = (-offset).coerceAtLeast(0f)
        val leadingReveal = offset.coerceAtLeast(0f)

        if (endToStart != null && trailingReveal > 0f) {
            ActionPanel(endToStart, trailingReveal * panelOpen, Alignment.CenterEnd)
        }
        if (startToEnd != null && leadingReveal > 0f) {
            ActionPanel(startToEnd, leadingReveal * panelOpen, Alignment.CenterStart)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offset.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !settling,
                    state = rememberDraggableState { delta ->
                        offset = (offset + delta).coerceIn(-width, width)
                    },
                    onDragStopped = { velocity ->
                        if (settling) return@draggable
                        // A drag that is let go slowly has to carry the card nearly all the
                        // way before it counts as a decision; a flick is a decision already,
                        // so it only has to set the row moving in the right direction. Anything
                        // short of either is the row going back where it came from.
                        val commitDistance = width * COMMIT_FRACTION
                        val flickDistance = width * FLICK_FRACTION
                        val action: Pair<SwipeAction, Int>? = when {
                            startToEnd != null && (offset > commitDistance ||
                                (offset > flickDistance && velocity > flickVelocity)) ->
                                startToEnd to 1

                            endToStart != null && (offset < -commitDistance ||
                                (offset < -flickDistance && velocity < -flickVelocity)) ->
                                endToStart to -1

                            else -> null
                        }
                        settling = true
                        scope.launch {
                            try {
                                if (action == null) {
                                    glideTo(0f, SpliitMotion.snappy())
                                    return@launch
                                }
                                val (chosen, direction) = action
                                if (chosen.collapses) {
                                    // One motion, not a glide and then a collapse: the row leaves,
                                    // the panel closes behind it and the gap it leaves closes too,
                                    // all on the same spring. Sequencing them made the swipe stop
                                    // at the edge before the row folded away. The action itself
                                    // waits until the row has finished leaving the screen: a
                                    // swipe acts when it has been made, not while it is still
                                    // being drawn.
                                    coroutineScope {
                                        launch { glideTo(direction * width, SpliitMotion.spatialFast()) }
                                        launch {
                                            animate(
                                                initialValue = 1f,
                                                targetValue = 0f,
                                                animationSpec = SpliitMotion.spatialFast(),
                                            ) { value, _ -> panelOpen = value }
                                        }
                                        launch {
                                            animate(
                                                initialValue = 0f,
                                                targetValue = 1f,
                                                animationSpec = SpliitMotion.spatialFast(),
                                            ) { value, _ -> shrink = value }
                                        }
                                    }
                                    chosen.onAction()
                                } else {
                                    // A toggle leaves the row in the list. Two motions, and both
                                    // are the person's swipe finishing rather than it stopping
                                    // where their thumb did.
                                    //
                                    // First the row travels the rest of the way to the edge and
                                    // the panel closes behind it: a swipe that was meant is
                                    // carried to the end, with the action's icon gone rather
                                    // than sitting half revealed.
                                    coroutineScope {
                                        launch { glideTo(direction * width, SpliitMotion.spatialFast()) }
                                        launch {
                                            animate(
                                                initialValue = 1f,
                                                targetValue = 0f,
                                                animationSpec = SpliitMotion.spatialFast(),
                                            ) { value, _ -> panelOpen = value }
                                        }
                                    }
                                    // Then it comes home while the list moves it to its section.
                                    // Both axes are animated below, in one coroutine, on one
                                    // spring: the row cannot arrive sideways first, and the list
                                    // is asked to leave the vertical to this row, so nothing
                                    // cancels the other out. The row is past the edge for the
                                    // wait, so nothing of it is on screen until it comes back.
                                    val from = topY
                                    val moved = CompletableDeferred<Float>()
                                    awaitingMove = moved
                                    onSlideStart()
                                    try {
                                        chosen.onAction()
                                        val to = withTimeoutOrNull(MOVE_WAIT_MS) { moved.await() }
                                        if (to != null) lift = from - to
                                        coroutineScope {
                                            launch { glideTo(0f, SpliitMotion.spatialDefault()) }
                                            launch {
                                                animate(
                                                    initialValue = lift,
                                                    targetValue = 0f,
                                                    animationSpec = SpliitMotion.spatialDefault(),
                                                ) { value, _ -> lift = value }
                                            }
                                        }
                                    } finally {
                                        awaitingMove = null
                                        onSlideEnd()
                                        // The panel is ready for the next swipe again; at rest
                                        // there is no gap for it to fill, so nothing shows.
                                        panelOpen = 1f
                                        lift = 0f
                                    }
                                }
                            } finally {
                                // Never leave the row settled at a half position, whatever happened.
                                offset = 0f
                                settling = false
                            }
                        }
                    },
                ),
        ) {
            content()
        }
    }
}

/** The colour of a swipe, as wide as the gap the row has opened and as tall as the row. */
@Composable
private fun BoxScope.ActionPanel(
    action: SwipeAction,
    reveal: Float,
    edge: Alignment,
) {
    val revealWidth = with(LocalDensity.current) { reveal.toDp() }
    // Inside a lazy item the height is unbounded, so a fillMaxHeight panel measured only its
    // icon and sat short of the card. Matching the parent's measured size gives it the card's
    // own height, growing out of the edge the row slid away from.
    Box(modifier = Modifier.matchParentSize(), contentAlignment = edge) {
        Box(
            modifier = Modifier
                .width(revealWidth)
                .fillMaxHeight()
                .clip(PanelShape)
                .background(action.containerColor),
            contentAlignment = if (edge == Alignment.CenterEnd) {
                Alignment.CenterEnd
            } else {
                Alignment.CenterStart
            },
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                modifier = Modifier.padding(horizontal = 22.dp).size(22.dp),
                tint = action.contentColor,
            )
        }
    }
}

/**
 * How long a toggle waits for the list to give it its new place before it simply comes home.
 * A read of the groups is a file read, so the answer is usually a frame or two; the wait only
 * runs while the row is past the edge and out of sight.
 */
private const val MOVE_WAIT_MS = 250L

/** How far a slow drag must travel before it is taken as a swipe: nearly the whole row. */
private const val COMMIT_FRACTION = 0.8f

/**
 * A flick decides for the person. The row still has to have moved a little in the direction of
 * the flick, so a release that barely moved is not read as a swipe in a direction it chose.
 */
private const val FLICK_FRACTION = 0.15f

/**
 * Dp per second at which a drag counts as a flick rather than a drag. Fast enough that a
 * considered swipe has to travel the distance above, slow enough that a flick does not need a
 * second attempt.
 */
private val FLICK_VELOCITY = 600.dp

/**
 * The panel is a pill: fully round on every side, whatever corner the card beside it happens to
 * have. It is a container of its own rather than a continuation of the row's shape, and the round
 * ends read as a button under the thumb instead of a sliver of tinted card.
 */
private val PanelShape = RoundedCornerShape(percent = 50)
