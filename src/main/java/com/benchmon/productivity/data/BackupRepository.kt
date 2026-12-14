package com.benchmon.productivity.data

import com.benchmon.productivity.backup.BackupCodec
import com.benchmon.productivity.backup.BackupData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupRepository(
    private val backupDao: BackupDao,
    private val transaction: TransactionRunner,
) {
    suspend fun snapshot(): BackupData = withContext(Dispatchers.IO) {
        BackupData(
            categories = backupDao.categories(),
            goals = backupDao.goals(),
            goalCategories = backupDao.goalCategories(),
            rewards = backupDao.rewards(),
            habits = backupDao.habits(),
            habitGroups = backupDao.habitGroups(),
            habitGroupMembers = backupDao.habitGroupMembers(),
            habitChecks = backupDao.habitChecks(),
            actionChecks = backupDao.actionChecks(),
            appRules = backupDao.appRules(),
            appRuleRequirements = backupDao.appRuleRequirements(),
            gateEvents = backupDao.gateEvents(),
            bypassEvents = backupDao.bypassEvents(),
            reflectionEvents = backupDao.reflectionEvents(),
            messageTemplates = backupDao.messageTemplates(),
            settings = backupDao.settings(),
        )
    }

    suspend fun exportJson(): String = BackupCodec.encode(snapshot())

    suspend fun importJson(text: String) {
        importData(BackupCodec.decode(text))
    }

    suspend fun importData(data: BackupData) = withContext(Dispatchers.IO) {
        transaction.run {
            clearAll()
            insertAll(data)
        }
    }

    private suspend fun clearAll() {
        backupDao.clearActionChecks()
        backupDao.clearHabitChecks()
        backupDao.clearHabitGroupMembers()
        backupDao.clearAppRuleRequirements()
        backupDao.clearGateEvents()
        backupDao.clearBypassEvents()
        backupDao.clearRewards()
        backupDao.clearGoalCategories()
        backupDao.clearGoals()
        backupDao.clearCategories()
        backupDao.clearHabitGroups()
        backupDao.clearHabits()
        backupDao.clearAppRules()
        backupDao.clearReflectionEvents()
        backupDao.clearMessageTemplates()
        backupDao.clearSettings()
    }

    private suspend fun insertAll(data: BackupData) {
        if (data.categories.isNotEmpty()) backupDao.insertCategories(data.categories)
        if (data.habits.isNotEmpty()) backupDao.insertHabits(data.habits)
        if (data.habitGroups.isNotEmpty()) backupDao.insertHabitGroups(data.habitGroups)
        if (data.appRules.isNotEmpty()) backupDao.insertAppRules(data.appRules)
        if (data.goals.isNotEmpty()) backupDao.insertGoals(data.goals)
        if (data.goalCategories.isNotEmpty()) backupDao.insertGoalCategories(data.goalCategories)
        if (data.rewards.isNotEmpty()) backupDao.insertRewards(data.rewards)
        if (data.habitGroupMembers.isNotEmpty()) {
            backupDao.insertHabitGroupMembers(data.habitGroupMembers)
        }
        if (data.habitChecks.isNotEmpty()) backupDao.insertHabitChecks(data.habitChecks)
        if (data.actionChecks.isNotEmpty()) backupDao.insertActionChecks(data.actionChecks)
        if (data.appRuleRequirements.isNotEmpty()) {
            backupDao.insertAppRuleRequirements(data.appRuleRequirements)
        }
        if (data.gateEvents.isNotEmpty()) backupDao.insertGateEvents(data.gateEvents)
        if (data.bypassEvents.isNotEmpty()) backupDao.insertBypassEvents(data.bypassEvents)
        if (data.reflectionEvents.isNotEmpty()) {
            backupDao.insertReflectionEvents(data.reflectionEvents)
        }
        if (data.messageTemplates.isNotEmpty()) {
            backupDao.insertMessageTemplates(data.messageTemplates)
        }
        if (data.settings.isNotEmpty()) backupDao.insertSettings(data.settings)
    }
}
