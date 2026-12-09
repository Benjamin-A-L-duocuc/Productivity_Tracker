package com.benchmon.productivity.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitScheduleTest {
    private val wednesday = LocalDate.of(2026, 12, 9)

    @Test
    fun dailyIsAlwaysDue() {
        assertTrue(HabitSchedule.isDue("daily", null, wednesday, checksThisWeek = 0))
    }

    @Test
    fun weekdaysMatchIsoDay() {
        assertTrue(HabitSchedule.isDue("weekdays", "3", wednesday, checksThisWeek = 0))
        assertFalse(HabitSchedule.isDue("weekdays", "1,2", wednesday, checksThisWeek = 0))
    }

    @Test
    fun weeklyCountDueUntilMet() {
        assertTrue(HabitSchedule.isDue("weekly_count", "3", wednesday, checksThisWeek = 2))
        assertFalse(HabitSchedule.isDue("weekly_count", "3", wednesday, checksThisWeek = 3))
    }

    @Test
    fun labelsMatchSchedule() {
        assertEquals("Daily", HabitSchedule.label("daily", null))
        assertEquals("Days: Mon, Wed", HabitSchedule.label("weekdays", "1,3"))
        assertEquals("3×/week", HabitSchedule.label("weekly_count", "3"))
    }
}
