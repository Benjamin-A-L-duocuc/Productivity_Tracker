package com.benchmon.productivity.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ActionItem(
    val id: Long,
    val title: String,
    val checked: Boolean,
)

data class ActiveGoalBlock(
    val id: Long,
    val title: String,
    val priority: Int,
    val type: String,
    val actions: List<ActionItem>,
    val callout: String? = null,
)

data class FreeTimeGoal(
    val id: Long,
    val title: String,
    val priority: Int,
    val type: String,
    val actions: List<ActionItem>,
    val callout: String? = null,
)

data class HiatusPrompt(
    val daysAway: Int,
)

data class HabitSectionStatus(
    val section: String,
    val checked: Int,
    val total: Int,
)

data class TodayModel(
    val dateLabel: String,
    val activitySummary: String,
    val prioritySplit: String,
    val activeGoals: List<ActiveGoalBlock>,
    val freeTimeGoals: List<FreeTimeGoal>,
    val habitSections: List<HabitSectionStatus>,
    val habitsChip: String,
    val selfMessage: String?,
    val hiatus: HiatusPrompt? = null,
)

data class GoalWithActions(
    val id: Long,
    val title: String,
    val priority: Int?,
    val type: String = "",
    val actions: List<ActionItem>,
    val callout: String? = null,
)

data class TodayInput(
    val date: LocalDate,
    val activeGoals: List<GoalWithActions>,
    val freeTimeGoals: List<GoalWithActions>,
    val habitSections: List<HabitSectionStatus>,
    val selfMessage: String?,
    val hiatus: HiatusPrompt? = null,
)

fun buildTodayModel(input: TodayInput): TodayModel {
    val active = input.activeGoals.sortedWith(
        compareByDescending<GoalWithActions> { it.priority ?: 0 }.thenBy { it.id },
    )
    val prioritySplit = active.joinToString(" · ") { (it.priority ?: 0).toString() }

    val visible = active + input.freeTimeGoals
    val totalActions = visible.sumOf { it.actions.size }
    val checkedActions = visible.sumOf { goal -> goal.actions.count { it.checked } }

    val morning = input.habitSections.firstOrNull { it.section == "morning" }
        ?: HabitSectionStatus("morning", 0, 0)
    val night = input.habitSections.firstOrNull { it.section == "night" }
        ?: HabitSectionStatus("night", 0, 0)

    return TodayModel(
        dateLabel = input.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
        activitySummary = "$checkedActions of $totalActions actions · Morning ${morning.checked}/${morning.total}",
        prioritySplit = prioritySplit,
        activeGoals = active.map {
            ActiveGoalBlock(it.id, it.title, it.priority ?: 0, it.type, it.actions, it.callout)
        },
        freeTimeGoals = input.freeTimeGoals
            .sortedWith(compareByDescending<GoalWithActions> { it.priority ?: 0 }.thenBy { it.id })
            .map {
                FreeTimeGoal(it.id, it.title, it.priority ?: 0, it.type, it.actions, it.callout)
            },
        habitSections = input.habitSections,
        habitsChip = "Morning ${morning.checked}/${morning.total} · Night ${night.checked}/${night.total}",
        selfMessage = input.selfMessage,
        hiatus = input.hiatus,
    )
}
