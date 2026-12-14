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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benchmon.productivity.domain.ActionItem
import com.benchmon.productivity.domain.ActiveGoalBlock
import com.benchmon.productivity.domain.FreeTimeGoal
import com.benchmon.productivity.domain.HiatusPrompt
import com.benchmon.productivity.domain.TodayModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    model: TodayModel?,
    onToggleAction: (Long, Boolean) -> Unit,
    onHiatusAnswer: suspend (Int, String, Int?) -> String,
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(model.dateLabel, style = MaterialTheme.typography.headlineSmall)
                Text(model.activitySummary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Big 3",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(12.dp))
                Text(model.prioritySplit, style = MaterialTheme.typography.titleMedium)
            }
        }
        items(model.activeGoals, key = { it.id }) { goal ->
            ActiveGoalCard(goal, onToggleAction)
        }
        item {
            FreeTimeAccordion(model.freeTimeGoals, onToggleAction)
        }
        item {
            Text(model.habitsChip, style = MaterialTheme.typography.titleMedium)
        }
        item {
            SelfMessageTile(model.selfMessage)
        }
        model.hiatus?.let { prompt ->
            item {
                HiatusCard(prompt, onHiatusAnswer)
            }
        }
    }
}

private fun priorityFontSize(priority: Int): TextUnit = (14f + priority.coerceIn(0, 10) * 0.8f).sp

private fun typeLabel(type: String): String = when (type) {
    "big" -> "Big"
    "medium" -> "Medium"
    "small" -> "Small"
    "action" -> "Action"
    else -> type
}

private fun priorityWeight(priority: Int): FontWeight = when {
    priority >= 8 -> FontWeight.Bold
    priority >= 5 -> FontWeight.SemiBold
    else -> FontWeight.Medium
}

@Composable
private fun priorityColor(priority: Int): Color =
    if (priority >= 8) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun ActiveGoalCard(
    goal: ActiveGoalBlock,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        typeLabel(goal.type),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    goal.priority.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = priorityFontSize(goal.priority),
                    fontWeight = priorityWeight(goal.priority),
                    color = priorityColor(goal.priority),
                )
            }
            goal.callout?.let { CalloutBanner(it) }
            goal.actions.forEach { action ->
                ActionRow(action, onToggleAction)
            }
        }
    }
}

@Composable
private fun CalloutBanner(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        ),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ActionRow(
    action: ActionItem,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleAction(action.id, !action.checked) }
            .padding(start = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = action.checked, onCheckedChange = null)
        Text(action.title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun FreeTimeAccordion(
    goals: List<FreeTimeGoal>,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Free time",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(if (expanded) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
            }
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                if (goals.isEmpty()) {
                    Text("No free-time goals", style = MaterialTheme.typography.bodyMedium)
                } else {
                    goals.forEach { goal ->
                        Text(goal.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            typeLabel(goal.type),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        goal.callout?.let { CalloutBanner(it) }
                        goal.actions.forEach { action -> ActionRow(action, onToggleAction) }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SelfMessageTile(message: String?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message ?: "Edit me",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun HiatusCard(
    prompt: HiatusPrompt,
    onAnswer: suspend (Int, String, Int?) -> String,
) {
    var message by remember(prompt) { mutableStateOf<String?>(null) }
    var mixMode by remember(prompt) { mutableStateOf(false) }
    var percent by remember(prompt) { mutableFloatStateOf(50f) }
    var submitting by remember(prompt) { mutableStateOf(false) }
    var dismissed by remember(prompt) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (dismissed) return

    fun submit(answer: String, bullshitPercent: Int?) {
        if (submitting) return
        submitting = true
        scope.launch {
            message = onAnswer(prompt.daysAway, answer, bullshitPercent)
            submitting = false
        }
    }

    val current = message
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (current != null) {
                Text(current, style = MaterialTheme.typography.bodyLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { dismissed = true }) { Text("Dismiss") }
                }
            } else {
                Text(
                    "You were away ${prompt.daysAway} days. What happened?",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled = !submitting, onClick = { submit("bullshit", null) }) {
                        Text("Bullshit")
                    }
                    TextButton(enabled = !submitting, onClick = { submit("things_happened", null) }) {
                        Text("Things happened")
                    }
                    TextButton(enabled = !submitting, onClick = { mixMode = true }) {
                        Text("Mix")
                    }
                }
                if (mixMode) {
                    Slider(
                        value = percent,
                        onValueChange = { percent = it },
                        valueRange = 0f..100f,
                    )
                    Text(
                        "${percent.roundToInt()}% bullshit",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        enabled = !submitting,
                        onClick = { submit("mix", percent.roundToInt()) },
                    ) {
                        Text("Log it")
                    }
                }
            }
        }
    }
}
