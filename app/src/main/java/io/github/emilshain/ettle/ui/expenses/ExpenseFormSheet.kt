package io.github.emilshain.ettle.ui.expenses

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.DefaultSplit
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.ExpenseCategory
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.SplitMode
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.data.remote.TrpcServerException
import io.github.emilshain.ettle.domain.ExpenseFormDraft
import io.github.emilshain.ettle.domain.Failures
import io.github.emilshain.ettle.domain.ParticipantShare
import io.github.emilshain.ettle.domain.PayerPartLedger
import io.github.emilshain.ettle.domain.PayerPayment
import io.github.emilshain.ettle.domain.ReceiptPhotos
import io.github.emilshain.ettle.domain.dateLabel
import io.github.emilshain.ettle.ui.theme.CategoryIcons
import io.github.emilshain.ettle.ui.theme.ExpandChevron
import io.github.emilshain.ettle.ui.theme.ExpressiveMenu
import io.github.emilshain.ettle.ui.theme.ExpressiveMenuItem
import io.github.emilshain.ettle.ui.theme.LocalSpliitColors
import io.github.emilshain.ettle.ui.theme.Money
import io.github.emilshain.ettle.ui.theme.MoneySize
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import java.io.File
import java.io.IOException
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The most receipt photographs one expense may carry.
 *
 * Spliit's web app caps the list at 100 documents per expense, so this form stops at the same
 * number: past it the server would refuse the whole save, not just the extra photographs.
 */
private const val MaxReceiptsPerExpense = 100

