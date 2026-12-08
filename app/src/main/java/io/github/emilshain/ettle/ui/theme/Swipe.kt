package io.github.emilshain.ettle.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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

/** Which edge a row was swiped from: the side the action it left behind sits on. */
enum class SwipeSide { StartToEnd, EndToStart }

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
 * - An action that keeps the row still moves it, to another section of the same list. By the
 *   time the gesture is decided the card is already out of the frame, and what is left of the row
 *   is the panel the action uncovered. The list draws two rows for the length of the move: a copy
 *   holding that panel, where the row stood, giving up its height, and the row itself at its new
 *   place, growing back as a card. Neither is scaled — a row changes height and only height, at
 *   the width it already had. That is the list's business, not this one's: a row is told its
 *   [presence], from 1 while it is at home in the list to 0 while it is not in it at all.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSwipe(
    modifier: Modifier = Modifier,
    /** 1 while the row is at home in the list, 0 while it is not in it at all. */
    presence: Float = 1f,
    /**
     * The side a swipe came from, for the copy a handover draws of a row whose card has already
     * left the frame: it is drawn as the panel that swipe uncovered, and nothing else.
     */
    panelOnly: SwipeSide? = null,
    startToEnd: SwipeAction? = null,
    endToStart: SwipeAction? = null,
    content: @Composable () -> Unit,
) {
    val panelSide = panelOnly
    if (panelSide != null) {
        // A row whose card has already left the frame. What is left of it is the panel the action
        // uncovered, holding the row open; the card is still composed, because it is what gives
        // the row its height, but there is nothing to see of it. The panel takes the row's own
        // size rather than the largest size it is offered — it is the back of this card, no
        // taller and no wider.
        Box(modifier = modifier) {
            Box(modifier = Modifier.graphicsLayer { alpha = 0f }) { content() }
            SwipePanel(
                action = if (panelSide == SwipeSide.StartToEnd) startToEnd else endToStart,
                modifier = Modifier.matchParentSize(),
            )
        }
        return
    }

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

    // A swipe that keeps the row takes the card off it so the panel can show, and hands the row
    // to the list, which draws it by height at its new place. That copy is this same row — it
    // keeps its key on the way, and with it this state — so the card has to be put back as soon
    // as the list says the row is arriving; otherwise it stayed at nothing and left a card-sized
    // hole where it landed.
    LaunchedEffect(presence) {
        if (presence < 1f && reveal.value < 1f) reveal.snapTo(1f)
    }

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
                    action.onAction()
                    // Back to the resting position before anything else: the box remembers the
                    // edge it was dragged to, and the next frame must not start from there.
                    state.reset()
                    reveal.snapTo(0f)
                    reveal.animateTo(1f, SpliitMotion.spatialDefault())
                } else {
                    // A swipe that keeps the row hands it over. Nothing about the card is
                    // animated: it is already out of the frame, and what is on screen is the panel
                    // the action uncovered. The list is told straight away — it puts a copy of
                    // this row, panel and all, where the row stood, and the row itself, now
                    // hidden, at its new place.
                    //
                    // The card is taken off the row first and the box put back to rest second:
                    // putting the box back drags its card to the middle of the row, and for the
                    // frame or two before the list takes this row away that is a whole card
                    // landing on top of the panel.
                    reveal.snapTo(0f)
                    action.onAction()
                    state.snapTo(SwipeToDismissBoxValue.Settled)
                }
            }
        },
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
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
 * The panel a completed swipe leaves: the action's tone across the whole row, its glyph in the
 * middle — the row as it stands with its card gone off the edge.
 */
@Composable
private fun SwipePanel(action: SwipeAction?, modifier: Modifier = Modifier) {
    if (action == null) return
    // The panel is a shape, not a window: when the row it holds open shrinks, the glyph is cut
    // off by the panel's edge rather than hanging out of it.
    Box(
        modifier = modifier.drawWithContent {
            clipRect { this@drawWithContent.drawContent() }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(percent = 50))
                .background(action.containerColor),
        )
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = action.contentColor,
            // Grown to its own size before anything the panel has to offer: a thin panel would
            // otherwise constrain the glyph down with it, and the action's mark would shrink into
            // a dot as the row closed. It is measured whole and the panel's edge cuts it off, so
            // the glyph is masked out by the row rather than shrunk with it.
            modifier = Modifier
                .wrapContentHeight(align = Alignment.CenterVertically, unbounded = true)
                .size(SwipeIconSize),
        )
    }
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
