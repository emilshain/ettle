package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.data.model.Reimbursement
import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestedPaymentsTest {

    @Test
    fun `a simple debt suggests one payment from the debtor to the creditor`() {
        val suggested = SuggestedPayments.suggest(mapOf("p1" to -2500, "p2" to 2500))

        assertEquals(listOf(Reimbursement(from = "p1", to = "p2", amount = 2500)), suggested)
    }

    @Test
    fun `one creditor with two debtors is paid back in the server's order`() {
        val totals = mapOf(
            "sOBga6AKvLOrgybBUpa1h" to -7796,
            "g1QtClsYIWLdmscDtTEKG" to 19373,
            "1r_TW1PWYtP12S6rBy6sL" to -11577,
        )

        val suggested = SuggestedPayments.suggest(totals)

        assertEquals(
            listOf(
                Reimbursement(from = "sOBga6AKvLOrgybBUpa1h", to = "g1QtClsYIWLdmscDtTEKG", amount = 7796),
                Reimbursement(from = "1r_TW1PWYtP12S6rBy6sL", to = "g1QtClsYIWLdmscDtTEKG", amount = 11577),
            ),
            suggested,
        )
    }

    @Test
    fun `a payment that clears both sides makes no extra zero row`() {
        val suggested = SuggestedPayments.suggest(
            mapOf("p1" to -1000, "p2" to -1000, "p3" to 2000),
        )

        assertEquals(
            listOf(
                Reimbursement(from = "p2", to = "p3", amount = 1000),
                Reimbursement(from = "p1", to = "p3", amount = 1000),
            ),
            suggested,
        )
    }

    @Test
    fun `zero balances and an empty group suggest nothing`() {
        assertEquals(emptyList<Reimbursement>(), SuggestedPayments.suggest(emptyMap()))
        assertEquals(
            emptyList<Reimbursement>(),
            SuggestedPayments.suggest(mapOf("p1" to 0, "p2" to 0)),
        )
    }
}
