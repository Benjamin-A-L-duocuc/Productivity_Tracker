package com.benchmon.productivity.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CategoryEntity::class,
        GoalEntity::class,
        GoalCategoryEntity::class,
        RewardEntity::class,
        HabitEntity::class,
        HabitGroupEntity::class,
        HabitGroupMemberEntity::class,
        HabitCheckEntity::class,
        ActionCheckEntity::class,
        AppRuleEntity::class,
        AppRuleRequirementEntity::class,
        GateEventEntity::class,
        BypassEventEntity::class,
        ReflectionEventEntity::class,
        MessageTemplateEntity::class,
        SettingEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun goalDao(): GoalDao
    abstract fun habitDao(): HabitDao
    abstract fun habitCheckDao(): HabitCheckDao
    abstract fun actionCheckDao(): ActionCheckDao
    abstract fun categoryDao(): CategoryDao
    abstract fun rewardDao(): RewardDao
    abstract fun habitGroupDao(): HabitGroupDao
    abstract fun habitGroupMemberDao(): HabitGroupMemberDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun appRuleRequirementDao(): AppRuleRequirementDao
    abstract fun gateEventDao(): GateEventDao
    abstract fun bypassEventDao(): BypassEventDao
    abstract fun messageTemplateDao(): MessageTemplateDao
    abstract fun reflectionEventDao(): ReflectionEventDao
    abstract fun settingDao(): SettingDao
    abstract fun backupDao(): BackupDao

    companion object {
        private const val DB_NAME = "productivity.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addCallback(
                    object : Callback() {
                        override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys = ON")
                        }
                    },
                )
                .build()
    }
}
