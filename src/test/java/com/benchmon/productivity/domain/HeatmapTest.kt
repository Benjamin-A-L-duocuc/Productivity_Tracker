package com.benchmon.productivity.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapTest {
    @Test
    fun levelsMapPercentageBuckets() {
        assertEquals(HeatmapLevels.NO_DATA, HeatmapLevels.level(0, 0))
        assertEquals(0, HeatmapLevels.level(0, 5))
        assertEquals(1, HeatmapLevels.level(1, 5))
        assertEquals(1, HeatmapLevels.level(1, 5))
        assertEquals(2, HeatmapLevels.level(2, 5))
        assertEquals(3, HeatmapLevels.level(3, 5))
        assertEquals(4, HeatmapLevels.level(4, 5))
        assertEquals(5, HeatmapLevels.level(5, 5))
        assertEquals(5, HeatmapLevels.level(10, 10))
    }

    @Test
    fun percentRoundsAndHasDataTracksTotal() {
        val day = LocalDate.of(2026, 12, 30)
        val partial = HeatmapDay(day, completed = 1, total = 3)
        val empty = HeatmapDay(day, completed = 0, total = 0)

        assertEquals(33, partial.percent)
        assertTrue(partial.hasData)
        assertEquals(0, empty.percent)
        assertFalse(empty.hasData)
    }

    @Test
    fun modelLooksUpDaysByDate() {
        val date = LocalDate.of(2026, 12, 30)
        val day = HeatmapDay(date, 2, 4)
        val model = HeatmapModel(date, date, mapOf(date to day))

        assertEquals(day, model.day(date))
        assertEquals(null, model.day(date.minusDays(1)))
    }
}
