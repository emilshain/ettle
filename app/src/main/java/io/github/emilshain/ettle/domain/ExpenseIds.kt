package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.data.remote.ExpenseFormValues
import kotlin.random.Random

/**
 * The IDs an expense is written under.
 *
 * Minted here, before saving, because the ID decides which participant is offered the leftover
 * minor unit of a split: the form previews the shares the expense will be stored with, so it has
 * to know the ID first. A bill paid by several people is several expenses, and each part needs an
 * ID of its own.
 */
object ExpenseIds {

    private const val ALPHABET =
        "useandom-26T198340PX75pxJACKVERYMINDBUSHWOLF_GQZbfghjklqvwyzrict"

    fun mint(): String = (0 until 21)
        .map { ALPHABET[Random.nextInt(ALPHABET.length)] }
        .joinToString("")
}

/**
 * The IDs a bill paid by several people is written under, and what the server has taken so far.
 *
 * A bill is several creates in a row, and a save can stop between them: the third of five fails,
 * and the first two are already expenses on the server. Minting fresh IDs on the next tap would
 * write those two again beside themselves — a bill that got bigger every time it was retried. So
 * a part keeps the ID it was first given for as long as this form is open, and a part the server
 * has accepted is not sent again unless the bill changed it in the meantime.
 */
class PayerPartLedger(
    private val leadId: String,
    private val mint: () -> String = ExpenseIds::mint,
) {

    private val ids = mutableMapOf<String, String>()
    private val accepted = mutableMapOf<String, ExpenseFormValues>()

    /**
     * Pairs each part with the ID it is written under.
     *
     * A part is keyed by its payer rather than by its position, so reordering the payers never
     * hands one expense's ID to another. The first payer becomes [leadId] — the ID the form
     * previewed its split with, so the shares on screen are the shares stored — and every other
     * payer gets an ID of its own, minted when that payer is first seen.
     */
    fun writes(parts: List<ExpenseFormValues>): List<Pair<String, ExpenseFormValues>> {
        val used = ids.values.toMutableSet().apply { add(leadId) }
        return parts.mapIndexed { index, part ->
            val id = ids.getOrPut(part.paidBy) {
                if (index == 0) {
                    leadId
                } else {
                    generateSequence(mint).first { it !in used }.also { used += it }
                }
            }
            id to part
        }
    }

    /**
     * The parts still to send: everything the server has not taken, and everything it took in a
     * version the bill no longer has.
     */
    fun pending(
        writes: List<Pair<String, ExpenseFormValues>>,
    ): List<Pair<String, ExpenseFormValues>> =
        writes.filterNot { (id, part) -> accepted[id] == part }

    /** Whether [id] is already on the server, so sending it again would be an update. */
    fun written(id: String): Boolean = id in accepted

    /** Records that the server has taken [part] under [id]. */
    fun accept(id: String, part: ExpenseFormValues) {
        accepted[id] = part
    }
}
