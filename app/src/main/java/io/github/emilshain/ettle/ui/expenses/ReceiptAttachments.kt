package io.github.emilshain.ettle.ui.expenses

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.pressScale
import coil.compose.AsyncImage

/**
 * The receipt photographs on an expense, and the button that adds one.
 *
 * This is the same feature the web app has: a photo of the receipt travels with the expense, so
 * everyone splitting it can see what was actually paid for. The thumbnail is the photograph
 * itself — the receipt is the evidence, and a name like "IMG_2041.jpg" is not.
 *
 * The strip grows with its contents on a spatial spring rather than snapping a tile in, so a
 * photo that has just finished uploading settles into the row instead of appearing beside it.
 */
@Composable
fun ReceiptAttachments(
    documents: List<ExpenseDocument>,
    uploading: Boolean,
    failure: String?,
    onAdd: () -> Unit,
    onRemove: (ExpenseDocument) -> Unit,
    onOpen: (ExpenseDocument) -> Unit = {},
    onReorder: (List<ExpenseDocument>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // The heading is a form heading, like "Paid for": the title on the left, the fact that
    // matters on the same line, in the same 13sp. The count is this section's "Select all",
    // which is what makes it read as one more part of the form rather than a label dropped in.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Receipts",
            style = SpliitType.SectionHeader,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        if (documents.isNotEmpty()) {
            Text(
                text = if (documents.size == 1) "1 photo" else "${documents.size} photos",
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(Modifier.height(2.dp))

    // One row, reorderable by hold and move. The plus card always sits at the end.
    ReorderableReceiptRow(
        documents = documents,
        uploading = uploading,
        onReorder = onReorder,
        onAdd = onAdd,
        onRemove = onRemove,
        onOpen = onOpen,
        modifier = modifier.fillMaxWidth().animateContentSize(SpliitMotion.spatialDefault()),
    )

    failure?.let { message ->
        Text(
            text = message,
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ReceiptThumbnail(document: ExpenseDocument, onRemove: () -> Unit, onOpen: () -> Unit = {}) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SpliitDimens.TileCorner)

    Box(modifier = Modifier.size(84.dp)) {
        Surface(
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

        // A small circle, not an icon button: the tile is the receipt, and the only thing that
        // may sit on it is the way to take it off.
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
