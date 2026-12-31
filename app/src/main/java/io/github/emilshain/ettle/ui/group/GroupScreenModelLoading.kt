package io.github.emilshain.ettle.ui.group

// Loading the group, its pages, the snapshot it is drawn from and one expense's detail. Part of
// [GroupScreenModel]: one class, kept one concern per file, with its state in the facade.

import io.github.emilshain.ettle.data.local.CachedGroup
import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.data.model.ExpenseCategory
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.remote.SpliitApi
import io.github.emilshain.ettle.data.remote.TrpcClient
import io.github.emilshain.ettle.data.remote.TrpcServerException
import io.github.emilshain.ettle.domain.ExpenseIds
import io.github.emilshain.ettle.domain.Failures
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** The outbox as it is on disk: another screen or an earlier launch may have changed it. */
suspend fun GroupScreenModel.refreshPending() {
    pendingExpenses = container.outbox.forGroup(groupId)
}

private const val MAX_CREATE_REKEYS = 3

/** Whether a server error looks like an ID that is already taken. */
private fun looksLikeIdConflict(error: TrpcServerException): Boolean {
    if (error.httpStatus == 409) return true
    val text = (error.code.orEmpty() + " " + error.message.orEmpty()).lowercase()
    return listOf("unique", "already exists", "duplicate", "p2002", "conflict").any { it in text }
}

private sealed interface CreateCollision {
    /** [base] is set when the server holds an older version of this create, not the newest. */
    data class AlreadyCreated(val base: PendingExpense.Base? = null) : CreateCollision
    data class Rekey(val newKey: String) : CreateCollision
    data object RetryLater : CreateCollision
}

/**
 * Finds out what an ID conflict means for a waiting create.
 *
 * A retry after a timeout can meet the expense this same create already made; a matching row
 * with the same title and amount is that expense, so it is treated as sent. A different row
 * owns the ID, so the create gets a fresh ID instead of overwriting or dropping the expense.
 */
private suspend fun GroupScreenModel.resolveCreateCollision(
    current: TrpcClient,
    pending: PendingExpense,
): CreateCollision {
    val existing = try {
        current.call(SpliitApi.expense(groupId, pending.key)).expense
    } catch (error: CancellationException) {
        throw error
    } catch (error: TrpcServerException) {
        if (error.httpStatus == 404 || error.isUnknownProcedure) null
        else return CreateCollision.RetryLater
    } catch (error: Exception) {
        return CreateCollision.RetryLater
    }
    if (existing != null) {
        val base = pending.base
        if (base != null && existing.title == base.title && existing.amount == base.amount) {
            return CreateCollision.AlreadyCreated(base)
        }
        if (existing.title == pending.title && existing.amount == pending.amount) {
            return CreateCollision.AlreadyCreated()
        }
    }
    val used = container.outbox.forGroup(groupId).mapTo(HashSet()) { it.key }
    used += expenses.map { it.id }
    val newKey = generateSequence { ExpenseIds.mint() }
        .first { it != pending.key && it !in used }
    return CreateCollision.Rekey(newKey)
}

/**
 * Sends whatever was waiting, oldest first.
 *
 * A change the server accepts leaves the outbox. A newer edit saved while the request was in
 * flight stays, and becomes an update when a create lands. A server refusal is dropped only
 * when retrying cannot help; a network failure or a 5xx error stops the run and keeps everything
 * for the next try. A create whose ID is taken gets a new ID, or is treated as sent when it is
 * the same expense a timeout already created.
 */
