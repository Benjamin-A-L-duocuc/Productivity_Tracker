package com.benchmon.productivity.domain

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GateScheduleTest {
    private val date = LocalDate.of(2026, 12, 12)
    private val zone = ZoneId.of("UTC")

    private fun epoch(hour: Int, minute: Int = 0, day: LocalDate = date): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun expiry_usesEarliestSchedule() {
        assertEquals(epoch(20), GateSchedule.expiryAt("22:00", "20:00", date, zone))
        assertEquals(epoch(20), GateSchedule.expiryAt(null, "20:00", date, zone))
        assertEquals(epoch(22), GateSchedule.expiryAt("22:00", null, date, zone))
        assertEquals(epoch(2, day = date.plusDays(1)), GateSchedule.expiryAt(null, null, date, zone))
    }

    @Test
    fun expiry_rollsAfterMidnightTimesIntoLogicalDay() {
        assertEquals(epoch(1, 30, date.plusDays(1)), GateSchedule.expiryAt(null, "01:30", date, zone))
        assertEquals(epoch(2, 0, date.plusDays(1)), GateSchedule.expiryAt("end_of_day", null, date, zone))
    }

    @Test
    fun validate_rejectsMalformedTimes() {
        assertEquals("Unlock time must be end_of_day or HH:MM", GateSchedule.validate("25:00", null))
        assertEquals("Relock time must be HH:MM", GateSchedule.validate(null, "noon"))
        assertNull(GateSchedule.validate("end_of_day", "20:00"))
        assertNull(GateSchedule.validate("09:30", null))
    }

    @Test
    fun parseTime_acceptsHourAndMinute() {
        assertEquals(9, GateSchedule.parseTime("9:30")?.hour)
        assertEquals(30, GateSchedule.parseTime("9:30")?.minute)
        assertNull(GateSchedule.parseTime("end_of_day"))
    }
}
