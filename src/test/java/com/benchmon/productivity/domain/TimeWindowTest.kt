package com.benchmon.productivity.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWindowTest {
    private val jan1 = LocalDate.of(2026, 1, 1)

    @Test
    fun tenDayWindow_noCalloutAtSevenDays_calloutAtThree() {
        val end = LocalDate.of(2026, 1, 10)

        val sevenLeft = TimeWindow.assess(jan1, end, LocalDate.of(2026, 1, 4))!!
        assertEquals(10L, sevenLeft.totalDays)
        assertEquals(7L, sevenLeft.daysLeft)
        assertEquals(3L, sevenLeft.thresholdDays)
        assertFalse(sevenLeft.callout)

        val threeLeft = TimeWindow.assess(jan1, end, LocalDate.of(2026, 1, 8))!!
        assertTrue(threeLeft.callout)
        assertEquals("Time window: 3 days left", threeLeft.calloutText)

        val twoLeft = TimeWindow.assess(jan1, end, LocalDate.of(2026, 1, 9))!!
        assertTrue(twoLeft.callout)
    }

    @Test
    fun shortWindowIsSuppressed() {
        val status = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 5))!!
        assertEquals(5L, status.totalDays)
        assertTrue(status.suppressed)
        assertFalse(status.callout)
        assertNull(status.calloutText)
    }

    @Test
    fun thresholdRoundsToNearestDayWithMinimumOne() {
        val sixDay = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 6), jan1)!!
        assertEquals(2L, sixDay.thresholdDays)

        val twentyDay = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 20), jan1)!!
        assertEquals(6L, twentyDay.thresholdDays)
    }

    @Test
    fun windowEndingToday_saysEndsToday() {
        val status = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 10))!!
        assertEquals(1L, status.daysLeft)
        assertTrue(status.callout)
        assertEquals("Time window: ends today", status.calloutText)
    }

    @Test
    fun beforeWindowStart_noCallout() {
        val status = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 10), LocalDate.of(2025, 12, 25))!!
        assertFalse(status.passed)
        assertFalse(status.callout)
    }

    @Test
    fun passedWindow_isMarkedPassedWithoutCallout() {
        val status = TimeWindow.assess(jan1, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 11))!!
        assertTrue(status.passed)
        assertFalse(status.callout)
        assertNull(status.calloutText)
    }

    @Test
    fun invalidWindowReturnsNull() {
        assertNull(
            TimeWindow.assess(
                LocalDate.of(2026, 1, 10),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 5),
            ),
        )
    }
}
