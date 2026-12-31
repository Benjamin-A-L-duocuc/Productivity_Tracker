package com.benchmon.productivity.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.benchmon.productivity.data.BackupRepository
import com.benchmon.productivity.data.GateRepository
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.data.HeatmapRepository
import com.benchmon.productivity.data.ReviewRepository
import com.benchmon.productivity.data.TodayRepository
import com.benchmon.productivity.domain.HeatmapModel
import com.benchmon.productivity.domain.TodayModel
import com.benchmon.productivity.notify.DailyReminderController
import kotlinx.coroutines.launch

private val TABS = listOf("Achieved", "Bank", "Today", "Habits", "Settings")

@Composable
fun ProductivityRoot(
    todayRepository: TodayRepository,
    goalRepository: GoalRepository,
    gateRepository: GateRepository,
    reviewRepository: ReviewRepository,
    heatmapRepository: HeatmapRepository,
    backupRepository: BackupRepository,
    reminderController: DailyReminderController,
    initialTab: Int = 2,
) {
    var selected by rememberSaveable { mutableIntStateOf(initialTab) }
    var today by remember { mutableStateOf<TodayModel?>(null) }
    var todayHeatmap by remember { mutableStateOf<HeatmapModel?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialTab) { selected = initialTab }

    LaunchedEffect(selected) {
        if (selected == 2) {
            today = todayRepository.loadToday()
            todayHeatmap = heatmapRepository.loadActionsHeatmap()
        }
    }

    val onToggleAction: (Long, Boolean) -> Unit = { id, checked ->
        scope.launch {
            todayRepository.setActionChecked(id, checked)
            today = todayRepository.loadToday()
            todayHeatmap = heatmapRepository.loadActionsHeatmap()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                TABS.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Text(label.first().toString()) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        when (selected) {
            0 -> AchievedScreen(goalRepository, Modifier.padding(padding))
            1 -> BankScreen(goalRepository, Modifier.padding(padding))
            2 -> TodayScreen(
                model = today,
                heatmap = todayHeatmap,
                onToggleAction = onToggleAction,
                onHiatusAnswer = { daysAway, answer, percent ->
                    todayRepository.recordHiatus(daysAway, answer, percent)
                },
                modifier = Modifier.padding(padding),
            )
            3 -> HabitsScreen(
                repository = todayRepository,
                heatmapRepository = heatmapRepository,
                modifier = Modifier.padding(padding),
            )
            4 -> SettingsScreen(
                repository = goalRepository,
                gateRepository = gateRepository,
                reviewRepository = reviewRepository,
                backupRepository = backupRepository,
                reminderController = reminderController,
                modifier = Modifier.padding(padding),
            )
            else -> PlaceholderScreen(TABS[selected], Modifier.padding(padding))
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("$title — coming in a later slice")
    }
}
