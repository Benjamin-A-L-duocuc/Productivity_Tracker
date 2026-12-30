package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.ActionItem
import com.benchmon.productivity.domain.GoalWithActions
import com.benchmon.productivity.domain.HabitItem
import com.benchmon.productivity.domain.HabitSchedule
import com.benchmon.productivity.domain.HabitSection
import com.benchmon.productivity.domain.HabitSectionStatus
import com.benchmon.productivity.domain.HabitsModel
import com.benchmon.productivity.domain.HiatusPrompt
import com.benchmon.productivity.domain.RoutineSummary
import com.benchmon.productivity.domain.SubGoalBlock
import com.benchmon.productivity.domain.TimeWindow
import com.benchmon.productivity.domain.TodayInput
import com.benchmon.productivity.domain.TodayModel
import com.benchmon.productivity.domain.buildTodayModel
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TodayRepository(
    private val goalDao: GoalDao,
    private val habitDao: HabitDao,
    private val habitCheckDao: HabitCheckDao,
    private val actionCheckDao: ActionCheckDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val habitGroupDao: HabitGroupDao,
    private val habitGroupMemberDao: HabitGroupMemberDao,
    private val reflectionEventDao: ReflectionEventDao,
    private val settingDao: SettingDao,
    private val rewardDao: RewardDao,
    private val clock: Clock,
) {
    suspend fun loadToday(): TodayModel = withContext(Dispatchers.IO) {
        val date = clock.logicalDate()
        val dateString = date.toString()

        processWindowPasses(date)
        val hiatus = detectHiatus(date)

        val checkedActions = actionCheckDao.checkedGoalIds(dateString).toSet()
        val checkedHabits = habitCheckDao.checkedHabitIds(dateString).toSet()

        val allGoals = goalDao.all()
        val byId = allGoals.associateBy { it.id }
        val childrenByParent = allGoals.groupBy { it.parentId }
        val rewards = allGoals.mapNotNull { goal ->
            rewardDao.firstFor(goal.id)?.let { goal.id to it.body }
        }.toMap()

        val active = allGoals
            .filter { it.status == "active" }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })
            .map {
                it.toGoalWithActions(
                    byId,
                    childrenByParent,
                    checkedActions,
                    date,
                    includeActions = true,
                    rewards = rewards,
                )
            }
        val freeTime = allGoals
            .filter { it.status == "free_time" }
            .filter { goal ->
                ancestorIds(goal, byId).none { ancestorId ->
                    val ancestor = byId[ancestorId]
                    ancestor?.status == "active" || ancestor?.status == "free_time"
                }
            }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })
            .map {
                it.toGoalWithActions(
                    byId,
                    childrenByParent,
                    checkedActions,
                    date,
                    includeActions = true,
                    rewards = rewards,
                )
            }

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
                hiatus = hiatus,
            ),
        )
    }

    suspend fun recordHiatus(daysAway: Int, answer: String, bullshitPercent: Int?): String =
        withContext(Dispatchers.IO) {
            require(daysAway >= 0) { "Days away must be positive" }
            require(answer in HIATUS_ANSWERS) { "Unknown hiatus answer: $answer" }
            if (answer == "mix") {
                require(bullshitPercent != null && bullshitPercent in 0..100) {
                    "Mix requires a percentage"
                }
            }
            val payload = buildString {
                append("{\"days_away\":")
                append(daysAway)
                append(",\"answer\":\"")
                append(jsonEscape(answer))
                append("\"")
                append(",\"bullshit_percent\":")
                if (bullshitPercent != null) append(bullshitPercent) else append("null")
                append("}")
            }
            reflectionEventDao.insert(
                ReflectionEventEntity(
                    kind = "hiatus",
                    payload = payload,
                    occurredAt = clock.nowMillis(),
                ),
            )
            messageTemplateDao.activeFor("hiatus")?.body ?: "Welcome back."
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
                            scheduleType = habit.scheduleType,
                            scheduleData = habit.scheduleData,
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

    suspend fun createHabit(name: String, section: String, scheduleType: String, scheduleData: String?) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Habit name is required" }
        withContext(Dispatchers.IO) {
            habitDao.insert(
                HabitEntity(
                    name = trimmed,
                    section = section,
                    scheduleType = scheduleType,
                    scheduleData = scheduleData,
                    createdAt = clock.nowMillis(),
                ),
            )
        }
    }

    suspend fun updateHabit(
        habitId: Long,
        name: String,
        section: String,
        scheduleType: String,
        scheduleData: String?,
    ) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Habit name is required" }
        withContext(Dispatchers.IO) {
            val habit = habitDao.byId(habitId) ?: throw IllegalArgumentException("Habit not found")
            habitDao.update(
                habit.copy(
                    name = trimmed,
                    section = section,
                    scheduleType = scheduleType,
                    scheduleData = scheduleData,
                ),
            )
        }
    }

    suspend fun archiveHabit(habitId: Long) {
        withContext(Dispatchers.IO) { habitDao.archive(habitId) }
    }

    suspend fun loadRoutines(): List<RoutineSummary> = withContext(Dispatchers.IO) {
        habitGroupDao.all().map { group ->
            val habits = habitGroupMemberDao.habitIds(group.id).mapNotNull { habitDao.byId(it) }
            RoutineSummary(
                id = group.id,
                name = group.name,
                habitIds = habits.map { it.id },
                habitNames = habits.map { it.name },
            )
        }
    }

    suspend fun createRoutine(name: String, habitIds: Collection<Long>) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Routine name is required" }
        require(habitIds.isNotEmpty()) { "Pick at least one habit" }
        withContext(Dispatchers.IO) {
            val groupId = habitGroupDao.insert(
                HabitGroupEntity(name = trimmed, createdAt = clock.nowMillis()),
            )
            habitIds.forEach { habitId ->
                habitGroupMemberDao.insert(
                    HabitGroupMemberEntity(groupId = groupId, habitId = habitId),
                )
            }
        }
    }

    suspend fun updateRoutine(routineId: Long, name: String, habitIds: Collection<Long>) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Routine name is required" }
        require(habitIds.isNotEmpty()) { "Pick at least one habit" }
        withContext(Dispatchers.IO) {
            val group = habitGroupDao.byId(routineId)
                ?: throw IllegalArgumentException("Routine not found")
            habitGroupDao.update(group.copy(name = trimmed))
            habitGroupMemberDao.deleteForGroup(routineId)
            habitIds.forEach { habitId ->
                habitGroupMemberDao.insert(
                    HabitGroupMemberEntity(groupId = routineId, habitId = habitId),
                )
            }
        }
    }

    suspend fun deleteRoutine(routineId: Long) {
        withContext(Dispatchers.IO) { habitGroupDao.deleteById(routineId) }
    }

    private fun GoalEntity.toGoalWithActions(
        byId: Map<Long, GoalEntity>,
        childrenByParent: Map<Long?, List<GoalEntity>>,
        checked: Set<Long>,
        today: LocalDate,
        includeActions: Boolean,
        rewards: Map<Long, String>,
    ): GoalWithActions {
        val actions = if (includeActions) actionsOf(this, childrenByParent, checked) else emptyList()
        return GoalWithActions(
            id = id,
            title = title,
            priority = priority,
            type = type,
            actions = actions,
            callout = windowCallout(today),
            parentTitle = parentTitle(this, byId),
            subGoals = subGoalsFor(id, childrenByParent, checked, today, includeActions, rewards),
            reward = rewards[id],
        )
    }

    private fun actionsOf(
        goal: GoalEntity,
        childrenByParent: Map<Long?, List<GoalEntity>>,
        checked: Set<Long>,
    ): List<ActionItem> = childrenByParent[goal.id].orEmpty()
        .filter { it.type == "action" && it.status != "archived" }
        .sortedWith(compareBy<GoalEntity> { it.createdAt }.thenBy { it.id })
        .map { ActionItem(it.id, it.title, it.id in checked) }

    private fun subGoalsFor(
        parentId: Long,
        childrenByParent: Map<Long?, List<GoalEntity>>,
        checked: Set<Long>,
        today: LocalDate,
        includeActions: Boolean,
        rewards: Map<Long, String>,
        depth: Int = 0,
    ): List<SubGoalBlock> {
        if (depth >= 32) return emptyList()
        return childrenByParent[parentId].orEmpty()
            .filter { it.type != "action" && it.status != "achieved" && it.status != "archived" }
            .sortedWith(compareBy<GoalEntity> { it.createdAt }.thenBy { it.id })
            .map { child ->
                val actions = if (
                    includeActions && (child.status == "active" || child.status == "free_time")
                ) {
                    actionsOf(child, childrenByParent, checked)
                } else {
                    emptyList()
                }
                SubGoalBlock(
                    id = child.id,
                    title = child.title,
                    type = child.type,
                    status = child.status,
                    priority = child.priority,
                    actions = actions,
                    subGoals = subGoalsFor(
                        parentId = child.id,
                        childrenByParent = childrenByParent,
                        checked = checked,
                        today = today,
                        includeActions = includeActions,
                        rewards = rewards,
                        depth = depth + 1,
                    ),
                    callout = child.windowCallout(today),
                    reward = rewards[child.id],
                )
            }
    }

    private fun ancestorIds(goal: GoalEntity, byId: Map<Long, GoalEntity>): List<Long> {
        val ids = mutableListOf<Long>()
        var current = goal.parentId?.let { byId[it] }
        var guard = 0
        while (current != null && guard < 32) {
            ids.add(current.id)
            current = current.parentId?.let { byId[it] }
            guard++
        }
        return ids
    }

    private fun parentTitle(goal: GoalEntity, byId: Map<Long, GoalEntity>): String? {
        val titles = mutableListOf<String>()
        var current = goal.parentId?.let { byId[it] }
        var guard = 0
        while (current != null && guard < 32) {
            if (current.status != "achieved" && current.status != "archived") {
                titles.add(0, current.title)
            }
            current = current.parentId?.let { byId[it] }
            guard++
        }
        return titles.takeIf { it.isNotEmpty() }?.joinToString(" › ")
    }

    private suspend fun detectHiatus(today: LocalDate): HiatusPrompt? {
        val previous = settingDao.get(LAST_OPEN_KEY)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        settingDao.put(SettingEntity(key = LAST_OPEN_KEY, value = today.toString()))
        if (previous == null) return null
        val daysAway = ChronoUnit.DAYS.between(previous, today)
        return if (daysAway >= 2) HiatusPrompt(daysAway = daysAway.toInt()) else null
    }

    private suspend fun processWindowPasses(today: LocalDate) {
        val zone = clock.zone()
        goalDao.all().forEach { goal ->
            if (goal.status == "achieved" || goal.status == "archived") return@forEach
            if (goal.timeWindowReviewed) return@forEach
            val end = goal.timeWindowEnd ?: return@forEach
            val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
            if (!today.isAfter(endDate)) return@forEach
            reflectionEventDao.insert(
                ReflectionEventEntity(
                    kind = "window_passed",
                    payload = "{\"goal_id\":${goal.id},\"title\":\"${jsonEscape(goal.title)}\"}",
                    occurredAt = clock.nowMillis(),
                ),
            )
            goalDao.update(goal.copy(timeWindowReviewed = true))
        }
    }

    private fun GoalEntity.windowCallout(today: LocalDate): String? {
        val start = timeWindowStart ?: return null
        val end = timeWindowEnd ?: return null
        val zone = clock.zone()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        return TimeWindow.assess(startDate, endDate, today)?.calloutText
    }

    private fun jsonEscape(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
    }

    private companion object {
        val SECTIONS = listOf("morning", "night", "other")
        val SECTION_TITLES = listOf(
            "morning" to "Morning",
            "night" to "Night",
            "other" to "Other",
        )
        val HIATUS_ANSWERS = setOf("bullshit", "things_happened", "mix")
        const val LAST_OPEN_KEY = "last_open_date"
    }
}
