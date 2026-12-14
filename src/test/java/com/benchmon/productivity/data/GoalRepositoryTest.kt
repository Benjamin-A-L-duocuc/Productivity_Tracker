package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalRepositoryTest {
    private val date: LocalDate = LocalDate.of(2026, 12, 9)

    private fun clock(): Clock = Clock(
        now = { date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() },
        zone = ZoneId.systemDefault(),
    )

    private fun repository(
        goalDao: FakeGoalDao = FakeGoalDao(),
        messageTemplateDao: MessageTemplateDao = FakeMessageTemplateDao(),
        rewardDao: RewardDao = FakeRewardDao(),
    ) = GoalRepository(
        goalDao = goalDao,
        messageTemplateDao = messageTemplateDao,
        rewardDao = rewardDao,
        clock = clock(),
        transaction = TransactionRunner { block -> block() },
    )

    @Test
    fun createGoal_requiresValidParentForType() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val big = goalDao.insert(GoalEntity(title = "Big", type = "big", createdAt = 1, updatedAt = 1))
        val medium = goalDao.insert(GoalEntity(title = "Medium", type = "medium", createdAt = 2, updatedAt = 2))

        assertTrue(runCatching { repository.createGoal("Action", "action", big) }.isFailure)
        val actionId = repository.createGoal("Action", "action", medium)
        assertEquals("action", goalDao.byId(actionId)?.type)
        assertEquals("bank", goalDao.byId(actionId)?.status)

        val smallRoot = repository.createGoal("Root small", "small", null)
        assertNotNull(goalDao.byId(smallRoot))
    }

    @Test
    fun markingAchieved_archivesNonAchievedDescendants() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val parent = goalDao.insert(
            GoalEntity(title = "Parent", type = "medium", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        val activeChild = goalDao.insert(
            GoalEntity(title = "Child", type = "small", parentId = parent, status = "active", priority = 10, createdAt = 2, updatedAt = 2),
        )
        val achievedChild = goalDao.insert(
            GoalEntity(title = "Done child", type = "small", parentId = parent, status = "achieved", createdAt = 3, updatedAt = 3),
        )
        val action = goalDao.insert(
            GoalEntity(title = "Action", type = "action", parentId = activeChild, status = "bank", createdAt = 4, updatedAt = 4),
        )

        repository.markAchieved(parent)

        assertEquals("achieved", goalDao.byId(parent)?.status)
        assertNull(goalDao.byId(parent)?.priority)
        assertEquals("archived", goalDao.byId(activeChild)?.status)
        assertEquals("achieved", goalDao.byId(achievedChild)?.status)
        assertEquals("archived", goalDao.byId(action)?.status)
    }

    @Test
    fun deletingGoal_removesSubtree() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val parent = goalDao.insert(GoalEntity(title = "Parent", type = "medium", createdAt = 1, updatedAt = 1))
        val child = goalDao.insert(GoalEntity(title = "Child", type = "small", parentId = parent, createdAt = 2, updatedAt = 2))
        val action = goalDao.insert(GoalEntity(title = "Action", type = "action", parentId = child, createdAt = 3, updatedAt = 3))

        repository.deleteGoal(parent)

        assertNull(goalDao.byId(parent))
        assertNull(goalDao.byId(child))
        assertNull(goalDao.byId(action))
    }

    @Test
    fun markingAchievedActive_appliesRebalancedPriorities() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val first = goalDao.insert(
            GoalEntity(title = "First", type = "medium", status = "active", priority = 6, createdAt = 1, updatedAt = 1),
        )
        val second = goalDao.insert(
            GoalEntity(title = "Second", type = "small", status = "active", priority = 4, createdAt = 2, updatedAt = 2),
        )

        repository.markAchieved(first, mapOf(second to 10))

        assertEquals("achieved", goalDao.byId(first)?.status)
        assertEquals(10, goalDao.byId(second)?.priority)
    }

    @Test
    fun markingAchievedActive_rejectsInvalidPrioritySum() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val first = goalDao.insert(
            GoalEntity(title = "First", type = "medium", status = "active", priority = 3, createdAt = 1, updatedAt = 1),
        )
        val second = goalDao.insert(
            GoalEntity(title = "Second", type = "small", status = "active", priority = 7, createdAt = 2, updatedAt = 2),
        )

        val failed = runCatching { repository.markAchieved(first, mapOf(second to 9)) }.isFailure

        assertTrue(failed)
        assertEquals("active", goalDao.byId(first)?.status)
        assertEquals(7, goalDao.byId(second)?.priority)
    }

    @Test
    fun unarchive_returnsGoalToBankWithoutPriority() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val goal = goalDao.insert(
            GoalEntity(title = "Done", type = "medium", status = "achieved", createdAt = 1, updatedAt = 1),
        )

        repository.unarchive(goal)

        assertEquals("bank", goalDao.byId(goal)?.status)
        assertNull(goalDao.byId(goal)?.priority)
    }

    @Test
    fun loadBank_separatesBankAndFreeTime() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        goalDao.insert(GoalEntity(title = "Bank goal", type = "medium", status = "bank", createdAt = 1, updatedAt = 1))
        goalDao.insert(GoalEntity(title = "Free goal", type = "small", status = "free_time", createdAt = 2, updatedAt = 2))
        goalDao.insert(GoalEntity(title = "Active goal", type = "small", status = "active", priority = 10, createdAt = 3, updatedAt = 3))
        goalDao.insert(GoalEntity(title = "Done goal", type = "small", status = "achieved", createdAt = 4, updatedAt = 4))

        val model = repository.loadBank()

        assertEquals(listOf("Active goal"), model.active.map { it.title })
        assertEquals(listOf("Bank goal"), model.bank.map { it.title })
        assertEquals(listOf("Free goal"), model.freeTime.map { it.title })
        assertFalse(model.bank.any { it.title == "Active goal" })
    }

    @Test
    fun promote_whenSlotsAvailable_setsActiveWithPriorities() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val active = goalDao.insert(
            GoalEntity(title = "Active", type = "medium", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        val bank = goalDao.insert(
            GoalEntity(title = "Bank", type = "small", status = "bank", createdAt = 2, updatedAt = 2),
        )

        repository.promote(bank, mapOf(active to 9, bank to 1))

        assertEquals("active", goalDao.byId(bank)?.status)
        assertEquals(1, goalDao.byId(bank)?.priority)
        assertEquals(9, goalDao.byId(active)?.priority)
    }

    @Test
    fun markingAchieved_firesRewardOnlyOnce() = runBlocking {
        val goalDao = FakeGoalDao()
        val rewardDao = FakeRewardDao()
        val repository = repository(goalDao = goalDao, rewardDao = rewardDao)
        val goal = goalDao.insert(
            GoalEntity(title = "Goal", type = "small", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        rewardDao.insert(RewardEntity(goalId = goal, body = "Coffee"))

        assertEquals("Coffee", repository.markAchieved(goal))
        assertNull(repository.markAchieved(goal))
    }

    @Test
    fun timeWindow_persistsValidatesAndClears() = runBlocking {
        val goalDao = FakeGoalDao()
        val repository = repository(goalDao)
        val goal = goalDao.insert(
            GoalEntity(title = "Goal", type = "small", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        val start = LocalDate.of(2026, 12, 1)
        val end = LocalDate.of(2026, 12, 10)

        repository.updateGoalWindow(goal, start, end)

        val withWindow = repository.loadBank().active.single()
        assertEquals(start, withWindow.timeWindowStart)
        assertEquals(end, withWindow.timeWindowEnd)

        assertTrue(runCatching { repository.updateGoalWindow(goal, start, null) }.isFailure)
        assertTrue(runCatching { repository.updateGoalWindow(goal, start, start.minusDays(1)) }.isFailure)

        repository.updateGoalWindow(goal, null, null)

        val cleared = repository.loadBank().active.single()
        assertNull(cleared.timeWindowStart)
        assertNull(cleared.timeWindowEnd)
    }
}
