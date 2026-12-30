package io.github.emilshain.ettle.ui.group

// Balances and suggested payments with the changes waiting in the outbox folded in.
// Part of [GroupScreenModel].

import io.github.emilshain.ettle.data.local.PendingExpense
import io.github.emilshain.ettle.data.model.Balance
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.Reimbursement
import io.github.emilshain.ettle.domain.ExpenseBalance
import io.github.emilshain.ettle.domain.ExpenseShares
import io.github.emilshain.ettle.domain.SuggestedPayments

/**
 * How much waiting changes add to one participant's balance, in minor units.
 *
 * The home list only needs one person's total, and it may not have the group's whole expense
 * page at hand; [oldRows] holds any server rows it does know, keyed by expense ID. Creates add
 * their own part, edits replace the old row's part with the new one, and deletes remove the old
 * row's part. A row that cannot be found is skipped rather than guessed.
 */
internal fun pendingParticipantBalanceDelta(
    participantId: String,
    pending: List<PendingExpense>,
    oldRows: Map<String, ExpenseListItem> = emptyMap(),
): Int {
    fun part(row: ExpenseListItem): Int = ExpenseBalance.of(participantId, row) ?: 0
    var delta = 0
    for (change in pending) {
        when (change.kind) {
            PendingExpense.Kind.CREATE -> {
                delta += part(change.toRow(null))
            }

            PendingExpense.Kind.UPDATE -> {
                val old = oldRows[change.key] ?: change.baseRow(null) ?: continue
                delta += part(change.applyTo(old, null)) - part(old)
            }

            PendingExpense.Kind.DELETE -> {
                val old = oldRows[change.key] ?: change.baseRow(null) ?: change.toRow(null)
                delta -= part(old)
            }
        }
    }
    return delta
}

/** What the balances tab and suggested payments show after waiting changes are applied. */
internal data class BalanceView(
    val balances: Map<String, Balance>,
    val reimbursements: List<Reimbursement>,
)

/**
 * Applies waiting creates, edits and deletes to the server's balances and suggestions.
 *
 * Every expense moves balances the same way, reimbursements included: the payer is owed the
 * amount, and each participant's share is what they owe. A waiting create adds those moves, an
 * edit takes the old row's moves out and puts the new row's moves in, and a delete takes the
 * old row's moves out. The suggestions are then rebuilt from the adjusted totals with the
 * server's own simplification rule, so they always match the numbers beside them.
 */
internal fun GroupScreenModel.balancesWithPending(): BalanceView {
    val queued = pendingExpenses
    if (queued.isEmpty()) return BalanceView(balances, reimbursements)

    val totals = LinkedHashMap<String, Int>()
    for ((id, balance) in balances) totals[id] = balance.total

    fun add(id: String, delta: Int) {
        if (delta != 0) totals[id] = (totals[id] ?: 0) + delta
    }

    fun apply(row: ExpenseListItem, sign: Int) {
        add(row.paidBy.id, sign * row.amount)
        ExpenseShares.shares(
            row.id,
            row.amount,
            row.splitMode,
            row.paidFor,
        ).forEach { (id, share) -> add(id, -sign * share) }
    }

    val oldRows = expenses.associateBy { it.id }
    for (pending in queued) {
        when (pending.kind) {
            PendingExpense.Kind.CREATE -> {
                apply(pending.toRow(group), 1)
            }

            PendingExpense.Kind.UPDATE -> {
                val old = oldRows[pending.key] ?: pending.baseRow(group) ?: continue
                apply(old, -1)
                apply(pending.applyTo(old, group), 1)
            }

            PendingExpense.Kind.DELETE -> {
                val old = oldRows[pending.key] ?: pending.baseRow(group)
                    ?: pending.toRow(group)
                apply(old, -1)
            }
        }
    }

    val suggested = SuggestedPayments.suggest(totals)
    val next = LinkedHashMap<String, Balance>()
    for (id in totals.keys) next[id] = Balance(0, 0, 0)
    for (payment in suggested) {
        val to = next.getOrPut(payment.to) { Balance(0, 0, 0) }
        next[payment.to] = to.copy(paid = to.paid + payment.amount)
        val from = next.getOrPut(payment.from) { Balance(0, 0, 0) }
        next[payment.from] = from.copy(paidFor = from.paidFor + payment.amount)
    }
    val adjusted = next.mapValues { (id, balance) ->
        val total = balance.paid - balance.paidFor
        // The server's public balances come from the suggested payments. If unbalanced input
        // leaves a total unsettled, keep the total rather than showing a zero that hides it.
        if (total == (totals[id] ?: 0)) {
            balance.copy(total = total)
        } else {
            Balance(paid = 0, paidFor = 0, total = totals[id] ?: 0)
        }
    }
    return BalanceView(adjusted, suggested)
}
