package io.github.emilshain.ettle.data.local

import android.content.Context
import io.github.emilshain.ettle.data.model.DocumentCount
import io.github.emilshain.ettle.data.model.ExpenseCategory
import io.github.emilshain.ettle.data.model.ExpenseDocument
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.SplitMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant

/**
 * An expense change that has not reached the server yet.
 *
 * Spliit has no offline API, so the only honest thing the app can do when a save cannot be sent
 * is to keep the change here, show it as waiting, and send it the next time the instance answers.
 * The record holds everything needed both to draw the row and to send the request later: the
 * request as the JSON the create/update procedure takes, and enough of the form to render a
 * pending row without asking the network for anything.
 *
 * *filesDir*, not *cacheDir*: this is data the person entered, and the system must not clear it
 * under storage pressure the way it may clear a snapshot of data the server still has.
 */
@Serializable
data class PendingExpense(
    /** The expense ID the request will use; also the row's key while it waits. */
    val key: String,
    val groupId: String,
    val kind: Kind,
    /** The serialized `ExpenseFormValues`, for a create or an update. */
    val valuesJson: String? = null,
    val actorId: String? = null,
    val title: String = "",
    val amount: Int = 0,
    val expenseDateEpochMillis: Long = 0L,
    val categoryId: Int = 0,
    val categoryName: String? = null,
    val categoryGrouping: String? = null,
    val paidById: String = "",
    val paidFor: List<PaidFor> = emptyList(),
    val isReimbursement: Boolean = false,
    val splitMode: SplitMode = SplitMode.EVENLY,
    val documents: List<ExpenseDocument> = emptyList(),
    val notes: String? = null,
    val queuedAtEpochMillis: Long = 0L,
    /** The server's version of an edited expense, kept so totals can replace it exactly. */
    val base: Base? = null,
) {
    enum class Kind { CREATE, UPDATE, DELETE }

    @Serializable
    data class PaidFor(val participantId: String, val shares: Int)

    @Serializable
    data class Base(
        val title: String = "",
        val amount: Int = 0,
        val categoryId: Int = 0,
        val categoryName: String? = null,
        val categoryGrouping: String? = null,
        val paidById: String = "",
        val paidFor: List<PaidFor> = emptyList(),
        val isReimbursement: Boolean = false,
        val splitMode: SplitMode = SplitMode.EVENLY,
    )

    private fun payer(group: Group?, id: String): Participant =
        group?.participants?.firstOrNull { it.id == id }
            ?: Participant(id = id, name = "Someone")

    private fun category(id: Int, name: String?, grouping: String?): ExpenseCategory? =
        id.takeIf { it != 0 }?.let { categoryId ->
            ExpenseCategory(
                id = categoryId,
                grouping = grouping ?: "Uncategorized",
                name = name ?: "General",
            )
        }

    private fun shareRows(
        group: Group?,
        rows: List<PaidFor>,
    ): List<ExpenseListItem.PaidFor> = rows.map { share ->
        ExpenseListItem.PaidFor(
            participant = payer(group, share.participantId),
            shares = share.shares,
        )
    }

    /** The row this change draws while it waits, for a create that has never been on the server. */
    fun toListItem(group: Group?): ExpenseListItem? {
        if (kind != Kind.CREATE) return null
        return toRow(group)
    }

    /** The waiting values as a list row, whatever the kind. */
    fun toRow(group: Group?): ExpenseListItem = ExpenseListItem(
        id = key,
        title = title,
        amount = amount,
        createdAt = Instant.ofEpochMilli(queuedAtEpochMillis),
        expenseDate = Instant.ofEpochMilli(expenseDateEpochMillis),
        isReimbursement = isReimbursement,
        splitMode = splitMode,
        category = category(categoryId, categoryName, categoryGrouping),
        paidBy = payer(group, paidById),
        paidFor = shareRows(group, paidFor),
        counts = DocumentCount(documents.size),
    )

    /** The server's version as a row, for taking its old values out of the totals. */
    fun baseRow(group: Group?): ExpenseListItem? {
        val saved = base ?: return null
        return ExpenseListItem(
            id = key,
            title = saved.title,
            amount = saved.amount,
            createdAt = Instant.ofEpochMilli(queuedAtEpochMillis),
            expenseDate = Instant.ofEpochMilli(expenseDateEpochMillis),
            isReimbursement = saved.isReimbursement,
            splitMode = saved.splitMode,
            category = category(saved.categoryId, saved.categoryName, saved.categoryGrouping),
            paidBy = payer(group, saved.paidById),
            paidFor = shareRows(group, saved.paidFor),
        )
    }

    /** The server's row with this waiting edit drawn over it, so the card is not stale. */
    fun applyTo(row: ExpenseListItem, group: Group?): ExpenseListItem = row.copy(
        title = title,
        amount = amount,
        expenseDate = Instant.ofEpochMilli(expenseDateEpochMillis),
        isReimbursement = isReimbursement,
        splitMode = splitMode,
        category = category(categoryId, categoryName, categoryGrouping),
        paidBy = payer(group, paidById),
        paidFor = shareRows(group, paidFor),
        counts = DocumentCount(documents.size),
    )
}