suspend fun GroupScreenModel.flushPendingExpenses(): Boolean = flushMutex.withLock {
    val current = client ?: return@withLock false
    var sent = false
    var rekeys = 0
    pendingLoop@ while (true) {
        val pending = container.outbox.forGroup(groupId).firstOrNull() ?: break
        val values: JsonElement? = pending.valuesJson?.let {
            runCatching { Json.parseToJsonElement(it) }.getOrNull()
        }
        if (pending.kind != PendingExpense.Kind.DELETE && values == null) {
            container.outbox.removeIfCurrent(pending)
            refreshPending()
            continue@pendingLoop
        }
        try {
            when (pending.kind) {
                PendingExpense.Kind.CREATE -> current.call(
                    SpliitApi.createExpenseRaw(
                        groupId = groupId,
                        values = values!!,
                        byParticipantId = pending.actorId,
                        expenseId = pending.key,
                    ),
                )

                PendingExpense.Kind.UPDATE -> current.call(
                    SpliitApi.updateExpenseRaw(
                        groupId = groupId,
                        expenseId = pending.key,
                        values = values!!,
                        byParticipantId = pending.actorId,
                    ),
                )

                PendingExpense.Kind.DELETE -> current.call(
                    SpliitApi.deleteExpenseRaw(groupId, pending.key, pending.actorId),
                )
            }
            if (pending.kind == PendingExpense.Kind.CREATE) {
                container.outbox.settleCreate(pending)
            } else {
                container.outbox.removeIfCurrent(pending)
            }
            refreshPending()
            pendingSyncFailure = null
            sent = true
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: TrpcServerException) {
            if (pending.kind == PendingExpense.Kind.CREATE &&
                looksLikeIdConflict(error) &&
                rekeys < MAX_CREATE_REKEYS
            ) {
                when (val collision = resolveCreateCollision(current, pending)) {
                    is CreateCollision.AlreadyCreated -> {
                        // Same as a plain success: an edit saved while this retry was in
                        // flight becomes an update over the row that already exists.
                        val old = collision.base
                        val sentRow = if (old == null) {
                            pending
                        } else {
                            pending.copy(
                                title = old.title,
                                amount = old.amount,
                                categoryId = old.categoryId,
                                categoryName = old.categoryName,
                                categoryGrouping = old.categoryGrouping,
                                paidById = old.paidById,
                                paidFor = old.paidFor,
                                isReimbursement = old.isReimbursement,
                                splitMode = old.splitMode,
                            )
                        }
                        container.outbox.settleCreate(sentRow, keepAsUpdate = old != null)
                        refreshPending()
                        pendingSyncFailure = null
                        sent = true
                        continue@pendingLoop
                    }

                    is CreateCollision.Rekey -> {
                        container.outbox.rekey(pending, collision.newKey)
                        refreshPending()
                        rekeys++
                        continue@pendingLoop
                    }

                    CreateCollision.RetryLater -> {
                        pendingSyncFailure = Failures.message(
                            error,
                            "Waiting changes could not be sent yet. The app will try again.",
                        )
                        break@pendingLoop
                    }
                }
            }
            val retryable = error.httpStatus >= 500 || error.httpStatus == 408 || error.httpStatus == 429
            if (retryable) {
                pendingSyncFailure = Failures.message(
                    error,
                    "Waiting changes could not be sent yet. The app will try again.",
                )
                break@pendingLoop
            }
            if (pending.kind == PendingExpense.Kind.DELETE &&
                (error.httpStatus == 404 || error.code == "NOT_FOUND")
            ) {
                // Somebody else already deleted it: the wanted result is already true.
                container.outbox.removeIfCurrent(pending)
                refreshPending()
                sent = true
                continue@pendingLoop
            }
            // The server refused this change, so trying it again would get the same answer.
            container.outbox.removeIfCurrent(pending)
            refreshPending()
            expensesFailure = Failures.message(error)
        } catch (error: Exception) {
            pendingSyncFailure = Failures.message(
                error,
                "Waiting changes could not be sent yet. The app will try again.",
            )
            break@pendingLoop
        }
    }
    sent
}

/**
 * Keeps sending waiting changes while this screen is open.
 *
 * One attempt can fail on a slow or weak network; stopping after one attempt or a short
 * window left the queue on disk forever. Each failure waits a little longer and then tries
 * again, and a successful item leaves the queue at once so the list and the badge follow it.
 */
fun GroupScreenModel.requestPendingSync() {
    if (pendingSyncJob?.isActive == true) return
    pendingSyncJob = scope.launch {
        val waits = longArrayOf(2_000L, 5_000L, 10_000L, 20_000L, 30_000L)
        var failures = 0
        try {
            while (true) {
                refreshPending()
                if (pendingExpenses.isEmpty()) break
                val sent = flushPendingExpenses()
                refreshPending()
                if (pendingExpenses.isEmpty()) {
                    pendingSyncFailure = null
                    if (sent) reloadAfterExpenseChangeNow()
                    refreshPending()
                    if (pendingExpenses.isEmpty()) break
                }
                if (sent) {
                    failures = 0
                    continue
                }
                delay(waits[failures.coerceAtMost(waits.lastIndex)])
                failures++
            }
        } finally {
            pendingSyncJob = null
        }
    }
}

