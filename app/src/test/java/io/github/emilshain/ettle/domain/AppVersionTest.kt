package io.github.emilshain.ettle.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun `a later number is an update`() {
        assertTrue(AppVersion.isNewer("1.1.0", "1.0.0"))
        assertTrue(AppVersion.isNewer("1.10.0", "1.9.0"))
        assertTrue(AppVersion.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun `the same version is not an update`() {
        assertFalse(AppVersion.isNewer("1.0.0", "1.0.0"))
        assertFalse(AppVersion.isNewer("v1.0.0", "1.0.0"))
        assertEquals(0, AppVersion.compare("v1.0", "1.0.0"))
    }

    @Test
    fun `an older version is not an update`() {
        assertFalse(AppVersion.isNewer("1.0.0-beta2", "1.0.0"))
        assertFalse(AppVersion.isNewer("1.0.0", "1.1.0"))
    }

    @Test
    fun `a prerelease comes before its release and after the previous one`() {
        assertTrue(AppVersion.isNewer("1.0.0", "1.0.0-beta2"))
        assertTrue(AppVersion.isNewer("1.0.0-beta3", "1.0.0-beta2"))
        assertFalse(AppVersion.isNewer("1.0.0-beta2", "1.0.0-beta10"))
    }

    @Test
    fun `a tag with more parts than the installed version still compares`() {
        assertTrue(AppVersion.isNewer("1.0.0.1", "1.0.0"))
        assertFalse(AppVersion.isNewer("1.0", "1.0.0.1"))
    }
}
