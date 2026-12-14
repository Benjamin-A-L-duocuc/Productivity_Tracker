package com.benchmon.productivity.domain

import java.time.LocalDate

data class HabitItem(
    val id: Long,
    val name: String,
    val section: String,
    val checkedToday: Boolean,
    val dueToday: Boolean,
    val scheduleLabel: String,
    val scheduleType: String,
    val scheduleData: String?,
)

data class HabitSection(
    val section: String,
    val title: String,
    val habits: List<HabitItem>,
)

data class HabitsModel(
    val sections: List<HabitSection>,
)

object HabitSchedule {
    fun isDue(
        type: String,
        scheduleData: String?,
        date: LocalDate,
        checksThisWeek: Int,
    ): Boolean = when (type) {
        "weekdays" -> {
            val days = parseDays(scheduleData)
            days.isEmpty() || date.dayOfWeek.value in days
        }
        "weekly_count" -> checksThisWeek < targetCount(scheduleData)
        "daily", "custom" -> true
        else -> true
    }

    fun label(type: String, scheduleData: String?): String = when (type) {
        "weekdays" -> {
            val days = parseDays(scheduleData)
            if (days.isEmpty()) {
                "Specific days"
            } else {
                "Days: " + days.sorted().joinToString(", ") { dayName(it) }
            }
        }
        "weekly_count" -> "${targetCount(scheduleData)}×/week"
        "custom" -> "Custom"
        else -> "Daily"
    }

    fun parseDays(data: String?): Set<Int> =
        data.orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()

    private fun targetCount(data: String?): Int =
        data?.trim()?.toIntOrNull()?.coerceAtLeast(1) ?: 1

    private fun dayName(isoDay: Int): String = when (isoDay) {
        1 -> "Mon"
        2 -> "Tue"
        3 -> "Wed"
        4 -> "Thu"
        5 -> "Fri"
        6 -> "Sat"
        else -> "Sun"
    }
}
