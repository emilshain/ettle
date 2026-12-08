package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.domain.Donations.Region
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which way of donating is offered, decided without asking for a location permission. */
class DonationsTest {

    @Test
    fun `an Indian SIM is India, whatever else says otherwise`() {
        assertEquals(
            Region.India,
            Donations.region(simCountry = "in", networkCountry = "US", localeCountry = "US"),
        )
    }

    @Test
    fun `a phone with no SIM follows the network it is on`() {
        assertEquals(
            Region.India,
            Donations.region(simCountry = "", networkCountry = "IN", localeCountry = "GB"),
        )
        assertEquals(
            Region.Elsewhere,
            Donations.region(simCountry = null, networkCountry = "GB", localeCountry = "IN"),
        )
    }

    @Test
    fun `with no SIM or network the language's country decides`() {
        assertEquals(Region.India, Donations.region(null, null, "IN"))
        assertEquals(Region.Elsewhere, Donations.region(null, null, "DE"))
    }

    @Test
    fun `a phone that says nothing at all gets both ways`() {
        val region = Donations.region(simCountry = "", networkCountry = "ZZ", localeCountry = "ZZ")

        assertEquals(Region.Unknown, region)
        assertTrue(Donations.offersUpi(region))
        assertTrue(Donations.offersKofi(region))
    }

    @Test
    fun `India is offered UPI only, and elsewhere Ko-fi only`() {
        assertTrue(Donations.offersUpi(Region.India))
        assertFalse(Donations.offersKofi(Region.India))
        assertFalse(Donations.offersUpi(Region.Elsewhere))
        assertTrue(Donations.offersKofi(Region.Elsewhere))
    }

    @Test
    fun `the UPI link names the payee and the currency, and encodes its note`() {
        assertEquals(
            "upi://pay?pa=emil-96@nyes&pn=Ettle&cu=INR&tn=Support%20Ettle",
            Donations.upiUri(),
        )
    }
}