/**
 * Every expense change still waiting to be sent, across every group.
 *
 * One JSON file in `filesDir`, rewritten on every change. The list is short — a handful of edits
 * made while a phone was out of signal — so reading and writing all of it costs nothing, and a
 * single file cannot half-apply the way many small ones could.
 */
class ExpenseOutbox(context: Context) {

    private val file = File(context.applicationContext.filesDir, "expense-outbox.json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Serialises the read-modify-write of the single file.
     *
     * A [Mutex] rather than a `synchronized` block: the work under it goes to the IO pool, and a
     * thread held across a suspension point is how a background pool ends up with no threads.
     */
    private val mutex = Mutex()

    suspend fun all(): List<PendingExpense> = mutex.withLock { readLocked() }

    suspend fun forGroup(groupId: String): List<PendingExpense> = all().filter { it.groupId == groupId }

    /** Adds or replaces the change for one expense: the newest version of it is the one to send. */
    suspend fun put(pending: PendingExpense) = mutex.withLock {
        val rows = readLocked().toMutableList()
        val previous = rows.firstOrNull {
            it.groupId == pending.groupId && it.key == pending.key
        }
        rows.removeAll { it.groupId == pending.groupId && it.key == pending.key }
        // A create replaced by a newer create may already have reached the server before the
        // network dropped. Keep the older values so an ID conflict can be recognised as ours.
        val next = if (pending.kind == PendingExpense.Kind.CREATE &&
            previous?.kind == PendingExpense.Kind.CREATE
        ) {
            pending.copy(
                base = PendingExpense.Base(
                    title = previous.title,
                    amount = previous.amount,
                    categoryId = previous.categoryId,
                    categoryName = previous.categoryName,
                    categoryGrouping = previous.categoryGrouping,
                    paidById = previous.paidById,
                    paidFor = previous.paidFor,
                    isReimbursement = previous.isReimbursement,
                    splitMode = previous.splitMode,
                ),
            )
        } else {
            pending
        }
        rows += next
        writeLocked(rows)
    }

    /** Removes every waiting change for one expense, old or new. */
    suspend fun remove(pending: PendingExpense) = mutex.withLock {
        writeLocked(readLocked().filterNot { it.groupId == pending.groupId && it.key == pending.key })
    }

    /**
     * Removes a sent change only when it is still the newest one.
     *
     * Edit can save a newer version while the old one is in flight. Removing by key alone
     * would delete that newer version, so only an exact match is removed here.
     */
    suspend fun removeIfCurrent(pending: PendingExpense) = mutex.withLock {
        val rows = readLocked()
        val kept = rows.filterNot { it == pending }
        if (kept.size != rows.size) writeLocked(kept)
    }

    /**
     * Settles a create the server accepted.
     *
     * A newer edit saved while the create was in flight is still waiting under the same key.
     * The expense now exists on the server, so that newer create becomes an update whose base
     * is the version that just landed. Future totals then replace the right server row.
     */
    suspend fun settleCreate(sent: PendingExpense, keepAsUpdate: Boolean = false) = mutex.withLock {
        val rows = readLocked().toMutableList()
        val index = rows.indexOfFirst { it.groupId == sent.groupId && it.key == sent.key }
        if (index < 0) return@withLock
        val current = rows[index]
        if (current == sent && !keepAsUpdate) {
            rows.removeAt(index)
            writeLocked(rows)
        } else if (current.kind == PendingExpense.Kind.CREATE) {
            rows[index] = current.copy(
                kind = PendingExpense.Kind.UPDATE,
                base = PendingExpense.Base(
                    title = sent.title,
                    amount = sent.amount,
                    categoryId = sent.categoryId,
                    categoryName = sent.categoryName,
                    categoryGrouping = sent.categoryGrouping,
                    paidById = sent.paidById,
                    paidFor = sent.paidFor,
                    isReimbursement = sent.isReimbursement,
                    splitMode = sent.splitMode,
                ),
            )
            writeLocked(rows)
        }
    }

    /** Moves a waiting create to a fresh ID, for an ID that already belongs to another row. */
    suspend fun rekey(old: PendingExpense, newKey: String) = mutex.withLock {
        val rows = readLocked()
        var changed = false
        val next = rows.map { row ->
            if (row.groupId == old.groupId && row.key == old.key && row.kind == PendingExpense.Kind.CREATE) {
                changed = true
                row.copy(key = newKey)
            } else {
                row
            }
        }
        if (changed) writeLocked(next)
    }

    suspend fun forget(groupId: String) = mutex.withLock {
        writeLocked(readLocked().filterNot { it.groupId == groupId })
    }

    /** Reading and writing the outbox is a file of its own; neither belongs on the main thread. */
    private suspend fun readLocked(): List<PendingExpense> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) emptyList()
            else json.decodeFromString(serializer, file.readText())
        }.getOrDefault(emptyList())
    }

    private suspend fun writeLocked(rows: List<PendingExpense>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val temporary = File(file.parentFile, "${file.name}.tmp")
                temporary.writeText(json.encodeToString(serializer, rows))
                if (!temporary.renameTo(file)) {
                    file.writeText(temporary.readText())
                    temporary.delete()
                }
            }
        }

    private companion object {
        /** The file is always the same shape, whatever Kotlin infers from the call site. */
        val serializer: KSerializer<List<PendingExpense>> =
            ListSerializer(PendingExpense.serializer())
    }
}
