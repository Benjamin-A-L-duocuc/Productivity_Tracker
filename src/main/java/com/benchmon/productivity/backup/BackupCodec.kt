package com.benchmon.productivity.backup

import com.benchmon.productivity.data.ActionCheckEntity
import com.benchmon.productivity.data.AppRuleEntity
import com.benchmon.productivity.data.AppRuleRequirementEntity
import com.benchmon.productivity.data.BypassEventEntity
import com.benchmon.productivity.data.CategoryEntity
import com.benchmon.productivity.data.GateEventEntity
import com.benchmon.productivity.data.GoalCategoryEntity
import com.benchmon.productivity.data.GoalEntity
import com.benchmon.productivity.data.HabitCheckEntity
import com.benchmon.productivity.data.HabitEntity
import com.benchmon.productivity.data.HabitGroupEntity
import com.benchmon.productivity.data.HabitGroupMemberEntity
import com.benchmon.productivity.data.MessageTemplateEntity
import com.benchmon.productivity.data.ReflectionEventEntity
import com.benchmon.productivity.data.RewardEntity
import com.benchmon.productivity.data.SettingEntity
import org.json.JSONArray
import org.json.JSONObject

object BackupCodec {
    const val VERSION = 1

    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("categories", array(data.categories) { it.toJson() })
        root.put("goals", array(data.goals) { it.toJson() })
        root.put("goal_categories", array(data.goalCategories) { it.toJson() })
        root.put("rewards", array(data.rewards) { it.toJson() })
        root.put("habits", array(data.habits) { it.toJson() })
        root.put("habit_groups", array(data.habitGroups) { it.toJson() })
        root.put("habit_group_members", array(data.habitGroupMembers) { it.toJson() })
        root.put("habit_checks", array(data.habitChecks) { it.toJson() })
        root.put("action_checks", array(data.actionChecks) { it.toJson() })
        root.put("app_rules", array(data.appRules) { it.toJson() })
        root.put("app_rule_requirements", array(data.appRuleRequirements) { it.toJson() })
        root.put("gate_events", array(data.gateEvents) { it.toJson() })
        root.put("bypass_events", array(data.bypassEvents) { it.toJson() })
        root.put("reflection_events", array(data.reflectionEvents) { it.toJson() })
        root.put("message_templates", array(data.messageTemplates) { it.toJson() })
        root.put("settings", array(data.settings) { it.toJson() })
        return root.toString(2)
    }

    fun decode(text: String): BackupData {
        val root = JSONObject(text)
        val version = root.optInt("version", -1)
        require(version == VERSION) { "Unsupported backup version: $version" }
        return BackupData(
            categories = objects(root, "categories").map { it.toCategory() },
            goals = objects(root, "goals").map { it.toGoal() },
            goalCategories = objects(root, "goal_categories").map { it.toGoalCategory() },
            rewards = objects(root, "rewards").map { it.toReward() },
            habits = objects(root, "habits").map { it.toHabit() },
            habitGroups = objects(root, "habit_groups").map { it.toHabitGroup() },
            habitGroupMembers = objects(root, "habit_group_members").map { it.toHabitGroupMember() },
            habitChecks = objects(root, "habit_checks").map { it.toHabitCheck() },
            actionChecks = objects(root, "action_checks").map { it.toActionCheck() },
            appRules = objects(root, "app_rules").map { it.toAppRule() },
            appRuleRequirements = objects(root, "app_rule_requirements").map { it.toAppRuleRequirement() },
            gateEvents = objects(root, "gate_events").map { it.toGateEvent() },
            bypassEvents = objects(root, "bypass_events").map { it.toBypassEvent() },
            reflectionEvents = objects(root, "reflection_events").map { it.toReflectionEvent() },
            messageTemplates = objects(root, "message_templates").map { it.toMessageTemplate() },
            settings = objects(root, "settings").map { it.toSetting() },
        )
    }

    private inline fun <T> array(items: List<T>, encode: (T) -> JSONObject): JSONArray {
        val array = JSONArray()
        items.forEach { array.put(encode(it)) }
        return array
    }

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val array = root.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { array.getJSONObject(it) }
    }

    private fun JSONObject.putNullable(name: String, value: Any?): JSONObject {
        if (value != null) put(name, value)
        return this
    }

    private fun JSONObject.longOrNull(name: String): Long? =
        if (has(name) && !isNull(name)) getLong(name) else null

    private fun JSONObject.stringOrNull(name: String): String? =
        if (has(name) && !isNull(name)) getString(name) else null

    private fun CategoryEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)

    private fun JSONObject.toCategory() = CategoryEntity(
        id = getLong("id"),
        name = getString("name"),
    )

    private fun GoalEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("type", type)
        .put("parent_id", parentId)
        .put("status", status)
        .put("priority", priority)
        .put("time_window_start", timeWindowStart)
        .put("time_window_end", timeWindowEnd)
        .put("time_window_reviewed", timeWindowReviewed)
        .put("why_note", whyNote)
        .put("created_at", createdAt)
        .put("updated_at", updatedAt)

    private fun JSONObject.toGoal() = GoalEntity(
        id = getLong("id"),
        title = getString("title"),
        type = getString("type"),
        parentId = longOrNull("parent_id"),
        status = getString("status"),
        priority = if (has("priority") && !isNull("priority")) getInt("priority") else null,
        timeWindowStart = longOrNull("time_window_start"),
        timeWindowEnd = longOrNull("time_window_end"),
        timeWindowReviewed = getBoolean("time_window_reviewed"),
        whyNote = stringOrNull("why_note"),
        createdAt = getLong("created_at"),
        updatedAt = getLong("updated_at"),
    )

    private fun GoalCategoryEntity.toJson(): JSONObject = JSONObject()
        .put("goal_id", goalId)
        .put("category_id", categoryId)
        .put("inherited", inherited)

    private fun JSONObject.toGoalCategory() = GoalCategoryEntity(
        goalId = getLong("goal_id"),
        categoryId = getLong("category_id"),
        inherited = getBoolean("inherited"),
    )

    private fun RewardEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("goal_id", goalId)
        .put("body", body)
        .putNullable("triggered_at", triggeredAt)

    private fun JSONObject.toReward() = RewardEntity(
        id = getLong("id"),
        goalId = getLong("goal_id"),
        body = getString("body"),
        triggeredAt = longOrNull("triggered_at"),
    )

    private fun HabitEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("section", section)
        .put("schedule_type", scheduleType)
        .put("schedule_data", scheduleData)
        .put("archived", archived)
        .put("created_at", createdAt)

    private fun JSONObject.toHabit() = HabitEntity(
        id = getLong("id"),
        name = getString("name"),
        section = getString("section"),
        scheduleType = getString("schedule_type"),
        scheduleData = stringOrNull("schedule_data"),
        archived = getBoolean("archived"),
        createdAt = getLong("created_at"),
    )

    private fun HabitGroupEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("created_at", createdAt)

    private fun JSONObject.toHabitGroup() = HabitGroupEntity(
        id = getLong("id"),
        name = getString("name"),
        createdAt = getLong("created_at"),
    )

    private fun HabitGroupMemberEntity.toJson(): JSONObject = JSONObject()
        .put("group_id", groupId)
        .put("habit_id", habitId)

    private fun JSONObject.toHabitGroupMember() = HabitGroupMemberEntity(
        groupId = getLong("group_id"),
        habitId = getLong("habit_id"),
    )

    private fun HabitCheckEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("habit_id", habitId)
        .put("date", date)
        .put("checked_at", checkedAt)

    private fun JSONObject.toHabitCheck() = HabitCheckEntity(
        id = getLong("id"),
        habitId = getLong("habit_id"),
        date = getString("date"),
        checkedAt = getLong("checked_at"),
    )

    private fun ActionCheckEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("goal_id", goalId)
        .put("date", date)
        .put("checked_at", checkedAt)

    private fun JSONObject.toActionCheck() = ActionCheckEntity(
        id = getLong("id"),
        goalId = getLong("goal_id"),
        date = getString("date"),
        checkedAt = getLong("checked_at"),
    )

    private fun AppRuleEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("app_package", appPackage)
        .put("app_label", appLabel)
        .put("enabled", enabled)
        .put("unlock_until", unlockUntil)
        .put("relock_at", relockAt)
        .put("created_at", createdAt)

    private fun JSONObject.toAppRule() = AppRuleEntity(
        id = getLong("id"),
        appPackage = getString("app_package"),
        appLabel = getString("app_label"),
        enabled = getBoolean("enabled"),
        unlockUntil = stringOrNull("unlock_until"),
        relockAt = stringOrNull("relock_at"),
        createdAt = getLong("created_at"),
    )

    private fun AppRuleRequirementEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("app_rule_id", appRuleId)
        .put("source_type", sourceType)
        .put("source_id", sourceId)
        .put("position", position)

    private fun JSONObject.toAppRuleRequirement() = AppRuleRequirementEntity(
        id = getLong("id"),
        appRuleId = getLong("app_rule_id"),
        sourceType = getString("source_type"),
        sourceId = getLong("source_id"),
        position = getInt("position"),
    )

    private fun GateEventEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("app_rule_id", appRuleId)
        .put("event_type", eventType)
        .put("occurred_at", occurredAt)

    private fun JSONObject.toGateEvent() = GateEventEntity(
        id = getLong("id"),
        appRuleId = getLong("app_rule_id"),
        eventType = getString("event_type"),
        occurredAt = getLong("occurred_at"),
    )

    private fun BypassEventEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("app_rule_id", appRuleId)
        .put("occurred_at", occurredAt)

    private fun JSONObject.toBypassEvent() = BypassEventEntity(
        id = getLong("id"),
        appRuleId = getLong("app_rule_id"),
        occurredAt = getLong("occurred_at"),
    )

    private fun ReflectionEventEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind)
        .putNullable("payload", payload)
        .put("occurred_at", occurredAt)

    private fun JSONObject.toReflectionEvent() = ReflectionEventEntity(
        id = getLong("id"),
        kind = getString("kind"),
        payload = stringOrNull("payload"),
        occurredAt = getLong("occurred_at"),
    )

    private fun MessageTemplateEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("context", context)
        .put("body", body)
        .put("active", active)
        .put("created_at", createdAt)
        .put("updated_at", updatedAt)

    private fun JSONObject.toMessageTemplate() = MessageTemplateEntity(
        id = getLong("id"),
        context = getString("context"),
        body = getString("body"),
        active = getBoolean("active"),
        createdAt = getLong("created_at"),
        updatedAt = getLong("updated_at"),
    )

    private fun SettingEntity.toJson(): JSONObject = JSONObject()
        .put("key", key)
        .put("value", value)

    private fun JSONObject.toSetting() = SettingEntity(
        key = getString("key"),
        value = getString("value"),
    )
}
