package io.github.emilshain.ettle.ui.expenses

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.domain.Failures
import io.github.emilshain.ettle.domain.ReceiptDownloads
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.pressScale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * The receipts an expense carries, as the photographs themselves.
 *
 * The tiles wrap onto a new row when they run out of width, so a long strip of receipts stays
 * on the page instead of running off its edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptStrip(
    documents: List<ExpenseDocument>,
    onOpen: (ExpenseDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        documents.forEach { document ->
            ReceiptTile(document = document, onClick = { onOpen(document) })
        }
    }
}

/**
 * How far a receipt may be zoomed in, and how far double-tap zooms.
 *
 * Four times the screen size is enough to read the smallest print on a receipt photo, and
 * past it the picture only gets soft, so the pinch stops there. Double-tap goes to half of
 * that, which lands on the part the reader tapped without losing the whole page.
 */
private const val MaxReceiptZoom = 4f
private const val DoubleTapReceiptZoom = 2f

/** The zoom at which the card corners are fully square. */
private const val SquareCornersZoom = 1.5f

/**
 * All the receipts of one expense, opened to read.
 *
 * The photograph sits in the same rounded card it used before zoom existed. A swipe left
 * or right shows the photograph next to it. Pinch to zoom, drag to pan when zoomed, and
 * double-tap to zoom in or out. All motion runs on the app springs, the Material 3
 * expressive motion. As the pinch passes 1.5 times, the card corners go square, so a zoomed
 * photograph meets the screen edge straight instead of leaving a rounded gap behind it.
 */
@Composable
fun ReceiptPreview(documents: List<ExpenseDocument>, initialIndex: Int, onDismiss: () -> Unit) {
    if (documents.isEmpty()) return
    val start = initialIndex.coerceIn(0, documents.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { documents.size }
    // How far the photo has been pulled down. It dims the surface under the photograph as
    // it moves, which is what makes a drag feel like it is taking the page away.
    var pull by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    // The photo being written and the one just written, by id: the reader can turn the page
    // while a download runs, and each card must show its own state rather than the last one's.
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var savedId by remember { mutableStateOf<String?>(null) }
    var waitingForPermission by remember { mutableStateOf<ExpenseDocument?>(null) }

    // Downloading is silent until it starts: the button turns into a spinner, then a tick,
    // and a snackbar says where the file went. That is the shape every Material app uses for
    // an action that leaves the app: the change is on the control the finger touched.
    fun download(document: ExpenseDocument) {
        if (downloadingId != null) return
        scope.launch {
            downloadingId = document.id
            savedId = null
            try {
                ReceiptDownloads.save(context, document.url)
            } catch (error: CancellationException) {
                downloadingId = null
                throw error
            } catch (error: Exception) {
                // The spinner stops before the message: a control that keeps working after
                // the work is over says the wrong thing about the app.
                downloadingId = null
                messages.showSnackbar(Failures.message(error, "Couldn’t save the photo."))
                return@launch
            }
            downloadingId = null
            savedId = document.id
            messages.showSnackbar("Saved to Downloads")
            delay(2200)
            if (savedId == document.id) savedId = null
        }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val document = waitingForPermission
        waitingForPermission = null
        if (granted && document != null) {
            download(document)
        } else if (!granted) {
            scope.launch { messages.showSnackbar("Allow storage access to save the photo") }
        }
    }

    fun requestDownload(document: ExpenseDocument) {
        if (downloadingId != null) return
        // Android 10 and later write through MediaStore, which asks for nothing. Older
        // versions need the storage permission before the public folder takes the file.
        val needsPermission = ReceiptDownloads.needsPermission() &&
            ContextCompat.checkSelfPermission(context, ReceiptDownloads.LEGACY_PERMISSION) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            waitingForPermission = document
            permission.launch(ReceiptDownloads.LEGACY_PERMISSION)
        } else {
            download(document)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                // A translucent surface rather than a flat black: the page is still there
                // behind the photograph, dimmed by the Material surface, not hidden. No blur
                // is used, because a blur is drawn again on every frame of a pinch. Pulling
                // the photo down lets more of the page through, so the gesture is visible.
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                        alpha = 0.9f * (1f - 0.75f * pull),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 16.dp,
                contentPadding = PaddingValues(horizontal = 24.dp),
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
                beyondViewportPageCount = 1,
            ) { page ->
                key(documents[page].id) {
                    ReceiptPage(
                        document = documents[page],
                        current = pagerState.currentPage == page,
                        onDismiss = onDismiss,
                        onPull = { pull = it },
                    )
                }
            }

            if (documents.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} of ${documents.size}",
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .statusBarsPadding()
                        .padding(bottom = 16.dp)
                        .wrapContentSize()
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            FilledTonalIconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 8.dp, start = 16.dp),
            ) {
                Icon(Symbols.Close, contentDescription = "Close receipt")
            }

            // One button for the photograph on screen. It shows the work on itself: a spinner
            // while the file is written, a tick once it is in Downloads, then the arrow again.
            val shown = documents[pagerState.currentPage]
            val isDownloading = downloadingId == shown.id
            val isSaved = savedId == shown.id
            FilledTonalIconButton(
                onClick = { requestDownload(shown) },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 16.dp),
            ) {
                when {
                    isDownloading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    isSaved -> Icon(Symbols.Check, contentDescription = "Saved to Downloads")
                    else -> Icon(Symbols.Download, contentDescription = "Download photo")
                }
            }

            // The confirmation sits above the page counter, where a Material snackbar belongs:
            // short, on the inverse surface, gone on its own.
            SnackbarHost(
                hostState = messages,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 72.dp),
            )
        }
    }
}

