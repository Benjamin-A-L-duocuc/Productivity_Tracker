package com.benchmon.productivity.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "category",
    indices = [Index(value = ["name"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "goal",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.SET_NULL,
            deferred = true,
        ),
    ],
    indices = [
        Index(value = ["parent_id"], name = "idx_goal_parent"),
        Index(value = ["status"], name = "idx_goal_status"),
        Index(value = ["type"], name = "idx_goal_type"),
    ],
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    @ColumnInfo(name = "parent_id") val parentId: Long? = null,
    val status: String = "bank",
    val priority: Int? = null,
    @ColumnInfo(name = "time_window_start") val timeWindowStart: Long? = null,
    @ColumnInfo(name = "time_window_end") val timeWindowEnd: Long? = null,
    @ColumnInfo(name = "time_window_reviewed") val timeWindowReviewed: Boolean = false,
    @ColumnInfo(name = "why_note") val whyNote: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "goal_category",
    primaryKeys = ["goal_id", "category_id"],
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class GoalCategoryEntity(
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    val inherited: Boolean = false,
)

@Entity(
    tableName = "reward",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["goal_id"], name = "idx_reward_goal")],
)
data class RewardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    val body: String,
    @ColumnInfo(name = "triggered_at") val triggeredAt: Long? = null,
)

@Entity(
    tableName = "habit",
    indices = [Index(value = ["section"], name = "idx_habit_section")],
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val section: String,
    @ColumnInfo(name = "schedule_type") val scheduleType: String = "daily",
    @ColumnInfo(name = "schedule_data") val scheduleData: String? = null,
    val archived: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "habit_group")
data class HabitGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "habit_group_member",
    primaryKeys = ["group_id", "habit_id"],
    foreignKeys = [
        ForeignKey(
            entity = HabitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class HabitGroupMemberEntity(
    @ColumnInfo(name = "group_id") val groupId: Long,
    @ColumnInfo(name = "habit_id") val habitId: Long,
)

@Entity(
    tableName = "habit_check",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "date"], unique = true, name = "index_habit_check_habit_id_date"),
        Index(value = ["date"], name = "idx_habit_check_date"),
    ],
)
data class HabitCheckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long,
    val date: String,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)

@Entity(
    tableName = "action_check",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["goal_id", "date"], unique = true, name = "index_action_check_goal_id_date"),
        Index(value = ["date"], name = "idx_action_check_date"),
        Index(value = ["goal_id"], name = "idx_action_check_goal"),
    ],
)
data class ActionCheckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    val date: String,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)

@Entity(
    tableName = "app_rule",
    indices = [Index(value = ["app_package"], unique = true, name = "index_app_rule_app_package")],
)
data class AppRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_package") val appPackage: String,
    @ColumnInfo(name = "app_label") val appLabel: String,
    val enabled: Boolean = true,
    @ColumnInfo(name = "unlock_until") val unlockUntil: String? = null,
    @ColumnInfo(name = "relock_at") val relockAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "app_rule_requirement",
    foreignKeys = [
        ForeignKey(
            entity = AppRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["app_rule_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["app_rule_id"], name = "idx_req_rule")],
)
data class AppRuleRequirementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_rule_id") val appRuleId: Long,
    @ColumnInfo(name = "source_type") val sourceType: String,
    @ColumnInfo(name = "source_id") val sourceId: Long,
    val position: Int = 0,
)

@Entity(
    tableName = "gate_event",
    foreignKeys = [
        ForeignKey(
            entity = AppRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["app_rule_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["app_rule_id"], name = "idx_gate_event_rule")],
)
data class GateEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_rule_id") val appRuleId: Long,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)

@Entity(
    tableName = "bypass_event",
    foreignKeys = [
        ForeignKey(
            entity = AppRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["app_rule_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BypassEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "app_rule_id") val appRuleId: Long,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)

@Entity(
    tableName = "reflection_event",
    indices = [Index(value = ["kind"], name = "idx_reflection_kind")],
)
data class ReflectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val payload: String? = null,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)

@Entity(
    tableName = "message_template",
    indices = [Index(value = ["context"], name = "idx_msg_ctx")],
)
data class MessageTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val context: String,
    val body: String,
    val active: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
