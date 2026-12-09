package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.ActionItem
import com.benchmon.productivity.domain.GoalWithActions
import com.benchmon.productivity.domain.HabitItem
import com.benchmon.productivity.domain.HabitSchedule
import com.benchmon.productivity.domain.HabitSection
import com.benchmon.productivity.domain.HabitSectionStatus
import com.benchmon.productivity.domain.HabitsModel
import com.benchmon.productivity.domain.TodayInput
import com.benchmon.productivity.domain.TodayModel
import com.benchmon.productivity.domain.buildTodayModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TodayRepository(
    private val goalDao: GoalDao,
    private val habitDao: HabitDao,
    private val habitCheckDao: HabitCheckDao,
    private val actionCheckDao: ActionCheckDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val clock: Clock,
) {
    suspend fun loadToday(): TodayModel = withContext(Dispatchers.IO) {
        val date = clock.logicalDate()
        val dateString = date.toString()

        val checkedActions = actionCheckDao.checkedGoalIds(dateString).toSet()
        val checkedHabits = habitCheckDao.checkedHabitIds(dateString).toSet()

        val active = goalDao.activeGoals().map { it.toGoalWithActions(checkedActions) }
        val freeTime = goalDao.freeTimeGoals().map { it.toGoalWithActions(checkedActions) }

        val sections = SECTIONS.map { section ->
            val habits = habitDao.bySection(section)
            HabitSectionStatus(
                section = section,
                checked = habits.count { it.id in checkedHabits },
                total = habits.size,
            )
        }

        val message = messageTemplateDao.activeFor("general")?.body

        buildTodayModel(
            TodayInput(
                date = date,
                activeGoals = active,
                freeTimeGoals = freeTime,
                habitSections = sections,
                selfMessage = message,
            ),
        )
    }

    suspend fun loadHabits(): HabitsModel = withContext(Dispatchers.IO) {
        val date = clock.logicalDate()
        val checkedToday = habitCheckDao.checkedHabitIds(date.toString()).toSet()
        val monday = date.minusDays((date.dayOfWeek.value - 1).toLong())
        val sunday = monday.plusDays(6)
        val weeklyCounts = habitCheckDao
            .checkedHabitIdsBetween(monday.toString(), sunday.toString())
            .groupingBy { it }
            .eachCount()

        val habits = habitDao.allActive()
        val sections = SECTION_TITLES.map { (section, title) ->
            HabitSection(
                section = section,
                title = title,
                habits = habits
                    .filter { it.section == section }
                    .map { habit ->
                        HabitItem(
                            id = habit.id,
                            name = habit.name,
                            section = habit.section,
                            checkedToday = habit.id in checkedToday,
                            dueToday = HabitSchedule.isDue(
                                type = habit.scheduleType,
                                scheduleData = habit.scheduleData,
                                date = date,
                                checksThisWeek = weeklyCounts[habit.id] ?: 0,
                            ),
                            scheduleLabel = HabitSchedule.label(habit.scheduleType, habit.scheduleData),
                        )
                    },
            )
        }
        HabitsModel(sections)
    }

    suspend fun setActionChecked(goalId: Long, checked: Boolean) {
        withContext(Dispatchers.IO) {
            val date = clock.logicalDateString()
            if (checked) {
                actionCheckDao.insert(
                    ActionCheckEntity(goalId = goalId, date = date, checkedAt = clock.nowMillis()),
                )
            } else {
                actionCheckDao.delete(goalId, date)
            }
        }
    }

    suspend fun setHabitChecked(habitId: Long, checked: Boolean) {
        withContext(Dispatchers.IO) {
            val date = clock.logicalDateString()
            if (checked) {
                habitCheckDao.insert(
                    HabitCheckEntity(habitId = habitId, date = date, checkedAt = clock.nowMillis()),
                )
            } else {
                habitCheckDao.delete(habitId, date)
            }
        }
    }

    private suspend fun GoalEntity.toGoalWithActions(checked: Set<Long>): GoalWithActions {
        val actions = goalDao.actionsFor(id).map { ActionItem(it.id, it.title, it.id in checked) }
        return GoalWithActions(id = id, title = title, priority = priority, actions = actions)
    }

    private companion object {
        val SECTIONS = listOf("morning", "night", "other")
        val SECTION_TITLES = listOf(
            "morning" to "Morning",
            "night" to "Night",
            "other" to "Other",
        )
    }
}