@Composable
private fun ReceiptPage(
    document: ExpenseDocument,
    current: Boolean,
    onDismiss: () -> Unit,
    onPull: (Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // Zoom and pan are plain state read only inside the drawing layer, so a pinch redraws that
    // layer without recomposing and without a new layout. That is what keeps a large photograph
    // light on a slow phone. A double-tap still animates, by writing the state frame by frame.
    var zoom by remember(document.id) { mutableFloatStateOf(1f) }
    var pan by remember(document.id) { mutableStateOf(Offset.Zero) }
    var cardSize by remember(document.id) { mutableStateOf(IntSize.Zero) }
    var squareCorners by remember(document.id) { mutableStateOf(false) }
    // How far the photograph has been pulled down towards the bottom of the screen.
    var dismissOffset by remember(document.id) { mutableFloatStateOf(0f) }

    // Off-screen pages come back at the fit, so a receipt is only zoomed while it is read.
    LaunchedEffect(current) {
        if (!current) {
            zoom = 1f
            pan = Offset.Zero
            dismissOffset = 0f
            onPull(0f)
        }
    }
    // The shape changes only when the zoom crosses the line, so the card recomposes once per
    // crossing rather than on every frame of the pinch.
    LaunchedEffect(document.id) {
        snapshotFlow { zoom >= SquareCornersZoom }
            .distinctUntilChanged()
            .collect { squareCorners = it }
    }
    // A spring driving a corner must not bounce below zero: Compose throws on a negative corner
    // size. Critically damped, and floored at zero as a second guard.
    val corner by animateDpAsState(
        targetValue = if (squareCorners) 0.dp else SpliitDimens.CardCorner,
        animationSpec = SpliitMotion.resize(),
        label = "receipt corner",
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))

    // The photograph may move only as far as its own edge allows, so no blank gap appears
    // beside it however it is pushed. At the fit it does not move at all.
    fun held(value: Offset, atScale: Float): Offset {
        if (atScale <= 1.001f) return Offset.Zero
        val maxX = cardSize.width * (atScale - 1f) / 2f
        val maxY = cardSize.height * (atScale - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    // The picture is inset from the top, so the close button has scrim of its own and never
    // sits on the receipt. The card is measured to fit the space that is left, so a tall photo
    // cannot grow past the screen.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 72.dp, bottom = 48.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ratio = if (document.width > 0 && document.height > 0) {
            document.width.toFloat() / document.height.toFloat()
        } else {
            4f / 3f
        }
        val cardWidth = minOf(maxWidth, maxHeight * ratio)
        OutlinedCard(
            shape = shape,
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(cardWidth, cardWidth / ratio)
                .onSizeChanged { cardSize = it }
                .graphicsLayer {
                    // A photo being pulled away shrinks a little as it goes, as a card
                    // lifted off a stack does. The page under it is what grows.
                    val away = (dismissOffset / (size.height * 0.9f)).coerceIn(0f, 1f)
                    scaleX = zoom * (1f - 0.18f * away)
                    scaleY = zoom * (1f - 0.18f * away)
                    translationX = pan.x
                    translationY = pan.y + dismissOffset
                },
        ) {
            SubcomposeAsyncImage(
                model = document.url,
                contentDescription = "Receipt photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .clip(shape)
                    .pointerInput(document.url) {
                        // One owner per gesture. A second finger, or a photograph already
                        // zoomed, makes this the owner: pinch and pan run here and are
                        // consumed. One finger on the fit consumes nothing, so the pager keeps
                        // the swipe. Double-tap reads the same stream and zooms to the tap.
                        var downTime = 0L
                        var downPos = Offset.Zero
                        var lastTapTime = 0L
                        var lastTapPos = Offset.Zero
                        // The point between the fingers, and how far apart they were. Zoom is
                        // worked out so the paper under that point stays under it: otherwise a
                        // pinch at one edge throws the receipt off the screen.
                        var pinchDistance = 0f
                        var focus = Offset.Zero
                        var fingerCount = 0
                        var pinched = false
                        // Whether this one finger is pulling the photograph down to close it.
                        var pulled = false
                        // How far the finger has travelled since it went down: a swipe must not
                        // be read as the second tap of a double-tap.
                        var travelled = 0f

                        fun forgetPinch() {
                            pinched = false
                            pinchDistance = 0f
                            focus = Offset.Zero
                            fingerCount = 0
                            travelled = 0f
                            pulled = false
                        }

                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val changes = event.changes
                                val pressed = changes.filter { it.pressed }
                                val now = changes.firstOrNull()?.uptimeMillis ?: 0L

                                if (pressed.isEmpty()) {
                                    // A pull that has gone far enough takes the page away; one
                                    // that has not springs back to where it was.
                                    if (pulled) {
                                        pulled = false
                                        val close = dismissOffset > size.height * 0.22f
                                        scope.launch {
                                            val slide = Animatable(dismissOffset)
                                            slide.animateTo(
                                                targetValue = if (close) {
                                                    size.height.toFloat() * 1.1f
                                                } else {
                                                    0f
                                                },
                                                animationSpec = SpliitMotion.smooth(),
                                            ) {
                                                dismissOffset = value
                                                onPull((value / size.height).coerceIn(0f, 1f))
                                            }
                                            if (close) onDismiss() else onPull(0f)
                                        }
                                        downTime = 0L
                                        forgetPinch()
                                        continue
                                    }
                                    // A lift. Two taps close in time and place zoom in or out.
                                    if (!pinched && travelled < 40f &&
                                        downTime > 0L && now - downTime < 300L
                                    ) {
                                        if (now - lastTapTime < 350L &&
                                            (downPos - lastTapPos).getDistance() < 120f
                                        ) {
                                            val target =
                                                if (zoom > 1.01f) 1f else DoubleTapReceiptZoom
                                            val centre = Offset(size.width / 2f, size.height / 2f)
                                            val tap = downPos
                                            // Move the point that was tapped to where it was
                                            // tapped, so the zoom follows the finger.
                                            val place = if (target <= 1f) {
                                                Offset.Zero
                                            } else {
                                                held(
                                                    Offset(
                                                        (tap.x - centre.x) * (1f - target),
                                                        (tap.y - centre.y) * (1f - target),
                                                    ),
                                                    target,
                                                )
                                            }
                                            scope.launch {
                                                val step = Animatable(zoom)
                                                step.animateTo(target, SpliitMotion.resize()) {
                                                    zoom = value
                                                }
                                                val slide = Animatable(pan, Offset.VectorConverter)
                                                slide.animateTo(place, SpliitMotion.resize()) {
                                                    pan = value
                                                }
                                            }
                                            lastTapTime = 0L
                                        } else {
                                            lastTapTime = now
                                            lastTapPos = downPos
                                        }
                                    }
                                    downTime = 0L
                                    forgetPinch()
                                    continue
                                }

                                if (changes.any { !it.previousPressed && it.pressed }) {
                                    downPos = pressed.first().position
                                    downTime = now
                                }

                                // A finger came down or left. The focus starts from the fingers
                                // that are still there, so lifting one of a pinch does not
                                // shove the photograph sideways.
                                if (pressed.size != fingerCount) {
                                    focus = if (pressed.size >= 2) {
                                        Offset(
                                            (pressed[0].position.x + pressed[1].position.x) / 2f,
                                            (pressed[0].position.y + pressed[1].position.y) / 2f,
                                        )
                                    } else {
                                        pressed[0].position
                                    }
                                    pinchDistance = if (pressed.size >= 2) {
                                        (pressed[0].position - pressed[1].position).getDistance()
                                    } else {
                                        0f
                                    }
                                    fingerCount = pressed.size
                                    if (pressed.size >= 2) pinched = true
                                    continue
                                }

                                if (pressed.size >= 2) {
                                    val centre = Offset(
                                        (pressed[0].position.x + pressed[1].position.x) / 2f,
                                        (pressed[0].position.y + pressed[1].position.y) / 2f,
                                    )
                                    val spread =
                                        (pressed[0].position - pressed[1].position).getDistance()
                                    if (pinchDistance > 0f && spread > 0f) {
                                        // Never below the size it opened at: the fit is the floor.
                                        val next = (zoom * (spread / pinchDistance))
                                            .coerceIn(1f, MaxReceiptZoom)
                                        // Keep the paper under the fingers in place while the
                                        // zoom changes: the scale grows about the card centre,
                                        // so the pan has to move against that growth.
                                        val growth = next / zoom
                                        val middle = Offset(size.width / 2f, size.height / 2f)
                                        pan = held(
                                            pan * growth + (focus - middle) * (1f - growth),
                                            next,
                                        )
                                        zoom = next
                                        pinchDistance = spread
                                    }
                                    // Two fingers moving together carry the photograph with them.
                                    if (focus != Offset.Zero) {
                                        pan = held(pan + (centre - focus), zoom)
                                    }
                                    focus = centre
                                    changes.forEach { it.consume() }
                                } else if (zoom > 1.001f) {
                                    // Zoomed in: one finger moves the photograph, and the pager
                                    // must not take the swipe.
                                    if (focus != Offset.Zero) {
                                        pan = held(pan + (pressed[0].position - focus), zoom)
                                        travelled += (pressed[0].position - focus).getDistance()
                                    }
                                    focus = pressed[0].position
                                    changes.forEach { it.consume() }
                                } else {
                                    // At the fit a sideways swipe belongs to the pager. A
                                    // downward pull belongs to this page: it carries the
                                    // photograph down and dims what is under it. The first
                                    // few pixels of a touch decide which one the finger meant.
                                    val step = if (focus != Offset.Zero) {
                                        pressed[0].position - focus
                                    } else {
                                        Offset.Zero
                                    }
                                    travelled += step.getDistance()
                                    if (!pulled && dismissOffset == 0f &&
                                        abs(step.y) > 24.dp.toPx() && abs(step.y) > abs(step.x)
                                    ) {
                                        pulled = true
                                    }
                                    if (pulled) {
                                        dismissOffset = (dismissOffset + step.y).coerceAtLeast(0f)
                                        onPull((dismissOffset / size.height).coerceIn(0f, 1f))
                                        changes.forEach { it.consume() }
                                    }
                                    focus = pressed[0].position
                                }
                            }
                        }
                    },
            ) {
                // A photograph that has not arrived yet, or cannot arrive, must not leave a
                // blank card that looks like a broken page. The card keeps its shape and says
                // what is happening inside it.
                when (painter.state) {
                    is AsyncImagePainter.State.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                        ) {
                            Icon(
                                Symbols.BrokenImage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "This photo didn’t load. Check your connection and try again.",
                                style = SpliitType.Secondary,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    is AsyncImagePainter.State.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                    else -> SubcomposeAsyncImageContent()
                }
            }
        }
    }
}

