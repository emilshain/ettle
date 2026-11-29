package io.github.emilshain.spliit.data.local

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The plain-http question is answered per instance: https needs no answer, an http instance needs
 * one, and agreeing to one says nothing about the next.
 */
class PlainHttpConsentTest {

    private val consent = PlainHttpConsent(InMemoryPreferencesDataStore())

    @Test
    fun `an https instance needs no agreement`() = runBlocking {
        assertTrue(consent.allows("https://spliit.app"))
        assertTrue(consent.allows("https://example.com/spliit"))
    }

    @Test
    fun `a plain-http instance is refused until it is agreed to`() = runBlocking {
        assertFalse(consent.allows("http://192.168.1.10:8080"))

        consent.allow("http://192.168.1.10:8080")

        assertTrue(consent.allows("http://192.168.1.10:8080"))
    }

    @Test
    fun `the agreement is per instance, and a trailing slash is the same instance`() = runBlocking {
        consent.allow("http://192.168.1.10:8080/")

        assertTrue(consent.allows("http://192.168.1.10:8080"))
        assertFalse(
            "a different instance is a different answer",
            consent.allows("http://192.168.1.11:8080"),
        )
    }
}
