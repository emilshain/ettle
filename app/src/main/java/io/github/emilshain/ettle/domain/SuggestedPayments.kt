package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.data.model.Reimbursement

/**
 * The shortest set of payments that settles a group's balances.
 *
 * A port of the server's `getSuggestedReimbursements`: positives first, then by participant
 * ID; each step pairs the first positive with the last negative and clears at least one of
 * them. The order is part of the answer, so the same balances always suggest the same rows.
 */
object SuggestedPayments {

    fun suggest(totals: Map<String, Int>): List<Reimbursement> {
        val rows = totals.entries
            .filter { it.value != 0 }
            .map { Row(it.key, it.value) }
            .sortedWith(
                compareBy<Row> { if (it.total > 0) 0 else 1 }
                    .thenBy { it.id },
            )
            .toMutableList()
        val suggested = mutableListOf<Reimbursement>()
        while (true) {
            rows.removeAll { it.total == 0 }
            if (rows.size <= 1) break
            val first = rows.first()
            val last = rows.last()
            // A balanced group has one positive at the front and one negative at the end.
            if (first.total <= 0 || last.total >= 0) break
            val amount = minOf(first.total, -last.total)
            if (amount > 0) {
                suggested += Reimbursement(from = last.id, to = first.id, amount = amount)
            }
            if (first.total > -last.total) {
                first.total += last.total
                rows.removeAt(rows.lastIndex)
            } else {
                last.total += first.total
                rows.removeAt(0)
            }
        }
        return suggested
    }

    private data class Row(val id: String, var total: Int)
}
