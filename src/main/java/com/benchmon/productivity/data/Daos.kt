package com.benchmon.productivity.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal WHERE status = 'active' ORDER BY priority DESC, id")
    suspend fun activeGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE status = 'free_time' ORDER BY priority DESC, id")
    suspend fun freeTimeGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE parent_id = :parentId AND type = 'action' ORDER BY created_at, id")
    suspend fun actionsFor(parentId: Long): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE status = :status ORDER BY priority DESC, id")
    suspend fun byStatus(status: String): List<GoalEntity>

    @Query("SELECT * FROM goal ORDER BY created_at, id")
    suspend fun all(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE id = :id")
    suspend fun byId(id: Long): GoalEntity?

    @Query("SELECT COUNT(*) FROM goal")
    suspend fun count(): Int

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Insert
    suspend fun insertAll(goals: List<GoalEntity>): List<Long>

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goal WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 AND section = :section ORDER BY created_at, id")
    suspend fun bySection(section: String): List<HabitEntity>

    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY created_at, id")
    suspend fun allActive(): List<HabitEntity>

    @Query("SELECT * FROM habit WHERE id = :id")
    suspend fun byId(id: Long): HabitEntity?

    @Query("SELECT COUNT(*) FROM habit")
    suspend fun count(): Int

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Insert
    suspend fun insertAll(habits: List<HabitEntity>): List<Long>

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("UPDATE habit SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)
}

@Dao
interface HabitCheckDao {
    @Query("SELECT habit_id FROM habit_check WHERE date = :date")
    suspend fun checkedHabitIds(date: String): List<Long>

    @Query("SELECT habit_id FROM habit_check WHERE date BETWEEN :start AND :end")
    suspend fun checkedHabitIdsBetween(start: String, end: String): List<Long>

    @Query("SELECT * FROM habit_check WHERE date BETWEEN :start AND :end")
    suspend fun between(start: String, end: String): List<HabitCheckEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(check: HabitCheckEntity): Long

    @Query("DELETE FROM habit_check WHERE habit_id = :habitId AND date = :date")
    suspend fun delete(habitId: Long, date: String)
}

@Dao
interface ActionCheckDao {
    @Query("SELECT goal_id FROM action_check WHERE date = :date")
    suspend fun checkedGoalIds(date: String): List<Long>

    @Query("SELECT * FROM action_check WHERE date BETWEEN :start AND :end")
    suspend fun between(start: String, end: String): List<ActionCheckEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(check: ActionCheckEntity): Long

    @Query("DELETE FROM action_check WHERE goal_id = :goalId AND date = :date")
    suspend fun delete(goalId: Long, date: String)
}

@Dao
interface RewardDao {
    @Query("SELECT * FROM reward WHERE goal_id = :goalId ORDER BY id LIMIT 1")
    suspend fun firstFor(goalId: Long): RewardEntity?

    @Insert
    suspend fun insert(reward: RewardEntity): Long

    @Update
    suspend fun update(reward: RewardEntity)

    @Query("DELETE FROM reward WHERE goal_id = :goalId")
    suspend fun deleteForGoal(goalId: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY name")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Insert
    suspend fun insert(category: CategoryEntity): Long
}

@Dao
interface HabitGroupDao {
    @Query("SELECT * FROM habit_group ORDER BY created_at, id")
    suspend fun all(): List<HabitGroupEntity>

    @Query("SELECT * FROM habit_group WHERE id = :id")
    suspend fun byId(id: Long): HabitGroupEntity?

    @Insert
    suspend fun insert(group: HabitGroupEntity): Long

    @Update
    suspend fun update(group: HabitGroupEntity)

    @Query("DELETE FROM habit_group WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface HabitGroupMemberDao {
    @Query("SELECT habit_id FROM habit_group_member WHERE group_id = :groupId")
    suspend fun habitIds(groupId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(member: HabitGroupMemberEntity): Long

    @Query("DELETE FROM habit_group_member WHERE group_id = :groupId")
    suspend fun deleteForGroup(groupId: Long)
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rule ORDER BY app_label, app_package")
    suspend fun all(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rule WHERE id = :id")
    suspend fun byId(id: Long): AppRuleEntity?

    @Query("SELECT * FROM app_rule WHERE app_package = :appPackage LIMIT 1")
    suspend fun byPackage(appPackage: String): AppRuleEntity?

    @Insert
    suspend fun insert(rule: AppRuleEntity): Long

    @Update
    suspend fun update(rule: AppRuleEntity)

    @Query("DELETE FROM app_rule WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AppRuleRequirementDao {
    @Query("SELECT * FROM app_rule_requirement WHERE app_rule_id = :ruleId ORDER BY position, id")
    suspend fun forRule(ruleId: Long): List<AppRuleRequirementEntity>

    @Query("SELECT * FROM app_rule_requirement ORDER BY app_rule_id, position, id")
    suspend fun all(): List<AppRuleRequirementEntity>

    @Insert
    suspend fun insert(requirement: AppRuleRequirementEntity): Long

    @Query("DELETE FROM app_rule_requirement WHERE app_rule_id = :ruleId")
    suspend fun deleteForRule(ruleId: Long)
}

@Dao
interface GateEventDao {
    @Query(
        "SELECT * FROM gate_event WHERE app_rule_id = :ruleId AND occurred_at BETWEEN :start AND :end " +
            "ORDER BY occurred_at DESC, id DESC LIMIT 1",
    )
    suspend fun latestBetween(ruleId: Long, start: Long, end: Long): GateEventEntity?

    @Insert
    suspend fun insert(event: GateEventEntity): Long
}

@Dao
interface BypassEventDao {
    @Query(
        "SELECT * FROM bypass_event WHERE app_rule_id = :ruleId AND occurred_at BETWEEN :start AND :end " +
            "ORDER BY occurred_at DESC, id DESC LIMIT 1",
    )
    suspend fun latestBetween(ruleId: Long, start: Long, end: Long): BypassEventEntity?

    @Query("SELECT COUNT(*) FROM bypass_event WHERE occurred_at BETWEEN :start AND :end")
    suspend fun countBetween(start: Long, end: Long): Int

    @Insert
    suspend fun insert(event: BypassEventEntity): Long
}

@Dao
interface ReflectionEventDao {
    @Query("SELECT * FROM reflection_event ORDER BY occurred_at DESC, id DESC")
    suspend fun all(): List<ReflectionEventEntity>

    @Insert
    suspend fun insert(event: ReflectionEventEntity): Long
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE key = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: SettingEntity)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM category ORDER BY id")
    suspend fun categories(): List<CategoryEntity>

    @Query("SELECT * FROM goal ORDER BY id")
    suspend fun goals(): List<GoalEntity>

    @Query("SELECT * FROM goal_category")
    suspend fun goalCategories(): List<GoalCategoryEntity>

    @Query("SELECT * FROM reward ORDER BY id")
    suspend fun rewards(): List<RewardEntity>

    @Query("SELECT * FROM habit ORDER BY id")
    suspend fun habits(): List<HabitEntity>

    @Query("SELECT * FROM habit_group ORDER BY id")
    suspend fun habitGroups(): List<HabitGroupEntity>

    @Query("SELECT * FROM habit_group_member")
    suspend fun habitGroupMembers(): List<HabitGroupMemberEntity>

    @Query("SELECT * FROM habit_check ORDER BY id")
    suspend fun habitChecks(): List<HabitCheckEntity>

    @Query("SELECT * FROM action_check ORDER BY id")
    suspend fun actionChecks(): List<ActionCheckEntity>

    @Query("SELECT * FROM app_rule ORDER BY id")
    suspend fun appRules(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rule_requirement ORDER BY id")
    suspend fun appRuleRequirements(): List<AppRuleRequirementEntity>

    @Query("SELECT * FROM gate_event ORDER BY id")
    suspend fun gateEvents(): List<GateEventEntity>

    @Query("SELECT * FROM bypass_event ORDER BY id")
    suspend fun bypassEvents(): List<BypassEventEntity>

    @Query("SELECT * FROM reflection_event ORDER BY id")
    suspend fun reflectionEvents(): List<ReflectionEventEntity>

    @Query("SELECT * FROM message_template ORDER BY id")
    suspend fun messageTemplates(): List<MessageTemplateEntity>

    @Query("SELECT * FROM settings ORDER BY key")
    suspend fun settings(): List<SettingEntity>

    @Insert
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert
    suspend fun insertGoals(items: List<GoalEntity>)

    @Insert
    suspend fun insertGoalCategories(items: List<GoalCategoryEntity>)

    @Insert
    suspend fun insertRewards(items: List<RewardEntity>)

    @Insert
    suspend fun insertHabits(items: List<HabitEntity>)

    @Insert
    suspend fun insertHabitGroups(items: List<HabitGroupEntity>)

    @Insert
    suspend fun insertHabitGroupMembers(items: List<HabitGroupMemberEntity>)

    @Insert
    suspend fun insertHabitChecks(items: List<HabitCheckEntity>)

    @Insert
    suspend fun insertActionChecks(items: List<ActionCheckEntity>)

    @Insert
    suspend fun insertAppRules(items: List<AppRuleEntity>)

    @Insert
    suspend fun insertAppRuleRequirements(items: List<AppRuleRequirementEntity>)

    @Insert
    suspend fun insertGateEvents(items: List<GateEventEntity>)

    @Insert
    suspend fun insertBypassEvents(items: List<BypassEventEntity>)

    @Insert
    suspend fun insertReflectionEvents(items: List<ReflectionEventEntity>)

    @Insert
    suspend fun insertMessageTemplates(items: List<MessageTemplateEntity>)

    @Insert
    suspend fun insertSettings(items: List<SettingEntity>)

    @Query("DELETE FROM action_check")
    suspend fun clearActionChecks()

    @Query("DELETE FROM habit_check")
    suspend fun clearHabitChecks()

    @Query("DELETE FROM habit_group_member")
    suspend fun clearHabitGroupMembers()

    @Query("DELETE FROM app_rule_requirement")
    suspend fun clearAppRuleRequirements()

    @Query("DELETE FROM gate_event")
    suspend fun clearGateEvents()

    @Query("DELETE FROM bypass_event")
    suspend fun clearBypassEvents()

    @Query("DELETE FROM reward")
    suspend fun clearRewards()

    @Query("DELETE FROM goal_category")
    suspend fun clearGoalCategories()

    @Query("DELETE FROM goal")
    suspend fun clearGoals()

    @Query("DELETE FROM category")
    suspend fun clearCategories()

    @Query("DELETE FROM habit_group")
    suspend fun clearHabitGroups()

    @Query("DELETE FROM habit")
    suspend fun clearHabits()

    @Query("DELETE FROM app_rule")
    suspend fun clearAppRules()

    @Query("DELETE FROM reflection_event")
    suspend fun clearReflectionEvents()

    @Query("DELETE FROM message_template")
    suspend fun clearMessageTemplates()

    @Query("DELETE FROM settings")
    suspend fun clearSettings()
}

@Dao
interface MessageTemplateDao {
    @Query(
        "SELECT * FROM message_template WHERE context = :context AND active = 1 " +
            "ORDER BY updated_at DESC LIMIT 1",
    )
    suspend fun activeFor(context: String): MessageTemplateEntity?

    @Query("SELECT * FROM message_template ORDER BY context, updated_at DESC")
    suspend fun all(): List<MessageTemplateEntity>

    @Query("SELECT COUNT(*) FROM message_template")
    suspend fun count(): Int

    @Insert
    suspend fun insert(template: MessageTemplateEntity): Long

    @Update
    suspend fun update(template: MessageTemplateEntity)
}
