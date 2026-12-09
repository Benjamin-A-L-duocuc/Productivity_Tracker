package com.benchmon.productivity.data

import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.domain.AchievedModel
import com.benchmon.productivity.domain.BankModel
import com.benchmon.productivity.domain.GoalRules
import com.benchmon.productivity.domain.GoalSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GoalRepository(
    private val goalDao: GoalDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val clock: Clock,
    private val transaction: TransactionRunner,
) {
    suspend fun loadBank(): BankModel = withContext(Dispatchers.IO) {
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        BankModel(
            active = all.filter { it.status == "active" && it.type != "action" }
                .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })
                .map { it.toSummary(byId) },
            bank = all.filter { it.status == "bank" && it.type != "action" }
                .sortedBy { it.title.lowercase() }
                .map { it.toSummary(byId) },
            freeTime = all.filter { it.status == "free_time" && it.type != "action" }
                .sortedBy { it.title.lowercase() }
                .map { it.toSummary(byId) },
        )
    }

    suspend fun loadAchieved(): AchievedModel = withContext(Dispatchers.IO) {
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        AchievedModel(
            achieved = all.filter { it.status == "achieved" }
                .sortedByDescending { it.updatedAt }
                .map { it.toSummary(byId) },
        )
    }

    suspend fun loadActive(): List<GoalSummary> = withContext(Dispatchers.IO) {
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        all.filter { it.status == "active" }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })
            .map { it.toSummary(byId) }
    }

    suspend fun eligibleParents(type: String): List<GoalSummary> = withContext(Dispatchers.IO) {
        val allowed = GoalRules.allowedParentTypes(type)
        val all = goalDao.all()
        val byId = all.associateBy { it.id }
        all.filter { it.type in allowed && it.status != "achieved" && it.status != "archived" }
            .sortedWith(compareBy<GoalEntity> { it.type }.thenBy { it.title.lowercase() })
            .map { it.toSummary(byId) }
    }

    suspend fun donePrompt(): String = prompt("done_prompt", DEFAULT_DONE)

    suspend fun editPrompt(): String = prompt("edit_prompt", DEFAULT_EDIT)

    suspend fun deletePrompt(): String = prompt("delete_prompt", DEFAULT_DELETE)

    suspend fun demotePrompt(): String = prompt("demote_prompt", DEFAULT_DEMOTE)

    suspend fun createGoal(title: String, type: String, parentId: Long?): Long {
        require(title.isNotBlank()) { "Title is required" }
        require(type in GoalRules.TYPES) { "Unknown goal type: $type" }
        val parent = parentId?.let { goalDao.byId(it) }
        require(parentId == null || parent != null) { "Parent not found" }
        require(GoalRules.isValidParent(type, parent?.type)) { "Invalid parent for $type" }
        val now = clock.nowMillis()
        return goalDao.insert(
            GoalEntity(
                title = title.trim(),
                type = type,
                parentId = parentId,
                status = "bank",
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun updateTitle(id: Long, title: String) {
        require(title.isNotBlank()) { "Title is required" }
        val goal = goalDao.byId(id) ?: return
        goalDao.update(goal.copy(title = title.trim(), updatedAt = clock.nowMillis()))
    }

    suspend fun markAchieved(id: Long, priorities: Map<Long, Int>? = null) {
        val all = goalDao.all()
        val goal = all.firstOrNull { it.id == id } ?: return
        val descendants = descendantsOf(id, all)
        validatePriorities(priorities)
        val now = clock.nowMillis()
        transaction.run {
            goalDao.update(goal.copy(status = "achieved", priority = null, updatedAt = now))
            descendants.forEach { child ->
                if (child.status != "achieved") {
                    goalDao.update(child.copy(status = "archived", priority = null, updatedAt = now))
                }
            }
            applyPriorities(priorities, now)
        }
    }

    suspend fun deleteGoal(id: Long, priorities: Map<Long, Int>? = null) {
        val all = goalDao.all()
        all.firstOrNull { it.id == id } ?: return
        val descendants = descendantsOf(id, all)
        validatePriorities(priorities)
        val now = clock.nowMillis()
        transaction.run {
            if (descendants.isNotEmpty()) {
                goalDao.deleteByIds(descendants.map { it.id })
            }
            goalDao.deleteByIds(listOf(id))
            applyPriorities(priorities, now)
        }
    }

    suspend fun unarchive(id: Long) {
        val goal = goalDao.byId(id) ?: return
        goalDao.update(goal.copy(status = "bank", priority = null, updatedAt = clock.nowMillis()))
    }

    suspend fun promote(id: Long, priorities: Map<Long, Int>, swapOutId: Long? = null) {
        val all = goalDao.all()
        val goal = all.firstOrNull { it.id == id } ?: return
        require(GoalRules.canBeActive(goal.type)) {
            "Only medium or small goals can be promoted"
        }
        require(goal.status == "bank" || goal.status == "free_time") {
            "Only bank or free-time goals can be promoted"
        }
        val actives = all.filter { it.status == "active" && it.id != id }
        if (actives.size >= GoalRules.MAX_ACTIVE) {
            require(swapOutId != null && actives.any { it.id == swapOutId }) {
                "Choose an active goal to move back to the Bank"
            }
        } else {
            require(swapOutId == null) { "There is a free slot; no swap is needed" }
        }
        val activeAfter = (actives.filter { it.id != swapOutId } + goal)
            .map { it.id }
            .toSet()
        validatePriorities(priorities)
        require(priorities.keys == activeAfter) {
            "Priorities must cover every active goal"
        }
        val now = clock.nowMillis()
        transaction.run {
            actives.firstOrNull { it.id == swapOutId }?.let { swapOut ->
                goalDao.update(swapOut.copy(status = "bank", priority = null, updatedAt = now))
            }
            goalDao.update(
                goal.copy(status = "active", priority = priorities.getValue(id), updatedAt = now),
            )
            applyPriorities(priorities, now)
        }
    }

    suspend fun demote(id: Long, priorities: Map<Long, Int>? = null) {
        val all = goalDao.all()
        val goal = all.firstOrNull { it.id == id } ?: return
        require(goal.status == "active") { "Only active goals can be demoted" }
        val remaining = all.filter { it.status == "active" && it.id != id }
        if (remaining.isNotEmpty()) {
            require(priorities != null) { "Remaining active goals must be rebalanced" }
            validatePriorities(priorities)
            require(priorities.keys == remaining.map { it.id }.toSet()) {
                "Priorities must cover every active goal"
            }
        }
        val now = clock.nowMillis()
        transaction.run {
            goalDao.update(goal.copy(status = "bank", priority = null, updatedAt = now))
            applyPriorities(priorities, now)
        }
    }

    private suspend fun applyPriorities(priorities: Map<Long, Int>?, now: Long) {
        if (priorities.isNullOrEmpty()) return
        priorities.forEach { (goalId, priority) ->
            val goal = goalDao.byId(goalId) ?: return@forEach
            if (goal.status == "active") {
                goalDao.update(goal.copy(priority = priority, updatedAt = now))
            }
        }
    }

    private fun validatePriorities(priorities: Map<Long, Int>?) {
        if (priorities.isNullOrEmpty()) return
        require(GoalRules.prioritiesValid(priorities.values)) {
            "Active priorities must sum to 10"
        }
    }

    private fun descendantsOf(rootId: Long, all: List<GoalEntity>): List<GoalEntity> {
        val result = mutableListOf<GoalEntity>()
        fun walk(parentId: Long) {
            all.filter { it.parentId == parentId }.forEach { child ->
                result.add(child)
                walk(child.id)
            }
        }
        walk(rootId)
        return result
    }

    private suspend fun prompt(context: String, fallback: String): String =
        messageTemplateDao.activeFor(context)?.body ?: fallback

    private fun GoalEntity.toSummary(byId: Map<Long, GoalEntity>): GoalSummary = GoalSummary(
        id = id,
        title = title,
        type = type,
        status = status,
        parentId = parentId,
        parentTitle = parentId?.let { byId[it]?.title },
        priority = priority,
    )

    private companion object {
        const val DEFAULT_DONE = "Don't bullshit yourself. Is this actually done?"
        const val DEFAULT_EDIT = "Save these changes?"
        const val DEFAULT_DELETE = "Delete this goal and all its sub-goals? This cannot be undone."
        const val DEFAULT_DEMOTE = "Remove this goal from the Big 3? It goes back to the Bank."
    }
}
