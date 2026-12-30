package io.github.emilshain.ettle.ui.group

// Deleting, with a way back. Part of [GroupScreenModel].

import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.data.remote.TrpcServerException
import io.github.emilshain.ettle.domain.Failures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * Takes the expense off the screen and starts the undo window.
 *
 * The row goes immediately, because a delete that waits five seconds to look deleted is a
 * delete that gets tapped twice. The request is what waits.
 */
fun GroupScreenModel.requestDelete(expense: ExpenseListItem) {
    // One at a time: deleting a second expense settles the first rather than queueing it,
    // which keeps "Undo" meaning the thing that just disappeared.
    commitPendingDeletion()
    pendingDeletion = GroupScreenModel.PendingDeletion(
        expense = expense,
        index = expenses.indexOfFirst { it.id == expense.id }.takeIf { it >= 0 },
        searchIndex = searchResults.indexOfFirst { it.id == expense.id }.takeIf { it >= 0 },
        actorId = actorId,
    )
    expenses = expenses.filterNot { it.id == expense.id }
    searchResults = searchResults.filterNot { it.id == expense.id }

    deletionJob?.cancel()
    deletionJob = scope.launch {
        delay(GroupScreenModel.UNDO_WINDOW)
        // Forget the handle before committing: committing cancels whatever is in
        // `deletionJob`, which at this point is this task, and a cancelled task would carry
        // the cancellation into the request.
        deletionJob = null
        commitPendingDeletion()
    }
}

/**
 * The same delete, for a screen that has an expense's identity rather than the row it came
 * from: the expense detail knows everything about one expense except where it sat.
 */
fun GroupScreenModel.requestDelete(expenseId: String) {
    val item = expenses.firstOrNull { it.id == expenseId }
        ?: searchResults.firstOrNull { it.id == expenseId }
        ?: return
    requestDelete(item)
}

/** Puts the row back where it was. Nothing was ever sent, so nothing needs undoing. */
fun GroupScreenModel.undoDelete() {
    deletionJob?.cancel()
    deletionJob = null
    val pending = pendingDeletion ?: return
    pendingDeletion = null

    // Back where it was, and only there: a row that came from the results goes back into
    // the results.
    pending.index?.let { was ->
        expenses = expenses.toMutableList().apply {
            add(was.coerceAtMost(size), pending.expense)
        }
    }

    val searchIndex = pending.searchIndex
    if (searchIndex != null && searchIndex <= searchResults.size) {
        searchResults = searchResults.toMutableList().apply {
            add(searchIndex, pending.expense)
        }
    }
}

/** Sends the delete the undo window was holding back. */
fun GroupScreenModel.commitPendingDeletion() {
    val pending = pendingDeletion ?: return
    deletionJob?.cancel()
    deletionJob = null
    pendingDeletion = null

    scope.launch {
        // Wait for a send in flight to finish first: a waiting create may just have reached
        // the server, and then it has to be deleted there instead of only forgotten here.
        var base: PendingExpense.Base? = null
        val wasWaitingCreate = flushMutex.withLock {
            val waiting = container.outbox.forGroup(groupId)
                .firstOrNull { it.key == pending.expense.id }
            base = waiting?.takeIf { it.kind == PendingExpense.Kind.UPDATE }?.base
            if (waiting?.kind == PendingExpense.Kind.CREATE) {
                container.outbox.remove(waiting)
                true
            } else {
                false
            }
        }
        if (wasWaitingCreate) {
            refreshPending()
            return@launch
        }
        val current = client ?: return@launch
        try {
            current.call(SpliitApi.deleteExpense(groupId, pending.expense.id, pending.actorId))
            reloadAfterExpenseChangeNow()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (isAlreadyGone(error)) {
                reloadAfterExpenseChangeNow()
                return@launch
            }
            if (isOfflineNetworkFailure(error)) {
                // The delete is kept, and the row stays gone: the intention is the data, not
                // the row. It will be sent when the instance answers.
                container.outbox.put(pendingDelete(pending.expense, pending.actorId, base))
                isOffline = true
                refreshPending()
                return@launch
            }
            // The server still has it, so the screen should too.
            pending.index?.let { was ->
                expenses = expenses.toMutableList().apply {
                    add(was.coerceAtMost(size), pending.expense)
                }
            }
            val searchIndex = pending.searchIndex
            if (searchIndex != null && searchIndex <= searchResults.size) {
                searchResults = searchResults.toMutableList().apply {
                    add(searchIndex, pending.expense)
                }
            }
            expensesFailure = Failures.message(error)
        }
    }
}

/**
 * Deletes several expenses at once, for a list that is selecting.
 *
 * A selection has no undo window to hang a single row off, so the rows leave together and
 * each delete is sent in turn. A row that could not be sent is kept in the outbox exactly as
 * a single delete would be; a row the server refused comes back to the list and says why,
 * because a bulk action that silently drops what it could not do is worse than none.
 *
 * A row that has never reached the server — a create still waiting in the outbox — is not
 * deleted at all: the way to get rid of it is to forget the change, which is what this does.
 */
