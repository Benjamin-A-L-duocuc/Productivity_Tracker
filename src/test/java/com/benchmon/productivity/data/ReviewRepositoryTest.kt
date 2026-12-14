package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRepositoryTest {
    private val date: LocalDate = LocalDate.of(2026, 12, 9)

    private fun clock(): Clock = Clock(
        now = { date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() },
        zone = ZoneId.systemDefault(),
    )

    @Test
    fun countsChecksOverSevenDayWindowPerActiveGoal() = runBlocking {
        val goalDao = FakeGoalDao()
        val goalId = goalDao.insert(
            GoalEntity(title = "Ship", type = "medium", status = "active", priority = 6, createdAt = 1, updatedAt = 1),
        )
        val actionOne = goalDao.insert(
            GoalEntity(title = "A1", type = "action", parentId = goalId, createdAt = 2, updatedAt = 2),
        )
        goalDao.insert(
            GoalEntity(title = "A2", type = "action", parentId = goalId, createdAt = 3, updatedAt = 3),
        )
        val checks = FakeActionCheckDao()
        checks.insert(ActionCheckEntity(goalId = actionOne, date = date.toString(), checkedAt = 1))
        checks.insert(
            ActionCheckEntity(goalId = actionOne, date = date.minusDays(1).toString(), checkedAt = 1),
        )
        checks.insert(
            ActionCheckEntity(
                goalId = actionOne,
                date = date.minusDays(10).toString(),
                checkedAt = 1,
            ),
        )

        val repository = ReviewRepository(goalDao, checks, clock())
        val model = repository.loadWeeklyReview()

        assertEquals(date.minusDays(6), model.windowStart)
        assertEquals(date, model.windowEnd)
        assertEquals(2, model.actionsChecked)
        assertEquals(1, model.goals.size)
        val row = model.goals.single()
        assertEquals("Ship", row.title)
        assertEquals(60, row.declaredPercent)
        assertEquals(2, row.checkedActions)
        assertEquals(14, row.totalActions)
        assertEquals(14, row.actualPercent)
        assertTrue(row.imbalance)
    }

    @Test
    fun ignoresActiveGoalWithoutActions() = runBlocking {
        val goalDao = FakeGoalDao()
        goalDao.insert(
            GoalEntity(title = "Empty", type = "small", status = "active", priority = 10, createdAt = 1, updatedAt = 1),
        )
        val repository = ReviewRepository(goalDao, FakeActionCheckDao(), clock())
        val model = repository.loadWeeklyReview()
        val row = model.goals.single()
        assertEquals(0, row.totalActions)
        assertEquals(0, row.actualPercent)
        assertTrue(!row.imbalance)
    }
}
