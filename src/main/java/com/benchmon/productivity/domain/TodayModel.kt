package com.benchmon.productivity.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ActionItem(
    val id: Long,
    val title: String,
    val checked: Boolean,
)

data class SubGoalBlock(
    val id: Long,
    val title: String,
    val type: String,
    val status: String,
    val priority: Int? = null,
    val actions: List<ActionItem> = emptyList(),
    val subGoals: List<SubGoalBlock> = emptyList(),
    val callout: String? = null,
    val reward: String? = null,
) {
    fun allActions(): List<ActionItem> = actions + subGoals.flatMap { it.allActions() }
}

data class ActiveGoalBlock(
    val id: Long,
    val title: String,
    val priority: Int,
    val type: String,
    val actions: List<ActionItem>,
    val callout: String? = null,
    val parentTitle: String? = null,
    val subGoals: List<SubGoalBlock> = emptyList(),
    val reward: String? = null,
) {
    fun allActions(): List<ActionItem> = actions + subGoals.flatMap { it.allActions() }
}

data class FreeTimeGoal(
    val id: Long,
    val title: String,
    val priority: Int?,
    val type: String,
    val actions: List<ActionItem>,
    val callout: String? = null,
    val parentTitle: String? = null,
    val subGoals: List<SubGoalBlock> = emptyList(),
    val reward: String? = null,
) {
    fun allActions(): List<ActionItem> = actions + subGoals.flatMap { it.allActions() }
}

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
    val parentTitle: String? = null,
    val subGoals: List<SubGoalBlock> = emptyList(),
    val reward: String? = null,
) {
    fun allActions(): List<ActionItem> = actions + subGoals.flatMap { it.allActions() }
}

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
    val totalActions = visible.sumOf { it.allActions().size }
    val checkedActions = visible.sumOf { goal -> goal.allActions().count { it.checked } }

    val morning = input.habitSections.firstOrNull { it.section == "morning" }
        ?: HabitSectionStatus("morning", 0, 0)
    val night = input.habitSections.firstOrNull { it.section == "night" }
        ?: HabitSectionStatus("night", 0, 0)

    return TodayModel(
        dateLabel = input.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
        activitySummary = "$checkedActions of $totalActions actions · Morning ${morning.checked}/${morning.total}",
        prioritySplit = prioritySplit,
        activeGoals = active.map {
            ActiveGoalBlock(
                id = it.id,
                title = it.title,
                priority = it.priority ?: 0,
                type = it.type,
                actions = it.actions,
                callout = it.callout,
                parentTitle = it.parentTitle,
                subGoals = it.subGoals,
                reward = it.reward,
            )
        },
        freeTimeGoals = input.freeTimeGoals
            .sortedWith(compareByDescending<GoalWithActions> { it.priority ?: 0 }.thenBy { it.id })
            .map {
                FreeTimeGoal(
                    id = it.id,
                    title = it.title,
                    priority = it.priority,
                    type = it.type,
                    actions = it.actions,
                    callout = it.callout,
                    parentTitle = it.parentTitle,
                    subGoals = it.subGoals,
                    reward = it.reward,
                )
            },
        habitSections = input.habitSections,
        habitsChip = "Morning ${morning.checked}/${morning.total} · Night ${night.checked}/${night.total}",
        selfMessage = input.selfMessage,
        hiatus = input.hiatus,
    )
}
