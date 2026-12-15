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
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
 * The tiles hold one row. When they would wrap onto a second row, the last tile of the row
 * becomes a count instead: "+3" and "more", saying how many photographs the row has no room
 * for. Tapping it opens the rest of the row, and the receipt card grows by a row on the app
 * spring. A second row that simply appeared would make the receipt card taller than the expense
 * it describes, so the row stays folded until the reader asks for the rest.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptStrip(
    documents: List<ExpenseDocument>,
    onOpen: (ExpenseDocument) -> Unit,
    modifier: Modifier = Modifier,
    origins: ReceiptOrigins? = null,
) {
    if (documents.isEmpty()) return
    // The reveal belongs to this expense: opening another one starts folded again.
    var expanded by remember(documents) { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // How many tiles the row holds at this width, from the same tile and gap the row uses.
        val perRow = maxOf(1, ((maxWidth + TileGap) / (ReceiptTileSize + TileGap)).toInt())
        val folded = documents.size > perRow
        // The count is the last place, so the tile before it is the one it stands in front of:
        // that photograph is shown through the count card, faintly, as the next thing to see.
        val shown = if (folded && !expanded) perRow - 1 else documents.size
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = SpliitMotion.snappy()),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
            verticalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            documents.take(shown).forEach { document ->
                ReceiptTile(document = document, origins = origins, onClick = { onOpen(document) })
            }
            if (shown < documents.size) {
                ReceiptOverflowTile(
                    hidden = documents.size - shown,
                    peek = documents.getOrNull(shown),
                    onClick = { expanded = true },
                )
            }
            // The way back. An open row ends with the tile that folds it again, in the place the
            // next photograph would have taken, so the row can always be closed from where it
            // was opened rather than only by leaving the page.
            if (folded && expanded) {
                ReceiptFoldTile(onClick = { expanded = false })
            }
        }
    }
}

/**
 * The last tile of an opened row: the one that folds it back to a single line.
 *
 * It is the same card as the count that opened the row — same size, same corner, same press —
 * so closing the row is the same gesture that opened it, at the end of the row it opened.
 */
