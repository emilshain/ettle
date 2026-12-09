package io.github.emilshain.ettle.ui.expenses

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.pressScale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The receipts an expense carries, as the photographs themselves.
 */
@Composable
fun ReceiptStrip(
    documents: List<ExpenseDocument>,
    onOpen: (ExpenseDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (opened) 0.32f else 0f,
        animationSpec = SpliitMotion.effectsDefault(),
        label = "receipt scrim",
    )
    if (documents.isEmpty()) return
    val start = initialIndex.coerceIn(0, documents.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { documents.size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha)),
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
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 16.dp),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close receipt")
            }
        }
    }
}

@Composable
private fun ReceiptPage(document: ExpenseDocument, current: Boolean) {
    var targetScale by remember(document.id) { mutableFloatStateOf(1f) }
    var targetOffset by remember(document.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember(document.id) { mutableStateOf(IntSize.Zero) }
    // Off-screen pages come back unzoomed, so a receipt is only ever zoomed while it is read.
    LaunchedEffect(current) {
        if (!current) {
            targetScale = 1f
            targetOffset = Offset.Zero
        }
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt zoom",
    )
    val offset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt pan",
    )
    val corner by animateDpAsState(
        targetValue = when {
            scale <= 1f -> SpliitDimens.CardCorner
            scale >= SquareCornersZoom -> 0.dp
            else -> SpliitDimens.CardCorner * (1f - (scale - 1f) / (SquareCornersZoom - 1f))
        },
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt corner",
    )
    val shape = RoundedCornerShape(corner)

    fun clampOffset(value: Offset, zoom: Float): Offset {
        if (zoom <= 1.01f) return Offset.Zero
        val limit = 1200f * (zoom - 1f)
        return Offset(value.x.coerceIn(-limit, limit), value.y.coerceIn(-limit, limit))
    }


    Box(
        modifier = Modifier.fillMaxSize().onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        OutlinedCard(
            onClick = { },
            enabled = false,
            shape = shape,
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(
                    if (document.width > 0 && document.height > 0) {
                        document.width.toFloat() / document.height.toFloat()
                    } else {
                        4f / 3f
                    },
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            AsyncImage(
                model = document.url,
                contentDescription = "Receipt photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .clip(shape)
                    .pointerInput(document.url) {
                        // One owner per gesture. A second finger, or a photo already zoomed,
                        // makes this the owner: pinch and pan run here and are consumed. One
                        // finger on a photo at rest consumes nothing, so the pager keeps the
                        // swipe. Double-tap reads the same stream and zooms to the tap.
                        var zoomed by androidx.compose.runtime.mutableStateOf(false)
                        var lastTapTime = 0L
                        var lastTapPos = Offset.Zero
                        var downPos = Offset.Zero
                        var downTime = 0L
                        var pinchCentroid = Offset.Zero
                        var pinchDistance = 0f
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main)
                                val changes = event.changes
                                val pressed = changes.filter { it.pressed }
                                val now = changes.firstOrNull()?.uptimeMillis ?: 0L
                                if (pressed.size >= 2) zoomed = true
                                if (pressed.isEmpty()) {
                                    // Lift: maybe a double-tap.
                                    if (downTime > 0L && now - downTime < 300L) {
                                        if (now - lastTapTime < 350L && (downPos - lastTapPos).getDistance() < 120f) {
                                            if (targetScale > 1.01f) {
                                                targetScale = 1f; targetOffset = Offset.Zero
                                            } else {
                                                val center = Offset(size.width / 2f, size.height / 2f)
                                                val z = DoubleTapReceiptZoom
                                                targetScale = z
                                                targetOffset = clampOffset(Offset((downPos.x - center.x) * (1f - z), (downPos.y - center.y) * (1f - z)), z)
                                            }
                                            lastTapTime = 0L
                                        } else {
                                            lastTapTime = now; lastTapPos = downPos
                                        }
                                    }
                                    zoomed = false; downTime = 0L; pinchDistance = 0f
                                    continue
                                }
                                if (pressed.size == 1 && changes.any { !it.previousPressed && it.pressed }) {
                                    downPos = pressed[0].position; downTime = now
                                }
                                if (zoomed || targetScale > 1.01f) {
                                    if (pressed.size >= 2) {
                                        val c = Offset((pressed[0].position.x + pressed[1].position.x) / 2f, (pressed[0].position.y + pressed[1].position.y) / 2f)
                                        val d = (pressed[0].position - pressed[1].position).getDistance()
                                        if (pinchDistance > 0f && d > 0f) {
                                            val next = (targetScale * (d / pinchDistance)).coerceIn(1f, MaxReceiptZoom)
                                            targetScale = next
                                        }
                                        if (pinchCentroid != Offset.Zero) {
                                            targetOffset = clampOffset(targetOffset + (c - pinchCentroid), targetScale)
                                        }
                                        pinchCentroid = c; pinchDistance = d
                                    } else if (pressed.size == 1 && pinchCentroid != Offset.Zero) {
                                        targetOffset = clampOffset(targetOffset + (pressed[0].position - pinchCentroid), targetScale)
                                        pinchCentroid = pressed[0].position
                                    } else if (pressed.size == 1) {
                                        pinchCentroid = pressed[0].position
                                    }
                                    if (pressed.size >= 2) {
                                        val c2 = Offset((pressed[0].position.x + pressed[1].position.x) / 2f, (pressed[0].position.y + pressed[1].position.y) / 2f)
                                        pinchCentroid = c2
                                    }
                                    changes.forEach { it.consume() }
                                }
                            }
                        }
                    },
            )
        }
    }
}

