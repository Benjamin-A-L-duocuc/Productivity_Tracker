package com.benchmon.productivity.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.benchmon.productivity.ProductivityApp
import kotlinx.coroutines.runBlocking

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? ProductivityApp ?: return
        runBlocking { app.dailyReminderController.restoreIfEnabled() }
    }
}
