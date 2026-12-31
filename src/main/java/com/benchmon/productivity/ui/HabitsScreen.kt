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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.HeatmapRepository
import com.benchmon.productivity.data.TodayRepository
import com.benchmon.productivity.domain.HabitItem
import com.benchmon.productivity.domain.HabitSchedule
import com.benchmon.productivity.domain.HabitSection
import com.benchmon.productivity.domain.HabitsModel
import com.benchmon.productivity.domain.HeatmapModel
import com.benchmon.productivity.domain.RoutineSummary
import kotlinx.coroutines.launch

private data class SectionChoice(val key: String, val label: String)

private val SECTIONS = listOf(
    SectionChoice("morning", "Morning"),
    SectionChoice("night", "Night"),
    SectionChoice("other", "Other"),
)

private val SCHEDULE_DAYS = listOf(
    1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu",
    5 to "Fri", 6 to "Sat", 7 to "Sun",
)

@Composable
fun HabitsScreen(
    repository: TodayRepository,
    heatmapRepository: HeatmapRepository,
    modifier: Modifier = Modifier,
) {
    var model by remember { mutableStateOf<HabitsModel?>(null) }
    var routines by remember { mutableStateOf<List<RoutineSummary>>(emptyList()) }
    var heatmap by remember { mutableStateOf<HeatmapModel?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorFor by remember { mutableStateOf<HabitItem?>(null) }
    var showRoutineEditor by remember { mutableStateOf(false) }
    var routineFor by remember { mutableStateOf<RoutineSummary?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        model = repository.loadHabits()
        routines = repository.loadRoutines()
        heatmap = heatmapRepository.loadHabitsHeatmap()
    }

    LaunchedEffect(Unit) { refresh() }

    val current = model
    if (current == null) {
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
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Habits",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        editorFor = null
                        showEditor = true
                    },
                ) { Text("New habit") }
            }
        }
        heatmap?.let { history ->
            item {
                HeatmapCard(
                    title = "Habit history",
                    subtitle = "Last 52 weeks · shade by % of habits completed",
                    model = history,
                    unitLabel = "habits",
                )
            }
        }
        items(current.sections, key = { it.section }) { section ->
            HabitSectionCard(
                section = section,
                onToggleHabit = { id, checked ->
                    scope.launch {
                        repository.setHabitChecked(id, checked)
                        refresh()
                    }
                },
                onEditHabit = { habit ->
                    editorFor = habit
                    showEditor = true
                },
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Routines",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        routineFor = null
                        showRoutineEditor = true
                    },
                ) { Text("New routine") }
            }
        }
        if (routines.isEmpty()) {
            item {
                Text(
                    "No routines yet. A routine groups habits; gate rules can require a whole routine.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(routines, key = { "routine-${it.id}" }) { routine ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(routine.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                routine.habitNames.joinToString(", ").ifEmpty { "No habits" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                routineFor = routine
                                showRoutineEditor = true
                            },
                        ) { Text("Edit") }
                    }
                }
            }
        }
    }

    if (showEditor) {
        HabitEditorDialog(
            existing = editorFor,
            onDismiss = { showEditor = false },
            onSave = { name, section, scheduleType, scheduleData ->
                showEditor = false
                scope.launch {
                    val existing = editorFor
                    if (existing == null) {
                        repository.createHabit(name, section, scheduleType, scheduleData)
                    } else {
                        repository.updateHabit(
                            existing.id,
                            name,
                            section,
                            scheduleType,
                            scheduleData,
                        )
                    }
                    refresh()
                }
            },
            onDelete = editorFor?.let { habit ->
                {
                    showEditor = false
                    scope.launch {
                        repository.archiveHabit(habit.id)
                        refresh()
                    }
                }
            },
        )
    }

    if (showRoutineEditor) {
        RoutineEditorDialog(
            existing = routineFor,
            allHabits = current.sections.flatMap { it.habits },
            onDismiss = { showRoutineEditor = false },
            onSave = { name, habitIds ->
                showRoutineEditor = false
                scope.launch {
                    val existing = routineFor
                    if (existing == null) {
                        repository.createRoutine(name, habitIds)
                    } else {
                        repository.updateRoutine(existing.id, name, habitIds)
                    }
                    refresh()
                }
            },
            onDelete = routineFor?.let { routine ->
                {
                    showRoutineEditor = false
                    scope.launch {
                        repository.deleteRoutine(routine.id)
                        refresh()
                    }
                }
            },
        )
    }
}

