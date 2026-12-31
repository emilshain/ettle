package io.github.emilshain.ettle.ui.expenses

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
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
import io.github.emilshain.ettle.ui.theme.Money
import io.github.emilshain.ettle.ui.theme.MoneySize
import io.github.emilshain.ettle.ui.theme.Monogram
import io.github.emilshain.ettle.ui.theme.MonogramPalette
import io.github.emilshain.ettle.ui.theme.SkeletonCard
import io.github.emilshain.ettle.ui.theme.SkeletonRow
import io.github.emilshain.ettle.ui.theme.SkeletonSection
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.TornReceiptShape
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val payable = actorId?.let { shares[it] }?.let { formatter.string(it) } ?: "—"
    val participantLabel = when (expense.paidFor.size) {
        0 -> "No participants"
        1 -> "1 participant"
        else -> "${expense.paidFor.size} participants"
    }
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
                Column(
                    modifier = Modifier.padding(SpliitDimens.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(60.dp),
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CategoryIcons.icon(expense.category),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = expense.title,
                                style = SpliitType.Title,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = expenseDateLabel(expense.expenseDate),
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (expense.isReimbursement) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Text(
                                            text = "Reimbursement",
                                            style = SpliitType.Overline,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 2.dp,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Overline("Total amount")
                            Money(
                                value = formatter.string(expense.amount),
                                size = MoneySize.HERO,
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ReceiptDetailRow(label = "Paid by") {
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
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReceiptDetailRow(label = "Split") {
                                ReceiptPill(text = splitLabel(expense.splitMode))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReceiptDetailRow(label = "Category") {
                                ReceiptPill(
                                    text = expense.category?.name ?: "Uncategorised",
                                    icon = CategoryIcons.icon(expense.category),
                                )
                            }
                        }
                    }

                    if (expense.documents.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Overline("Attachments")
                            ReceiptStrip(
                                documents = expense.documents,
                                onOpen = { preview = it },
                                origins = origins,
                            )
                        }
                    }

                    expense.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Overline("Note")
                                Text(
                                    text = notes,
                                    style = SpliitType.Secondary,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // What the reader of the receipt actually owes, at the foot of it.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Extra at the foot: the tear cuts into the card below this row.
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Payable",
                                style = SpliitType.RowTitle,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = payable,
                                style = SpliitType.Title,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space100)) {
            Row(
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Symbols.People,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = participantLabel,
                    style = SpliitType.SectionHeader,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expense.paidFor.isNotEmpty()) {
                Surface(
                    onClick = onEdit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(SpliitDimens.CardCorner),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column {
                        expense.paidFor.forEachIndexed { index, share ->
                            val participant = participants.firstOrNull {
                                it.id == share.participantId
                            }
                            val name = participant?.name ?: "Someone"
                            val position = participants.indexOfFirst {
                                it.id == share.participantId
                            }.coerceAtLeast(0)
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(
                                        horizontal = SpliitDimens.RowPaddingHorizontal,
                                    ),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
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
                                    size = 38.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (share.participantId == actorId) {
                                            "$name (You)"
                                        } else {
                                            name
                                        },
                                        style = SpliitType.RowTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Share",
                                        style = SpliitType.Secondary,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = formatter.string(shares[share.participantId] ?: 0),
                                    style = SpliitType.RowTitle,
                                )
                            }
                        }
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
private fun ReceiptDetailRow(
    label: String,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun ReceiptPill(text: String, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
