package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayRepositoryTest {
    private val date: LocalDate = LocalDate.of(2026, 12, 9)

    private fun clock(): Clock = Clock(
        now = { date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() },
        zone = ZoneId.systemDefault(),
    )

    private fun startMillis(value: LocalDate): Long =
        value.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun endMillis(value: LocalDate): Long =
        value.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun repository(
        goalDao: GoalDao = FakeGoalDao(),
        habitDao: HabitDao = FakeHabitDao(),
        habitCheckDao: HabitCheckDao = FakeHabitCheckDao(),
        actionCheckDao: ActionCheckDao = FakeActionCheckDao(),
        messageTemplateDao: MessageTemplateDao = FakeMessageTemplateDao(),
        habitGroupDao: HabitGroupDao = FakeHabitGroupDao(),
        habitGroupMemberDao: HabitGroupMemberDao = FakeHabitGroupMemberDao(),
        reflectionEventDao: ReflectionEventDao = FakeReflectionEventDao(),
        settingDao: SettingDao = FakeSettingDao(),
        rewardDao: RewardDao = FakeRewardDao(),
    ) = TodayRepository(
        goalDao = goalDao,
        habitDao = habitDao,
        habitCheckDao = habitCheckDao,
        actionCheckDao = actionCheckDao,
        messageTemplateDao = messageTemplateDao,
        habitGroupDao = habitGroupDao,
        habitGroupMemberDao = habitGroupMemberDao,
        reflectionEventDao = reflectionEventDao,
        settingDao = settingDao,
        rewardDao = rewardDao,
        clock = clock(),
    )

    @Test
    fun checkingAction_persistsRowAndTodayReflects() = runBlocking {
        val goalDao = FakeGoalDao()
        val goalId = goalDao.insert(
            GoalEntity(title = "Ship", type = "medium", status = "active", priority = 6, createdAt = 1, updatedAt = 1),
        )
        val actionOne = goalDao.insert(GoalEntity(title = "A1", type = "action", parentId = goalId, createdAt = 2, updatedAt = 2))
        val actionTwo = goalDao.insert(GoalEntity(title = "A2", type = "action", parentId = goalId, createdAt = 3, updatedAt = 3))
        val actionChecks = FakeActionCheckDao()
        val repository = repository(goalDao = goalDao, actionCheckDao = actionChecks)

        assertEquals(0, repository.loadToday().activeGoals[0].actions.count { it.checked })

        repository.setActionChecked(actionOne, checked = true)

        assertTrue(actionChecks.checks.contains(actionOne to date.toString()))
        val afterCheck = repository.loadToday()
        assertTrue(afterCheck.activeGoals[0].actions.first { it.id == actionOne }.checked)
        assertFalse(afterCheck.activeGoals[0].actions.first { it.id == actionTwo }.checked)
        assertEquals("1 of 2 actions · Morning 0/0", afterCheck.activitySummary)

        repository.setActionChecked(actionOne, checked = false)

        assertFalse(actionChecks.checks.contains(actionOne to date.toString()))
        assertEquals(0, repository.loadToday().activeGoals[0].actions.count { it.checked })
    }

    @Test
    fun checkingHabit_persistsRowAndTodayReflects() = runBlocking {
        val habitDao = FakeHabitDao()
        val habitId = habitDao.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habitChecks = FakeHabitCheckDao()
        val repository = repository(habitDao = habitDao, habitCheckDao = habitChecks)

        repository.setHabitChecked(habitId, checked = true)

        assertTrue(habitChecks.checks.contains(habitId to date.toString()))
        assertEquals("Morning 1/1 · Night 0/0", repository.loadToday().habitsChip)

        repository.setHabitChecked(habitId, checked = false)

        assertFalse(habitChecks.checks.contains(habitId to date.toString()))
        assertEquals("Morning 0/1 · Night 0/0", repository.loadToday().habitsChip)
    }

    @Test
    fun habitsDueToday_followsSchedule() = runBlocking {
        val habitDao = FakeHabitDao()
        val daily = habitDao.insert(HabitEntity(name = "Daily", section = "morning", createdAt = 1))
        val wednesdayOnly = habitDao.insert(
            HabitEntity(name = "Wed", section = "morning", scheduleType = "weekdays", scheduleData = "3", createdAt = 2),
        )
        val mondayOnly = habitDao.insert(
            HabitEntity(name = "Mon", section = "morning", scheduleType = "weekdays", scheduleData = "1", createdAt = 3),
        )
        val weeklyOpen = habitDao.insert(
            HabitEntity(name = "Weekly open", section = "night", scheduleType = "weekly_count", scheduleData = "2", createdAt = 4),
        )
        val weeklyMet = habitDao.insert(
            HabitEntity(name = "Weekly met", section = "night", scheduleType = "weekly_count", scheduleData = "2", createdAt = 5),
        )
        val habitChecks = FakeHabitCheckDao()
        habitChecks.insert(HabitCheckEntity(habitId = weeklyMet, date = "2026-12-07", checkedAt = 1))
        habitChecks.insert(HabitCheckEntity(habitId = weeklyMet, date = "2026-12-08", checkedAt = 2))

        val model = repository(habitDao = habitDao, habitCheckDao = habitChecks).loadHabits()
        val byId = model.sections.flatMap { it.habits }.associateBy { it.id }

        assertTrue(byId.getValue(daily).dueToday)
        assertTrue(byId.getValue(wednesdayOnly).dueToday)
        assertFalse(byId.getValue(mondayOnly).dueToday)
        assertTrue(byId.getValue(weeklyOpen).dueToday)
        assertFalse(byId.getValue(weeklyMet).dueToday)
    }

    @Test
    fun habitCrud_createUpdateArchive() = runBlocking {
        val habitDao = FakeHabitDao()
        val repository = repository(habitDao = habitDao)

        repository.createHabit("Floss", section = "night", scheduleType = "weekdays", scheduleData = "1,3")
        val created = habitDao.allActive().single()
        assertEquals("Floss", created.name)
        assertEquals("night", created.section)
        assertEquals("weekdays", created.scheduleType)
        assertEquals("1,3", created.scheduleData)

        repository.updateHabit(created.id, "Floss daily", section = "morning", scheduleType = "daily", scheduleData = null)
        val updated = habitDao.byId(created.id)!!
        assertEquals("Floss daily", updated.name)
        assertEquals("morning", updated.section)
        assertEquals("daily", updated.scheduleType)
        assertNull(updated.scheduleData)

        repository.archiveHabit(created.id)
        assertTrue(habitDao.allActive().isEmpty())
    }

    @Test
    fun timeWindowCallout_appearsOnlyAtThreshold() = runBlocking {
        val goalDao = FakeGoalDao()
        val goalId = goalDao.insert(
            GoalEntity(
                title = "Ship",
                type = "medium",
                status = "active",
                priority = 10,
                timeWindowStart = startMillis(LocalDate.of(2026, 12, 1)),
                timeWindowEnd = endMillis(LocalDate.of(2026, 12, 11)),
                createdAt = 1,
                updatedAt = 1,
            ),
        )
        val repository = repository(goalDao = goalDao)

        assertEquals("Time window: 3 days left", repository.loadToday().activeGoals.single().callout)

        goalDao.update(
            goalDao.byId(goalId)!!.copy(timeWindowEnd = endMillis(LocalDate.of(2026, 12, 16))),
        )
        assertNull(repository.loadToday().activeGoals.single().callout)
    }

    @Test
    fun windowPass_logsReflectionOnlyOnce() = runBlocking {
        val goalDao = FakeGoalDao()
        val reflections = FakeReflectionEventDao()
        val goalId = goalDao.insert(
            GoalEntity(
                title = "Ship",
                type = "medium",
                status = "active",
                priority = 10,
                timeWindowStart = startMillis(LocalDate.of(2026, 11, 25)),
                timeWindowEnd = endMillis(LocalDate.of(2026, 12, 8)),
                createdAt = 1,
                updatedAt = 1,
            ),
        )
        val repository = repository(goalDao = goalDao, reflectionEventDao = reflections)

        repository.loadToday()
        repository.loadToday()

        assertEquals(1, reflections.events.size)
        assertEquals("window_passed", reflections.events.single().kind)
        assertTrue(reflections.events.single().payload.orEmpty().contains("\"goal_id\":$goalId"))
        assertTrue(goalDao.byId(goalId)!!.timeWindowReviewed)
    }

    @Test
    fun hiatus_appearsOnlyAfterMissedDay_andAnswersLogOnce() = runBlocking {
        val messages = FakeMessageTemplateDao().apply {
            insert(
                MessageTemplateEntity(
                    context = "hiatus",
                    body = "Welcome back.",
                    createdAt = 1,
                    updatedAt = 1,
                ),
            )
        }
        val settings = FakeSettingDao().apply { values["last_open_date"] = "2026-12-06" }
        val reflections = FakeReflectionEventDao()
        val repository = repository(
            messageTemplateDao = messages,
            settingDao = settings,
            reflectionEventDao = reflections,
        )

        val prompt = repository.loadToday().hiatus
        assertEquals(3, prompt?.daysAway)
        assertNull(repository.loadToday().hiatus)
        assertEquals("2026-12-09", settings.values["last_open_date"])
        assertTrue(reflections.events.isEmpty())

        val message = repository.recordHiatus(3, "mix", 40)

        assertEquals("Welcome back.", message)
        assertEquals(1, reflections.events.size)
        assertEquals("hiatus", reflections.events.single().kind)
        val payload = reflections.events.single().payload.orEmpty()
        assertTrue(payload.contains("\"days_away\":3"))
        assertTrue(payload.contains("\"bullshit_percent\":40"))
    }

    @Test
    fun subGoals_areVisibleOnToday() = runBlocking {
        val goalDao = FakeGoalDao()
        val big = goalDao.insert(
            GoalEntity(title = "Career", type = "big", status = "bank", createdAt = 1, updatedAt = 1),
        )
        val active = goalDao.insert(
            GoalEntity(
                title = "Tutor Side Gig",
                type = "medium",
                parentId = big,
                status = "active",
                priority = 10,
                createdAt = 2,
                updatedAt = 2,
            ),
        )
        val subGoal = goalDao.insert(
            GoalEntity(
                title = "Make first 500",
                type = "small",
                parentId = active,
                status = "free_time",
                createdAt = 3,
                updatedAt = 3,
            ),
        )
        val subAction = goalDao.insert(
            GoalEntity(
                title = "Send invoice",
                type = "action",
                parentId = subGoal,
                createdAt = 4,
                updatedAt = 4,
            ),
        )
        val rewardDao = FakeRewardDao().apply {
            rewards.add(RewardEntity(goalId = subGoal, body = "TCG start"))
        }
        val repository = repository(goalDao = goalDao, rewardDao = rewardDao)
        repository.setActionChecked(subAction, checked = true)

        val model = repository.loadToday()

        val activeBlock = model.activeGoals.single()
        assertEquals("Career", activeBlock.parentTitle)
        val nested = activeBlock.subGoals.single()
        assertEquals(subGoal, nested.id)
        assertEquals("free_time", nested.status)
        assertTrue(nested.actions.single().checked)
        assertEquals("TCG start", nested.reward)
        assertEquals(10, activeBlock.priority)

        assertTrue(model.freeTimeGoals.isEmpty())
        assertEquals("1 of 1 actions · Morning 0/0", model.activitySummary)
    }

    @Test
    fun hiatus_isNotShownWhenOnlyYesterdayWasMissed() = runBlocking {
        val settings = FakeSettingDao().apply { values["last_open_date"] = "2026-12-08" }
        val repository = repository(settingDao = settings)

        assertNull(repository.loadToday().hiatus)
    }
}
