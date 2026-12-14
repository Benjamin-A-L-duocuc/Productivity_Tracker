package com.benchmon.productivity.domain

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class WeeklyGoalInput(
    val goalId: Long,
    val title: String,
    val priority: Int?,
    val checkedActions: Int,
    val totalActions: Int,
)

data class WeeklyGoalReview(
    val goalId: Long,
    val title: String,
    val declaredPercent: Int,
    val actualPercent: Int,
    val checkedActions: Int,
    val totalActions: Int,
    val hasActions: Boolean,
    val imbalance: Boolean,
)

data class WeeklyReviewModel(
    val windowStart: LocalDate,
    val windowEnd: LocalDate,
    val actionsChecked: Int,
    val goals: List<WeeklyGoalReview>,
)

object WeeklyReview {
    const val IMBALANCE_THRESHOLD_PERCENT = 25

    fun build(
        windowStart: LocalDate,
        windowEnd: LocalDate,
        actionsChecked: Int,
        goals: List<WeeklyGoalInput>,
    ): WeeklyReviewModel {
        val rows = goals.map { goal ->
            val hasActions = goal.totalActions > 0
            val actual = if (hasActions) {
                (goal.checkedActions * 100.0 / goal.totalActions).roundToInt()
            } else {
                0
            }
            val declared = (goal.priority ?: 0) * 10
            WeeklyGoalReview(
                goalId = goal.goalId,
                title = goal.title,
                declaredPercent = declared,
                actualPercent = actual,
                checkedActions = goal.checkedActions,
                totalActions = goal.totalActions,
                hasActions = hasActions,
                imbalance = hasActions && abs(declared - actual) > IMBALANCE_THRESHOLD_PERCENT,
            )
        }
        return WeeklyReviewModel(
            windowStart = windowStart,
            windowEnd = windowEnd,
            actionsChecked = actionsChecked,
            goals = rows,
        )
    }
}
