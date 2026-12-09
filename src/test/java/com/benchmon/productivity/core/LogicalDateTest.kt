package com.benchmon.productivity.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicalDateTest {
    private fun clockAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Clock {
        val millis = LocalDateTime.of(year, month, day, hour, minute)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        return Clock(NowProvider { millis }, ZoneOffset.UTC)
    }

    @Test
    fun beforeTwoAm_belongsToPreviousDay() {
        assertEquals(LocalDate.of(2026, 12, 8), clockAt(2026, 12, 9, 1, 59).logicalDate())
    }

    @Test
    fun atTwoAm_belongsToCurrentDay() {
        assertEquals(LocalDate.of(2026, 12, 9), clockAt(2026, 12, 9, 2, 0).logicalDate())
    }

    @Test
    fun midday_belongsToCurrentDay() {
        assertEquals(LocalDate.of(2026, 12, 9), clockAt(2026, 12, 9, 12, 0).logicalDate())
    }
}