/**
 * Creating and editing an expense — who paid, how much, and how it's divided.
 *
 * The split picker is four segments over one list of participants, as the reference draws it;
 * what each share comes to is printed beside the name, from the same apportionment the balances
 * tab uses.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormSheet(
    container: AppContainer,
    group: Group,
    /** The expense being edited, or null for a new one. */
    editing: ExpenseDetails?,
    initialDraft: ExpenseFormDraft,
    /** The ID a new expense is created under: it decides who is offered the odd cent. */
    mintedExpenseId: String,
    /** What the category picker offers. Empty while the instance has not answered. */
    categories: List<ExpenseCategory>,
    /** Whether this group's instance stores receipt photographs: off, the section is not shown. */
    receiptsEnabled: Boolean = true,
    /** The instance this group is on: an expense is written to the server the group is on. */
    instanceUrl: String,
    actorId: String?,
    /**
     * Whether the page behind the form has just failed to read this group. When it has, saving
     * does not try the instance again: it is kept in the outbox and sent once the group can be
     * read, rather than holding the form open for a timeout that already failed.
     */
    readsFailed: Boolean = false,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    var draft by remember(initialDraft, editing?.id) { mutableStateOf(initialDraft) }
    var hasAttemptedSave by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var payerMenuOpen by remember { mutableStateOf(false) }
    var uploadingReceipt by remember { mutableStateOf(false) }
    var receiptFailure by remember { mutableStateOf<String?>(null) }
    // The cap is told once, when the add tile is pressed at it, and not kept as a line under
    // the row: nothing is wrong with the expense, the person simply asked for one photo more.
    var limitReached by remember { mutableStateOf(false) }
    var receiptPreview by remember { mutableStateOf<io.github.emilshain.ettle.data.model.ExpenseDocument?>(null) }

    val client = remember(instanceUrl) { container.client(instanceUrl) }
    val expenseId = editing?.id ?: mintedExpenseId
    // A bill paid by several people is several creates in a row, and a save can stop between
    // them. The ledger holds the ID of each part and the parts the server has taken, so pressing
    // Save again sends what is left instead of the whole bill a second time.
    val ledger = remember(group.id, editing?.id) { PayerPartLedger(expenseId) }
    val shares = if (draft.showsShareAmounts) draft.shareAmounts(expenseId) else null
    // The category a settlement is filed under. The server's own list names it Payment;
    // the id keeps a settlement valid even before the categories arrive.
    val paymentCategory = remember(categories) {
        categories.firstOrNull { it.name.equals("Payment", ignoreCase = true) }
            ?: ExpenseCategory(id = 1, grouping = "Uncategorized", name = "Payment")
    }
    val amountTextStyle = amountStyle(MaterialTheme.colorScheme.onSurface)
    val amountHintStyle = amountStyle(MaterialTheme.colorScheme.onSurfaceVariant)
    // The figure is written the way this region writes numbers: grouped, with its own separators.
    val amountGrouping = remember { AmountGrouping() }
    // The band is the field: a figure this large is tapped, not aimed at, so a tap anywhere on
    // the amount's line puts the caret in it.
    val amountFocus = remember { FocusRequester() }
    // Whether the caret was in the amount a frame ago: a calculation is worked out when the
    // field is left, so it must know that it was entered rather than merely seen.
    var amountWasFocused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    // The photograph the camera is writing to, between the tap and its result.
    var cameraTarget by remember { mutableStateOf<Uri?>(null) }

    /**
     * Reads the photograph and sends it, trying each of [candidates] in turn.
     *
     * Every file picked is uploaded in turn, and each one that succeeds joins the expense even
     * if another fails, so one bad file does not lose the rest. Failures are gathered and shown
     * together at the end.
     */
    fun upload(candidates: List<Uri>) {
        uploadingReceipt = true
        receiptFailure = null
        scope.launch {
            val failures = mutableListOf<String>()
            // What the expense can still hold. Anything past the cap is not read or sent.
            val room = (MaxReceiptsPerExpense - draft.documents.size).coerceAtLeast(0)
            val accepted = candidates.take(room)
            if (accepted.size < candidates.size) {
                limitReached = true
            }
            try {
                for (candidate in accepted) {
                    try {
                        val photo = withContext(Dispatchers.IO) {
                            ReceiptPhotos.read(context, candidate)
                        }
                        val document = client.uploadDocument(
                            bytes = photo.bytes,
                            mimeType = photo.mimeType,
                            fileName = photo.fileName,
                            width = photo.width,
                            height = photo.height,
                        )
                        draft = draft.copy(documents = draft.documents + document)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        failures += Failures.message(error, "Couldn’t add a receipt.")
                    }
                }
                if (failures.isNotEmpty()) {
                    receiptFailure = if (failures.size == 1) {
                        failures.single()
                    } else {
                        "${failures.size} receipts couldn’t be added. ${failures.first()}"
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } finally {
                uploadingReceipt = false
            }
        }
    }

    // A receipt is uploaded the moment it is picked, not when the expense is saved: the photo is
    // somebody's evidence that the expense happened, and losing the form must not lose it.
    //
    // The picker is the system's own: one chooser offering the camera and the file app, so the
    // photo comes from wherever it actually is. The camera writes into a file this app owns and
    // hands back through the FileProvider, which is why a picture taken here reads back as
    // reliably as one chosen from storage.
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data
        // Several files at once: the picker returns them as a clip of URIs when more than one
        // is chosen, and as a single URI when one is. A camera shot counts on its own: it is
        // in neither place, only in the file it was asked to write into.
        val picked = mutableListOf<Uri>()
        val clip = data?.clipData
        if (clip != null) {
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index).uri?.let { picked += it }
            }
        }
        data?.data?.let { picked += it }
        (listOfNotNull(cameraTarget)).forEach { camera ->
            if (camera !in picked && picked.isEmpty()) picked += camera
        }
        val chosen = picked.distinct()
        if (chosen.isNotEmpty()) upload(chosen)
    }

    fun pickReceipt() {
        val target = runCatching {
            val directory = File(context.cacheDir, "receipts").apply { mkdirs() }
            val file = File.createTempFile("receipt-", ".jpg", directory)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
        if (target == null) {
            // No provider to hand a camera: the file app still works, and says so if it does not.
            receiptFailure = "This phone can’t take a photo here. Choose a file instead."
            return
        }
        cameraTarget = target
        val capture = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, target)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val files = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            // The web app accepts only JPEG and PNG receipts, so the file app is asked for
            // those two types and no others — the same list its picker declares. `type` can
            // name only one pattern, so it stays open and EXTRA_MIME_TYPES carries the exact
            // list. The camera capture above is unaffected (it writes JPEG), and several
            // files can still be picked at once.
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("image/jpeg", "image/png"),
            )
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        receiptPicker.launch(
            Intent.createChooser(files, "Add a receipt").apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(capture))
            },
        )
    }

    /** Whether a failure means nothing was sent, rather than the server refusing what was sent. */
    fun offline(error: Exception): Boolean =
        error is IOException && error !is TrpcServerException

    /**
     * Keeps a change that could not be sent, so closing the app does not lose it.
     *
     * The request is stored exactly as it was built, which is what lets it be sent later without
     * the form existing any more.
     */
    suspend fun queue(
        values: io.github.emilshain.ettle.data.remote.ExpenseFormValues,
        key: String = expenseId,
        asUpdate: Boolean = false,
    ) {
        val category = categories.firstOrNull { it.id == values.category }
        // What is waiting decides what this is. An edit to an expense the server has never seen
        // is still a create: written as an update it would ask the server to change something
        // it does not have, and the waiting create would be replaced by a request that fails.
        val waiting = container.outbox.forGroup(group.id).firstOrNull { it.key == key }
        val kind = when {
            // An expense this bill has already written, waiting to be corrected rather than made.
            asUpdate -> PendingExpense.Kind.UPDATE
            editing == null -> PendingExpense.Kind.CREATE
            waiting?.kind == PendingExpense.Kind.CREATE -> PendingExpense.Kind.CREATE
            // The expense being edited is on the server already; every part beside it — a payer
            // added by editing the bill into several — is an expense the server has not seen.
            editing.id == key -> PendingExpense.Kind.UPDATE
            else -> PendingExpense.Kind.CREATE
        }
        val savedBase = if (kind == PendingExpense.Kind.UPDATE) {
            waiting?.takeIf { it.kind == PendingExpense.Kind.UPDATE }?.base
                ?: editing?.takeIf { it.id == key }?.let { old ->
                    PendingExpense.Base(
                        title = old.title,
                        amount = old.amount,
                        categoryId = old.categoryId,
                        categoryName = old.category?.name,
                        categoryGrouping = old.category?.grouping,
                        paidById = old.paidById,
                        paidFor = old.paidFor.map {
                            PendingExpense.PaidFor(it.participantId, it.shares)
                        },
                        isReimbursement = old.isReimbursement,
                        splitMode = old.splitMode,
                    )
                }
        } else {
            null
        }
        container.outbox.put(
            PendingExpense(
                key = key,
                groupId = group.id,
                kind = kind,
                valuesJson = values.toJson().toString(),
                actorId = actorId,
                title = values.title,
                amount = values.amount,
                expenseDateEpochMillis = draft.expenseDate
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli(),
                categoryId = values.category,
                categoryName = category?.name,
                categoryGrouping = category?.grouping,
                paidById = values.paidBy,
                paidFor = values.paidFor.map {
                    PendingExpense.PaidFor(it.participant, it.shares)
                },
                isReimbursement = values.isReimbursement,
                splitMode = values.splitMode,
                documents = values.documents,
                notes = values.notes,
                queuedAtEpochMillis = System.currentTimeMillis(),
                base = savedBase,
            ),
        )
    }

    fun save() {
        // A figure that is still an expression is a figure the person meant: work it out before
        // the form is read, so Save does not need the field to be left first.
        draft = draft.copy(amountText = draft.resolvedAmountText())
        hasAttemptedSave = true
        val values = draft.formValues ?: return
        // A bill several people paid for is not one expense: the server takes one payer, so it
        // is written as one expense per payer, each carrying that payer's part of the split.
        // One payer (the ordinary case) is one write, exactly as before.
        val parts = draft.multiPayerValues()
        val writes: List<Pair<String, io.github.emilshain.ettle.data.remote.ExpenseFormValues>> =
            if (parts != null) {
                // The first part is written under the ID the form previewed the split with, so
                // the shares on screen are the shares stored. The rest get IDs of their own,
                // minted once and kept: a retried save must not write a part twice.
                ledger.writes(parts)
            } else {
                listOf(expenseId to values)
            }
        isSaving = true
        scope.launch {
            try {
                // The save is instant: the change is written to the local outbox right away, so
                // the form can close and the row shows up at once. The instance is reached
                // afterwards, in the background, by the group screen's pending sync. Nothing
                // here waits for the network, and a slow or missing connection cannot hold the
                // form open.
                ledger.pending(writes).forEach { (id, part) ->
                    queue(part, id, asUpdate = ledger.written(id))
                }
                // A split remembered locally does not depend on the server having taken the
                // expense, so it is kept the moment the change is saved.
                if (draft.saveSplitAsDefault && draft.isSplitWorthRemembering) {
                    container.recentGroups.setDefaultSplit(
                        DefaultSplit.remembering(values, group.participants),
                        group.id,
                    )
                }
                onSaved()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failure = Failures.message(error, "Couldn’t save the expense.")
            } finally {
                isSaving = false
            }
        }
    }

    // A form is not a peek: dragging it is how a long one gets closed by accident while the
    // thumb is scrolling its fields. The gestures are off and the handle is gone, so the only
    // ways out are the Cancel button, the scrim and back - all of them deliberate.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.weight(1f))
                Text(if (editing == null) "New expense" else "Edit expense", style = SpliitType.RowTitle)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { save() }, enabled = !isSaving) {
                    Text(when { isSaving -> "Saving…"; editing == null -> "Create"; else -> "Save" })
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The amount leads the form: it is what the expense is, and it is read before
                // anything else. It sits on the page itself rather than on a plate — the figure
                // is the loudest thing here without a box drawn around it — in a band with twice
                // the air of a field, so the title under it reads as the next thought.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // The band is the field: a figure this large is tapped, not aimed at, so a
                        // tap anywhere on it puts the caret in the amount.
                        .padding(vertical = SpliitDimens.Space400 + SpliitDimens.Space200)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            amountFocus.requestFocus()
                            keyboard?.show()
                        },
                ) {
                    if (draft.conversionRequired) {
                        // A converted amount is read rather than typed, so it is one centred line.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SpliitDimens.Space100),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.currency,
                                style = SpliitType.Title,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(SpliitDimens.Space50))
                            val total = draft.amountMinorUnits
                            if (total == null) {
                                Text(text = "—", style = amountHintStyle)
                            } else {
                                Money(
                                    value = groupFormatter(group).string(total),
                                    size = MoneySize.HERO,
                                )
                            }
                        }
                    } else {
                        // The field runs the whole band and draws the symbol inside itself, so the
                        // two are one centred statement: a short figure sits in the middle of the
                        // page, and a long one takes the room the symbol leaves and scrolls within
                        // itself rather than pushing the symbol off the edge.
                        val amountFieldState = rememberTextFieldState(initialText = draft.amountText)
                        // The last amount the field typed or took from the draft. This keeps a
                        // stale draft value from being written back over newer typing and
                        // moving the cursor to the end.
                        val lastReportedAmount = remember { mutableStateOf(draft.amountText) }
                        LaunchedEffect(amountFieldState) {
                            snapshotFlow { amountFieldState.text.toString() }.collect { text ->
                                if (text != lastReportedAmount.value) {
                                    lastReportedAmount.value = text
                                    if (text != draft.amountText) {
                                        draft = draft.copy(amountText = text)
                                    }
                                }
                            }
                        }
                        LaunchedEffect(draft.amountText) {
                            if (draft.amountText != lastReportedAmount.value) {
                                lastReportedAmount.value = draft.amountText
                                if (amountFieldState.text.toString() != draft.amountText) {
                                    amountFieldState.setTextAndPlaceCursorAtEnd(draft.amountText)
                                }
                            }
                        }
                        BasicTextField(
                            state = amountFieldState,
                            textStyle = amountTextStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            outputTransformation = OutputTransformation {
                                amountGrouping.run { transformOutput() }
                            },
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SpliitDimens.Space100)
                                .focusRequester(amountFocus)
                                // Tapping the next field, a button or the page itself leaves the
                                // amount; that is when a calculation in it becomes its answer.
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        amountWasFocused = true
                                    } else if (amountWasFocused) {
                                        amountWasFocused = false
                                        draft = draft.copy(amountText = draft.resolvedAmountText())
                                    }
                                },
                            // A text field fills the width it is offered, so a Row that centres
                            // its children never moves them: the field took the whole line and the
                            // figure began at the left edge. The figure is therefore given the
                            // width its drawn text needs — the symbol and that box are what the
                            // Row centres, and the pair sits on the middle of the page.
                            decorator = { field ->
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val measurer = rememberTextMeasurer()
                                    val density = LocalDensity.current
                                    val symbolWidth = measurer.measure(
                                        text = AnnotatedString(group.currency),
                                        style = SpliitType.Title,
                                        maxLines = 1,
                                    ).size.width
                                    // Grouped, because the separators are drawn too.
                                    val shown = amountGrouping.group(draft.amountText)
                                    val figureWidth = if (shown.isEmpty()) {
                                        // Nothing typed yet: the box holds the hint.
                                        measurer.measure(
                                            text = AnnotatedString("0"),
                                            style = amountHintStyle,
                                            maxLines = 1,
                                        ).size.width
                                    } else {
                                        measurer.measure(
                                            text = shown,
                                            style = amountTextStyle,
                                            maxLines = 1,
                                        ).size.width
                                    }
                                    // A couple of pixels past the last digit, so its caret is visible.
                                    val caret = with(density) { 2.dp.roundToPx() }
                                    val gap = with(density) { SpliitDimens.Space50.roundToPx() }
                                    // A figure too long for the page keeps the room the symbol leaves
                                    // and scrolls within it, rather than pushing the symbol off.
                                    val room = (constraints.maxWidth - symbolWidth - gap)
                                        .coerceAtLeast(caret)
                                    val fieldWidth = with(density) {
                                        (figureWidth + caret).coerceIn(caret, room).toDp()
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = group.currency,
                                            style = SpliitType.Title,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(SpliitDimens.Space50))
                                        Box(
                                            modifier = Modifier.width(fieldWidth),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            // The hint starts where the first digit will, and moves
                                            // with the figure as the pair re-centres.
                                            if (draft.amountText.isEmpty()) {
                                                Text(
                                                    text = "0",
                                                    style = amountHintStyle,
                                                    modifier = Modifier.padding(start = 2.dp),
                                                )
                                            }
                                            field()
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
                problemText(
                    draft,
                    hasAttemptedSave,
                    ExpenseFormDraft.Problem.AmountMissing,
                    ExpenseFormDraft.Problem.AmountNotANumber,
                    ExpenseFormDraft.Problem.AmountZero,
                    ExpenseFormDraft.Problem.AmountTooLarge,
                )

                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { draft = draft.copy(title = it) },
                    label = { Text("What was it for?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                problemText(draft, hasAttemptedSave, ExpenseFormDraft.Problem.TitleTooShort)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { datePickerOpen = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Date", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Text(dateLabel(draft.expenseDate))
                }

                // The payer: one row, one menu. A group is a handful of people.
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { payerMenuOpen = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Paid by", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.weight(1f))
                        Text(
                            // The row says who paid, or that several people did — the names
                            // themselves are in the dialog, where their amounts are.
                            text = if (draft.isMultiPayer) {
                                "${draft.payerAmounts.size} people"
                            } else {
                                group.participants.firstOrNull { it.id == draft.paidById }?.name
                                    ?: "Choose"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ExpandChevron(
                                expanded = payerMenuOpen,
                            )
                    }
                    ExpressiveMenu(
                        expanded = payerMenuOpen,
                        onDismissRequest = { payerMenuOpen = false },
                    ) {
                        // Spliit stores one payer per expense, and the web app's totals have to
                        // agree with this one's: a bill paid by several people is sent as one
                        // expense per payer, the split scaled down to each. Editing works the
                        // same way — the expense already on the server becomes the first payer's
                        // part, and the other payers are added beside it.
                        if (!draft.isReimbursement) {
                            ExpressiveMenuItem(
                                text = "Multiple payers…",
                                selected = draft.isMultiPayer,
                                onClick = {
                                    payerMenuOpen = false
                                    if (draft.payerPayments.isEmpty()) {
                                        draft = draft.copy(
                                            payerPayments = group.participants.map { participant ->
                                                PayerPayment(
                                                    participantId = participant.id,
                                                    amountText = if (participant.id == draft.paidById) {
                                                        draft.amountText
                                                    } else {
                                                        ""
                                                    },
                                                )
                                            },
                                        )
                                    }
                                },
                            )
                        }
                        group.participants.forEach { participant ->
                            ExpressiveMenuItem(
                                text = participant.name,
                                selected = !draft.isMultiPayer && participant.id == draft.paidById,
                                onClick = {
                                    payerMenuOpen = false
                                    val next = draft.copy(
                                        paidById = participant.id,
                                        payerPayments = emptyList(),
                                    )
                                    // A reimbursement always has somebody else to pay back.
                                    val needsRecipient = next.isReimbursement &&
                                        next.includedParticipants.none { it.id != participant.id }
                                    val recipient = if (needsRecipient) {
                                        next.participants.firstOrNull { it.id != participant.id }
                                    } else {
                                        null
                                    }
                                    draft = if (recipient != null) {
                                        next.copy(
                                            participants = next.participants.map {
                                                it.copy(isIncluded = it.id == recipient.id)
                                            },
                                        )
                                    } else {
                                        next
                                    }
                                },
                            )
                        }
                    }
                }
                problemText(draft, hasAttemptedSave, ExpenseFormDraft.Problem.PayerMissing)

                // What each payer put in, on the page itself rather than behind a dialog: the
                // amounts being typed and the figure they have to add up to belong on one
                // screen, so the sum can be watched while it is being built.
                if (draft.payerPayments.isNotEmpty()) {
                    Text(
                        text = "What each person put in. Together they must be the whole expense.",
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    group.participants.forEach { participant ->
                        val payment = draft.payerPayments
                            .firstOrNull { it.participantId == participant.id }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space150),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = participant.name,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            OutlinedTextField(
                                value = payment?.amountText.orEmpty(),
                                onValueChange = { text ->
                                    val payments = draft.payerPayments.toMutableList()
                                    val index = payments
                                        .indexOfFirst { it.participantId == participant.id }
                                    val entry = PayerPayment(participant.id, text)
                                    if (index >= 0) payments[index] = entry else payments += entry
                                    draft = draft.copy(payerPayments = payments)
                                },
                                singleLine = true,
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                ),
                                modifier = Modifier.width(132.dp),
                            )
                        }
                    }
                    PayerAllocationHint(draft, group)
                    if (hasAttemptedSave) {
                        draft.problems.filter {
                            it is ExpenseFormDraft.Problem.PayerAmountNotANumber ||
                                it is ExpenseFormDraft.Problem.PayerAmountNotPositive
                        }.forEach { FieldError(it.message) }
                    }
                }

                if (draft.isReimbursement) {
                    // A reimbursement is always filed as Payment, so the picker is not offered:
                    // the row stays as a quiet statement of the category the app chose.
                    val category = categories.firstOrNull { it.id == draft.categoryId }
                        ?: paymentCategory
                    ReimbursementCategoryRow(category)
                } else {
                    CategoryPicker(
                        categories = categories,
                        selectedId = draft.categoryId,
                        onSelect = { draft = draft.copy(categoryId = it) },
                    )
                }

                // The whole row is the switch: a tap anywhere on the line changes it, not
                // only the small control at its end. The Switch itself is not clickable a
                // second time, so one tap makes one change.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = draft.isReimbursement,
                            role = Role.Switch,
                            onValueChange = { on ->
                                draft = if (on) {
                                    draft.asReimbursement(paymentCategory.id)
                                } else {
                                    draft.withoutReimbursement()
                                }
                            },
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("This is a reimbursement", modifier = Modifier.weight(1f))
                    Switch(
                        checked = draft.isReimbursement,
                        onCheckedChange = null,
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

                // The split, as the reference presents it: the mode, then who is in it, then
                // what each of them owes.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Paid for", style = SpliitType.SectionHeader)
                    Spacer(Modifier.weight(1f))
                    if (!draft.isReimbursement) {
                        TextButton(
                            onClick = {
                                draft = draft.setAllParticipantsIncluded(!draft.allParticipantsIncluded)
                            },
                        ) {
                            Text(if (draft.allParticipantsIncluded) "Select none" else "Select all")
                        }
                    }
                }

                if (draft.isReimbursement) {
                    // A reimbursement is one person handing the whole amount to one other, so
                    // the split modes and the multi-select list have nothing to say here.
                    Text(
                        text = "The whole amount goes to one person.",
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ReimbursementRecipientList(
                        draft = draft,
                        onSelect = { id ->
                            draft = draft.copy(
                                splitMode = SplitMode.EVENLY,
                                participants = draft.participants.map {
                                    it.copy(isIncluded = it.id == id)
                                },
                            )
                        },
                    )
                } else {
                val splitModeShapes = SplitMode.entries.mapIndexed { index, _ ->
                    when {
                        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        index == SplitMode.entries.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                }
                ButtonGroup(
                    overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        ButtonGroupDefaults.ConnectedSpaceBetween,
                    ),
                ) {
                    SplitMode.entries.forEachIndexed { index, mode ->
                        splitModeItem(
                            mode = mode,
                            checked = draft.splitMode == mode,
                            shapes = splitModeShapes[index],
                            onSelect = { draft = draft.copy(splitMode = mode) },
                        )
                    }
                }

                SplitStatus(draft, hasAttemptedSave, group)

                // The people being split between are one stack of cards, the same as a day's
                // expenses in the list: shared sides take the small corner, the ends take the
                // card's own. The form spaces its own children 8dp apart, so the stack owns
                // its spacing instead, and the gap between two of its cards is exactly the
                // stack gap every other stack in the app uses. A plain run of rows read as a
                // form; this reads as the group it is.
                Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space0)) {
                    draft.participants.forEachIndexed { index, participant ->
                        val cardShape = stackedCardShape(
                            first = index == 0,
                            last = index == draft.participants.lastIndex,
                        )
                        val onChangeIncluded: (Boolean) -> Unit = { included ->
                            draft = draft.copy(
                                participants = draft.participants.map {
                                    if (it.id == participant.id) {
                                        it.copy(isIncluded = included)
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = if (index == 0) {
                                        SpliitDimens.Space0
                                    } else {
                                        SpliitDimens.CardGap
                                    },
                                ),
                            shape = cardShape,
                            // The sheet itself is already `surfaceContainerLow`, so a card in that
                            // role would be white on white. One step up the tonal ladder is what
                            // makes the stack visible inside a sheet.
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            // The whole card is the check: the tap area and its ripple cover the
                            // card's padding as well as the row inside it, clipped to the card's
                            // corners. A tap is read by its position, so a tap on the field
                            // inside gives the field the focus and leaves the check alone, while
                            // a tap anywhere else on the card changes the check.
                            Box(
                                modifier = Modifier
                                    .clip(cardShape)
                                    .toggleable(
                                        value = participant.isIncluded,
                                        role = Role.Checkbox,
                                        onValueChange = onChangeIncluded,
                                    ),
                            ) {
                                val fieldFocus = remember(participant.id) { FocusRequester() }
                                val fieldInteraction = remember(participant.id) { MutableInteractionSource() }
                                var fieldBounds by remember(participant.id) {
                                    mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
                                }
                                var rowCoordinates by remember(participant.id) {
                                    mutableStateOf<LayoutCoordinates?>(null)
                                }
                                Column(
                                    modifier = Modifier
                                        .padding(
                                            horizontal = SpliitDimens.RowPaddingHorizontal,
                                            vertical = if (
                                                !participant.isIncluded ||
                                                    draft.splitMode == SplitMode.EVENLY
                                            ) {
                                                SpliitDimens.RowPaddingHorizontal
                                            } else {
                                                SpliitDimens.Space100
                                            },
                                        )
                                        .onGloballyPositioned { rowCoordinates = it }
                                        .pointerInput(participant.id, participant.isIncluded, draft.splitMode, fieldBounds, rowCoordinates) {
                                            detectTapGestures { offset ->
                                                val windowOffset = rowCoordinates?.localToWindow(offset) ?: offset
                                                if (typedFieldVisible(participant, draft.splitMode) &&
                                                    fieldBounds.contains(windowOffset)
                                                ) {
                                                    fieldFocus.requestFocus()
                                                } else {
                                                    onChangeIncluded(!participant.isIncluded)
                                                }
                                            }
                                        },
                                ) {
                                    ParticipantRow(
                                        participant = participant,
                                        splitMode = draft.splitMode,
                                        shareAmount = shares?.get(participant.id),
                                        moneyFormatter = groupFormatter(group),
                                        fieldFocus = fieldFocus,
                                        fieldInteraction = fieldInteraction,
                                        onFieldBounds = { fieldBounds = it },
                                        onChangeValue = { value ->
                                            draft = draft.copy(
                                                participants = draft.participants.map {
                                                    if (it.id == participant.id) {
                                                        it.copy(valueText = value)
                                                    } else {
                                                        it
                                                    }
                                                },
                                            )
                                        },
                                    )
                                    if (hasAttemptedSave) {
                                        draft.problemsForParticipant(participant.id).firstOrNull()?.let {
                                            FieldError(it.message)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }

                // Splitting by amount is the one mode where a total is typed by hand and then
                // divided up, which is exactly the shape of a bill with tax on it. The tax is
                // added to the total and shared equally, so what is sent is still one BY_AMOUNT
                // expense whose shares add up to its amount.
                if (draft.splitMode == SplitMode.BY_AMOUNT) {
                    OutlinedTextField(
                        value = draft.taxText,
                        onValueChange = { draft = draft.copy(taxText = it).rebalanced() },
                        label = { Text("Tax, split equally") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        suffix = { Text(groupFormatter(group).currencySymbol) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    problemText(
                        draft,
                        hasAttemptedSave,
                        ExpenseFormDraft.Problem.TaxNotANumber,
                        ExpenseFormDraft.Problem.TaxNegative,
                    )
                }

                if (draft.isSplitWorthRemembering) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = draft.saveSplitAsDefault,
                                role = Role.Switch,
                                onValueChange = { draft = draft.copy(saveSplitAsDefault = it) },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Save as default split", modifier = Modifier.weight(1f))
                        Switch(
                            checked = draft.saveSplitAsDefault,
                            onCheckedChange = null,
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { draft = draft.copy(notes = it) },
                    label = { Text("Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Documents are opt-in on a Spliit instance. Where the server has no bucket,
                // offering the button would be offering an upload that can only be refused, so
                // the row is not there at all.
                if (receiptsEnabled) {
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

                    ReceiptAttachments(
                        documents = draft.documents,
                        uploading = uploadingReceipt,
                        failure = receiptFailure,
                        onAdd = {
                            if (!uploadingReceipt) {
                                if (draft.documents.size >= MaxReceiptsPerExpense) {
                                    limitReached = true
                                } else {
                                    pickReceipt()
                                }
                            }
                        },
                        onRemove = { document ->
                            draft = draft.copy(
                                documents = draft.documents.filterNot { it.id == document.id },
                            )
                        },
                        onOpen = { document -> receiptPreview = document },
                        onReorder = { order -> draft = draft.copy(documents = order) },
                    )
                }

                // Deleting the whole expense is a different, heavier act than removing one
                // photograph. A rule and a gap keep it out of the receipts block.
                if (editing != null) {
                    HorizontalDivider(modifier = Modifier.padding(top = 20.dp))
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            scope.launch {
                                isSaving = true
                                try {
                                    client.call(
                                        SpliitApi.deleteExpense(group.id, editing.id, actorId),
                                    )
                                    onSaved()
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    failure = Failures.message(error, "Couldn’t delete the expense.")
                                } finally {
                                    isSaving = false
                                }
                            }
                        },
                    ) {
                        Icon(Symbols.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete expense", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    receiptPreview?.let { document ->
        val index = draft.documents.indexOfFirst { it.id == document.id }.coerceAtLeast(0)
        ReceiptPreview(documents = draft.documents, initialIndex = index, onDismiss = { receiptPreview = null })
    }

    if (datePickerOpen) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = draft.expenseDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            draft = draft.copy(
                                expenseDate = java.time.Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate(),
                            )
                        }
                        datePickerOpen = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = state)
        }
    }

    failure?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { failure = null },
            title = { Text("Couldn’t save the expense") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { failure = null }) { Text("OK") } },
        )
    }

    if (limitReached) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { limitReached = false },
            title = { Text("Receipt limit reached") },
            text = {
                Text("An expense can hold up to $MaxReceiptsPerExpense receipt photos.")
            },
            confirmButton = {
                TextButton(onClick = { limitReached = false }) { Text("OK") }
            },
        )
    }
}

/**
 * How far the split being typed is from covering the bill, as money or as percent.
 *
 * Only the remainder is stated. How much has already been allocated is the sum of the rows on
 * screen, so printing it too would be saying the same figure twice. Over the total is an error:
 * the parts have to be the expense, not more than it.
 *
 * It sits above the rows rather than under them: the figure being typed is watched against it,
 * and a note that has scrolled off the bottom is a note nobody reads while typing. Its colour is
 * the same gauge: the error colour over the total, the money-positive green once the parts are
 * exactly the expense, and quiet ink while there is still something to allocate.
 */
@Composable
private fun SplitStatus(draft: ExpenseFormDraft, hasAttemptedSave: Boolean, group: Group) {
    val problem = if (hasAttemptedSave) {
        draft.problems.firstOrNull {
            it is ExpenseFormDraft.Problem.AmountsDoNotSumToTotal ||
                it is ExpenseFormDraft.Problem.PercentagesDoNotSumTo100 ||
                it is ExpenseFormDraft.Problem.NoParticipantsSelected ||
                it is ExpenseFormDraft.Problem.ShareNotPositive ||
                it is ExpenseFormDraft.Problem.ShareNotANumber
        }
    } else {
        null
    }
    if (problem != null) {
        FieldError(problem.message)
        return
    }

    val remainder = draft.unallocated
    val text = when {
        remainder == null || remainder == 0 -> draft.splitMode.explanation

        draft.splitMode == SplitMode.BY_AMOUNT -> {
            val amount = groupFormatter(group).string(kotlin.math.abs(remainder))
            if (remainder > 0) "$amount still to allocate." else "$amount over the total."
        }

        draft.splitMode == SplitMode.BY_PERCENTAGE -> {
            val percent = kotlin.math.abs(remainder) / 100.0
            val label = if (percent % 1.0 == 0.0) percent.toInt().toString() else percent.toString()
            if (remainder > 0) "$label% still to allocate." else "$label% over 100%."
        }

        else -> draft.splitMode.explanation
    }
    Text(
        text = text,
        style = SpliitType.Secondary,
        // The line is the split's own gauge: red while the parts exceed the whole, green once
        // they are exactly it, and the page's quiet ink in between.
        color = when {
            remainder == null -> MaterialTheme.colorScheme.onSurfaceVariant
            remainder < 0 -> MaterialTheme.colorScheme.error
            remainder == 0 -> LocalSpliitColors.current.moneyPositive
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

/**
 * What the payers' parts still leave of the bill.
 *
 * Spliit has one payer per expense, so these amounts are not stored on one — they are what the
 * expense is split into when it is saved, one part per payer. The sum is the whole point, and it
 * is said as what is missing: what has been put in is the sum of the fields just above.
 */
@Composable
private fun PayerAllocationHint(draft: ExpenseFormDraft, group: Group) {
    val total = draft.amountMinorUnits
    if (total == null) {
        Text(
            text = "Enter the amount first.",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val remaining = total - draft.payerAmounts.sumOf { it.second }
    val text = when {
        remaining > 0 -> "${groupFormatter(group).string(remaining)} still to allocate."
        remaining < 0 -> "${groupFormatter(group).string(-remaining)} over the total."
        else -> "Every part is allocated."
    }
    Text(
        text = text,
        style = SpliitType.Secondary,
        color = when {
            remaining < 0 -> MaterialTheme.colorScheme.error
            remaining > 0 -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> LocalSpliitColors.current.moneyPositive
        },
    )
}

@Composable
private fun ReimbursementCategoryRow(category: ExpenseCategory) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Category",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = CategoryIcons.icon(category),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * The one person a reimbursement pays back.
 *
 * A repayment goes from the payer to one other person, so the list is a single choice rather than
 * the multi-select stack an ordinary split uses. The payer's own row is greyed out: paying
 * yourself back is not a settlement.
 */
@Composable
private fun ReimbursementRecipientList(
    draft: ExpenseFormDraft,
    onSelect: (String) -> Unit,
) {
    val canPaySomeoneElse = draft.participants.any { it.id != draft.paidById }
    Column(verticalArrangement = Arrangement.spacedBy(SpliitDimens.Space0)) {
        draft.participants.forEachIndexed { index, participant ->
            val cardShape = stackedCardShape(
                first = index == 0,
                last = index == draft.participants.lastIndex,
            )
            val isPayer = participant.id == draft.paidById
            val enabled = !isPayer || !canPaySomeoneElse
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) SpliitDimens.Space0 else SpliitDimens.CardGap,
                    ),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .selectable(
                            selected = participant.isIncluded,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(participant.id) },
                        )
                        .padding(
                            horizontal = SpliitDimens.RowPaddingHorizontal,
                            vertical = SpliitDimens.Space100,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = participant.isIncluded,
                        onClick = null,
                        enabled = enabled,
                    )
                    Spacer(Modifier.width(SpliitDimens.Space100))
                    Text(
                        text = participant.name,
                        modifier = Modifier.weight(1f),
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticipantRow(
    participant: ParticipantShare,
    splitMode: SplitMode,
    shareAmount: Int?,
    moneyFormatter: io.github.emilshain.ettle.domain.MoneyFormatter,
    fieldFocus: FocusRequester = remember { FocusRequester() },
    fieldInteraction: MutableInteractionSource = remember { MutableInteractionSource() },
    onFieldBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    onChangeValue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val share = shareAmount?.takeIf { participant.isIncluded }
    val typed = typedFieldVisible(participant, splitMode)

    // One line, always: the name and what the share comes to on the left, whatever the mode
    // asks the person to type on the right. The amount used to be a row of its own under the
    // whole card, which in Percent — where the field is as tall as a field — left it stranded
    // near the bottom edge as if it belonged to the card rather than to the person.
    // The check belongs to the whole card around this row, so a tap on the name or the amount
    // includes or leaves out that person, padding included. A field on the line still takes
    // its own tap for typing, and does not change the check.
    Column(modifier = modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = participant.isIncluded, onCheckedChange = null)
        Spacer(Modifier.width(SpliitDimens.Space100))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(participant.name)
            // Where a value is typed on the right, the share sits right under the name it
            // belongs to: second line of the name, not a footnote to the card.
            if (typed && share != null) {
                Money(
                    value = moneyFormatter.string(share),
                    size = MoneySize.SUPPORT,
                )
            }
        }

        if (typed) {
            OutlinedTextField(
                value = participant.valueText,
                onValueChange = onChangeValue,
                interactionSource = fieldInteraction,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .width(100.dp)
                    .focusRequester(fieldFocus)
                    .onGloballyPositioned { onFieldBounds(it.boundsInWindow()) },
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = splitMode.unitLabel(moneyFormatter.currencySymbol),
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (share != null) {
            // Evenly: nothing is typed per person, so the share is the row's trailing value
            // and takes the right edge itself, level with the name.
            Money(
                value = moneyFormatter.string(share),
                size = MoneySize.ROW,
            )
        }
    }
    }
}

private fun ButtonGroupScope.splitModeItem(
    mode: SplitMode,
    checked: Boolean,
    shapes: ToggleButtonShapes,
    onSelect: () -> Unit,
) {
    val itemModifier = Modifier.weight(1f)
    customItem(
        buttonGroupContent = {
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect() },
                modifier = itemModifier,
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = SpliitDimens.Space100),
            ) {
                Text(mode.label, maxLines = 1, softWrap = false)
            }
        },
        menuContent = { state ->
            ExpressiveMenuItem(
                text = mode.label,
                selected = checked,
                onClick = {
                    state.dismiss()
                    onSelect()
                },
            )
        },
    )
}

private fun typedFieldVisible(participant: ParticipantShare, splitMode: SplitMode): Boolean =
    participant.isIncluded && splitMode != SplitMode.EVENLY

@Composable
private fun problemText(
    draft: ExpenseFormDraft,
    hasAttemptedSave: Boolean,
    vararg candidates: ExpenseFormDraft.Problem,
) {
    if (!hasAttemptedSave) return
    val problem = draft.problems.firstOrNull { it in candidates } ?: return
    FieldError(problem.message)
}

@Composable
private fun FieldError(text: String) {
    Text(text = text, style = SpliitType.Secondary, color = MaterialTheme.colorScheme.error)
}

private val SplitMode.label: String
    get() = when (this) {
        SplitMode.EVENLY -> "Evenly"
        SplitMode.BY_SHARES -> "Shares"
        SplitMode.BY_PERCENTAGE -> "Percent"
        SplitMode.BY_AMOUNT -> "Amount"
    }

private val SplitMode.explanation: String
    get() = when (this) {
        SplitMode.EVENLY -> "Everyone selected pays an equal part."
        SplitMode.BY_SHARES -> "Give anyone paying a larger part more shares."
        SplitMode.BY_PERCENTAGE -> "Percentages must add up to 100."
        SplitMode.BY_AMOUNT -> "Amounts must add up to the expense total."
    }

private fun SplitMode.unitLabel(currency: String): String = when (this) {
    SplitMode.EVENLY -> ""
    SplitMode.BY_SHARES -> "shares"
    SplitMode.BY_PERCENTAGE -> "%"
    SplitMode.BY_AMOUNT -> currency
}

/**
 * The amount's type: the display face, larger than the page states any other number, at the
 * regular weight — the figure is the page's subject, and it is stated once rather than shouted.
 *
 * Aligned to the start of the box that holds it, while the symbol and that box are centred as a
 * pair: a field that centres its own (empty) line puts the caret in the middle of the width it was
 * given, which is how the cursor ended up sitting inside the zero.
 */
@Composable
private fun amountStyle(color: Color): TextStyle = SpliitType.Display.copy(
    fontSize = 44.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = (-0.6).sp,
    color = color,
    textAlign = TextAlign.Start,
)

/**
 * Writes a typed amount the way the region writes numbers: "1234567" reads "1,234,567".
 *
 * Only the display is grouped — the field still holds what was typed, so a comma the person did
 * not type never has to be taken out again before the figure is parsed. The separators and the
 * group sizes come from the device's locale, which needs no location permission. A calculation
 * being worked out is left alone: its symbols and brackets are not a figure yet.
 */
internal class AmountGrouping(private val locale: Locale = Locale.getDefault()) : OutputTransformation {

    private val symbols = DecimalFormatSymbols(locale)
    private val decimalSeparator = symbols.decimalSeparator
    private val groupingSeparator = symbols.groupingSeparator
    private val groupingSize: Int
    private val secondaryGroupingSize: Int

    init {
        // The region decides both the separator and whether it groups in threes or, as the
        // subcontinent does, in twos after the first three — the pattern says which: "#,##0"
        // is one repeated group, "#,##,##0" a wide one followed by narrow ones.
        val pattern = (NumberFormat.getIntegerInstance(locale) as? DecimalFormat)
            ?.toPattern()
            ?.substringBefore('.')
            ?: "#,##0"
        val groups = pattern.split(',').map { group -> group.count { it == '0' || it == '#' } }
        groupingSize = groups.lastOrNull()?.takeIf { it > 0 } ?: 3
        secondaryGroupingSize = groups.getOrNull(groups.size - 2)
            ?.takeIf { it > 0 && groups.size > 2 }
            ?: groupingSize
    }

    fun group(original: String): String {
        // Either separator, because the keyboard and the person disagree with the region often
        // enough to matter: a decimal point typed on a phone set to a comma region (or the other
        // way round) is a decimal point, and refusing it dropped the grouping for the whole
        // figure. Two separators in one number is still not a number.
        if (original.any { !it.isDigit() && it != '.' && it != ',' } ||
            original.count { it == '.' || it == ',' } > 1
        ) {
            return original
        }

        val separatorAt = original.indexOfFirst { it == '.' || it == ',' }
        val wholeLength = if (separatorAt >= 0) separatorAt else original.length

        // The digits a separator goes before, counted from the right in the region's groups.
        val breaks = HashSet<Int>()
        var end = wholeLength
        var size = groupingSize
        while (end > size) {
            breaks.add(end - size)
            end -= size
            size = secondaryGroupingSize
        }

        val builder = StringBuilder(original.length + breaks.size)
        var out = 0
        for (i in original.indices) {
            if (i in breaks) {
                builder.append(groupingSeparator)
                out++
            }
            // The region's own decimal separator, whichever one was typed.
            builder.append(if (i == separatorAt) decimalSeparator else original[i])
            out++
        }
        return builder.toString()
    }

    override fun TextFieldBuffer.transformOutput() {
        val raw = toString()
        if (raw.any { !it.isDigit() && it != '.' && it != ',' } ||
            raw.count { it == '.' || it == ',' } > 1
        ) {
            return
        }
        val separatorAt = raw.indexOfFirst { it == '.' || it == ',' }
        val wholeLength = if (separatorAt >= 0) separatorAt else raw.length
        // Insert only the separators, from the end so earlier indices stay valid. Replacing
        // the whole text made the field lose the cursor's place in the middle of a figure.
        var end = wholeLength
        var size = groupingSize
        val breaks = ArrayList<Int>()
        while (end > size) {
            breaks.add(end - size)
            end -= size
            size = secondaryGroupingSize
        }
        if (separatorAt >= 0 && raw[separatorAt] != decimalSeparator) {
            replace(separatorAt, separatorAt + 1, decimalSeparator.toString())
        }
        for (index in breaks.sortedDescending()) {
            replace(index, index, groupingSeparator.toString())
        }
    }
}

private fun groupFormatter(group: Group): io.github.emilshain.ettle.domain.MoneyFormatter =
    io.github.emilshain.ettle.domain.MoneyFormatter(group.currency, group.currencyCode)
