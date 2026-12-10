package io.github.emilshain.ettle.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow

/**
 * How this app moves.
 *
 * Taken from Material 3 Expressive, whose motion is spring-based rather than timed: a spring
 * carries its velocity into whatever the user does next, so a tab switch interrupted halfway
 * bends into the new direction instead of restarting. That is also how SwiftUI animates — the
 * reference app's `.snappy` and `.smooth` are springs — so the two themes agree on the shape of
 * the motion even though the numbers here come from Google's tokens.
 *
 * The scheme splits in two, which is the part that matters:
 *
 * - **Spatial** specs move, size and reshape things. A damping ratio below 1 lets them overshoot
 *   slightly — the "expressive" part — and is what makes a card land rather than arrive.
 * - **Effects** specs fade and tint. Overshoot here would read as a flicker, so they are
 *   critically damped: fast, smooth, no bounce.
 *
 * The values sit between Material's expressive preset (damping 0.6, stiffness 700) and SwiftUI's
 * snappy spring (damping ~0.85, stiffness ~500): 0.78 at 420f is alive at arm's length without
 * looking like a toy. Raise the damping to calm the whole app down; lower it to make it playful.
 */
object SpliitMotion {

    /**
     * When true, every spec below collapses to [snap]: the same states, reached in one frame.
     *
     * The "Reduce motion" switch in the app's settings, which is what this is modelled on. It is a
     * process-wide flag rather than a composition local because a spec is built in a dozen
     * places that are not composables (an `AnimatedVisibility`'s enter and exit, a lazy list's
     * placement spec, a swipe's settle) and threading a parameter through all of them would make
     * every screen know about a setting that is about the phone, not about its content.
     *
     * The app root sets it before the screens compose, so a toggle takes effect on the next
     * animation started — a push, a menu, a row leaving. Motion already in flight finishes on
     * the spec it began with, which is the right way round: a half-slid page must not jump.
     */
    @Volatile
    var reduced: Boolean = false
        private set

    fun setReduced(value: Boolean) {
        reduced = value
    }

    /** Position, size and shape. Partly covering the screen: sheets, tab content, bars. */
    fun <T> spatialDefault(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = 0.78f, stiffness = 420f)

    /** Small things reacting to a touch: a pressed control, a checkbox, a slice of a bar. */
    fun <T> spatialFast(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = 0.80f, stiffness = 900f)

    /**
     * A size changing — a row's height as it leaves or arrives.
     *
     * [spatialFast]'s speed, critically damped, because a size has a floor. A spring at 0.8
     * damping undershoots the target it is heading for, and a height heading for nothing goes
     * *below* nothing: Compose throws on a negative size, so a row shrinking out on
     * [spatialFast] could take the app down with it. Growing back, the same overshoot makes a row
     * briefly taller than its own content. Damping 1 is the only ratio a length may use.
     */
    fun <T> resize(): FiniteAnimationSpec<T> = swiftSpring(response = 0.26f, dampingRatio = 1f)

    /** Whole screens arriving or leaving. Slower, and a touch more bounce is visible on the way. */
    fun <T> spatialSlow(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = 0.74f, stiffness = 260f)

    /**
     * A control answering a finger: the dip of a card or a button under a press.
     *
     * A half-second response — the SwiftUI presets below — settles too late to be believed as a
     * press: a finger is down for a fraction of that, and a control that dips after it was let go
     * reads as lag. 0.2s to look settled, and felt rather than watched.
     */
    fun <T> press(): FiniteAnimationSpec<T> = swiftSpring(response = 0.2f, dampingRatio = 0.9f)

    /**
     * A whole surface fading in: the search page arriving over the group.
     *
     * [effectsDefault] is the spec for a chip's tint or a line of text appearing, and on a page it
     * is over before the eye has registered it — the screen looks like it was always there rather
     * than arriving. This is the same critically damped curve with a 0.36s response behind it, so
     * a page takes about as long to come up as one takes to slide in.
     */
    fun <T> reveal(): FiniteAnimationSpec<T> = swiftSpring(response = 0.36f, dampingRatio = 1f)

    /** Colour and opacity. No overshoot: a fading surface that bounces looks like a glitch. */
    fun <T> effectsDefault(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f)

    /** The same, for things that must be gone before the user notices they were there. */
    fun <T> effectsFast(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3800f)

