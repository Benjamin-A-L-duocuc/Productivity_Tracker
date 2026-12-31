package com.benchmon.productivity.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benchmon.productivity.domain.ActionItem
import com.benchmon.productivity.domain.ActiveGoalBlock
import com.benchmon.productivity.domain.FreeTimeGoal
import com.benchmon.productivity.domain.HeatmapModel
import com.benchmon.productivity.domain.HiatusPrompt
import com.benchmon.productivity.domain.SubGoalBlock
import com.benchmon.productivity.domain.TodayModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    model: TodayModel?,
    heatmap: HeatmapModel? = null,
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
        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TodayHeader(model)
        }
        heatmap?.let { history ->
            item {
                HeatmapCard(
                    title = "Action history",
                    subtitle = "Last 52 weeks · shade by % of actions done",
                    model = history,
                    unitLabel = "actions",
                )
            }
        }
        item {
            BigThreeCard(model.activeGoals, model.prioritySplit, onToggleAction)
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                HabitsPill(model.habitsChip)
            }
        }
        item {
            NarrowSection {
                FreeTimeAccordion(model.freeTimeGoals, onToggleAction)
            }
        }
        item {
            NarrowSection {
                SelfMessageTile(model.selfMessage)
            }
        }
        model.hiatus?.let { prompt ->
            item {
                NarrowSection {
                    HiatusCard(prompt, onHiatusAnswer)
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(model: TodayModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                model.dateLabel,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                model.activitySummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BigThreeCard(
    goals: List<ActiveGoalBlock>,
    prioritySplit: String,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Big 3",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "Today's focus · priorities $prioritySplit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "3",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiary,
                    )
                }
            }

            if (goals.isEmpty()) {
                Text(
                    "No active goals yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp),
                )
            } else {
                goals.forEachIndexed { index, goal ->
                    GoalFocusBlock(goal, onToggleAction)
                    if (index < goals.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 26.dp, end = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalFocusBlock(
    goal: ActiveGoalBlock,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .width(priorityBarWidth(goal.priority))
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = priorityAlpha(goal.priority))),
        )
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    goal.parentTitle?.let { parent ->
                        Text(
                            "Under $parent",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = priorityTitleSize(goal.priority),
                    )
                    Text(
                        goalMeta(goal.type, "active"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PriorityBadge(goal.priority)
            }
            goal.callout?.let { CalloutBanner(it) }
            goal.reward?.let { RewardLine(it) }
            goal.actions.forEach { action ->
                ActionRow(action, onToggleAction)
            }
            if (goal.subGoals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    goal.subGoals.forEach { subGoal ->
                        SubGoalRow(
                            goal = subGoal,
                            onToggleAction = onToggleAction,
                            depth = 0,
                            compact = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: Int) {
    val value = priority.coerceIn(0, 10)
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f + value * 0.045f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = (16f + value * 0.5f).sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                "/10",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.65f),
            )
        }
    }
}

private fun priorityBarWidth(priority: Int): Dp =
    (4f + priority.coerceIn(0, 10) * 1.2f).dp

private fun priorityAlpha(priority: Int): Float =
    0.35f + priority.coerceIn(0, 10) * 0.065f

private fun priorityTitleSize(priority: Int) =
    (16f + priority.coerceIn(0, 10) * 0.4f).sp

private fun typeLabel(type: String): String = when (type) {
    "big" -> "Big"
    "medium" -> "Medium"
    "small" -> "Small"
    "action" -> "Action"
    else -> type
}

private fun goalMeta(type: String, status: String): String {
    val statusLabel = when (status) {
        "active" -> "Big 3"
        "free_time" -> "Free time"
        "bank" -> "Bank"
        "achieved" -> "Achieved"
        "archived" -> "Archived"
        else -> status
    }
    return "${typeLabel(type)} · $statusLabel"
}

@Composable
private fun SubGoalRow(
    goal: SubGoalBlock,
    onToggleAction: (Long, Boolean) -> Unit,
    depth: Int,
    compact: Boolean,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 12).dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        goal.title,
                        style = if (compact) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        goalMeta(goal.type, goal.status),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                goal.priority?.let { CompactPriorityBadge(it) }
            }
            goal.callout?.let { CalloutBanner(it) }
            goal.reward?.let { RewardLine(it) }
            goal.subGoals.forEach { nested ->
                SubGoalRow(nested, onToggleAction, depth + 1, compact)
            }
            goal.actions.forEach { action ->
                if (compact) {
                    CompactActionRow(action, onToggleAction)
                } else {
                    ActionRow(action, onToggleAction)
                }
            }
        }
    }
}

@Composable
private fun HabitsPill(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun NarrowSection(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth(0.9f)) {
            content()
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
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun RewardLine(reward: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            "Reward: $reward",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
            .clickable { onToggleAction(action.id, !action.checked) },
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
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Free time",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        if (goals.isEmpty()) {
                            "Nothing queued · bank it or rest"
                        } else {
                            "${goals.size} goal(s) · extra focus"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                }
                Text(
                    if (expanded) "Hide" else "Show",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        goals.size.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiary,
                    )
                }
            }
            if (expanded) {
                if (goals.isEmpty()) {
                    Text(
                        "No free-time goals",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                } else {
                    goals.forEachIndexed { index, goal ->
                        FreeTimeGoalBlock(goal, onToggleAction)
                        if (index < goals.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 22.dp, end = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeTimeGoalBlock(
    goal: FreeTimeGoal,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(compactPriorityBarWidth(goal.priority ?: 0))
                .fillMaxHeight()
                .clip(RoundedCornerShape(5.dp))
                .background(
                    MaterialTheme.colorScheme.tertiary.copy(alpha = priorityAlpha(goal.priority ?: 0)),
                ),
        )
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    goal.parentTitle?.let { parent ->
                        Text(
                            "Under $parent",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        goal.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontSize = goal.priority?.let { compactPriorityTitleSize(it) } ?: 15.sp,
                    )
                    Text(
                        goalMeta(goal.type, "free_time"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                goal.priority?.let { CompactPriorityBadge(it) }
            }
            goal.callout?.let { CalloutBanner(it) }
            goal.reward?.let { RewardLine(it) }
            goal.actions.forEach { action ->
                CompactActionRow(action, onToggleAction)
            }
            if (goal.subGoals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    goal.subGoals.forEach { subGoal ->
                        SubGoalRow(
                            goal = subGoal,
                            onToggleAction = onToggleAction,
                            depth = 0,
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPriorityBadge(priority: Int) {
    val value = priority.coerceIn(0, 10)
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f + value * 0.045f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontSize = (13f + value * 0.4f).sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                "/10",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun CompactActionRow(
    action: ActionItem,
    onToggleAction: (Long, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleAction(action.id, !action.checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = action.checked, onCheckedChange = null)
        Text(action.title, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun compactPriorityBarWidth(priority: Int): Dp =
    (3f + priority.coerceIn(0, 10) * 0.9f).dp

private fun compactPriorityTitleSize(priority: Int) =
    (14f + priority.coerceIn(0, 10) * 0.3f).sp

@Composable
private fun SelfMessageTile(message: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Text(
            text = message ?: "Edit me",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
