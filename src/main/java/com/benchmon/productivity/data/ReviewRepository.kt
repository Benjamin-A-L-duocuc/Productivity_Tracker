package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.WeeklyGoalInput
import com.benchmon.productivity.domain.WeeklyReview
import com.benchmon.productivity.domain.WeeklyReviewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReviewRepository(
    private val goalDao: GoalDao,
    private val actionCheckDao: ActionCheckDao,
    private val clock: Clock,
    private val windowDays: Int = 7,
) {
    suspend fun loadWeeklyReview(): WeeklyReviewModel = withContext(Dispatchers.IO) {
        require(windowDays > 0) { "Window must be at least one day" }
        val end = clock.logicalDate()
        val start = end.minusDays((windowDays - 1).toLong())
        val checks = actionCheckDao.between(start.toString(), end.toString())
        val inputs = goalDao.activeGoals().map { goal ->
            val actionIds = goalDao.actionsFor(goal.id).map { it.id }.toSet()
            WeeklyGoalInput(
                goalId = goal.id,
                title = goal.title,
                priority = goal.priority,
                checkedActions = checks.count { it.goalId in actionIds },
                totalActions = actionIds.size * windowDays,
            )
        }
        WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = checks.size,
            goals = inputs,
        )
    }
}