suspend fun GroupScreenModel.reload() {
    val current = client ?: return
    refreshPending()
    // The last good read goes up before the network is asked, so returning to a group shows
    // what it showed last time instead of a skeleton. A successful read replaces it below;
    // a failed one leaves it there, marked offline.
    if (group == null) container.groupCache.load(groupId)?.let { restoreSnapshot(it) }
    // The page in front of the person is the group and its expenses, and nothing on it can be
    // drawn before those two answers are in. They are asked for on their own so that an
    // instance which queues what it is given puts them first, rather than behind the balances,
    // the categories and the log - three other pages' worth of reading that nobody is waiting
    // for yet.
    coroutineScope {
        listOf(
            async { loadGroup(current) },
            async { loadFirstPage(current) },
        ).awaitAll()
    }
    // Everything the other pages show, asked for once the list on screen is complete.
    coroutineScope {
        listOf(
            async { loadBalances(current) },
            async { loadCategories(current) },
            async { loadActivitiesIfNeeded() },
        ).awaitAll()
    }
    // Reached the server: the snapshot on disk becomes this read, and whatever was waiting
    // to be sent is sent now that there is somewhere to send it. Written once, at the end:
    // the file holds the whole group, so a write before the flush would only be undone by
    // the one after it.
    if (group != null && !isOffline) {
        persistSnapshot()
    }
    refreshPending()
    if (pendingExpenses.isNotEmpty()) requestPendingSync()
}

/** Writes the group as it stands, so the next launch has something to open. */
suspend fun GroupScreenModel.persistSnapshot() {
    val currentGroup = group ?: return
    // Details are another reader's cache; this write must not drop them.
    val keptDetails = knownDetails
        ?: container.groupCache.load(groupId)?.details.orEmpty().also { knownDetails = it }
    container.groupCache.save(
        CachedGroup(
            group = currentGroup,
            expenses = expenses,
            balances = balances,
            reimbursements = reimbursements,
            categories = categories,
            activities = activities,
            savedAtEpochMillis = System.currentTimeMillis(),
            hasMoreExpenses = hasMoreExpenses,
            nextCursor = nextCursor,
            // The server's answer, not the queued change added to it: the outbox still has
            // that change, so restoring it would count it twice.
            stats = statsBase,
            statsParticipantId = statsBaseParticipantId,
            categorySpending = categorySpending,
            monthlySpending = monthlySpending,
            details = keptDetails,
        ),
    )
}

/**
 * Puts a snapshot on screen and says it is one. Everything the screen asks ("have the
 * expenses loaded?") answers yes, because they have - just not now, and not from here.
 */
suspend fun GroupScreenModel.restoreSnapshot(snapshot: CachedGroup) {
    knownDetails = snapshot.details
    group = snapshot.group
    expenses = snapshot.expenses
    balances = snapshot.balances
    reimbursements = snapshot.reimbursements
    categories = snapshot.categories
    activities = snapshot.activities
    if (snapshot.activities.isNotEmpty()) didLoadActivities = true
    snapshot.stats?.let { saved ->
        statsBase = saved
        statsBaseParticipantId = snapshot.statsParticipantId
        stats = withPendingStats(saved, snapshot.statsParticipantId)
        statsAreLocal = false
        statsParticipantId = snapshot.statsParticipantId
        didRequestStats = true
    }
    if (snapshot.categorySpending.isNotEmpty()) {
        categorySpending = snapshot.categorySpending
        // Caches written before the monthly chart have no months; let the sweep fill both.
        if (snapshot.monthlySpending.months.isNotEmpty()) {
            monthlySpending = snapshot.monthlySpending
            didLoadCategorySpending = true
        }
    }
    if (pendingExpenses.isNotEmpty()) {
        // The saved breakdown is the server's; waiting changes still have to show in it.
        categorySpending = io.github.emilshain.ettle.domain.CategorySpending.breakdownOf(displayExpenses)
        monthlySpending = io.github.emilshain.ettle.domain.MonthlySpending.breakdownOf(displayExpenses)
    }
    nextCursor = snapshot.nextCursor
    hasMoreExpenses = false
    didLoadExpenses = true
    didLoadBalances = true
    groupFailure = null
    expensesFailure = null
    balancesFailure = null
    isOffline = true
    cachedAt = java.time.Instant.ofEpochMilli(snapshot.savedAtEpochMillis)
    refreshActor()
}

