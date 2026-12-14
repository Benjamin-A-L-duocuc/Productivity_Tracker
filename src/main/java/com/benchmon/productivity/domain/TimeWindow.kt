package com.benchmon.productivity.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToLong

data class WindowStatus(
    val start: LocalDate,
    val end: LocalDate,
    val totalDays: Long,
    val daysLeft: Long,
    val thresholdDays: Long,
    val passed: Boolean,
    val suppressed: Boolean,
) {
    val callout: Boolean
        get() = !passed && !suppressed && daysLeft in 0L..thresholdDays

    val calloutText: String?
        get() = when {
            !callout -> null
            daysLeft == 1L -> "Time window: ends today"
            else -> "Time window: $daysLeft days left"
        }
}

object TimeWindow {
    const val CALLOUT_FRACTION: Double = 0.3
    const val MIN_TOTAL_DAYS: Long = 6

    fun assess(start: LocalDate, end: LocalDate, today: LocalDate): WindowStatus? {
        if (end.isBefore(start)) return null
        val total = ChronoUnit.DAYS.between(start, end) + 1
        val left = ChronoUnit.DAYS.between(today, end) + 1
        val threshold = max(1L, (total * CALLOUT_FRACTION).roundToLong())
        return WindowStatus(
            start = start,
            end = end,
            totalDays = total,
            daysLeft = left,
            thresholdDays = threshold,
            passed = today.isAfter(end),
            suppressed = total < MIN_TOTAL_DAYS,
        )
    }
}
