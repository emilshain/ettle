package io.github.emilshain.ettle.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DateHeadingTest {

    private val today = LocalDate.of(2026, 8, 13)

    @Test
    fun `today and yesterday are named, and older days keep their date`() {
        assertEquals("TODAY", DateHeading.of(today, today))
        assertEquals("YESTERDAY", DateHeading.of(today.minusDays(1), today))
        assertEquals("AUG 11, 2026 TUE", DateHeading.of(today.minusDays(2), today))
    }

    @Test
    fun `a card's line uses sentence case for the same two days`() {
        assertEquals("Today", DateHeading.short(today, today))
        assertEquals("Yesterday", DateHeading.short(today.minusDays(1), today))
        assertEquals(dateLabel(today.minusDays(2)), DateHeading.short(today.minusDays(2), today))
    }
}
