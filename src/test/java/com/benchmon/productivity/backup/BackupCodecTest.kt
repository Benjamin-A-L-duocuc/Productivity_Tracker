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
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupCodecTest {
    private fun fullData() = BackupData(
        categories = listOf(CategoryEntity(id = 1, name = "Study")),
        goals = listOf(
            GoalEntity(
                id = 1,
                title = "Career",
                type = "big",
                parentId = null,
                status = "bank",
                priority = null,
                timeWindowStart = null,
                timeWindowEnd = null,
                timeWindowReviewed = false,
                whyNote = null,
                createdAt = 10,
                updatedAt = 11,
            ),
            GoalEntity(
                id = 2,
                title = "Ship portfolio",
                type = "medium",
                parentId = 1,
                status = "active",
                priority = 6,
                timeWindowStart = 100,
                timeWindowEnd = 200,
                timeWindowReviewed = true,
                whyNote = "because",
                createdAt = 12,
                updatedAt = 13,
            ),
        ),
        goalCategories = listOf(
            GoalCategoryEntity(goalId = 2, categoryId = 1, inherited = true),
        ),
        rewards = listOf(
            RewardEntity(id = 1, goalId = 2, body = "Coffee", triggeredAt = null),
            RewardEntity(id = 2, goalId = 2, body = "Movie", triggeredAt = 55),
        ),
        habits = listOf(
            HabitEntity(
                id = 1,
                name = "Stretch",
                section = "morning",
                scheduleType = "daily",
                scheduleData = null,
                archived = false,
                createdAt = 20,
            ),
            HabitEntity(
                id = 2,
                name = "Walk",
                section = "other",
                scheduleType = "weekly_count",
                scheduleData = "3",
                archived = true,
                createdAt = 21,
            ),
        ),
        habitGroups = listOf(HabitGroupEntity(id = 1, name = "Morning", createdAt = 30)),
        habitGroupMembers = listOf(HabitGroupMemberEntity(groupId = 1, habitId = 1)),
        habitChecks = listOf(HabitCheckEntity(id = 1, habitId = 1, date = "2026-12-09", checkedAt = 40)),
        actionChecks = listOf(ActionCheckEntity(id = 1, goalId = 2, date = "2026-12-09", checkedAt = 41)),
        appRules = listOf(
            AppRuleEntity(
                id = 1,
                appPackage = "com.example.app",
                appLabel = "Example",
                enabled = true,
                unlockUntil = "end_of_day",
                relockAt = null,
                createdAt = 50,
            ),
        ),
        appRuleRequirements = listOf(
            AppRuleRequirementEntity(
                id = 1,
                appRuleId = 1,
                sourceType = "habit",
                sourceId = 1,
                position = 0,
            ),
        ),
        gateEvents = listOf(
            GateEventEntity(id = 1, appRuleId = 1, eventType = "unlocked", occurredAt = 60),
        ),
        bypassEvents = listOf(
            BypassEventEntity(id = 1, appRuleId = 1, occurredAt = 61),
        ),
        reflectionEvents = listOf(
            ReflectionEventEntity(id = 1, kind = "hiatus", payload = "{\"days_away\":2}", occurredAt = 70),
            ReflectionEventEntity(id = 2, kind = "window_passed", payload = null, occurredAt = 71),
        ),
        messageTemplates = listOf(
            MessageTemplateEntity(
                id = 1,
                context = "general",
                body = "Edit me",
                active = true,
                createdAt = 80,
                updatedAt = 81,
            ),
        ),
        settings = listOf(SettingEntity(key = "last_open_date", value = "2026-12-09")),
    )

    @Test
    fun roundtripPreservesEveryTable() {
        val original = fullData()
        val encoded = BackupCodec.encode(original)
        val decoded = BackupCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun unsupportedVersionIsRejected() {
        val error = runCatching {
            BackupCodec.decode("{\"version\":99}")
        }.exceptionOrNull()
        assertEquals(
            "Unsupported backup version: 99",
            error?.message,
        )
    }
}
