package com.benchmon.productivity.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayModelBuilderTest {
    private fun input(): TodayInput = TodayInput(
        date = LocalDate.of(2026, 12, 9),
        activeGoals = listOf(
            GoalWithActions(
                id = 1,
                title = "Ship portfolio",
                priority = 6,
                actions = listOf(
                    ActionItem(11, "Write case study", true),
                    ActionItem(12, "Publish site", false),
                ),
            ),
            GoalWithActions(
                id = 2,
                title = "Read 20 pages",
                priority = 4,
                actions = listOf(
                    ActionItem(21, "Read ch. 1", true),
                    ActionItem(22, "Read ch. 2", false),
                ),
            ),
        ),
        freeTimeGoals = listOf(
            GoalWithActions(
                id = 3,
                title = "Learn guitar",
                priority = null,
                actions = listOf(
                    ActionItem(31, "Practice 15 min", false),
                    ActionItem(32, "Tune", false),
                ),
            ),
        ),
        habitSections = listOf(
            HabitSectionStatus("morning", 2, 4),
            HabitSectionStatus("night", 0, 3),
            HabitSectionStatus("other", 0, 1),
        ),
        selfMessage = "Edit me",
    )

    @Test
    fun prioritySplit_isDescending() {
        assertEquals("6 · 4", buildTodayModel(input()).prioritySplit)
    }

    @Test
    fun actionsAreNestedUnderTheirGoal() {
        val model = buildTodayModel(input())
        assertEquals(listOf(11L, 12L), model.activeGoals[0].actions.map { it.id })
        assertEquals(listOf(21L, 22L), model.activeGoals[1].actions.map { it.id })
    }

    @Test
    fun freeTimePreserved() {
        assertEquals(listOf(3L), buildTodayModel(input()).freeTimeGoals.map { it.id })
    }

    @Test
    fun habitsChip_matchesSpec() {
        assertEquals("Morning 2/4 · Night 0/3", buildTodayModel(input()).habitsChip)
    }

    @Test
    fun activitySummary_countsVisibleActions() {
        assertEquals("2 of 6 actions · Morning 2/4", buildTodayModel(input()).activitySummary)
    }

    @Test
    fun subGoalsAndRewards_areCarriedThrough() {
        val input = input().copy(
            activeGoals = listOf(
                GoalWithActions(
                    id = 1,
                    title = "Ship portfolio",
                    priority = 10,
                    parentTitle = "Career",
                    actions = emptyList(),
                    reward = "New keyboard",
                    subGoals = listOf(
                        SubGoalBlock(
                            id = 2,
                            title = "Publish",
                            type = "small",
                            status = "active",
                            priority = 5,
                            actions = listOf(ActionItem(21, "Deploy", true)),
                            reward = "Book",
                        ),
                    ),
                ),
            ),
            freeTimeGoals = emptyList(),
        )

        val model = buildTodayModel(input)

        assertEquals("Career", model.activeGoals.single().parentTitle)
        assertEquals("New keyboard", model.activeGoals.single().reward)
        assertEquals(listOf(2L), model.activeGoals.single().subGoals.map { it.id })
        assertEquals("Book", model.activeGoals.single().subGoals.single().reward)
        assertEquals("1 of 1 actions · Morning 2/4", model.activitySummary)
    }

    @Test
    fun selfMessagePassthrough() {
        assertEquals("Edit me", buildTodayModel(input()).selfMessage)
    }
}
