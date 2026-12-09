package com.benchmon.productivity.domain

object GoalRules {
    val TYPES = setOf("big", "medium", "small", "action")

    val ROOT_TYPES = setOf("big", "medium", "small")

    val ACTIVE_TYPES = setOf("medium", "small")

    const val MAX_ACTIVE = 3

    fun canBeActive(type: String): Boolean = type in ACTIVE_TYPES

    fun allowedParentTypes(type: String): Set<String> = when (type) {
        "medium" -> setOf("big")
        "small" -> setOf("medium")
        "action" -> setOf("medium", "small")
        else -> emptySet()
    }

    fun isValidParent(type: String, parentType: String?): Boolean {
        if (type !in TYPES) return false
        if (parentType == null) return type in ROOT_TYPES
        return parentType in allowedParentTypes(type)
    }

    fun prioritiesValid(priorities: Collection<Int>): Boolean =
        priorities.all { it in 0..10 } && priorities.sum() == 10

    fun seedPromotionPriorities(
        goals: List<GoalSummary>,
        promotedId: Long,
    ): Map<Long, Int> {
        if (goals.size == 1) return mapOf(promotedId to 10)
        val values = goals
            .associate { it.id to (it.priority ?: 0).coerceIn(0, 10) }
            .toMutableMap()
        values[promotedId] = 1
        val donor = values.entries
            .filter { it.key != promotedId && it.value > 0 }
            .maxByOrNull { it.value }
        if (donor != null) values[donor.key] = donor.value - 1
        return values
    }
}
