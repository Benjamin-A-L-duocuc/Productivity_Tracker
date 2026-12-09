package com.benchmon.productivity

import android.app.Application
import androidx.room.withTransaction
import com.benchmon.productivity.core.Clock
import com.benchmon.productivity.data.AppDatabase
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.data.Seed
import com.benchmon.productivity.data.TodayRepository
import com.benchmon.productivity.data.TransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class ProductivityApp : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var todayRepository: TodayRepository
        private set

    lateinit var goalRepository: GoalRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.build(this)
        val clock = Clock()
        todayRepository = TodayRepository(
            goalDao = database.goalDao(),
            habitDao = database.habitDao(),
            habitCheckDao = database.habitCheckDao(),
            actionCheckDao = database.actionCheckDao(),
            messageTemplateDao = database.messageTemplateDao(),
            clock = clock,
        )
        goalRepository = GoalRepository(
            goalDao = database.goalDao(),
            messageTemplateDao = database.messageTemplateDao(),
            clock = clock,
            transaction = TransactionRunner { block ->
                database.withTransaction { block() }
            },
        )
        if (BuildConfig.DEBUG) {
            runBlocking(Dispatchers.IO) { Seed.seedIfEmpty(database, clock) }
        }
    }
}