/**
 * The receipts on the edit form, in a row the reader can rearrange.
 *
 * Holding a photograph still and moving it puts it where it is dropped. The other
 * photographs move aside on the app springs. Each photograph keeps its own remove button:
 * a short tap opens it, a long hold and move reorders it, and the small circle takes it
 * off. The plus card at the end adds more.
 */
@Composable
fun ReorderableReceiptRow(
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
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragStartIndex by remember { mutableIntStateOf(0) }
    val entryWidthPx = with(LocalDensity.current) { (84.dp + 8.dp).toPx() }

    fun commit() {
        val order = items.toList()
        draggingId = null
        dragOffset = 0f
        if (order != documents) onReorder(order)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { index, document ->
            val isDragging = draggingId == document.id
            val shift by animateFloatAsState(
                targetValue = when {
                    !isDragging -> 0f
                    dragOffset == 0f -> 0f
                    else -> {
                        val steps = (dragOffset / entryWidthPx).roundToInt()
                        (index.coerceIn(
                            minOf(dragStartIndex, dragStartIndex + steps),
                            maxOf(dragStartIndex, dragStartIndex + steps),
                        ) - dragStartIndex).toFloat() * entryWidthPx
                    }
                },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "receipt reorder",
            )
            key(document.id) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(((if (isDragging) dragOffset else 0f) + shift).roundToInt(), 0) }
                        .graphicsLayer { if (isDragging) { scaleX = 1.06f; scaleY = 1.06f; shadowElevation = 12f } }
                        .semantics { contentDescription = "Receipt photo, hold and move to reorder" }
                        .pointerInput(document.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingId = document.id
                                    dragStartIndex = index
                                    dragOffset = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount.x
                                    val steps = (dragOffset / entryWidthPx).roundToInt()
                                    val target = (dragStartIndex + steps).coerceIn(0, items.lastIndex)
                                    if (target != dragStartIndex) {
                                        val moving = items[dragStartIndex]
                                        items.removeAt(dragStartIndex)
                                        items.add(target, moving)
                                        dragStartIndex = target
                                        dragOffset -= steps.toFloat() * entryWidthPx
                                    }
                                },
                                onDragEnd = { commit() },
                                onDragCancel = { commit() },
                            )
                        },
                ) {
                    ReceiptThumbnailEdit(
                        document = document,
                        elevated = isDragging,
                        onRemove = { onRemove(document) },
                        onOpen = { onOpen(document) },
                    )
                }
            }
        }
        AddReceiptCard(uploading = uploading, onAdd = onAdd)
    }
}

@Composable
private fun ReceiptThumbnailEdit(
    document: ExpenseDocument,
    elevated: Boolean,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)

    Box(modifier = Modifier.size(84.dp)) {
        Surface(
            modifier = Modifier.size(84.dp).clickable(onClick = onOpen),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = if (elevated) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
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
                Icons.Outlined.Close,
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
                    Icons.Outlined.Add,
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