    /**
     * How many rows one action may take away before the list stops animating them one by one.
     *
     * A lazy list animates a row that leaves, and a row that moves, by keeping the old and the new
     * placement of every affected row alive at once. That is cheap for a row or two and grows with
     * the square of the change for a large one: deleting thirty expenses put sixty rows' worth of
     * animation on the frame clock for half a second, which on a phone with a few hundred rows is
     * where the list stuttered and, in the worst case, where the page was lost. Past this many
     * rows the change is instead a single movement of the page — see [bulkSettle] — and the rows
     * themselves take their new places at once.
     */
    const val BULK_ROWS = 8

    /**
     * The fade a bulk change comes back on: the page dips and settles as one layer.
     *
     * One alpha on one layer, rather than a hundred springs on a hundred rows. Reduced motion and
     * an over-large change both collapse it to nothing, so the cheapest possible path is also the
     * one that is taken when the list is at its most expensive to draw.
     */
    fun bulkSettle(): FiniteAnimationSpec<Float> =
        if (reduced) snap() else swiftSpring(response = 0.32f, dampingRatio = 1f)

    /**
     * Material's "emphasized" curves, for the few places a duration is the right tool — a
     * screen-wide content swap, where three things have to line up and a spring each would
     * arrive at slightly different moments.
     */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /**
     * How far the page behind a push gives way: a third of its width, the distance iOS moves
     * the outgoing view controller. That is what makes a push read as depth rather than as a
     * curtain over the old page; the arriving page is the one that crosses the whole screen.
     */
    const val PageParallax = 0.3f

    const val SHORT_MILLIS = 150
    const val MEDIUM_MILLIS = 250
    const val LONG_MILLIS = 400

    /**
     * The spring a whole page moves on.
     *
     * A push is the system's own transition, and iOS makes it in 0.35 s: the arriving page
     * crosses the screen while the one behind it gives up [PageParallax] of its width. A
     * critically damped spring with a 0.24 s response is 90% of the way there at 0.15 s and
     * within a pixel at 0.35 s — the same movement, with the spring's advantage that it carries
     * the velocity of an interrupted gesture rather than restarting from a keyframe.
     *
     * It is not a rounded 0.34: a spring finishes when it is within a pixel of its target, and a
     * pixel of a full-width slide is 99.9%, not 99%. At a 0.34 s response that last pixel took
     * until 0.50 s, and the measured back transition on an API 34 emulator ran 0.47–0.51 s — half
     * again as long as iOS, with a few pixels crawling at the end that read as a slow page. The
     * response is set so the whole movement, tail included, ends where iOS ends.
     *
     * This used to be `smooth()` (SwiftUI's 0.5 response), which took ~0.53 s to settle.
     * Every page transition in the app uses this one spring, including the parts of a push that
     * are not the slide itself (the group page rising into its header's strip), so nothing in
     * one transition can arrive on a different curve from the rest of it.
     *
     * It stays critically damped, and a spring rather than a duration, on purpose:
     *
     * - Damping 1 removes the overshoot [spatialSlow] has. Overshoot is what makes a card land;
     *   on a whole screen it is a page that travels past its edge, shows a strip of background,
     *   and comes back — a bounce, not a push, and with a second page moving at the same time it
     *   reads as the two depths flickering.
     * - A spring animates from the frame clock, so it runs the same whether or not the system
     *   animation scale is touched; a timed tween is the first thing to disappear when it is,
     *   and a push that does not move at all reads as broken rather than fast.
     *
     * The outgoing page travels a third of the distance, as iOS's does, so the page arriving is
     * the one that lands.
     */
    fun <T> pageSlide(): FiniteAnimationSpec<T> = swiftSpring(response = 0.24f, dampingRatio = 1f)

    /** The incoming page of a push (or of a pop, mirrored). */
    fun pageEnter(forward: Boolean): EnterTransition = slideInHorizontally(
        animationSpec = pageSlide(),
    ) { width -> if (forward) width else (-width * PageParallax).toInt() }

