package com.benchmon.productivity.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.domain.HabitItem
import com.benchmon.productivity.domain.HabitSection
import com.benchmon.productivity.domain.HabitsModel

@Composable
fun HabitsScreen(
    model: HabitsModel?,
    onToggleHabit: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (model == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(model.sections, key = { it.section }) { section ->
            HabitSectionCard(section, onToggleHabit)
        }
    }
}

@Composable
private fun HabitSectionCard(
    section: HabitSection,
    onToggleHabit: (Long, Boolean) -> Unit,
) {
    Column {
        Text(
            section.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        if (section.habits.isEmpty()) {
            Text("No habits", style = MaterialTheme.typography.bodyMedium)
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    section.habits.forEach { habit ->
                        HabitRow(habit, onToggleHabit)
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitRow(
    habit: HabitItem,
    onToggleHabit: (Long, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleHabit(habit.id, !habit.checkedToday) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = habit.checkedToday, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(habit.name, style = MaterialTheme.typography.bodyLarge)
            if (!habit.dueToday) {
                Text(
                    "Not due today · ${habit.scheduleLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (habit.scheduleLabel != "Daily") {
                Text(
                    habit.scheduleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