@Composable
private fun HabitSectionCard(
    section: HabitSection,
    onToggleHabit: (Long, Boolean) -> Unit,
    onEditHabit: (HabitItem) -> Unit,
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
                        HabitRow(habit, onToggleHabit, onEditHabit)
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
    onEditHabit: (HabitItem) -> Unit,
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
        TextButton(onClick = { onEditHabit(habit) }) { Text("Edit") }
    }
}

@Composable
private fun HabitEditorDialog(
    existing: HabitItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var section by remember { mutableStateOf(existing?.section ?: "morning") }
    var scheduleType by remember { mutableStateOf(existing?.scheduleType ?: "daily") }
    var days by remember { mutableStateOf(HabitSchedule.parseDays(existing?.scheduleData)) }
    var count by remember {
        mutableStateOf(existing?.scheduleData?.toIntOrNull()?.coerceAtLeast(1) ?: 3)
    }

    val scheduleData = when (scheduleType) {
        "weekdays" -> days.sorted().joinToString(",").ifEmpty { null }
        "weekly_count" -> count.toString()
        else -> null
    }
    val canSave = name.isNotBlank() && (scheduleType != "weekdays" || days.isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New habit" else "Edit habit") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                Text("Section", style = MaterialTheme.typography.labelLarge)
                SECTIONS.forEach { choice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { section = choice.key },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = section == choice.key,
                            onClick = { section = choice.key },
                        )
                        Text(choice.label)
                    }
                }
                Text("Schedule", style = MaterialTheme.typography.labelLarge)
                val scheduleChoices = listOf(
                    "daily" to "Daily",
                    "weekdays" to "Specific days",
                    "weekly_count" to "Times per week",
                )
                scheduleChoices.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scheduleType = key },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = scheduleType == key,
                            onClick = { scheduleType = key },
                        )
                        Text(label)
                    }
                }
                if (scheduleType == "weekdays") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SCHEDULE_DAYS.chunked(4).forEach { rowDays ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                rowDays.forEach { (iso, label) ->
                                    val selected = iso in days
                                    TextButton(
                                        onClick = {
                                            days = if (selected) days - iso else days + iso
                                        },
                                    ) {
                                        Text(
                                            label,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (selected) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (scheduleType == "weekly_count") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Times per week", modifier = Modifier.weight(1f))
                        TextButton(onClick = { count = (count - 1).coerceAtLeast(1) }) {
                            Text("−")
                        }
                        Text(count.toString())
                        TextButton(onClick = { count = (count + 1).coerceAtMost(7) }) {
                            Text("+")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onSave(name, section, scheduleType, scheduleData) },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun RoutineEditorDialog(
    existing: RoutineSummary?,
    allHabits: List<HabitItem>,
    onDismiss: () -> Unit,
    onSave: (String, Set<Long>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var selected by remember { mutableStateOf(existing?.habitIds?.toSet() ?: emptySet<Long>()) }
    val canSave = name.isNotBlank() && selected.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New routine" else "Edit routine") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                Text("Habits", style = MaterialTheme.typography.labelLarge)
                if (allHabits.isEmpty()) {
                    Text("Create habits first.")
                }
                allHabits.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (habit.id in selected) {
                                    selected - habit.id
                                } else {
                                    selected + habit.id
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = habit.id in selected, onCheckedChange = null)
                        Column(Modifier.weight(1f)) {
                            Text(habit.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                SECTIONS.firstOrNull { it.key == habit.section }?.label ?: habit.section,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = { onSave(name, selected) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
