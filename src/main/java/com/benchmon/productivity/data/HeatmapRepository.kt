package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.HeatmapDay
import com.benchmon.productivity.domain.HeatmapModel
import com.benchmon.productivity.domain.HabitSchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HeatmapRepository(
    private val goalDao: GoalDao,
    private val habitDao: HabitDao,
    private val habitCheckDao: HabitCheckDao,
    private val actionCheckDao: ActionCheckDao,
    private val clock: Clock,
) {
    suspend fun loadHabitsHeatmap(weeks: Int = DEFAULT_WEEKS): HeatmapModel =
        withContext(Dispatchers.IO) {
            require(weeks > 0) { "Weeks must be positive" }
            val endDate = clock.logicalDate()
            val startDate = endDate.minusDays(weeks * 7L - 1)
            val queryStart = startDate.minusDays(7)
            val checks = habitCheckDao.between(queryStart.toString(), endDate.toString())
            val checksByHabit = checks.groupBy { it.habitId }
            val checkedByDate = checks
                .filter { it.date >= startDate.toString() }
                .groupBy { LocalDate.parse(it.date) }
                .mapValues { (_, dayChecks) -> dayChecks.map { it.habitId }.toSet() }
            val habits = habitDao.allActive().map { habit ->
                HabitHeatInput(
                    id = habit.id,
                    scheduleType = habit.scheduleType,
                    scheduleData = habit.scheduleData,
                    createdOn = logicalDateOf(habit.createdAt),
                )
            }
            val days = buildMap {
                var date = startDate
                while (!date.isAfter(endDate)) {
                    val due = habits.filter { habit ->
                        !date.isBefore(habit.createdOn) &&
                            isDueForHeatmap(habit, date, checksByHabit)
                    }
                    val checked = checkedByDate[date].orEmpty()
                    put(
                        date,
                        HeatmapDay(
                            date = date,
                            completed = due.count { it.id in checked },
                            total = due.size,
                        ),
                    )
                    date = date.plusDays(1)
                }
            }
            HeatmapModel(startDate = startDate, endDate = endDate, days = days)
        }

    suspend fun loadActionsHeatmap(weeks: Int = DEFAULT_WEEKS): HeatmapModel =
        withContext(Dispatchers.IO) {
            require(weeks > 0) { "Weeks must be positive" }
            val endDate = clock.logicalDate()
            val startDate = endDate.minusDays(weeks * 7L - 1)
            val allGoals = goalDao.all()
            val byId = allGoals.associateBy { it.id }
            val visibleRoots = allGoals.filter { goal ->
                goal.status == "active" || (
                    goal.status == "free_time" &&
                        ancestorIds(goal, byId).none { ancestorId ->
                            val ancestor = byId[ancestorId]
                            ancestor?.status == "active" || ancestor?.status == "free_time"
                        }
                    )
            }
            val actions = collectVisibleActions(visibleRoots, allGoals)
                .map { action -> action.id to logicalDateOf(action.createdAt) }
            val checks = actionCheckDao.between(startDate.toString(), endDate.toString())
            val checkedByDate = checks
                .groupBy { LocalDate.parse(it.date) }
                .mapValues { (_, dayChecks) -> dayChecks.map { it.goalId }.toSet() }
            val days = buildMap {
                var date = startDate
                while (!date.isAfter(endDate)) {
                    val dueIds = actions
                        .filter { (_, createdOn) -> !date.isBefore(createdOn) }
                        .map { (id, _) -> id }
                        .toSet()
                    val checked = checkedByDate[date].orEmpty()
                    put(
                        date,
                        HeatmapDay(
                            date = date,
                            completed = dueIds.count { it in checked },
                            total = dueIds.size,
                        ),
                    )
                    date = date.plusDays(1)
                }
            }
            HeatmapModel(startDate = startDate, endDate = endDate, days = days)
        }

    private fun isDueForHeatmap(
        habit: HabitHeatInput,
        date: LocalDate,
        checksByHabit: Map<Long, List<HabitCheckEntity>>,
    ): Boolean {
        if (habit.scheduleType == "weekdays") {
            val days = HabitSchedule.parseDays(habit.scheduleData)
            return days.isEmpty() || date.dayOfWeek.value in days
        }
        if (habit.scheduleType == "weekly_count") {
            val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val checksBeforeDay = checksByHabit[habit.id].orEmpty().count { check ->
                val checkDate = runCatching { LocalDate.parse(check.date) }.getOrNull()
                checkDate != null && !checkDate.isBefore(weekStart) && checkDate.isBefore(date)
            }
            return HabitSchedule.isDue(
                type = habit.scheduleType,
                scheduleData = habit.scheduleData,
                date = date,
                checksThisWeek = checksBeforeDay,
            )
        }
        return HabitSchedule.isDue(
            type = habit.scheduleType,
            scheduleData = habit.scheduleData,
            date = date,
            checksThisWeek = 0,
        )
    }

    private fun collectVisibleActions(
        roots: List<GoalEntity>,
        allGoals: List<GoalEntity>,
    ): List<GoalEntity> {
        val childrenByParent = allGoals.groupBy { it.parentId }
        val result = mutableListOf<GoalEntity>()

        fun addDirectActions(goal: GoalEntity) {
            result += childrenByParent[goal.id].orEmpty()
                .filter { it.type == "action" && it.status != "archived" }
        }

        fun addSubGoals(parentId: Long, depth: Int) {
            if (depth >= MAX_DEPTH) return
            childrenByParent[parentId].orEmpty()
                .filter {
                    it.type != "action" && it.status != "achieved" && it.status != "archived"
                }
                .forEach { child ->
                    if (child.status == "active" || child.status == "free_time") {
                        addDirectActions(child)
                    }
                    addSubGoals(child.id, depth + 1)
                }
        }

        roots.forEach { root ->
            addDirectActions(root)
            addSubGoals(root.id, 0)
        }
        return result.distinctBy { it.id }
    }

    private fun ancestorIds(goal: GoalEntity, byId: Map<Long, GoalEntity>): List<Long> {
        val ids = mutableListOf<Long>()
        var current = goal.parentId?.let { byId[it] }
        var guard = 0
        while (current != null && guard < MAX_DEPTH) {
            ids.add(current.id)
            current = current.parentId?.let { byId[it] }
            guard++
        }
        return ids
    }

    private fun logicalDateOf(epochMillis: Long): LocalDate {
        val local = Instant.ofEpochMilli(epochMillis).atZone(clock.zone()).toLocalDateTime()
        val date = local.toLocalDate()
        return if (local.hour < Clock.DAY_START_HOUR) date.minusDays(1) else date
    }

    private data class HabitHeatInput(
        val id: Long,
        val scheduleType: String,
        val scheduleData: String?,
        val createdOn: LocalDate,
    )

    companion object {
        const val DEFAULT_WEEKS = 52
        private const val MAX_DEPTH = 32
    }
}
