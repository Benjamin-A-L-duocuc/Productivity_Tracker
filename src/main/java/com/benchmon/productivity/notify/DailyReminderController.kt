package com.benchmon.productivity.notify

import com.benchmon.productivity.data.SettingDao
import com.benchmon.productivity.data.SettingEntity

interface ReminderScheduler {
    fun schedule()

    fun cancel()
}

class DailyReminderController(
    private val settingDao: SettingDao,
    private val scheduler: ReminderScheduler,
) {
    suspend fun isEnabled(): Boolean = settingDao.get(KEY) == ENABLED

    suspend fun setEnabled(enabled: Boolean) {
        settingDao.put(SettingEntity(key = KEY, value = if (enabled) ENABLED else DISABLED))
        if (enabled) {
            scheduler.schedule()
        } else {
            scheduler.cancel()
        }
    }

    suspend fun restoreIfEnabled() {
        if (isEnabled()) scheduler.schedule()
    }

    companion object {
        const val KEY = "daily_5am_notification"
        const val ENABLED = "1"
        const val DISABLED = "0"
    }
}
