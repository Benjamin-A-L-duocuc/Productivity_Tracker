package com.benchmon.productivity.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.benchmon.productivity.ProductivityApp
import com.benchmon.productivity.ui.theme.ProductivityTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ProductivityApp
        setContent {
            ProductivityTheme {
                ProductivityRoot(app.todayRepository, app.goalRepository)
            }
        }
    }
}
