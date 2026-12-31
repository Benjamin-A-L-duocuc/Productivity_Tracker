package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HeatmapRepositoryTest {
    private val end: LocalDate = LocalDate.of(2026, 12, 30)

    private fun epoch(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun clockAt(date: LocalDate = end): Clock = Clock(
        now = { epoch(date) },
        zone = ZoneId.systemDefault(),
    )

    private fun repository(
        goalDao: FakeGoalDao = FakeGoalDao(),
        habitDao: FakeHabitDao = FakeHabitDao(),
        habitCheckDao: FakeHabitCheckDao = FakeHabitCheckDao(),
        actionCheckDao: FakeActionCheckDao = FakeActionCheckDao(),
        clock: Clock = clockAt(),
    ) = HeatmapRepository(
        goalDao = goalDao,
        habitDao = habitDao,
        habitCheckDao = habitCheckDao,
        actionCheckDao = actionCheckDao,
        clock = clock,
    )

    @Test
    fun habits_percentUsesActiveDueHabitsAndCreationDate() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val created = epoch(end.minusDays(60))
        val first = habits.insert(HabitEntity(name = "A", section = "morning", createdAt = created))
        val second = habits.insert(HabitEntity(name = "B", section = "night", createdAt = created))
        val archived = habits.insert(
            HabitEntity(name = "Old", section = "morning", archived = true, createdAt = created),
        )
        val newHabit = habits.insert(HabitEntity(name = "New", section = "morning", createdAt = epoch(end)))
        checks.insert(HabitCheckEntity(habitId = first, date = end.toString(), checkedAt = 1))
        checks.insert(HabitCheckEntity(habitId = second, date = end.toString(), checkedAt = 1))
        checks.insert(HabitCheckEntity(habitId = first, date = end.minusDays(1).toString(), checkedAt = 1))
        checks.insert(HabitCheckEntity(habitId = archived, date = end.toString(), checkedAt = 1))

        val model = repository(habitDao = habits, habitCheckDao = checks).loadHabitsHeatmap(weeks = 1)

        val today = model.day(end)!!
        assertEquals(3, today.total)
        assertEquals(2, today.completed)
        assertEquals(67, today.percent)

        val yesterday = model.day(end.minusDays(1))!!
        assertEquals(2, yesterday.total)
        assertEquals(1, yesterday.completed)

        val beforeCreation = model.day(end.minusDays(1))!!
        assertEquals(2, beforeCreation.total)
        org.junit.Assert.assertTrue(newHabit > 0)
    }

    @Test
    fun habits_weekdayScheduleOnlyCountsDueDays() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val weekdays = end.dayOfWeek.value.toString()
        val habit = habits.insert(
            HabitEntity(
                name = "Gym",
                section = "other",
                scheduleType = "weekdays",
                scheduleData = weekdays,
                createdAt = epoch(end.minusDays(30)),
            ),
        )
        checks.insert(HabitCheckEntity(habitId = habit, date = end.toString(), checkedAt = 1))

        val model = repository(habitDao = habits, habitCheckDao = checks).loadHabitsHeatmap(weeks = 1)

        val dueDay = model.day(end)!!
        assertEquals(1, dueDay.total)
        assertEquals(1, dueDay.completed)
        val notDueDay = model.day(end.minusDays(1))!!
        assertEquals(0, notDueDay.total)
        assertEquals(0, notDueDay.completed)
    }

    @Test
    fun habits_weeklyCountStopsBeingDueAfterTargetMet() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val monday = end.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val habit = habits.insert(
            HabitEntity(
                name = "Run",
                section = "other",
                scheduleType = "weekly_count",
                scheduleData = "2",
                createdAt = epoch(monday.minusDays(30)),
            ),
        )
        checks.insert(HabitCheckEntity(habitId = habit, date = monday.toString(), checkedAt = 1))
        checks.insert(
            HabitCheckEntity(habitId = habit, date = monday.plusDays(1).toString(), checkedAt = 1),
        )

        val model = repository(habitDao = habits, habitCheckDao = checks).loadHabitsHeatmap(weeks = 1)

        assertEquals(1, model.day(monday)!!.completed)
        assertEquals(1, model.day(monday)!!.total)
        assertEquals(1, model.day(monday.plusDays(1))!!.completed)
        assertEquals(1, model.day(monday.plusDays(1))!!.total)
        assertEquals(0, model.day(end)!!.total)
    }

    @Test
    fun actions_percentUsesVisibleActionsAndCreationDate() = runBlocking {
        val goals = FakeGoalDao()
        val checks = FakeActionCheckDao()
        val created = epoch(end.minusDays(60))
        val active = goals.insert(
            GoalEntity(
                title = "Active",
                type = "medium",
                status = "active",
                priority = 10,
                createdAt = created,
                updatedAt = created,
            ),
        )
        val actionA = goals.insert(
            GoalEntity(title = "A", type = "action", parentId = active, createdAt = created, updatedAt = created),
        )
        val actionB = goals.insert(
            GoalEntity(title = "B", type = "action", parentId = active, createdAt = created, updatedAt = created),
        )
        goals.insert(
            GoalEntity(
                title = "Archived action",
                type = "action",
                parentId = active,
                status = "archived",
                createdAt = created,
                updatedAt = created,
            ),
        )
        val subGoal = goals.insert(
            GoalEntity(
                title = "Sub goal",
                type = "small",
                parentId = active,
                status = "active",
                createdAt = created,
                updatedAt = created,
            ),
        )
        val subAction = goals.insert(
            GoalEntity(
                title = "Sub action",
                type = "action",
                parentId = subGoal,
                createdAt = created,
                updatedAt = created,
            ),
        )
        val freeTime = goals.insert(
            GoalEntity(
                title = "Free time",
                type = "medium",
                status = "free_time",
                createdAt = created,
                updatedAt = created,
            ),
        )
        val freeAction = goals.insert(
            GoalEntity(
                title = "Free action",
                type = "action",
                parentId = freeTime,
                createdAt = created,
                updatedAt = created,
            ),
        )
        val newAction = goals.insert(
            GoalEntity(
                title = "New action",
                type = "action",
                parentId = active,
                createdAt = epoch(end),
                updatedAt = epoch(end),
            ),
        )
        val bankParent = goals.insert(
            GoalEntity(title = "Bank", type = "medium", status = "bank", createdAt = created, updatedAt = created),
        )
        goals.insert(
            GoalEntity(
                title = "Bank action",
                type = "action",
                parentId = bankParent,
                createdAt = created,
                updatedAt = created,
            ),
        )

        checks.insert(ActionCheckEntity(goalId = actionA, date = end.toString(), checkedAt = 1))
        checks.insert(ActionCheckEntity(goalId = subAction, date = end.toString(), checkedAt = 1))
        checks.insert(ActionCheckEntity(goalId = newAction, date = end.toString(), checkedAt = 1))
        checks.insert(ActionCheckEntity(goalId = actionB, date = end.minusDays(1).toString(), checkedAt = 1))

        val model = repository(goalDao = goals, actionCheckDao = checks).loadActionsHeatmap(weeks = 1)

        val today = model.day(end)!!
        assertEquals(5, today.total)
        assertEquals(3, today.completed)
        assertEquals(60, today.percent)

        val yesterday = model.day(end.minusDays(1))!!
        assertEquals(4, yesterday.total)
        assertEquals(1, yesterday.completed)

        org.junit.Assert.assertTrue(freeAction > 0)
    }
}