fun GroupScreenModel.reloadAfterExpenseChange() {
    scope.launch { reloadAfterExpenseChangeNow() }
}

/**
 * The same reload, driven by a pull on the list.
 *
 * Deliberately not [loadNextPage]: paging appends the next page, while a pull asks the
 * question the screen asks when it opens — the first page, and everything that counts it.
 */
fun GroupScreenModel.refresh() {
    scope.launch {
        isRefreshing = true
        try {
            reloadAfterExpenseChangeNow()
        } finally {
            isRefreshing = false
        }
    }
}

/**
 * Refreshes what an expense change can affect — including an open search, whose results are a
 * view of the same expenses and would otherwise still show the old title, and the activity
 * log, which has just gained the line describing the change.
 */
suspend fun GroupScreenModel.reloadAfterExpenseChangeNow() {
    val current = client ?: return
    // The change just made may already be in the outbox - the save that could not be sent
    // is still a change the person expects to see.
    refreshPending()
    coroutineScope {
        listOf(
            async { loadFirstPage(current) },
            async { loadBalances(current) },
            async { reloadSearchIfRequested(current) },
            async { reloadStatsIfRequested(current) },
            async { reloadActivitiesIfLoaded(current) },
        ).awaitAll()
    }
    // The snapshot is what the page shows next time it opens with no network, so a change
    // written here has to reach it too - otherwise going offline would undo the edit.
    if (!isOffline) {
        persistSnapshot()
    }
    refreshPending()
    if (pendingExpenses.isNotEmpty()) requestPendingSync()
}

