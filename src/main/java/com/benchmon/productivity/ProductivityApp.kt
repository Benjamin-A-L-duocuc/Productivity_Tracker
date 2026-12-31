package com.benchmon.productivity

import android.app.Application
import androidx.room.withTransaction
import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.data.AppDatabase
import com.benchmon.productivity.data.BackupRepository
import com.benchmon.productivity.data.GateRepository
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.data.HeatmapRepository
import com.benchmon.productivity.data.ReviewRepository
import com.benchmon.productivity.data.Seed
import com.benchmon.productivity.data.TodayRepository
import com.benchmon.productivity.data.TransactionRunner
import com.benchmon.productivity.notify.AlarmDailyReminder
import com.benchmon.productivity.notify.DailyReminderController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class ProductivityApp : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var todayRepository: TodayRepository
        private set

    lateinit var goalRepository: GoalRepository
        private set

    lateinit var gateRepository: GateRepository
        private set

    lateinit var reviewRepository: ReviewRepository
        private set

    lateinit var heatmapRepository: HeatmapRepository
        private set

    lateinit var backupRepository: BackupRepository
        private set

    lateinit var dailyReminderController: DailyReminderController
        private set

    var pendingTab: Int? = null

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.build(this)
        val clock = Clock()
        val transaction = TransactionRunner { block ->
            database.withTransaction { block() }
        }
        todayRepository = TodayRepository(
            goalDao = database.goalDao(),
            habitDao = database.habitDao(),
            habitCheckDao = database.habitCheckDao(),
            actionCheckDao = database.actionCheckDao(),
            messageTemplateDao = database.messageTemplateDao(),
            habitGroupDao = database.habitGroupDao(),
            habitGroupMemberDao = database.habitGroupMemberDao(),
            reflectionEventDao = database.reflectionEventDao(),
            settingDao = database.settingDao(),
            rewardDao = database.rewardDao(),
            clock = clock,
        )
        goalRepository = GoalRepository(
            goalDao = database.goalDao(),
            messageTemplateDao = database.messageTemplateDao(),
            rewardDao = database.rewardDao(),
            clock = clock,
            transaction = transaction,
        )
        gateRepository = GateRepository(
            appRuleDao = database.appRuleDao(),
            appRuleRequirementDao = database.appRuleRequirementDao(),
            gateEventDao = database.gateEventDao(),
            bypassEventDao = database.bypassEventDao(),
            goalDao = database.goalDao(),
            habitDao = database.habitDao(),
            habitGroupDao = database.habitGroupDao(),
            habitGroupMemberDao = database.habitGroupMemberDao(),
            habitCheckDao = database.habitCheckDao(),
            actionCheckDao = database.actionCheckDao(),
            messageTemplateDao = database.messageTemplateDao(),
            settingDao = database.settingDao(),
            clock = clock,
            transaction = transaction,
        )
        reviewRepository = ReviewRepository(
            goalDao = database.goalDao(),
            actionCheckDao = database.actionCheckDao(),
            clock = clock,
        )
        heatmapRepository = HeatmapRepository(
            goalDao = database.goalDao(),
            habitDao = database.habitDao(),
            habitCheckDao = database.habitCheckDao(),
            actionCheckDao = database.actionCheckDao(),
            clock = clock,
        )
        backupRepository = BackupRepository(
            backupDao = database.backupDao(),
            transaction = transaction,
        )
        dailyReminderController = DailyReminderController(
            settingDao = database.settingDao(),
            scheduler = AlarmDailyReminder(this),
        )
        if (BuildConfig.DEBUG) {
            runBlocking(Dispatchers.IO) { Seed.seedIfEmpty(database, clock) }
        }
        runBlocking(Dispatchers.IO) { dailyReminderController.restoreIfEnabled() }
    }

    fun consumePendingTab(): Int? {
        val tab = pendingTab
        pendingTab = null
        return tab
    }
}
