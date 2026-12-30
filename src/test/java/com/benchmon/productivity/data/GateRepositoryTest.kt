package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.GateSourceOption
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GateRepositoryTest {
    private val date: LocalDate = LocalDate.of(2026, 12, 12)
    private var nowMillis: Long =
        date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun clock(): Clock = Clock(
        now = { nowMillis },
        zone = ZoneId.systemDefault(),
    )

    private fun repository(
        goalDao: FakeGoalDao = FakeGoalDao(),
        habitDao: FakeHabitDao = FakeHabitDao(),
        habitCheckDao: FakeHabitCheckDao = FakeHabitCheckDao(),
        actionCheckDao: FakeActionCheckDao = FakeActionCheckDao(),
        appRuleDao: FakeAppRuleDao = FakeAppRuleDao(),
        requirementDao: FakeAppRuleRequirementDao = FakeAppRuleRequirementDao(),
        gateEventDao: FakeGateEventDao = FakeGateEventDao(),
        bypassEventDao: FakeBypassEventDao = FakeBypassEventDao(),
        habitGroupDao: FakeHabitGroupDao = FakeHabitGroupDao(),
        habitGroupMemberDao: FakeHabitGroupMemberDao = FakeHabitGroupMemberDao(),
        messageTemplateDao: FakeMessageTemplateDao = FakeMessageTemplateDao(),
    ) = GateRepository(
        appRuleDao = appRuleDao,
        appRuleRequirementDao = requirementDao,
        gateEventDao = gateEventDao,
        bypassEventDao = bypassEventDao,
        goalDao = goalDao,
        habitDao = habitDao,
        habitGroupDao = habitGroupDao,
        habitGroupMemberDao = habitGroupMemberDao,
        habitCheckDao = habitCheckDao,
        actionCheckDao = actionCheckDao,
        messageTemplateDao = messageTemplateDao,
        clock = clock(),
        transaction = TransactionRunner { block -> block() },
    )

    private fun habitOption(habit: HabitEntity) =
        GateSourceOption("habit", habit.id, habit.name, "Habit")

    @Test
    fun habitRequirement_satisfiedOnlyWhenCheckedToday() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val habitId = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habit = habits.byId(habitId)!!
        val repository = repository(habitDao = habits, habitCheckDao = checks)
        val ruleId = repository.createRule("com.x", "X", listOf(habitOption(habit)))

        assertFalse(repository.evaluate(ruleId)!!.allSatisfied)

        checks.insert(HabitCheckEntity(habitId = habitId, date = date.toString(), checkedAt = 1))

        assertTrue(repository.evaluate(ruleId)!!.allSatisfied)
    }

    @Test
    fun routineRequirement_needsEveryMember() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val groups = FakeHabitGroupDao()
        val members = FakeHabitGroupMemberDao()
        val first = habits.insert(HabitEntity(name = "A", section = "morning", createdAt = 1))
        val second = habits.insert(HabitEntity(name = "B", section = "morning", createdAt = 2))
        val groupId = groups.insert(HabitGroupEntity(name = "Morning routine", createdAt = 1))
        members.insert(HabitGroupMemberEntity(groupId = groupId, habitId = first))
        members.insert(HabitGroupMemberEntity(groupId = groupId, habitId = second))

        val repository = repository(
            habitDao = habits,
            habitCheckDao = checks,
            habitGroupDao = groups,
            habitGroupMemberDao = members,
        )
        val ruleId = repository.createRule(
            "com.x",
            "X",
            listOf(GateSourceOption("routine", groupId, "Morning routine", "Routine")),
        )

        checks.insert(HabitCheckEntity(habitId = first, date = date.toString(), checkedAt = 1))
        assertFalse(repository.evaluate(ruleId)!!.allSatisfied)

        checks.insert(HabitCheckEntity(habitId = second, date = date.toString(), checkedAt = 2))
        assertTrue(repository.evaluate(ruleId)!!.allSatisfied)
    }

    @Test
    fun sectionRoutineRequirement_needsEveryHabitInThatSection() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val first = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val second = habits.insert(HabitEntity(name = "Make bed", section = "morning", createdAt = 2))
        habits.insert(HabitEntity(name = "Journal", section = "night", createdAt = 3))

        val repository = repository(habitDao = habits, habitCheckDao = checks)
        val options = repository.editorOptions()
        assertTrue(options.routines.any { it.sourceType == "section" && it.label == "Morning routine" })
        assertTrue(options.routines.any { it.sourceType == "section" && it.label == "Night routine" })
        val morningRoutine = options.routines.single {
            it.sourceType == "section" && it.label == "Morning routine"
        }
        val ruleId = repository.createRule("com.x", "X", listOf(morningRoutine))

        checks.insert(HabitCheckEntity(habitId = first, date = date.toString(), checkedAt = 1))
        assertFalse(repository.evaluate(ruleId)!!.allSatisfied)

        checks.insert(HabitCheckEntity(habitId = second, date = date.toString(), checkedAt = 2))
        assertTrue(repository.evaluate(ruleId)!!.allSatisfied)
    }

    @Test
    fun actionRequirement_requiresActiveParentChain() = runBlocking {
        val goals = FakeGoalDao()
        val parent = goals.insert(
            GoalEntity(title = "Ship", type = "medium", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        val action = goals.insert(
            GoalEntity(title = "Write", type = "action", parentId = parent, createdAt = 2, updatedAt = 2),
        )
        val bankParent = goals.insert(
            GoalEntity(title = "Later", type = "medium", status = "bank", createdAt = 3, updatedAt = 3),
        )
        val bankAction = goals.insert(
            GoalEntity(title = "Someday", type = "action", parentId = bankParent, createdAt = 4, updatedAt = 4),
        )
        val checks = FakeActionCheckDao()
        val repository = repository(goalDao = goals, actionCheckDao = checks)

        val options = repository.editorOptions()
        assertTrue(options.actions.any { it.sourceId == action })
        assertFalse(options.actions.any { it.sourceId == bankAction })

        try {
            repository.createRule(
                "com.bad",
                "Bad",
                listOf(GateSourceOption("action", bankAction, "Someday", "Action")),
            )
            fail("Expected ineligible action to be rejected")
        } catch (expected: IllegalArgumentException) {
        }

        val ruleId = repository.createRule(
            "com.x",
            "X",
            listOf(GateSourceOption("action", action, "Write", "Action")),
        )
        assertFalse(repository.evaluate(ruleId)!!.allSatisfied)
        checks.insert(ActionCheckEntity(goalId = action, date = date.toString(), checkedAt = 1))
        assertTrue(repository.evaluate(ruleId)!!.allSatisfied)
    }

    @Test
    fun session_logsUnlockThenRelocksAtSchedule() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val events = FakeGateEventDao()
        val habitId = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habit = habits.byId(habitId)!!
        checks.insert(HabitCheckEntity(habitId = habitId, date = date.toString(), checkedAt = 1))
        val repository = repository(
            habitDao = habits,
            habitCheckDao = checks,
            gateEventDao = events,
        )
        val ruleId = repository.createRule(
            appPackage = "com.x",
            appLabel = "X",
            requirements = listOf(habitOption(habit)),
            relockAt = "13:00",
        )

        val first = repository.ensureSession(ruleId)!!
        assertTrue(first.unlocked)
        assertEquals("unlocked", events.events.last().eventType)

        nowMillis = date.atTime(14, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val second = repository.ensureSession(ruleId)!!
        assertFalse(second.unlocked)
        assertTrue(second.lockedForDay)
        assertEquals("relocked", events.events.last().eventType)
    }

    @Test
    fun session_staysUnlockedPastMidnightUntilLogicalDayResets() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val events = FakeGateEventDao()
        val habitId = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habit = habits.byId(habitId)!!
        checks.insert(HabitCheckEntity(habitId = habitId, date = date.toString(), checkedAt = 1))
        val repository = repository(
            habitDao = habits,
            habitCheckDao = checks,
            gateEventDao = events,
        )
        val ruleId = repository.createRule("com.x", "X", listOf(habitOption(habit)))

        assertTrue(repository.ensureSession(ruleId)!!.unlocked)

        nowMillis = date.plusDays(1).atTime(0, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val afterMidnight = repository.ensureSession(ruleId)!!
        assertTrue(afterMidnight.unlocked)
        assertEquals("unlocked", events.events.last().eventType)

        nowMillis = date.plusDays(1).atTime(2, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val afterReset = repository.ensureSession(ruleId)!!
        assertFalse(afterReset.unlocked)
    }

    @Test
    fun bypass_isLoggedButDoesNotUnlockTheDay() = runBlocking {
        val goals = FakeGoalDao()
        val habits = FakeHabitDao()
        val bypasses = FakeBypassEventDao()
        val events = FakeGateEventDao()
        val habitId = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habit = habits.byId(habitId)!!
        val repository = repository(
            goalDao = goals,
            habitDao = habits,
            gateEventDao = events,
            bypassEventDao = bypasses,
        )
        val ruleId = repository.createRule("com.x", "X", listOf(habitOption(habit)))

        repository.logBypass(ruleId)

        val session = repository.ensureSession(ruleId)!!
        assertFalse(session.unlocked)
        assertEquals(1, bypasses.events.size)
        assertEquals("bypassed", events.events.last().eventType)
    }

    @Test
    fun bypassedEventDoesNotBlockUnlockWhenRequirementsAreMet() = runBlocking {
        val habits = FakeHabitDao()
        val checks = FakeHabitCheckDao()
        val bypasses = FakeBypassEventDao()
        val events = FakeGateEventDao()
        val habitId = habits.insert(HabitEntity(name = "Stretch", section = "morning", createdAt = 1))
        val habit = habits.byId(habitId)!!
        checks.insert(HabitCheckEntity(habitId = habitId, date = date.toString(), checkedAt = 1))
        val repository = repository(
            habitDao = habits,
            habitCheckDao = checks,
            gateEventDao = events,
            bypassEventDao = bypasses,
        )
        val ruleId = repository.createRule("com.x", "X", listOf(habitOption(habit)))

        repository.logBypass(ruleId)

        val session = repository.ensureSession(ruleId)!!
        assertTrue(session.unlocked)
        assertEquals("unlocked", events.events.last().eventType)
    }
}