@Composable
private fun ReceiptFoldTile(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier
            .size(ReceiptTileSize)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .pressScale(interaction, pressedScale = 0.94f)
            .semantics { contentDescription = "Show fewer receipt photos" },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                Symbols.KeyboardArrowUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** The size of one receipt tile on the page, and the air between two of them. */
private val ReceiptTileSize = 76.dp
private val TileGap = 8.dp

/**
 * The last tile of the row when more receipts exist than the row holds.
 *
 * The card that sits in this place is shown through it, faint and under a tonal wash, so the
 * count reads as standing in front of a photograph instead of in place of one. Only the count
 * is written: the tile is the number, and the whole card opens the row to the rest.
 */
@Composable
private fun ReceiptOverflowTile(hidden: Int, peek: ExpenseDocument?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier
            .size(ReceiptTileSize)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .pressScale(interaction, pressedScale = 0.94f)
            .semantics { contentDescription = "Show $hidden more receipt photos" },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (peek != null) {
                // The next photograph, let through just enough to be seen as a photograph.
                AsyncImage(
                    model = peek.url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        ),
                )
            }
            Text(
                text = "+$hidden",
                style = SpliitType.RowTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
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

private fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp =
    start + (stop - start) * fraction

/**
 * Fit at the start of a fold and crop at its end, so the photograph fills the tile as the card
 * becomes it.
 */
private fun foldingScale(fraction: Float): ContentScale = object : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val fit = ContentScale.Fit.computeScaleFactor(srcSize, dstSize)
        val crop = ContentScale.Crop.computeScaleFactor(srcSize, dstSize)
        return ScaleFactor(
            scaleX = fit.scaleX + (crop.scaleX - fit.scaleX) * fraction,
            scaleY = fit.scaleY + (crop.scaleY - fit.scaleY) * fraction,
        )
    }
}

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
fun ReceiptPreview(
    documents: List<ExpenseDocument>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    origins: ReceiptOrigins? = null,
) {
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
                        // The scrim goes with the photograph: by the time the page has left,
                        // nothing is left behind for the dialog to pop away.
                        alpha = 0.9f * (1f - pull),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // The controls leave with the photograph, not after it: they fade and draw in a
            // little as the pull grows, so the page is undressed before it goes. This is the
            // same move a sheet makes when it is dragged away on iOS, and it is why the exit
            // no longer ends with buttons standing on a dim screen.
            val controls = (1f - pull * 1.8f).coerceIn(0f, 1f)
            val controlsScale = 1f - 0.12f * pull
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
                        origin = { origins?.of(documents[page].id) },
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
                        .graphicsLayer {
                            alpha = controls
                            scaleX = controlsScale
                            scaleY = controlsScale
                        }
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
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        alpha = controls
                        scaleX = controlsScale
                        scaleY = controlsScale
                    }
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 16.dp),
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
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        alpha = controls
                        scaleX = controlsScale
                        scaleY = controlsScale
                    }
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp),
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
    origin: () -> Rect?,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // The page's own bounds on screen, and how far the photograph has folded into its tile.
    var pageBounds by remember(document.id) { mutableStateOf(Rect.Zero) }
    var folded by remember(document.id) { mutableFloatStateOf(0f) }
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
    // Folding into a tile, the corners go to the tile's own corner as the card goes to its size.
    val shape = RoundedCornerShape(lerpDp(corner, SpliitDimens.TileCorner, folded).coerceAtLeast(0.dp))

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
            .padding(top = 72.dp, bottom = 48.dp, start = 16.dp, end = 16.dp)
                    .onGloballyPositioned { pageBounds = it.boundsInWindow() }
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
                        // The point of the photograph under the fingers when the gesture
                        // started, and the zoom it started at. Every move puts that same
                        // point back under the fingers, so the picture travels exactly as
                        // far as the hand does and cannot drift or shake.
                        var anchor = Offset.Zero
                        var startZoom = 1f
                        // Whether this one finger is pulling the photograph down to close it.
                        var pulled = false
                        // How far the finger has travelled since it went down: a swipe must not
                        // be read as the second tap of a double-tap.
                        var travelled = 0f
                        // How fast the photograph is being pulled down, in pixels a second.
                        var pullSpeed = 0f
                        var lastPullAt = 0L

                        fun forgetPinch() {
                            pinched = false
                            pinchDistance = 0f
                            focus = Offset.Zero
                            fingerCount = 0
                            travelled = 0f
                            pulled = false
                            anchor = Offset.Zero
                            startZoom = 1f
                        }

                        // The card's own centre: zoom scales about it, so the pan has to be
                        // measured from it.
                        val middle = Offset(size.width / 2f, size.height / 2f)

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
                                        // A fast throw takes the page even if it has not gone
                                        // far; a pull that stops springs back. The spring starts
                                        // with the finger's own speed, so the release keeps the
                                        // motion the hand had instead of deciding to jump.
                                        val close = dismissOffset > size.height * 0.22f ||
                                            pullSpeed > 1200f
                                        if (close && origin() != null) {
                                            // Continue from the pull the finger ended on, so the
                                            // controls keep fading out rather than flashing back.
                                            val pullAtRelease = (dismissOffset / (size.height * 0.9f))
                                                .coerceIn(0f, 1f)
                                            scope.launch {
                                                Animatable(0f).animateTo(1f, SpliitMotion.snappy()) {
                                                    folded = value
                                                    onPull(pullAtRelease + (1f - pullAtRelease) * value)
                                                }
                                                onDismiss()
                                            }
                                            downTime = 0L
                                            forgetPinch()
                                            continue
                                        }
                                        scope.launch {
                                            val slide = Animatable(dismissOffset)
                                            slide.animateTo(
                                                targetValue = if (close) {
                                                    size.height.toFloat() * 1.15f
                                                } else {
                                                    0f
                                                },
                                                animationSpec = SpliitMotion.snappy(),
                                                initialVelocity = if (close) pullSpeed else 0f,
                                            ) {
                                                dismissOffset = value
                                                // The scrim and every control read this one
                                                // number, so they are gone by the time the
                                                // photograph has left and the dialog closes.
                                                onPull(
                                                    (value / (size.height * 0.9f))
                                                        .coerceIn(0f, 1f),
                                                )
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
                                            // One animation for both numbers. Zooming first
                                            // and sliding after is what made a double-tap
                                            // shake: the picture grew about the centre and
                                            // only then jumped to the tapped point.
                                            val fromZoom = zoom
                                            val fromPan = pan
                                            scope.launch {
                                                val step = Animatable(0f)
                                                step.animateTo(1f, SpliitMotion.resize()) {
                                                    zoom = fromZoom + (target - fromZoom) * value
                                                    pan = fromPan + (place - fromPan) * value
                                                }
                                                zoom = target
                                                pan = place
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
                                    // Where the photograph is picked up: the point under
                                    // the fingers, worked out through the current zoom and
                                    // pan, so lifting or adding a finger does not shift it.
                                    anchor = (focus - middle - pan) / zoom.coerceAtLeast(0.001f)
                                    startZoom = zoom
                                    fingerCount = pressed.size
                                    if (pressed.size >= 2) {
                                        pinched = true
                                        // The pager must not see the frame the second finger
                                        // lands on, or it starts a swipe the pinch then fights.
                                        changes.forEach { it.consume() }
                                    }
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
                                        // Read from where the pinch started, not from the last
                                        // frame: a finger that shakes by a pixel cannot add
                                        // up into a picture that shakes with it.
                                        zoom = (startZoom * (spread / pinchDistance))
                                            .coerceIn(1f, MaxReceiptZoom)
                                    }
                                    // The point that was under the fingers goes back under
                                    // them, so two fingers moving together carry the
                                    // photograph exactly with them.
                                    pan = held(centre - middle - anchor * zoom, zoom)
                                    focus = centre
                                    changes.forEach { it.consume() }
                                } else if (zoom > 1.001f) {
                                    // Zoomed in: one finger moves the photograph, and the pager
                                    // must not take the swipe. The same anchor makes the
                                    // travel exactly the finger's own.
                                    pan = held(pressed[0].position - middle - anchor * zoom, zoom)
                                    travelled += (pressed[0].position - focus).getDistance()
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
                                        pullSpeed = 0f
                                        lastPullAt = now
                                    }
                                    if (pulled) {
                                        val before = dismissOffset
                                        dismissOffset = (dismissOffset + step.y).coerceAtLeast(0f)
                                        val elapsed = (now - lastPullAt).coerceAtLeast(1L)
                                        pullSpeed = (dismissOffset - before) * 1000f / elapsed
                                        lastPullAt = now
                                        onPull(
                                            (dismissOffset / (size.height * 0.9f))
                                                .coerceIn(0f, 1f),
                                        )
                                        changes.forEach { it.consume() }
                                    }
                                    focus = pressed[0].position
                                }
                            }
                        }
                    },
        contentAlignment = Alignment.Center,
    ) {
        val ratio = if (document.width > 0 && document.height > 0) {
            document.width.toFloat() / document.height.toFloat()
        } else {
            4f / 3f
        }
        val cardWidth = minOf(maxWidth, maxHeight * ratio)
        val tileRect = origin()
        val foldWidth = tileRect?.let { with(density) { it.width.toDp() } } ?: cardWidth
        val foldHeight = tileRect?.let { with(density) { it.height.toDp() } } ?: (cardWidth / ratio)
        OutlinedCard(
            shape = shape,
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(
                    lerpDp(cardWidth, foldWidth, folded),
                    lerpDp(cardWidth / ratio, foldHeight, folded),
                )
                .onSizeChanged { cardSize = it }
                .graphicsLayer {
                    // A photo being pulled away shrinks a little as it goes, as a card
                    // lifted off a stack does. The page under it is what grows.
                    val away = (dismissOffset / (size.height * 0.9f)).coerceIn(0f, 1f)
                    // Closing into a tile: the card meets the tile's centre and width, and the
                    // pull it was released from gives way to that path.
                    val tile = origin()
                    val k = folded
                    val towardX = tile?.let { it.center.x - pageBounds.center.x } ?: 0f
                    val towardY = tile?.let { it.center.y - pageBounds.center.y } ?: 0f
                    val base = zoom * (1f - 0.18f * away)
                    scaleX = base + (1f - base) * k
                    scaleY = base + (1f - base) * k
                    translationX = pan.x + (towardX - pan.x) * k
                    translationY = (pan.y + dismissOffset) * (1f - k) + towardY * k
                },
        ) {
            SubcomposeAsyncImage(
                model = document.url,
                contentDescription = "Receipt photo",
                contentScale = foldingScale(folded),
                modifier = Modifier.fillMaxSize()
                    .clip(shape),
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
    var dragY by remember { mutableFloatStateOf(0f) }
    // The card that was let go, until it has come to rest in its slot.
    var settlingId by remember { mutableStateOf<String?>(null) }
    // Where each card is drawn, in pixels, on top of the place the grid gives it. The drop reads
    // this: the row moves a card to its new slot in one frame, so a card still on its way to a
    // step-aside place would jump by the rest of that travel. Holding the offset here, not in an
    // animate*AsState, lets the drop keep every card exactly where it is drawn, in the same frame.
    val offsets = remember { mutableStateMapOf<String, androidx.compose.ui.unit.IntOffset>() }
    var motion by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    // Each card sits in a cell with 6dp of air around it. That air is what lets a lifted card
    // grow and show its shadow inside the grid, instead of being cut off by the grid's edge.
    // The cell is square, so the pitch is the same number in both directions.
    val baseCell = 88.dp
    val tileInset = 6.dp
    // The room a lifted card needs past its own edge: half of the 5% it grows, plus the shadow.
    val LiftRoom = 10.dp
    val density = LocalDensity.current
    val baseCellPx = with(density) { baseCell.toPx() }
    val tileInsetPx = with(density) { tileInset.toPx() }
    // The grid is laid out by hand. It needs the cell pitch, and the drop needs the column the
    // finger is over: with a FlowRow those are whatever the measurement made of the children, so
    // they agree only until a density or width changes.
    //
    // The pitch comes from the width the grid is given, so a full first row fills it rather
    // than ending in a strip of empty page: when the first row is full, every cell takes an
    // equal share of the whole width. When the first row is short, the cells keep the base size
    // and the strip stays — a row with a gap in it is a short row, not a row stretched to fit.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val given = constraints.maxWidth
        val gridWidthPx =
            if (given == androidx.compose.ui.unit.Constraints.Infinity) baseCellPx.roundToInt()
            else given
        // The plus card is a cell of the grid too.
        val cellCount = items.size + 1
        val columns = maxOf(1, (gridWidthPx / baseCellPx).toInt())
        // The air between two tiles, and the air a held card needs at the two ends of the row:
        // the room its lift and its shadow take, so the first and last column are not cut off.
        // The row still fills the width, shared out with that room kept at both edges.
        //
        // The width is shared out the same way whether the row is full or short. A row with
        // one photograph on it draws that photograph at the size a full row would give it,
        // instead of holding a smaller width back until more photographs arrive.
        val gapPx = (tileInsetPx * 2f).roundToInt()
        val liftRoomPx = with(density) { LiftRoom.toPx() }.roundToInt()
        val usablePx = (gridWidthPx - liftRoomPx * 2).coerceAtLeast(1)
        val tilePx = ((usablePx - (columns - 1) * gapPx) / columns).coerceAtLeast(1)
        val cellPx = tilePx + gapPx
        val gridRightPx = liftRoomPx + columns * cellPx - gapPx
        val tileDp = with(density) { tilePx.toDp() }
        val gridRows = (cellCount + columns - 1) / columns

    /** Starts every card at where it is drawn now and moves it to its target. */
    val intOffsetConverter = androidx.compose.animation.core.TwoWayConverter<androidx.compose.ui.unit.IntOffset, androidx.compose.animation.core.AnimationVector2D>(
        convertToVector = { androidx.compose.animation.core.AnimationVector2D(it.x.toFloat(), it.y.toFloat()) },
        convertFromVector = { androidx.compose.ui.unit.IntOffset(it.v1.roundToInt(), it.v2.roundToInt()) },
    )
    fun glideTo(
        targets: Map<String, androidx.compose.ui.unit.IntOffset>,
        spec: FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>,
        // The speed a card already has, in pixels a second. A card thrown by a finger carries
        // that throw into the spring, so the hand and the animation do not disagree at the
        // moment of the drop; a card that steps aside starts from rest.
        velocities: Map<String, androidx.compose.ui.unit.IntOffset> = emptyMap(),
        // A spec of its own for a named card, where one card has less to travel than the rest.
        specs: Map<String, FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>> = emptyMap(),
        done: (() -> Unit)? = null,
    ) {
        motion?.cancel()
        motion = scope.launch {
            val moves = targets.map { (id, target) ->
                launch {
                    val anim = androidx.compose.animation.core.Animatable(
                        initialValue = offsets[id] ?: androidx.compose.ui.unit.IntOffset.Zero,
                        typeConverter = intOffsetConverter,
                    )
                    val write = launch { snapshotFlow { anim.value }.collect { offsets[id] = it } }
                    try {
                        anim.animateTo(
                            targetValue = target,
                            animationSpec = specs[id] ?: spec,
                            initialVelocity = velocities[id]
                                ?: androidx.compose.ui.unit.IntOffset.Zero,
                        )
                    } finally {
                        write.cancel()
                    }
                    offsets[id] = target
                }
            }
            moves.joinAll()
            done?.invoke()
        }
    }

    // What a card has to do with its offset, once it steps one place aside. A target maps its
    // flat index to an offset pair: the card in the place the held card came from does not
    // move, the cards between the held card and the drop point move one place out of the way
    // along the reading order, and every other card stays put.
    fun offsetFor(from: Int, to: Int, index: Int): androidx.compose.ui.unit.IntOffset {
        val move = when {
            to > from && index in (from + 1)..to -> -1
            to < from && index in to until from -> 1
            else -> 0
        }
        if (move == 0) return androidx.compose.ui.unit.IntOffset.Zero
        val target = index + move
        val fromX = (index % columns) * cellPx
        val fromY = (index / columns) * cellPx
        val toX = (target % columns) * cellPx
        val toY = (target / columns) * cellPx
        return androidx.compose.ui.unit.IntOffset(toX - fromX, toY - fromY)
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
                if (document.id == lifted) null else document.id to offsetFor(from, to, index)
            }.toMap(),
            spec = SpliitMotion.snappy(),
        )
    }
    fun drop(
        velocity: androidx.compose.ui.unit.Velocity = androidx.compose.ui.unit.Velocity.Zero,
        // A cancelled gesture has not chosen a place: the cards go home and the list keeps
        // the order it had, so an interrupted drag never reorders a receipt by itself.
        commit: Boolean = true,
    ) {
        val from = dragFrom
        val to = dragTo
        val dragged = items.getOrNull(from)
        val travelledX = dragX
        val travelledY = dragY
        draggingId = null
        dragFrom = -1
        dragTo = -1
        dragX = 0f
        dragY = 0f
        if (dragged == null) return
        val target = if (commit && to in items.indices) to else from
        // Where every card is drawn on the screen right now, before the grid moves any of them.
        fun placeOf(index: Int): androidx.compose.ui.unit.IntOffset =
            androidx.compose.ui.unit.IntOffset(
                liftRoomPx + (index % columns) * cellPx,
                (index / columns) * cellPx,
            )
        val drawn = items.mapIndexed { index, document ->
            val place = placeOf(index)
            val off = if (document.id == dragged.id) {
                androidx.compose.ui.unit.IntOffset(
                    place.x + travelledX.roundToInt(),
                    place.y + travelledY.roundToInt(),
                )
            } else {
                val o = offsets[document.id] ?: androidx.compose.ui.unit.IntOffset.Zero
                androidx.compose.ui.unit.IntOffset(place.x + o.x, place.y + o.y)
            }
            document.id to off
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
            val d = drawn.getValue(document.id)
            val place = placeOf(index)
            offsets[document.id] =
                androidx.compose.ui.unit.IntOffset(d.x - place.x, d.y - place.y)
        }
        // Only the card in the hand has a distance to travel. Every other card stepped aside
        // while the finger moved, and the reorder has now given each of them the place it was
        // already heading for, so what is left is at most the last part of that step. That
        // leftover finishes on a very short spring instead of a hard jump, so nothing snaps.
        val leftovers = order.map { it.id }.filter { it != dragged.id }.toSet()
        // No overshoot on the way in: a card that has been let go lands in its slot instead of
        // passing it and coming back, which is the wobble at the end of a drop.
        glideTo(
            targets = order.associate { it.id to androidx.compose.ui.unit.IntOffset.Zero },
            spec = SpliitMotion.settle(),
            specs = leftovers.associateWith { SpliitMotion.effectsFast() },
            velocities = mapOf(
                dragged.id to androidx.compose.ui.unit.IntOffset(
                    velocity.x.roundToInt(),
                    velocity.y.roundToInt(),
                ),
            ),
        ) {
            if (settlingId == dragged.id) settlingId = null
        }
    }

    // Tiles wrap onto a new row when they run out of width instead of running off the edge.
    // The grid is laid out by hand at the one cell pitch declared above, so the places the
    // tiles sit in and the places a drag drops them in are the same places.
    androidx.compose.ui.layout.Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            items.forEach { document ->
                val isDragging = draggingId == document.id
                val isSettling = settlingId == document.id
                // The lift runs on a spring, like a SwiftUI ``.snappy`` press: it answers the
                // hold at once and settles without a keyframe, so a hold that ends early
                // springs back from wherever it had got to.
                val lift by animateFloatAsState(
                    targetValue = if (isDragging || isSettling) 1f else 0f,
                    animationSpec = SpliitMotion.snappy(),
                    label = "receipt lift",
                )
                val off = if (isDragging) {
                    androidx.compose.ui.unit.IntOffset(dragX.roundToInt(), dragY.roundToInt())
                } else {
                    offsets[document.id] ?: androidx.compose.ui.unit.IntOffset.Zero
                }
                // A held card takes Material's lifted shape: its corners open up towards the
                // card's own corner, it grows a little and it casts a shadow, so the lift is
                // read as the card rising off the grid rather than as a line drawn around it.
                val held = isDragging || isSettling
                val liftCorner by animateDpAsState(
                    targetValue = if (held) SpliitDimens.CardCorner else SpliitDimens.TileCorner,
                    animationSpec = SpliitMotion.spatialFast(),
                    label = "receipt lift corner",
                )
                val heldShape = RoundedCornerShape(liftCorner)
                key(document.id) {
                    Box(
                        modifier = Modifier
                            .size(tileDp)
                            .zIndex(if (isDragging || isSettling) 1f else 0f)
                            .offset { off }
                        .semantics { contentDescription = "Receipt photo, hold and move to reorder" }
                        .pointerInput(document.id) {
                            // The finger's own speed, so the drop starts with the motion the
                            // hand had instead of stopping dead and springing from rest.
                            val tracker = VelocityTracker()
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    // A settle that was still running must not keep writing offsets
                                    // while this card is dragged; the cards it was moving go home.
                                    motion?.cancel()
                                    settlingId = null
                                    glideTo(
                                        targets = offsets.keys.associateWith {
                                            androidx.compose.ui.unit.IntOffset.Zero
                                        },
                                        spec = SpliitMotion.smooth(),
                                    )
                                    dragFrom = items.indexOfFirst { it.id == document.id }
                                    dragTo = dragFrom
                                    // Pick the card up where it is drawn: a card still gliding
                                    // home keeps its place under the finger instead of jumping
                                    // back to its slot as the hold begins.
                                    val at = offsets[document.id]
                                    dragX = at?.x?.toFloat() ?: 0f
                                    dragY = at?.y?.toFloat() ?: 0f
                                    tracker.resetTracking()
                                    draggingId = document.id
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    // The flat index under the finger: the held card's own place
                                    // plus where it has travelled, both in whole cells.
                                    val fromPlace = androidx.compose.ui.unit.IntOffset(
                                        (dragFrom % columns) * cellPx,
                                        (dragFrom / columns) * cellPx,
                                    )
                                    // The card is locked inside the grid: its cell may reach the
                                    // grid's edge and no further. The cell is the tile plus the
                                    // 6dp of air around it, so a card stopped at the edge still
                                    // shows its whole tile and is never masked by the grid.
                                    val minX = liftRoomPx - fromPlace.x
                                    val maxX = gridRightPx - tilePx - fromPlace.x
                                    val minY = -fromPlace.y
                                    val maxY = gridRows * cellPx - gapPx - tilePx - fromPlace.y
                                    dragX = (dragX + dragAmount.x).coerceIn(
                                        minX.toFloat(),
                                        maxX.coerceAtLeast(minX).toFloat(),
                                    )
                                    dragY = (dragY + dragAmount.y).coerceIn(
                                        minY.toFloat(),
                                        maxY.coerceAtLeast(minY).toFloat(),
                                    )
                                    val overX = fromPlace.x + dragX.roundToInt() + tilePx / 2
                                    val overY = fromPlace.y + dragY.roundToInt() + tilePx / 2
                                    val col = (overX / cellPx).coerceIn(0, columns - 1)
                                    val row = (overY / cellPx).coerceAtLeast(0)
                                    val next = (row * columns + col).coerceIn(0, items.lastIndex)
                                    if (next != dragTo) {
                                        dragTo = next
                                        stepAside(dragFrom, next)
                                    }
                                },
                                onDragEnd = {
                                    val v = tracker.calculateVelocity()
                                    drop(androidx.compose.ui.unit.Velocity(v.x, v.y))
                                },
                                onDragCancel = { drop(commit = false) },
                            )
                        },
                    contentAlignment = Alignment.Center,
                                    ) {
                        // The lift and its shadow belong to the tile, not to the cell, so the
                    // shadow follows the photograph and never the 6dp of air around it. No
                    // line is drawn around the held card: the corners, the size and the
                    // shadow say it has been picked up, the way an expressive surface does.
                    Box(
                        modifier = Modifier
                            .size(tileDp)
                            .graphicsLayer {
                                val grow = 1f + 0.05f * lift
                                scaleX = grow
                                scaleY = grow
                                shadowElevation = 8f * lift
                                shape = heldShape
                                // A lifted card may draw outside its cell, but its own
                                // corners and its ripple are cut to the card, never to the
                                // shadow's rectangle.
                                clip = false
                            }
                            .clip(heldShape),
                    ) {
                        ReceiptThumbnailEdit(
                            document = document,
                            onRemove = { onRemove(document) },
                            onOpen = { onOpen(document) },
                            size = tileDp,
                        )
                        if (lift > 0f) {
                            // A wash of the lifted surface over the photo: the tonal half of
                            // the lift, so the shadow is not doing the whole job.
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                            .copy(alpha = 0.16f * lift),
                                    ),
                            )
                        }
                    }
                }
            }
        }
            Box(
                modifier = Modifier.size(tileDp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(tileDp)) {
                    AddReceiptCard(uploading = uploading, onAdd = onAdd, size = tileDp)
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        // The column count and the pitch were fixed above from this same width, so the cells
        // are placed on the pitch the drag and the drop already use.
        val cols = columns
        val total = measurables.size
        val rows = (total + cols - 1) / cols
        val measured = measurables.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(tilePx, tilePx)) }
        layout(width, (rows * cellPx - gapPx).coerceAtLeast(tilePx)) {
            measured.forEachIndexed { index, placeable ->
                placeable.placeRelative(
                    x = liftRoomPx + (index % cols) * cellPx,
                    y = (index / cols) * cellPx,
                )
            }
        }
    }
    }
}

