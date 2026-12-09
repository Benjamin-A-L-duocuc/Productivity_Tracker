package com.benchmon.productivity.data

class FakeGoalDao : GoalDao {
    val goals = mutableListOf<GoalEntity>()
    private var nextId = 1L

    override suspend fun activeGoals(): List<GoalEntity> =
        goals.filter { it.status == "active" }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })

    override suspend fun freeTimeGoals(): List<GoalEntity> =
        goals.filter { it.status == "free_time" }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })

    override suspend fun actionsFor(parentId: Long): List<GoalEntity> =
        goals.filter { it.parentId == parentId && it.type == "action" }
            .sortedWith(compareBy<GoalEntity> { it.createdAt }.thenBy { it.id })

    override suspend fun byStatus(status: String): List<GoalEntity> =
        goals.filter { it.status == status }
            .sortedWith(compareByDescending<GoalEntity> { it.priority ?: 0 }.thenBy { it.id })

    override suspend fun all(): List<GoalEntity> =
        goals.sortedWith(compareBy<GoalEntity> { it.createdAt }.thenBy { it.id })

    override suspend fun byId(id: Long): GoalEntity? = goals.firstOrNull { it.id == id }

    override suspend fun count(): Int = goals.size

    override suspend fun insert(goal: GoalEntity): Long {
        val id = if (goal.id == 0L) nextId else goal.id
        if (id >= nextId) nextId = id + 1
        goals.add(goal.copy(id = id))
        return id
    }

    override suspend fun insertAll(goals: List<GoalEntity>): List<Long> = goals.map { insert(it) }

    override suspend fun update(goal: GoalEntity) {
        val index = goals.indexOfFirst { it.id == goal.id }
        if (index >= 0) goals[index] = goal
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        goals.removeAll { it.id in ids }
    }
}

class FakeHabitDao : HabitDao {
    val habits = mutableListOf<HabitEntity>()
    private var nextId = 1L

    override suspend fun bySection(section: String): List<HabitEntity> =
        habits.filter { !it.archived && it.section == section }
            .sortedWith(compareBy<HabitEntity> { it.createdAt }.thenBy { it.id })

    override suspend fun allActive(): List<HabitEntity> =
        habits.filter { !it.archived }
            .sortedWith(compareBy<HabitEntity> { it.createdAt }.thenBy { it.id })

    override suspend fun count(): Int = habits.size

    override suspend fun insert(habit: HabitEntity): Long {
        val id = if (habit.id == 0L) nextId else habit.id
        if (id >= nextId) nextId = id + 1
        habits.add(habit.copy(id = id))
        return id
    }

    override suspend fun insertAll(habits: List<HabitEntity>): List<Long> = habits.map { insert(it) }
}

class FakeHabitCheckDao : HabitCheckDao {
    val checks = linkedSetOf<Pair<Long, String>>()

    override suspend fun checkedHabitIds(date: String): List<Long> =
        checks.filter { it.second == date }.map { it.first }

    override suspend fun checkedHabitIdsBetween(start: String, end: String): List<Long> =
        checks.filter { it.second in start..end }.map { it.first }

    override suspend fun insert(check: HabitCheckEntity): Long =
        if (checks.add(check.habitId to check.date)) 1 else -1

    override suspend fun delete(habitId: Long, date: String) {
        checks.remove(habitId to date)
    }
}

class FakeActionCheckDao : ActionCheckDao {
    val checks = linkedSetOf<Pair<Long, String>>()

    override suspend fun checkedGoalIds(date: String): List<Long> =
        checks.filter { it.second == date }.map { it.first }

    override suspend fun insert(check: ActionCheckEntity): Long =
        if (checks.add(check.goalId to check.date)) 1 else -1

    override suspend fun delete(goalId: Long, date: String) {
        checks.remove(goalId to date)
    }
}

class FakeMessageTemplateDao : MessageTemplateDao {
    val templates = mutableListOf<MessageTemplateEntity>()
    private var nextId = 1L

    override suspend fun activeFor(context: String): MessageTemplateEntity? =
        templates.filter { it.context == context && it.active }.maxByOrNull { it.updatedAt }

    override suspend fun count(): Int = templates.size

    override suspend fun insert(template: MessageTemplateEntity): Long {
        val id = if (template.id == 0L) nextId else template.id
        if (id >= nextId) nextId = id + 1
        templates.add(template.copy(id = id))
        return id
    }
}
