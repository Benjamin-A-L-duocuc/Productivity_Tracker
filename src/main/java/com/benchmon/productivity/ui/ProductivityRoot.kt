package com.benchmon.productivity.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.data.TodayRepository
import com.benchmon.productivity.domain.HabitsModel
import com.benchmon.productivity.domain.TodayModel
import kotlinx.coroutines.launch

private val TABS = listOf("Today", "Bank", "Achieved", "Habits", "Settings")

@Composable
fun ProductivityRoot(todayRepository: TodayRepository, goalRepository: GoalRepository) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var today by remember { mutableStateOf<TodayModel?>(null) }
    var habits by remember { mutableStateOf<HabitsModel?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(selected) {
        when (selected) {
            0 -> today = todayRepository.loadToday()
            3 -> habits = todayRepository.loadHabits()
        }
    }

    val onToggleAction: (Long, Boolean) -> Unit = { id, checked ->
        scope.launch {
            todayRepository.setActionChecked(id, checked)
            today = todayRepository.loadToday()
        }
    }
    val onToggleHabit: (Long, Boolean) -> Unit = { id, checked ->
        scope.launch {
            todayRepository.setHabitChecked(id, checked)
            habits = todayRepository.loadHabits()
            today = todayRepository.loadToday()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Text(label.first().toString()) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        when (selected) {
            0 -> TodayScreen(today, onToggleAction, Modifier.padding(padding))
            1 -> BankScreen(goalRepository, Modifier.padding(padding))
            2 -> AchievedScreen(goalRepository, Modifier.padding(padding))
            3 -> HabitsScreen(habits, onToggleHabit, Modifier.padding(padding))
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
