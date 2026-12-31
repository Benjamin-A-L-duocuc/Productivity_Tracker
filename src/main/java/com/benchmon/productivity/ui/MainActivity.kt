package com.benchmon.productivity.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import com.benchmon.productivity.ProductivityApp
import com.benchmon.productivity.ui.theme.ProductivityTheme

class MainActivity : ComponentActivity() {
    private val requestedTab = mutableIntStateOf(2)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTab.intValue = tabFrom(intent)
        val app = application as ProductivityApp
        setContent {
            ProductivityTheme {
                ProductivityRoot(
                    todayRepository = app.todayRepository,
                    goalRepository = app.goalRepository,
                    gateRepository = app.gateRepository,
                    reviewRepository = app.reviewRepository,
                    heatmapRepository = app.heatmapRepository,
                    backupRepository = app.backupRepository,
                    reminderController = app.dailyReminderController,
                    initialTab = requestedTab.intValue,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            requestedTab.intValue = tabFrom(intent)
        }
    }

    private fun tabFrom(intent: Intent?): Int =
        (intent?.getIntExtra(EXTRA_TAB, 2) ?: 2).coerceIn(0, 4)

    companion object {
        const val EXTRA_TAB = "com.benchmon.productivity.extra.TAB"
    }
}
