package io.github.emilshain.ettle.ui.expenses

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.SplitMode
import io.github.emilshain.ettle.domain.ExpenseShares
import io.github.emilshain.ettle.domain.MoneyFormatter
import io.github.emilshain.ettle.domain.expenseDateLabel
import io.github.emilshain.ettle.ui.theme.flexibleTopBarScrollBehavior
import io.github.emilshain.ettle.ui.theme.CategoryIcons
import io.github.emilshain.ettle.ui.theme.EmptyArtShape
import io.github.emilshain.ettle.ui.theme.EmptyState
import io.github.emilshain.ettle.ui.theme.EmptyStateArt
import io.github.emilshain.ettle.ui.theme.ExpressiveMenu
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.MonogramPalette
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.TornReceiptShape
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import java.util.Locale

/**
 * One expense, read rather than edited.
 *
 * The list answers "what happened lately"; this answers "what is this one", in the order the
 * questions come: what it was, who paid and how much, how it was split, and what each person
 * carries. Editing is a button, not the default — a mis-tap on a list row used to open a form
 * whose only safe exit was back.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpenseDetailScreen(
    expense: ExpenseDetails?,
    isLoading: Boolean,
    failure: String?,
    formatter: MoneyFormatter,
    actorId: String?,
    participants: List<Participant>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val scrollBehavior = flexibleTopBarScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Expense") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Symbols.ArrowBack, contentDescription = "Back")
                    }
                },
                // Two things are done to an expense — changing it and being rid of it — and
                // both are menu items rather than buttons: neither is what the screen is for.
                actions = {
                    if (expense != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Symbols.MoreVert,
                                    contentDescription = "Expense actions",
                                )
                            }
                            ExpressiveMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                ExpressiveMenuItem(
                                    text = "Edit",
                                    leadingIcon = Symbols.Edit,
                                    onClick = {
                                        menuOpen = false
                                        onEdit()
                                    },
                                )
                                ExpressiveMenuItem(
                                    text = "Delete",
                                    leadingIcon = Symbols.DeleteOutline,
                                    destructive = true,
                                    onClick = {
                                        menuOpen = false
                                        onDelete()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            when {
                expense != null -> Receipt(
                    expense = expense,
                    formatter = formatter,
                    actorId = actorId,
                    participants = participants,
                    onEdit = onEdit,
                )

                isLoading -> ReceiptSkeleton()

                else -> EmptyState(
                    art = EmptyStateArt.Icon(Symbols.Warning, EmptyArtShape.Sunny),
                    title = "Couldn’t load the expense",
                    description = failure ?: "The server didn’t respond.",
                ) {
                    Button(onClick = onRetry) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
private fun Receipt(
    expense: ExpenseDetails,
    formatter: MoneyFormatter,
    actorId: String?,
    participants: List<Participant>,
    onEdit: () -> Unit,
) {
    // Exactly the numbers the balances tab charges, from the one definition of a share.
    val shares = remember(expense.id, expense.amount, expense.splitMode) {
        ExpenseShares.shares(expense.id, expense.amount, expense.splitMode, expense.paidFor)
    }
    val payerPosition = participants.indexOfFirst { it.id == expense.paidBy.id }.coerceAtLeast(0)
    var preview by remember(expense.id) { mutableStateOf<ExpenseDocument?>(null) }
    val origins = remember(expense.id) { ReceiptOrigins() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth(),
            shape = TornReceiptShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                Column(modifier = Modifier.padding(SpliitDimens.CardPadding)) {
                    Text(
                        text = expense.title,
                        style = SpliitType.Title,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = expenseDateLabel(expense.expenseDate),
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Overline("Paid by")
                            Spacer(Modifier.size(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Monogram(
                                    name = expense.paidBy.name,
                                    colorIndex = MonogramPalette.indexAtPosition(payerPosition),
                                    size = 28.dp,
                                )
                                Text(
                                    text = expense.paidBy.name,
                                    style = SpliitType.RowTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Overline("Total amount")
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = formatter.string(expense.amount),
                                style = SpliitType.Title,
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Overline("Split type")
                            Spacer(Modifier.size(8.dp))
                            Chip(text = splitLabel(expense.splitMode))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Overline("Category")
                            Spacer(Modifier.size(8.dp))
                            Chip(
                                text = expense.category?.name ?: "Uncategorised",
                                icon = CategoryIcons.icon(expense.category),
                            )
                        }
                    }

                    if (expense.documents.isNotEmpty()) {
                        Spacer(Modifier.size(16.dp))
                        ReceiptStrip(
                            documents = expense.documents,
                            onOpen = { preview = it },
                            origins = origins,
                        )
                    }

                    expense.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                        Spacer(Modifier.size(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.size(12.dp))
                        Text(text = notes, style = SpliitType.Secondary)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // What the reader of the receipt actually owes, at the foot of it.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Extra at the foot: the tear cuts into the card below this row.
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Payable",
                        style = SpliitType.RowTitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = actorId?.let { shares[it] }?.let { formatter.string(it) } ?: "—",
                        style = SpliitType.Title,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space0)) {
            Row(
                modifier = Modifier.padding(
                    start = 4.dp,
                    top = 4.dp,
                    // The heading is not part of the stack below it: its own space is what keeps
                    // it a caption on the list rather than the first card's top edge.
                    bottom = SpliitDimens.Space100,
                ),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Symbols.People,
                    contentDescription = "Participants",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = expense.paidFor.size.toString(),
                    style = SpliitType.SectionHeader,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            expense.paidFor.forEachIndexed { index, share ->
                val participant = participants.firstOrNull { it.id == share.participantId }
                val name = participant?.name ?: "Someone"
                val position = participants.indexOfFirst { it.id == share.participantId }
                    .coerceAtLeast(0)

                // One stack, like every other list of cards in the app: the people named on the
                // receipt share small corners with their neighbours and take the large one at the
                // two ends, so they read as one list of who pays what rather than as a handful of
                // tiles that happen to have the same size.
                Surface(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (index == 0) SpliitDimens.Space0 else SpliitDimens.CardGap),
                    shape = stackedCardShape(
                        first = index == 0,
                        last = index == expense.paidFor.lastIndex,
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = SpliitDimens.RowPaddingHorizontal,
                                vertical = SpliitDimens.RowPaddingVertical,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Monogram(
                            name = name,
                            colorIndex = MonogramPalette.indexAtPosition(position),
                            size = 36.dp,
                        )
                        Text(
                            text = if (share.participantId == actorId) "$name (You)" else name,
                            style = SpliitType.RowTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatter.string(shares[share.participantId] ?: 0),
                            style = SpliitType.RowTitle,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.size(8.dp))
    }

    preview?.let { document ->
        val index = expense.documents.indexOfFirst { it.id == document.id }.coerceAtLeast(0)
        ReceiptPreview(
            documents = expense.documents,
            initialIndex = index,
            onDismiss = { preview = null },
            origins = origins,
        )
    }
}

@Composable
private fun Overline(text: String) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = SpliitType.Overline,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Chip(text: String, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(SpliitDimens.ChipCorner),
        color = MaterialTheme.colorScheme.outlineVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = text,
                style = SpliitType.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun splitLabel(mode: SplitMode): String = when (mode) {
    SplitMode.EVENLY -> "Equally"
    SplitMode.BY_SHARES -> "By shares"
    SplitMode.BY_PERCENTAGE -> "By percentage"
    SplitMode.BY_AMOUNT -> "By amount"
}

/** The receipt, before the expense arrives. */
@Composable
private fun ReceiptSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonCard(height = 220.dp, shape = RoundedCornerShape(SpliitDimens.CardCorner))
        SkeletonSection(modifier = Modifier.padding(top = 8.dp))
        repeat(3) { SkeletonRow(trailingWidth = 64.dp) }
    }
}
