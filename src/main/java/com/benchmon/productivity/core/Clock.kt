package com.benchmon.productivity.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

fun interface NowProvider {
    fun nowMillis(): Long
}

class SystemNowProvider : NowProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

class Clock(
    private val now: NowProvider = SystemNowProvider(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    fun nowMillis(): Long = now.nowMillis()

    fun instant(): Instant = Instant.ofEpochMilli(now.nowMillis())

    fun localDateTime(): LocalDateTime = instant().atZone(zone).toLocalDateTime()

    fun logicalDate(): LocalDate {
        val local = localDateTime()
        return if (local.hour < DAY_START_HOUR) {
            local.toLocalDate().minusDays(1)
        } else {
            local.toLocalDate()
        }
    }

    fun logicalDateString(): String = logicalDate().toString()

    fun zone(): ZoneId = zone

    fun logicalDayStart(date: LocalDate = logicalDate()): Long =
        date.atTime(DAY_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()

    companion object {
        const val DAY_START_HOUR: Int = 2
    }
}
