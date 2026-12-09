package io.github.emilshain.ettle.ui.expenses

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.pressScale
import coil.compose.AsyncImage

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

/**
 * One receipt, opened to read: full screen over a dim background, with a close button.
 * Pinch to zoom, drag to pan, double-tap to zoom in or out. Zoom runs on the app springs.
 */
@Composable
fun ReceiptPreview(document: ExpenseDocument, onDismiss: () -> Unit) {
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (opened) 0.32f else 0f,
        animationSpec = SpliitMotion.effectsDefault(),
        label = "receipt scrim",
    )
    val enterScale by animateFloatAsState(
        targetValue = if (opened) 1f else 0.92f,
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt enter scale",
    )
    var targetScale by remember { mutableFloatStateOf(1f) }
    var targetOffset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scale by animateFloatAsState(
        targetValue = targetScale * enterScale,
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt zoom",
    )
    val offset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = SpliitMotion.spatialFast(),
        label = "receipt pan",
    )
    fun clampOffset(value: Offset, zoom: Float): Offset {
        if (zoom <= 1.01f) return Offset.Zero
        val limit = 1200f * (zoom - 1f)
        return Offset(value.x.coerceIn(-limit, limit), value.y.coerceIn(-limit, limit))
    }
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (targetScale * zoomChange).coerceIn(1f, MaxReceiptZoom)
        targetScale = next
        targetOffset = clampOffset(targetOffset + panChange, next)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
                .onSizeChanged { containerSize = it },
        ) {
            AsyncImage(
                model = document.url,
                contentDescription = "Receipt photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .transformable(transformableState)
                    .pointerInput(document.url) {
                        detectTapGestures(onDoubleTap = { tap ->
                            if (targetScale > 1.01f) {
                                targetScale = 1f
                                targetOffset = Offset.Zero
                            } else {
                                val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                val zoom = DoubleTapReceiptZoom
                                targetScale = zoom
                                targetOffset = clampOffset(
                                    Offset((tap.x - center.x) * (1f - zoom), (tap.y - center.y) * (1f - zoom)),
                                    zoom,
                                )
                            }
                        })
                    },
            )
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
