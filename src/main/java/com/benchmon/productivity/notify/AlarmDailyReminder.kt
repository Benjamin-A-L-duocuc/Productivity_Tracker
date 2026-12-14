package com.benchmon.productivity.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

class AlarmDailyReminder(private val context: Context) : ReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun schedule() {
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            nextFiveAmMillis(ZonedDateTime.now()),
            AlarmManager.INTERVAL_DAY,
            pendingIntent(context),
        )
    }

    override fun cancel() {
        alarmManager.cancel(pendingIntent(context))
    }

    companion object {
        fun nextFiveAmMillis(now: ZonedDateTime): Long {
            val today = now.withHour(5).withMinute(0).withSecond(0).withNano(0)
            val next = if (now.isBefore(today)) today else today.plusDays(1)
            return next.toInstant().toEpochMilli()
        }

        private fun pendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, DailyReminderReceiver::class.java)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private const val REQUEST_CODE = 5001
    }
}
