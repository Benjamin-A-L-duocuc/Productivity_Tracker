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

    override suspend fun byId(id: Long): HabitEntity? = habits.firstOrNull { it.id == id }

    override suspend fun count(): Int = habits.size

    override suspend fun insert(habit: HabitEntity): Long {
        val id = if (habit.id == 0L) nextId else habit.id
        if (id >= nextId) nextId = id + 1
        habits.add(habit.copy(id = id))
        return id
    }

    override suspend fun insertAll(habits: List<HabitEntity>): List<Long> = habits.map { insert(it) }

    override suspend fun update(habit: HabitEntity) {
        val index = habits.indexOfFirst { it.id == habit.id }
        if (index >= 0) habits[index] = habit
    }

    override suspend fun archive(id: Long) {
        val index = habits.indexOfFirst { it.id == id }
        if (index >= 0) habits[index] = habits[index].copy(archived = true)
    }
}

class FakeHabitCheckDao : HabitCheckDao {
    val checks = linkedSetOf<Pair<Long, String>>()

    override suspend fun checkedHabitIds(date: String): List<Long> =
        checks.filter { it.second == date }.map { it.first }

    override suspend fun checkedHabitIdsBetween(start: String, end: String): List<Long> =
        checks.filter { it.second in start..end }.map { it.first }

    override suspend fun between(start: String, end: String): List<HabitCheckEntity> =
        checks.filter { it.second in start..end }
            .map { HabitCheckEntity(habitId = it.first, date = it.second, checkedAt = 0) }

    override suspend fun insert(check: HabitCheckEntity): Long =
        if (checks.add(check.habitId to check.date)) 1 else -1

    override suspend fun delete(habitId: Long, date: String) {
        checks.remove(habitId to date)
    }
}

class FakeActionCheckDao : ActionCheckDao {    val checks = linkedSetOf<Pair<Long, String>>()

    override suspend fun checkedGoalIds(date: String): List<Long> =
        checks.filter { it.second == date }.map { it.first }

    override suspend fun between(start: String, end: String): List<ActionCheckEntity> =
        checks.filter { it.second in start..end }
            .map { ActionCheckEntity(goalId = it.first, date = it.second, checkedAt = 0) }

    override suspend fun insert(check: ActionCheckEntity): Long =
        if (checks.add(check.goalId to check.date)) 1 else -1

    override suspend fun delete(goalId: Long, date: String) {
        checks.remove(goalId to date)
    }
}

class FakeRewardDao : RewardDao {
    val rewards = mutableListOf<RewardEntity>()
    private var nextId = 1L

    override suspend fun firstFor(goalId: Long): RewardEntity? =
        rewards.firstOrNull { it.goalId == goalId }

    override suspend fun insert(reward: RewardEntity): Long {
        val id = if (reward.id == 0L) nextId else reward.id
        if (id >= nextId) nextId = id + 1
        rewards.add(reward.copy(id = id))
        return id
    }

    override suspend fun update(reward: RewardEntity) {
        val index = rewards.indexOfFirst { it.id == reward.id }
        if (index >= 0) rewards[index] = reward
    }

    override suspend fun deleteForGoal(goalId: Long) {
        rewards.removeAll { it.goalId == goalId }
    }
}

class FakeMessageTemplateDao : MessageTemplateDao {
    val templates = mutableListOf<MessageTemplateEntity>()
    private var nextId = 1L

    override suspend fun activeFor(context: String): MessageTemplateEntity? =
        templates.filter { it.context == context && it.active }.maxByOrNull { it.updatedAt }

    override suspend fun all(): List<MessageTemplateEntity> =
        templates.sortedWith(compareBy<MessageTemplateEntity> { it.context }.thenBy { it.updatedAt })

    override suspend fun count(): Int = templates.size

    override suspend fun insert(template: MessageTemplateEntity): Long {
        val id = if (template.id == 0L) nextId else template.id
        if (id >= nextId) nextId = id + 1
        templates.add(template.copy(id = id))
        return id
    }

    override suspend fun update(template: MessageTemplateEntity) {
        val index = templates.indexOfFirst { it.id == template.id }
        if (index >= 0) templates[index] = template
    }
}

class FakeHabitGroupDao : HabitGroupDao {
    val groups = mutableListOf<HabitGroupEntity>()
    private var nextId = 1L

    override suspend fun all(): List<HabitGroupEntity> =
        groups.sortedWith(compareBy<HabitGroupEntity> { it.createdAt }.thenBy { it.id })

    override suspend fun byId(id: Long): HabitGroupEntity? = groups.firstOrNull { it.id == id }

    override suspend fun insert(group: HabitGroupEntity): Long {
        val id = if (group.id == 0L) nextId else group.id
        if (id >= nextId) nextId = id + 1
        groups.add(group.copy(id = id))
        return id
    }

    override suspend fun update(group: HabitGroupEntity) {
        val index = groups.indexOfFirst { it.id == group.id }
        if (index >= 0) groups[index] = group
    }