/**
 * The receipts on the edit form, in a grid the reader can rearrange.
 *
 * Holding a photograph still and moving it puts it where it is dropped. While it is held, the
 * other photographs step one place aside, so the card that takes the held card's previous
 * place is already home when the card is let go and does not move during the settle. Each
 * photograph keeps its own remove button: a short tap opens it, a long hold and move
 * reorders it, and the small circle takes it off. The plus card at the end adds more.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReorderableReceiptGrid(
    documents: List<ExpenseDocument>,
    uploading: Boolean,
    onReorder: (List<ExpenseDocument>) -> Unit,
    onAdd: () -> Unit,
    onRemove: (ExpenseDocument) -> Unit,
    onOpen: (ExpenseDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = remember { mutableStateListOf<ExpenseDocument>().apply { addAll(documents) } }
    LaunchedEffect(documents) {
        if (items.toList() != documents) {
            items.clear()
            items.addAll(documents)
        }
    }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragTo by remember { mutableIntStateOf(-1) }
    var dragX by remember { mutableFloatStateOf(0f) }
    // The card that was let go, until it has come to rest in its slot.
    var settlingId by remember { mutableStateOf<String?>(null) }
    // Where each card is drawn, in pixels, on top of the place the row gives it. The drop reads
    // this: the row moves a card to its new slot in one frame, so a card still on its way to a
    // step-aside place would jump by the rest of that travel. Holding the offset here, not in an
    // animate*AsState, lets the drop keep every card exactly where it is drawn, in the same frame.
    val offsets = remember { mutableStateMapOf<String, Float>() }
    var motion by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    // Each card sits in a 96dp cell with 6dp of air around it. That air is what lets a lifted
    // card grow and show a shadow inside the grid, instead of being cut off by the grid's edge.
    val cellWidth = 96.dp
    val entryWidthPx = with(LocalDensity.current) { cellWidth.toPx() }
    val liftShape = RoundedCornerShape(SpliitDimens.TileCorner)

    /** Starts every card at where it is drawn now and moves it to its target. */
    fun glideTo(
        targets: Map<String, Float>,
        spec: FiniteAnimationSpec<Float>,
        done: (() -> Unit)? = null,
    ) {
        motion?.cancel()
        motion = scope.launch {
            val moves = targets.map { (id, target) ->
                launch {
                    animate(
                        initialValue = offsets[id] ?: 0f,
                        targetValue = target,
                        animationSpec = spec,
                    ) { value, _ -> offsets[id] = value }
                }
            }
            moves.joinAll()
            done?.invoke()
        }
    }

    // While a card is held the cards between it and the drop point step one place out of the
    // way, on the snappy spring, so a gap opens where the card will land. The card that ends
    // up in the held card's previous place is therefore already in place when the list moves
    // on the drop, and takes no part in the settle. The list itself does not change during
    // the drag: moving it on every pixel would restart the drag under the finger.
    fun stepAside(from: Int, to: Int) {
        val lifted = items.getOrNull(from)?.id
        glideTo(
            targets = items.mapIndexedNotNull { index, document ->
                if (document.id == lifted) {
                    null
                } else {
                    document.id to when {
                        to > from && index in (from + 1)..to -> -entryWidthPx
                        to < from && index in to until from -> entryWidthPx
                        else -> 0f
                    }
                }
            }.toMap(),
            spec = SpliitMotion.snappy(),
        )
    }
    fun drop() {
        val from = dragFrom
        val to = dragTo
        val dragged = items.getOrNull(from)
        val travelled = dragX
        draggingId = null
        dragFrom = -1
        dragTo = -1
        dragX = 0f
        if (dragged == null) return
        val target = if (to in items.indices) to else from
        // Where every card is drawn on the screen right now, before the row moves any of them.
        val drawn = items.mapIndexed { index, document ->
            document.id to index * entryWidthPx +
                (if (document.id == dragged.id) travelled else offsets[document.id] ?: 0f)
        }.toMap()
        val order = if (target != from) {
            items.toMutableList().apply {
                removeAt(from)
                add(target, dragged)
            }
        } else {
            items.toList()
        }
        if (target != from) {
            items.clear()
            items.addAll(order)
            onReorder(order)
        }
        // Each card gets, in this frame, the offset that keeps it exactly where it was drawn,
        // and the glide home starts from there. A card half way through stepping aside
        // therefore carries on from that place instead of jumping by the rest of it.
        settlingId = dragged.id
        order.forEachIndexed { index, document ->
            offsets[document.id] = drawn.getValue(document.id) - index * entryWidthPx
        }
        // No overshoot on the way in: a card that has been let go lands in its slot instead of
        // passing it and coming back, which is the wobble at the end of a drop.
        glideTo(targets = order.associate { it.id to 0f }, spec = SpliitMotion.settle()) {
            if (settlingId == dragged.id) settlingId = null
        }
    }

    // Tiles wrap onto a new row when they run out of width instead of running off the edge.
    // The whole grid is decorated as one card, so a tile lifted out of it reads against a
    // surface rather than floating over the form, and the form's own scroll carries it.
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        items.forEach { document ->
            val isDragging = draggingId == document.id
            val isSettling = settlingId == document.id
            val lift by animateFloatAsState(
                targetValue = if (isDragging || isSettling) 1f else 0f,
                animationSpec = SpliitMotion.snappy(),
                label = "receipt lift",
            )
            val x = if (isDragging) dragX else offsets[document.id] ?: 0f
            key(document.id) {
                Box(
                    modifier = Modifier
                        .size(cellWidth)
                        .zIndex(if (isDragging || isSettling) 1f else 0f)
                        .offset { IntOffset(x.roundToInt(), 0) }
                        .semantics { contentDescription = "Receipt photo, hold and move to reorder" }
                        .pointerInput(document.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    // A settle that was still running must not keep writing offsets
                                    // while this card is dragged; the cards it was moving go home.
                                    motion?.cancel()
                                    settlingId = null
                                    glideTo(
                                        targets = offsets.keys.associateWith { 0f },
                                        spec = SpliitMotion.smooth(),
                                    )
                                    dragFrom = items.indexOfFirst { it.id == document.id }
                                    dragTo = dragFrom
                                    dragX = 0f
                                    draggingId = document.id
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragX += dragAmount.x
                                    val steps = (dragX / entryWidthPx).roundToInt()
                                    val next = (dragFrom + steps).coerceIn(0, items.lastIndex)
                                    if (next != dragTo) {
                                        dragTo = next
                                        stepAside(dragFrom, next)
                                    }
                                },
                                onDragEnd = { drop() },
                                onDragCancel = { drop() },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // The lift and its shadow belong to the tile, not to the cell, so the
                    // shadow follows the photograph and never the 6dp of air around it. The
                    // held card drops its rounded corners and gains a plain outline, so a
                    // long press reads the same way everywhere: this card is in your hand.
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .graphicsLayer {
                                scaleX = 1f + 0.04f * lift
                                scaleY = 1f + 0.04f * lift
                                shadowElevation = 4f * lift
                                shape = liftShape
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = lift }
                                .border(2.dp, MaterialTheme.colorScheme.outline),
                        )
                        ReceiptThumbnailEdit(
                            document = document,
                            onRemove = { onRemove(document) },
                            onOpen = { onOpen(document) },
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier.size(cellWidth),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(84.dp)) {
                AddReceiptCard(uploading = uploading, onAdd = onAdd)
            }
        }
    }
}

@Composable
private fun ReceiptThumbnailEdit(
    document: ExpenseDocument,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)

    Box(modifier = Modifier.size(84.dp)) {
        Surface(
            // The clip comes before the click, so the ripple is cut to the card's corners
            // instead of spilling out as a square.
            modifier = Modifier.size(84.dp).clip(shape).clickable(onClick = onOpen),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            AsyncImage(
                model = document.url,
                contentDescription = "Receipt photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.clip(shape),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.inverseSurface)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onRemove,
                )
                .pressScale(interaction, pressedScale = 0.9f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Symbols.Close,
                contentDescription = "Remove receipt",
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AddReceiptCard(uploading: Boolean, onAdd: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier.size(84.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, enabled = !uploading, onClick = onAdd)
            .pressScale(interaction, pressedScale = 0.94f),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
            if (uploading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Symbols.Add,
                    contentDescription = "Add receipt photo",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun ReceiptTile(document: ExpenseDocument, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier.size(76.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .pressScale(interaction, pressedScale = 0.94f),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        AsyncImage(
            model = document.url,
            contentDescription = "Receipt photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.clip(shape),
        )
    }
}