    /**
     * A whole push or pop, as one transition, with the two pages in the right order.
     *
     * [ContentTransform.targetContentZIndex] is the only thing that can order them: AnimatedContent
     * wraps every page in a layer of its own and sets the stacking there, so a `Modifier.zIndex`
     * written inside a page is a child of that layer and has nothing beside it to be ordered
     * against. What it does by default is put the *target* on top, whichever page that is — and
     * on a pop the target is the page being uncovered, so the page you are leaving slips behind
     * the one it should be sliding over.
     *
     * A push therefore lifts the arriving page; a pop drops it, leaving the page being dismissed
     * where it belongs, on top.
     */
    fun pageTransform(forward: Boolean): ContentTransform = ContentTransform(
        targetContentEnter = pageEnter(forward),
        initialContentExit = pageExit(forward),
        targetContentZIndex = if (forward) 1f else -1f,
    )

    /**
     * The nav host's own pop.
     *
     * A nav host transition is an [EnterTransition] and an [ExitTransition], not a
     * [ContentTransform], so it cannot say which of the two pages is on top — and its default is
     * the same wrong one. Its pages therefore must not overlap: the page being left travels the
     * full width while the page below travels the same distance the other way, so the two edges
     * meet on every frame and neither is ever drawn over the other. A push keeps the parallax,
     * where the page arriving is the one that should be on top anyway.
     */
    fun hostPopEnter(): EnterTransition = slideInHorizontally(
        animationSpec = pageSlide(),
    ) { width -> -width }

    /**
     * The page being left behind. It moves a quarter of the way, so the two pages keep their
     * relative depth without the outgoing screen competing with the incoming one.
     */
    fun pageExit(forward: Boolean): ExitTransition = slideOutHorizontally(
        animationSpec = pageSlide(),
    ) { width -> if (forward) (-width * PageParallax).toInt() else width }

    // SwiftUI's spring presets.
    //
    // SwiftUI names its springs by feel — `.snappy`, `.bouncy`, `.smooth` — and each is a
    // response-and-damping pair rather than a stiffness. A response is the period of the
    // undamped spring in seconds, which for a unit mass is k = (2π / response)²; damping is the
    // ratio SwiftUI exposes directly. Expressing the presets that way keeps the numbers here
    // readable next to a SwiftUI view, and lets a spec be ported by copying its two numbers.

    /** SwiftUI's `.snappy`: quick, a hair of overshoot at most. Menus and presses. */
    fun <T> snappy(): FiniteAnimationSpec<T> = swiftSpring(response = 0.5f, dampingRatio = 0.85f)

    /** SwiftUI's `.bouncy`: slower, visibly elastic. For things that should feel thrown. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = swiftSpring(response = 0.55f, dampingRatio = 0.7f)

    /**
     * A drop landing in its place: [snappy]'s speed with no overshoot at all.
     *
     * A card that has been let go is already where the finger left it; what is left to animate
     * is the part of a slot it has not reached. On [snappy] that last part can pass the slot and
     * come back, which reads as a wobble exactly when the user is watching the card land. Damping
     * 1 means it stops in its slot; the shorter response keeps the landing from looking like a
     * slow creep.
     */
    fun <T> settle(): FiniteAnimationSpec<T> = swiftSpring(response = 0.3f, dampingRatio = 1f)

    /** SwiftUI's `.smooth`: no overshoot. Fades and anything that must not wobble. */
    fun <T> smooth(): FiniteAnimationSpec<T> = swiftSpring(response = 0.5f, dampingRatio = 1f)

    /** A spring written the way SwiftUI writes one: `.spring(response: 0.4, dampingFraction: 0.8)`. */
    fun <T> swiftSpring(response: Float, dampingRatio: Float): FiniteAnimationSpec<T> {
        if (reduced) return snap()
        val stiffness = (2.0 * PI / response).pow(2.0).toFloat()
        return spring(dampingRatio = dampingRatio, stiffness = stiffness)
    }
}

/**
 * SwiftUI's `.scaleEffect(isPressed ? 0.96 : 1)`, which Compose has no button style for, on the
 * press spring rather than the menu one: a control has to answer the finger while it is still
 * down. Keeping it on a spring means releasing halfway springs back smoothly instead of snapping
 * to a keyframe.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = SpliitMotion.press(),
        label = "press scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Corner radii, rounded up from Material's defaults.
 *
 * Expressive leans on generous, almost pill-like corners for anything the user touches, and
 * keeps the tighter ones for dense content. Only the roles Material components read are set
 * here; the hand-drawn surfaces in the screens use their own radii.
 */
object SpliitShapes {
    val Material = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
}