@Composable
private fun ReceiptThumbnailEdit(
    document: ExpenseDocument,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    size: Dp = 76.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)

    // The tap on the photograph answers like a SwiftUI button: the card gives a little under
    // the finger on the press spring, and comes back on the same spring if the finger leaves.
    // Its own interaction source keeps that press apart from the remove button's.
    val press = remember { MutableInteractionSource() }

    Box(modifier = Modifier.size(size)) {
        Surface(
            // The clip comes before the click, so the ripple is cut to the card's corners
            // instead of spilling out as a square.
            modifier = Modifier
                .size(size)
                .clip(shape)
                .clickable(
                    interactionSource = press,
                    indication = LocalIndication.current,
                    onClick = onOpen,
                )
                .pressScale(press, pressedScale = 0.96f),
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
private fun AddReceiptCard(uploading: Boolean, onAdd: () -> Unit, size: Dp = 76.dp) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier.size(size)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, enabled = !uploading, onClick = onAdd)
            .pressScale(interaction, pressedScale = 0.94f),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(shape)) {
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

/**
 * Where each receipt tile sits on screen, so the preview can fold back into the tile it was
 * opened from. Read only when a preview closes, so it is not state.
 */
class ReceiptOrigins {
    private val bounds = HashMap<String, Rect>()

    fun record(id: String, rect: Rect) {
        bounds[id] = rect
    }

    fun of(id: String): Rect? = bounds[id]
}

@Composable
private fun ReceiptTile(document: ExpenseDocument, origins: ReceiptOrigins?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)
    Surface(
        modifier = Modifier.size(76.dp)
            .onGloballyPositioned { origins?.record(document.id, it.boundsInWindow()) }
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
