package com.benchmon.productivity.domain

import java.time.LocalDate
import kotlin.math.roundToInt

data class HeatmapDay(
    val date: LocalDate,
    val completed: Int,
    val total: Int,
) {
    val hasData: Boolean get() = total > 0
    val percent: Int get() = if (total <= 0) 0 else ((completed * 100.0) / total).roundToInt()
    val level: Int get() = HeatmapLevels.level(completed, total)
}

data class HeatmapModel(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val days: Map<LocalDate, HeatmapDay>,
) {
    fun day(date: LocalDate): HeatmapDay? = days[date]
}

object HeatmapLevels {
    const val NO_DATA = -1

    fun level(completed: Int, total: Int): Int {
        if (total <= 0) return NO_DATA
        if (completed <= 0) return 0
        if (completed >= total) return 5
        val ratio = completed.toDouble() / total.toDouble()
        return when {
            ratio >= 0.75 -> 4
            ratio >= 0.50 -> 3
            ratio >= 0.25 -> 2
            else -> 1
        }
    }
}
