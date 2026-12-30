package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.AchievedModel
import com.benchmon.productivity.domain.BankModel
import com.benchmon.productivity.domain.GoalRules
import com.benchmon.productivity.domain.GoalSummary
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class GoalRepository(
    private val goalDao: GoalDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val rewardDao: RewardDao,
    private val clock: Clock,
    private val transaction: TransactionRunner,
) {
    suspend fun loadBank(): BankModel {
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        suspend fun section(status: String): List<GoalSummary> = all
            .filter { it.status == status }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })
            .map { it.toSummary(byId) }
        return BankModel(
            active = section("active"),
            bank = section("bank"),
            freeTime = section("free_time"),
        )
    }

    suspend fun loadAchieved(): AchievedModel {
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        val achieved = all
            .filter { it.status == "achieved" }
            .sortedByDescending { it.updatedAt }
            .map { it.toSummary(byId) }
        return AchievedModel(achieved)
    }

    suspend fun eligibleParents(type: String): List<GoalSummary> {
        val allowed = GoalRules.allowedParentTypes(type)
        if (allowed.isEmpty()) return emptyList()
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        return all
            .filter { it.type in allowed && it.status != "archived" && it.status != "achieved" }
            .map { it.toSummary(byId) }
    }

    suspend fun createGoal(
        title: String,
        type: String,
        parentId: Long?,
        reward: String? = null,
    ): Long {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "Title is required" }
        require(type in GoalRules.TYPES) { "Unknown goal type: $type" }
        val parent = parentId?.let { id ->
            goalDao.byId(id) ?: throw IllegalArgumentException("Parent goal not found")
        }
        require(GoalRules.isValidParent(type, parent?.type)) {
            "A $type goal cannot be placed under a ${parent?.type ?: "root"} goal"
        }
        if (type == "action") {
            require(parentId != null) { "An action must belong to a medium or small goal" }
        }
        val now = clock.nowMillis()
        val id = goalDao.insert(
            GoalEntity(
                title = trimmed,
                type = type,
                parentId = parentId,
                status = "bank",
                createdAt = now,
                updatedAt = now,
            ),
        )
        reward?.trim()?.takeIf { it.isNotEmpty() }?.let { body ->
            rewardDao.insert(RewardEntity(goalId = id, body = body))
        }
        return id
    }

    suspend fun rewardFor(goalId: Long): String? = rewardDao.firstFor(goalId)?.body

    suspend fun setReward(goalId: Long, body: String?) {
        val trimmed = body?.trim().orEmpty()
        val existing = rewardDao.firstFor(goalId)
        if (trimmed.isEmpty()) {
            rewardDao.deleteForGoal(goalId)
        } else if (existing != null) {
            rewardDao.update(existing.copy(body = trimmed))
        } else {
            rewardDao.insert(RewardEntity(goalId = goalId, body = trimmed))
        }
    }

    suspend fun updateGoalTitle(goalId: Long, title: String) {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "Title is required" }
        val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
        goalDao.update(goal.copy(title = trimmed, updatedAt = clock.nowMillis()))
    }

    suspend fun updateGoalWindow(goalId: Long, start: LocalDate?, end: LocalDate?) {
        require((start == null) == (end == null)) {
            "Set both start and end dates, or clear both"
        }
        if (start != null && end != null) {
            require(!end.isBefore(start)) { "End date must be on or after the start date" }
        }
        val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
        val zone = clock.zone()
        goalDao.update(
            goal.copy(
                timeWindowStart = start?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                timeWindowEnd = end?.atTime(LocalTime.MAX)?.atZone(zone)?.toInstant()?.toEpochMilli(),
                timeWindowReviewed = false,
                updatedAt = clock.nowMillis(),
            ),
        )
    }

    suspend fun setFreeTime(goalId: Long) = setStatus(goalId, "free_time")

    suspend fun setBank(goalId: Long) = setStatus(goalId, "bank")

    private suspend fun setStatus(goalId: Long, status: String) {
        val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
        require(goal.status != "achieved" && goal.status != "archived") {
            "Goal is already ${goal.status}"
        }
        goalDao.update(goal.copy(status = status, priority = null, updatedAt = clock.nowMillis()))
    }

    suspend fun promote(goalId: Long, priorities: Map<Long, Int>, demoteId: Long? = null) {
        transaction.run {
            val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
            require(GoalRules.canBeActive(goal.type)) { "Only medium or small goals can be active" }
            require(goal.status == "bank" || goal.status == "free_time") {
                "Goal cannot be promoted from ${goal.status}"
            }
            val all = goalDao.all()
            if (demoteId != null) {
                val demoted = all.firstOrNull { it.id == demoteId && it.status == "active" }
                    ?: throw IllegalArgumentException("Goal to swap out is not active")
                goalDao.update(
                    demoted.copy(status = "bank", priority = null, updatedAt = clock.nowMillis()),
                )
            }
            val activeIds = all
                .filter { it.status == "active" && it.id != demoteId && it.id != goalId }
                .map { it.id } + goalId
            require(activeIds.size <= GoalRules.MAX_ACTIVE) { "Big 3 is full" }
            require(priorities.keys == activeIds.toSet()) {
                "Priorities must be provided for every active goal"
            }
            require(GoalRules.prioritiesValid(priorities.values)) {
                "Priorities must be between 0 and 10 and sum to 10"
            }
            val byId = all.associateBy { it.id }
            val now = clock.nowMillis()
            activeIds.forEach { id ->
                val entity = if (id == goalId) goal else byId.getValue(id)
                goalDao.update(
                    entity.copy(
                        status = "active",
                        priority = priorities.getValue(id),
                        updatedAt = now,
                    ),
                )
            }
        }
    }

    suspend fun demote(goalId: Long, priorities: Map<Long, Int>) {
        transaction.run {
            val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
            require(goal.status == "active") { "Goal is not active" }
            val remaining = goalDao.all().filter { it.status == "active" && it.id != goalId }
            applyPriorities(remaining, priorities)
            goalDao.update(
                goal.copy(status = "bank", priority = null, updatedAt = clock.nowMillis()),
            )
        }
    }

    suspend fun markAchieved(goalId: Long): String? = achieve(goalId, priorities = null)

    suspend fun markAchieved(goalId: Long, priorities: Map<Long, Int>): String? =
        achieve(goalId, priorities)

    private suspend fun achieve(goalId: Long, priorities: Map<Long, Int>?): String? {
        var firedReward: String? = null
        transaction.run {
            val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
            val all = goalDao.all()
            val remainingActive = all.filter { it.status == "active" && it.id != goalId }
            if (priorities != null) {
                applyPriorities(remainingActive, priorities)
            }
            val now = clock.nowMillis()
            goalDao.update(goal.copy(status = "achieved", priority = null, updatedAt = now))
            collectDescendants(goalId, all).forEach { child ->
                if (child.status != "achieved") {
                    goalDao.update(child.copy(status = "archived", updatedAt = now))
                }
            }
            rewardDao.firstFor(goalId)?.let { reward ->
                if (reward.triggeredAt == null) {
                    rewardDao.update(reward.copy(triggeredAt = now))
                    firedReward = reward.body
                }
            }
        }
        return firedReward
    }

    suspend fun deleteGoal(goalId: Long) = delete(goalId, priorities = null)

    suspend fun deleteGoal(goalId: Long, priorities: Map<Long, Int>) =
        delete(goalId, priorities)

    private suspend fun delete(goalId: Long, priorities: Map<Long, Int>?) {
        transaction.run {
            val all = goalDao.all()
            val goal = all.firstOrNull { it.id == goalId }
                ?: throw IllegalArgumentException("Goal not found")
            val remainingActive = all.filter { it.status == "active" && it.id != goalId }
            if (priorities != null) {
                applyPriorities(remainingActive, priorities)
            }
            val ids = listOf(goalId) + collectDescendants(goalId, all).map { it.id }
            goalDao.deleteByIds(ids)
        }
    }

    suspend fun unarchive(goalId: Long) {
        val goal = goalDao.byId(goalId) ?: throw IllegalArgumentException("Goal not found")
        goalDao.update(
            goal.copy(status = "bank", priority = null, updatedAt = clock.nowMillis()),
        )
    }

    suspend fun donePrompt(): String = prompt("done_prompt", "Don't bullshit yourself. Achieved?")

    suspend fun editPrompt(): String = prompt("edit_prompt", "Save these changes?")

    suspend fun deletePrompt(): String =
        prompt("delete_prompt", "Delete this goal and everything under it?")

    suspend fun demotePrompt(): String = prompt("demote_prompt", "Remove this goal from the Big 3?")

    suspend fun loadMessageTemplates(): Map<String, String> =
        messageTemplateDao.all()
            .groupBy { it.context }
            .mapValues { (_, rows) -> rows.maxByOrNull { it.updatedAt }?.body.orEmpty() }

    suspend fun updateMessageTemplate(context: String, body: String) {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty" }
        val now = clock.nowMillis()
        val existing = messageTemplateDao.activeFor(context)
        if (existing != null) {
            messageTemplateDao.update(existing.copy(body = trimmed, updatedAt = now))
        } else {
            messageTemplateDao.insert(
                MessageTemplateEntity(
                    context = context,
                    body = trimmed,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    private suspend fun prompt(context: String, fallback: String): String =
        messageTemplateDao.activeFor(context)?.body ?: fallback

    private suspend fun applyPriorities(
        remainingActive: List<GoalEntity>,
        priorities: Map<Long, Int>,
    ) {
        if (remainingActive.isEmpty()) {
            require(priorities.isEmpty()) { "There are no active goals left to prioritise" }
            return
        }
        require(priorities.keys == remainingActive.map { it.id }.toSet()) {
            "Priorities must be provided for every remaining active goal"
        }
        require(GoalRules.prioritiesValid(priorities.values)) {
            "Priorities must be between 0 and 10 and sum to 10"
        }
        remainingActive.forEach { goal ->
            goalDao.update(goal.copy(priority = priorities.getValue(goal.id)))
        }
    }

    private fun collectDescendants(rootId: Long, all: List<GoalEntity>): List<GoalEntity> {
        val childrenByParent = all.groupBy { it.parentId }
        val result = mutableListOf<GoalEntity>()
        val queue = ArrayDeque<Long>()
        childrenByParent[rootId]?.forEach { queue.addLast(it.id) }
        val seen = mutableSetOf<Long>()
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!seen.add(id)) continue
            val node = all.firstOrNull { it.id == id } ?: continue
            result.add(node)
            childrenByParent[id]?.forEach { queue.addLast(it.id) }
        }
        return result
    }

    private suspend fun GoalEntity.toSummary(byId: Map<Long, GoalEntity>): GoalSummary = GoalSummary(
        id = id,
        title = title,
        type = type,
        status = status,
        parentId = parentId,
        parentTitle = parentId?.let { byId[it]?.title },
        priority = priority,
        timeWindowStart = timeWindowStart?.let {
            Instant.ofEpochMilli(it).atZone(clock.zone()).toLocalDate()
        },
        timeWindowEnd = timeWindowEnd?.let {
            Instant.ofEpochMilli(it).atZone(clock.zone()).toLocalDate()
        },
        reward = rewardDao.firstFor(id)?.body,
    )
}
