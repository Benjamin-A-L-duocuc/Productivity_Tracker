package com.benchmon.productivity.domain

data class GoalSummary(
    val id: Long,
    val title: String,
    val type: String,
    val status: String,
    val parentId: Long?,
    val parentTitle: String?,
    val priority: Int?,
)

data class BankModel(
    val active: List<GoalSummary>,
    val bank: List<GoalSummary>,
    val freeTime: List<GoalSummary>,
)

data class AchievedModel(
    val achieved: List<GoalSummary>,
)