    override suspend fun deleteById(id: Long) {
        groups.removeAll { it.id == id }
    }
}

class FakeHabitGroupMemberDao : HabitGroupMemberDao {
    val members = mutableListOf<HabitGroupMemberEntity>()

    override suspend fun habitIds(groupId: Long): List<Long> =
        members.filter { it.groupId == groupId }.map { it.habitId }

    override suspend fun insert(member: HabitGroupMemberEntity): Long {
        if (members.none { it.groupId == member.groupId && it.habitId == member.habitId }) {
            members.add(member)
        }
        return 1
    }

    override suspend fun deleteForGroup(groupId: Long) {
        members.removeAll { it.groupId == groupId }
    }
}

class FakeAppRuleDao : AppRuleDao {
    val rules = mutableListOf<AppRuleEntity>()
    private var nextId = 1L

    override suspend fun all(): List<AppRuleEntity> =
        rules.sortedWith(compareBy<AppRuleEntity> { it.appLabel }.thenBy { it.appPackage })

    override suspend fun byId(id: Long): AppRuleEntity? = rules.firstOrNull { it.id == id }

    override suspend fun byPackage(appPackage: String): AppRuleEntity? =
        rules.firstOrNull { it.appPackage == appPackage }

    override suspend fun insert(rule: AppRuleEntity): Long {
        val id = if (rule.id == 0L) nextId else rule.id
        if (id >= nextId) nextId = id + 1
        rules.add(rule.copy(id = id))
        return id
    }

    override suspend fun update(rule: AppRuleEntity) {
        val index = rules.indexOfFirst { it.id == rule.id }
        if (index >= 0) rules[index] = rule
    }

    override suspend fun deleteById(id: Long) {
        rules.removeAll { it.id == id }
    }
}

class FakeAppRuleRequirementDao : AppRuleRequirementDao {
    val requirements = mutableListOf<AppRuleRequirementEntity>()
    private var nextId = 1L

    override suspend fun forRule(ruleId: Long): List<AppRuleRequirementEntity> =
        requirements.filter { it.appRuleId == ruleId }
            .sortedWith(compareBy<AppRuleRequirementEntity> { it.position }.thenBy { it.id })

    override suspend fun all(): List<AppRuleRequirementEntity> =
        requirements.sortedWith(
            compareBy<AppRuleRequirementEntity> { it.appRuleId }
                .thenBy { it.position }
                .thenBy { it.id },
        )

    override suspend fun insert(requirement: AppRuleRequirementEntity): Long {
        val id = if (requirement.id == 0L) nextId else requirement.id
        if (id >= nextId) nextId = id + 1
        requirements.add(requirement.copy(id = id))
        return id
    }

    override suspend fun deleteForRule(ruleId: Long) {
        requirements.removeAll { it.appRuleId == ruleId }
    }
}

class FakeGateEventDao : GateEventDao {
    val events = mutableListOf<GateEventEntity>()
    private var nextId = 1L

    override suspend fun latestBetween(ruleId: Long, start: Long, end: Long): GateEventEntity? =
        events.filter { it.appRuleId == ruleId && it.occurredAt in start..end }
            .maxWithOrNull(
                compareBy<GateEventEntity> { it.occurredAt }.thenBy { it.id },
            )

    override suspend fun insert(event: GateEventEntity): Long {
        val id = if (event.id == 0L) nextId else event.id
        if (id >= nextId) nextId = id + 1
        events.add(event.copy(id = id))
        return id
    }
}

class FakeBypassEventDao : BypassEventDao {
    val events = mutableListOf<BypassEventEntity>()

    override suspend fun latestBetween(ruleId: Long, start: Long, end: Long): BypassEventEntity? =
        events.filter { it.appRuleId == ruleId && it.occurredAt in start..end }
            .maxByOrNull { it.occurredAt }

    override suspend fun countBetween(start: Long, end: Long): Int =
        events.count { it.occurredAt in start..end }

    override suspend fun insert(event: BypassEventEntity): Long {
        events.add(event)
        return events.size.toLong()
    }
}

class FakeReflectionEventDao : ReflectionEventDao {
    val events = mutableListOf<ReflectionEventEntity>()
    private var nextId = 1L

    override suspend fun all(): List<ReflectionEventEntity> =
        events.sortedWith(
            compareByDescending<ReflectionEventEntity> { it.occurredAt }.thenByDescending { it.id },
        )

    override suspend fun insert(event: ReflectionEventEntity): Long {
        val id = if (event.id == 0L) nextId else event.id
        if (id >= nextId) nextId = id + 1
        events.add(event.copy(id = id))
        return id
    }
}

class FakeSettingDao : SettingDao {
    val values = mutableMapOf<String, String>()

    override suspend fun get(key: String): String? = values[key]

    override suspend fun put(setting: SettingEntity) {
        values[setting.key] = setting.value
    }
}
