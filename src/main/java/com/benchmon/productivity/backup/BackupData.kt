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

data class BackupData(
    val categories: List<CategoryEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val goalCategories: List<GoalCategoryEntity> = emptyList(),
    val rewards: List<RewardEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitGroups: List<HabitGroupEntity> = emptyList(),
    val habitGroupMembers: List<HabitGroupMemberEntity> = emptyList(),
    val habitChecks: List<HabitCheckEntity> = emptyList(),
    val actionChecks: List<ActionCheckEntity> = emptyList(),
    val appRules: List<AppRuleEntity> = emptyList(),
    val appRuleRequirements: List<AppRuleRequirementEntity> = emptyList(),
    val gateEvents: List<GateEventEntity> = emptyList(),
    val bypassEvents: List<BypassEventEntity> = emptyList(),
    val reflectionEvents: List<ReflectionEventEntity> = emptyList(),
    val messageTemplates: List<MessageTemplateEntity> = emptyList(),
    val settings: List<SettingEntity> = emptyList(),
)
