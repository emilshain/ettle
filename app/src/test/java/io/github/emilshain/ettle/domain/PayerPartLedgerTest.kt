package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.data.remote.ExpenseFormValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Retrying a bill that several people paid for: a save can stop halfway, and what it already
 * wrote must stay written once — under the same ID — rather than being written again beside
 * itself.
 */
class PayerPartLedgerTest {

    private fun part(payer: String, amount: Int) = ExpenseFormValues(
        title = "Dinner",
        expenseDate = Instant.parse("2026-01-05T10:00:00Z"),
        amount = amount,
        paidBy = payer,
        paidFor = listOf(ExpenseFormValues.PaidFor("p1", amount)),
    )

    private val parts = listOf(part("p1", 1800), part("p2", 1200), part("p3", 600))

    @Test
    fun `a second save attempt reuses the IDs of the first`() {
        val ledger = PayerPartLedger("lead")
        val first = ledger.writes(parts)
        val second = ledger.writes(parts)

        assertEquals(first.map { it.first }, second.map { it.first })
        assertEquals("lead", first.first().first)
        assertEquals(3, first.map { it.first }.toSet().size)
    }

    @Test
    fun `a part keeps its ID when the payers are reordered`() {
        val ledger = PayerPartLedger("lead")
        val ids = ledger.writes(parts).associate { (id, part) -> part.paidBy to id }

        val reordered = ledger.writes(parts.reversed()).associate { (id, part) -> part.paidBy to id }

        // Each payer keeps its own expense, wherever it sits in the list.
        assertEquals(ids["p1"], reordered["p1"])
        assertEquals(ids["p2"], reordered["p2"])
        assertEquals(ids["p3"], reordered["p3"])
        assertEquals("lead", reordered["p1"])
    }

    @Test
    fun `parts the server already took are not sent again`() {
        val ledger = PayerPartLedger("lead")
        val writes = ledger.writes(parts)
        ledger.accept(writes[0].first, writes[0].second)
        ledger.accept(writes[1].first, writes[1].second)

        val pending = ledger.pending(ledger.writes(parts))

        assertEquals(listOf("p3"), pending.map { it.second.paidBy })
        assertTrue(ledger.written(writes[0].first))
        assertFalse(ledger.written(writes[2].first))
    }

    @Test
    fun `a part id never repeats the lead id or an earlier part`() {
        val ids = ArrayDeque(listOf("lead", "same", "same", "fresh"))
        val ledger = PayerPartLedger("lead") { ids.removeFirst() }

        val writes = ledger.writes(parts)

        assertEquals(listOf("lead", "same", "fresh"), writes.map { it.first })
        assertEquals(3, writes.map { it.first }.toSet().size)
    }

    @Test
    fun `a part whose amount changed is pending again, and known to exist`() {
        val ledger = PayerPartLedger("lead")
        val writes = ledger.writes(parts)
        ledger.accept(writes[0].first, writes[0].second)

        val changed = listOf(part("p1", 2000), parts[1], parts[2])
        val pending = ledger.pending(ledger.writes(changed))

        assertEquals(3, pending.size)
        assertTrue(ledger.written(writes[0].first))
    }
}
