package com.benchmon.productivity.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReviewTest {
    private val start: LocalDate = LocalDate.of(2026, 12, 1)
    private val end: LocalDate = LocalDate.of(2026, 12, 7)

    @Test
    fun flagsGoalsWhereDeclaredAndActualDifferByMoreThan25Points() {
        val model = WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = 10,
            goals = listOf(
                WeeklyGoalInput(1, "Ship", 5, checkedActions = 2, totalActions = 10),
                WeeklyGoalInput(2, "Read", 3, checkedActions = 8, totalActions = 10),
                WeeklyGoalInput(3, "Guitar", 2, checkedActions = 0, totalActions = 10),
            ),
        )

        assertEquals(50, model.goals[0].declaredPercent)
        assertEquals(20, model.goals[0].actualPercent)
        assertTrue(model.goals[0].imbalance)

        assertEquals(30, model.goals[1].declaredPercent)
        assertEquals(80, model.goals[1].actualPercent)
        assertTrue(model.goals[1].imbalance)

        assertEquals(20, model.goals[2].declaredPercent)
        assertEquals(0, model.goals[2].actualPercent)
        assertFalse(model.goals[2].imbalance)
    }

    @Test
    fun exactlyTwentyFivePointsIsNotImbalance() {
        val model = WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = 1,
            goals = listOf(
                WeeklyGoalInput(1, "Boundary", priority = 5, checkedActions = 1, totalActions = 4),
            ),
        )
        assertEquals(25, model.goals[0].actualPercent)
        assertFalse(model.goals[0].imbalance)
    }

    @Test
    fun justOverTwentyFivePointsIsImbalance() {
        val model = WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = 2,
            goals = listOf(
                WeeklyGoalInput(1, "Over", priority = 6, checkedActions = 1, totalActions = 4),
            ),
        )
        assertEquals(25, model.goals[0].actualPercent)
        assertEquals(60, model.goals[0].declaredPercent)
        assertTrue(model.goals[0].imbalance)
    }

    @Test
    fun goalWithoutActionsIsNeverFlagged() {
        val model = WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = 0,
            goals = listOf(
                WeeklyGoalInput(1, "No actions", priority = 10, checkedActions = 0, totalActions = 0),
            ),
        )
        assertFalse(model.goals[0].hasActions)
        assertFalse(model.goals[0].imbalance)
        assertEquals(0, model.goals[0].actualPercent)
    }

    @Test
    fun actualPercentRoundsToNearestDay() {
        val model = WeeklyReview.build(
            windowStart = start,
            windowEnd = end,
            actionsChecked = 1,
            goals = listOf(
                WeeklyGoalInput(1, "Rounded", priority = 3, checkedActions = 1, totalActions = 3),
            ),
        )
        assertEquals(33, model.goals[0].actualPercent)
        assertEquals(1, model.actionsChecked)
    }
}