suspend fun GroupScreenModel.loadGroup(client: TrpcClient) {
    try {
        val loaded = client.call(SpliitApi.group(groupId)).group
        isOffline = false
        readFailed = false
        cachedAt = null
        if (loaded == null) {
            groupFailure = "This group no longer exists on this server."
        } else {
            group = loaded
            groupFailure = null
            refreshActor()
            // Opening a group is the plainest statement that it belongs in the list.
            container.recentGroups.remember(
                RecentGroup(
                    groupId = loaded.id,
                    groupName = loaded.name,
                    instanceURL = client.baseUrl,
                ),
            )
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        groupFailure = Failures.message(error)
        if (group != null && isOfflineNetworkFailure(error)) {
            isOffline = true
            readFailed = true
        }
    }
}

suspend fun GroupScreenModel.loadFirstPage(client: TrpcClient) {
    try {
        val response = client.call(SpliitApi.expenses(groupId, cursor = 0, limit = GroupScreenModel.PAGE_SIZE))
        expenses = withoutPendingDeletion(response.expenses)
        hasMoreExpenses = response.hasMore
        nextCursor = response.nextCursor
        expensesFailure = null
        didLoadExpenses = true
        // A page that came back proves the server is reachable again: the refresh is what
        // puts the label away once the group has been reopened in the same visit.
        isOffline = false
        readFailed = false
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        expensesFailure = Failures.message(error)
        didLoadExpenses = true
        if (expenses.isNotEmpty() && isOfflineNetworkFailure(error)) {
            isOffline = true
            readFailed = true
        }
    }
}

/**
 * Appends the next page.
 *
 * A failure here keeps what is already on screen and simply stops offering more, rather than
 * replacing the list with an error.
 */
fun GroupScreenModel.loadNextPage() {
    if (!hasMoreExpenses || isLoadingMore) return
    scope.launch {
        val current = client ?: return@launch
        isLoadingMore = true
        try {
            val response = current.call(
                SpliitApi.expenses(groupId, cursor = nextCursor, limit = GroupScreenModel.PAGE_SIZE),
            )
            // Guard against a duplicate page if an expense was added while paging.
            val known = expenses.mapTo(HashSet()) { it.id }
            expenses = expenses + withoutPendingDeletion(response.expenses)
                .filterNot { it.id in known }
            hasMoreExpenses = response.hasMore
            nextCursor = response.nextCursor
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            hasMoreExpenses = false
        } finally {
            isLoadingMore = false
        }
    }
}

suspend fun GroupScreenModel.loadBalances(client: TrpcClient) {
    try {
        val response = client.call(SpliitApi.balances(groupId))
        balances = response.balances
        reimbursements = response.reimbursements
        balancesFailure = null
        didLoadBalances = true
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        balancesFailure = Failures.message(error)
        didLoadBalances = true
    }
}

suspend fun GroupScreenModel.loadCategories(client: TrpcClient) {
    if (categories.isNotEmpty()) return
    categories = runCatching { client.call(SpliitApi.categories()).categories }.getOrDefault(emptyList())
}

/**
 * One expense, for its page and the edit form.
 *
 * A detail that has been read once is kept in the snapshot, so the page still opens with no
 * network; a change still waiting to be sent is drawn from the outbox, because it has never
 * been on the server to be read back.
 */
suspend fun GroupScreenModel.expense(id: String): ExpenseDetails? {
    val cached = container.groupCache.load(groupId)?.details?.get(id)
    // A waiting edit is newer than both the cache and the server's copy, so it is always the
    // detail shown — online or offline.
    val queued = pendingDetail(id)
    if (queued != null) return queued
    val offlineCopy = { cached ?: listDetail(id) }
    val current = client ?: return offlineCopy()
    if (isOffline) return offlineCopy()
    val loaded = runCatching {
        current.call(SpliitApi.expense(groupId, id)).expense
    }.getOrNull()
    if (loaded != null) {
        knownDetails = (knownDetails ?: emptyMap()) + (loaded.id to loaded)
        container.groupCache.saveDetail(groupId, loaded)
        return loaded
    }
    return offlineCopy()
}

/**
 * One expense rebuilt from its row in the cached list.
 *
 * The list is what a group keeps for the whole of its history, the detail only for the ones
 * that were opened. Reading a row is not as rich - no notes, no receipts - but it is the
 * expense, and it can be edited, which is what the page is for offline.
 */
internal fun GroupScreenModel.listDetail(id: String): ExpenseDetails? {
    val item = expenses.firstOrNull { it.id == id } ?: return null
    return ExpenseDetails(
        id = item.id,
        groupId = groupId,
        title = item.title,
        amount = item.amount,
        categoryId = item.category?.id ?: 0,
        category = item.category,
        expenseDate = item.expenseDate,
        createdAt = item.createdAt,
        paidById = item.paidBy.id,
        paidBy = item.paidBy,
        paidFor = item.paidFor.map { share ->
            ExpenseDetails.PaidFor(share.participantId, share.shares)
        },
        isReimbursement = item.isReimbursement,
        splitMode = item.splitMode,
        recurrenceRule = item.recurrenceRule,
    )
}

/** The detail of a change that has not reached the server, built from what it will send. */
internal suspend fun GroupScreenModel.pendingDetail(id: String): ExpenseDetails? {
    val currentGroup = group ?: return null
    val pending = container.outbox.forGroup(groupId).firstOrNull { it.key == id } ?: return null
    if (pending.kind == PendingExpense.Kind.DELETE) return null
    val payer = currentGroup.participants.firstOrNull { it.id == pending.paidById }
        ?: Participant(id = pending.paidById, name = "Someone")
    val category = pending.categoryId.takeIf { it != 0 }?.let {
        ExpenseCategory(
            id = it,
            grouping = pending.categoryGrouping ?: "Uncategorized",
            name = pending.categoryName ?: "General",
        )
    }
    return ExpenseDetails(
        id = pending.key,
        groupId = groupId,
        title = pending.title,
        amount = pending.amount,
        categoryId = pending.categoryId,
        category = category,
        expenseDate = Instant.ofEpochMilli(pending.expenseDateEpochMillis),
        createdAt = Instant.ofEpochMilli(pending.queuedAtEpochMillis),
        paidById = pending.paidById,
        paidBy = payer,
        paidFor = pending.paidFor.map { share ->
            ExpenseDetails.PaidFor(share.participantId, share.shares)
        },
        isReimbursement = pending.isReimbursement,
        splitMode = pending.splitMode,
        notes = pending.notes,
        documents = pending.documents,
    )
}

/** Whether a failure means the instance could not be reached, rather than answered and refused. */
internal fun isOfflineNetworkFailure(error: Exception): Boolean =
    error is IOException && (error !is TrpcServerException || error.httpStatus >= 500)