fun GroupScreenModel.deleteExpenses(ids: Collection<String>) {
    if (ids.isEmpty()) return
    val chosen = ids.toList()
    val queued = pendingExpenses.filter { it.key in ids }
    val removed = expenses.filter { it.id in ids }
    val removedSearch = searchResults.filter { it.id in ids }

    expenses = expenses.filterNot { it.id in ids }
    searchResults = searchResults.filterNot { it.id in ids }
    // A queued create is only a row here; the server has never seen it. It leaves the screen
    // now, and the outbox itself is rewritten below, off the main thread.
    pendingExpenses = pendingExpenses.filterNot { it.key in ids }

    scope.launch {
        // A queued create that a send in flight finishes now exists on the server, so after
        // the wait it must be deleted there too, not only forgotten from the outbox.
        val extraDeletes = mutableListOf<ExpenseListItem>()
        flushMutex.withLock {
            val currentQueued = container.outbox.forGroup(groupId)
            for (pending in queued) {
                val stillQueued = currentQueued.any {
                    it.groupId == pending.groupId && it.key == pending.key
                }
                if (stillQueued) {
                    container.outbox.remove(pending)
                } else if (pending.kind == PendingExpense.Kind.CREATE) {
                    extraDeletes += pending.toRow(group)
                }
            }
        }
        refreshPending()
        val current = client ?: return@launch
        var failure: String? = null
        val refused = mutableListOf<ExpenseListItem>()
        val targets = removed + extraDeletes.filterNot { row -> removed.any { it.id == row.id } }
        for (item in targets) {
            try {
                current.call(SpliitApi.deleteExpense(groupId, item.id, actorId))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (isAlreadyGone(error)) continue
                if (isOfflineNetworkFailure(error)) {
                    val base = queued.firstOrNull {
                        it.key == item.id && it.kind == PendingExpense.Kind.UPDATE
                    }?.base
                    container.outbox.put(pendingDelete(item, actorId, base))
                    isOffline = true
                } else {
                    refused += item
                    if (failure == null) failure = Failures.message(error)
                }
            }
        }
        if (refused.isNotEmpty()) {
            val known = expenses.mapTo(HashSet()) { it.id }
            expenses = (expenses + refused.filterNot { it.id in known }).sortedByDescending {
                it.expenseDate
            }
            val knownInSearch = searchResults.mapTo(HashSet()) { it.id }
            searchResults = (searchResults + removedSearch.filter {
                it.id in refused.map { refusedRow -> refusedRow.id }
            }.filterNot { it.id in knownInSearch })
        }
        refreshPending()
        failure?.let { expensesFailure = it }
        reloadAfterExpenseChangeNow()
    }
}

/** Closes the window on the way out of the screen. */
fun GroupScreenModel.flushPendingDeletion() {
    val pending = pendingDeletion ?: return
    deletionJob?.cancel()
    deletionJob = null
    pendingDeletion = null

    val current = client ?: return
    scope.launch {
        runCatching { current.call(SpliitApi.deleteExpense(groupId, pending.expense.id, pending.actorId)) }
    }
}

private fun isAlreadyGone(error: Exception): Boolean =
    error is TrpcServerException && (error.httpStatus == 404 || error.code == "NOT_FOUND")

private fun GroupScreenModel.pendingDelete(
    item: ExpenseListItem,
    actorId: String?,
    base: PendingExpense.Base? = null,
) = PendingExpense(
    key = item.id,
    groupId = groupId,
    kind = PendingExpense.Kind.DELETE,
    actorId = actorId,
    title = item.title,
    amount = item.amount,
    expenseDateEpochMillis = item.expenseDate.toEpochMilli(),
    categoryId = item.category?.id ?: 0,
    categoryName = item.category?.name,
    categoryGrouping = item.category?.grouping,
    paidById = item.paidBy.id,
    paidFor = item.paidFor.map {
        PendingExpense.PaidFor(it.participantId, it.shares)
    },
    isReimbursement = item.isReimbursement,
    splitMode = item.splitMode,
    queuedAtEpochMillis = System.currentTimeMillis(),
    base = base,
)

/** Drops anything waiting to be deleted out of a freshly loaded page. */
fun GroupScreenModel.withoutPendingDeletion(items: List<ExpenseListItem>): List<ExpenseListItem> {
    val queued = pendingExpenses.filter { it.kind == PendingExpense.Kind.DELETE }
        .map { it.key }
        .toSet()
    val id = pendingDeletion?.expense?.id
    if (id == null && queued.isEmpty()) return items
    return items.filterNot { it.id == id || it.id in queued }
}
