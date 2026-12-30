package com.benchmon.productivity.domain

import java.time.LocalDate

data class GoalSummary(
    val id: Long,
    val title: String,
    val type: String,
    val status: String,
    val parentId: Long?,
    val parentTitle: String?,
    val priority: Int?,
    val timeWindowStart: LocalDate? = null,
    val timeWindowEnd: LocalDate? = null,
    val reward: String? = null,
)

data class BankModel(
    val active: List<GoalSummary>,
    val bank: List<GoalSummary>,
    val freeTime: List<GoalSummary>,
)

data class AchievedModel(
    val achieved: List<GoalSummary>,
)
