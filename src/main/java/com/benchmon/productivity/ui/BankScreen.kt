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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.domain.BankModel
import com.benchmon.productivity.domain.GoalRules
import com.benchmon.productivity.domain.GoalSummary
import java.time.LocalDate
import kotlinx.coroutines.launch

private val GOAL_TYPES = listOf("big", "medium", "small", "action")

private fun typeLabel(type: String): String = when (type) {
    "big" -> "Big"
    "medium" -> "Medium"
    "small" -> "Small"
    "action" -> "Action"
    else -> type
}

private data class BankPrompts(
    val done: String,
    val edit: String,
    val delete: String,
    val demote: String,
)

private data class PriorityRequest(
    val goals: List<GoalSummary>,
    val initial: Map<Long, Int>,
    val onConfirm: suspend (Map<Long, Int>) -> String?,
)

private data class EditDraft(
    val goal: GoalSummary,
    val title: String,
    val reward: String,
    val windowStart: LocalDate?,
    val windowEnd: LocalDate?,
)

@Composable
fun BankScreen(repository: GoalRepository, modifier: Modifier = Modifier) {
    var model by remember { mutableStateOf<BankModel?>(null) }
    var prompts by remember { mutableStateOf(BankPrompts("", "", "", "")) }
    var showNewGoal by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var editTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var editReward by remember { mutableStateOf("") }
    var editConfirm by remember { mutableStateOf<EditDraft?>(null) }
    var achieveTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var promoteTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var demoteTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var swapTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var priorityRequest by remember { mutableStateOf<PriorityRequest?>(null) }
    var firedReward by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        model = repository.loadBank()
        prompts = BankPrompts(
            done = repository.donePrompt(),
            edit = repository.editPrompt(),
            delete = repository.deletePrompt(),
            demote = repository.demotePrompt(),
        )
    }

    LaunchedEffect(Unit) { refresh() }

    val active = model?.active.orEmpty()

    fun startAchieve(goal: GoalSummary) {
        val remaining = active.filter { it.id != goal.id }
        if (goal.status != "active" || remaining.isEmpty()) {
            scope.launch {
                val reward = repository.markAchieved(goal.id)
                refresh()
                if (reward != null) firedReward = reward
            }
        } else {
            priorityRequest = PriorityRequest(
                goals = remaining,
                initial = remaining.associate { it.id to (it.priority ?: 0) },
            ) { priorities -> repository.markAchieved(goal.id, priorities) }
        }
    }

    fun startDelete(goal: GoalSummary) {
        val remaining = active.filter { it.id != goal.id }
        if (goal.status != "active" || remaining.isEmpty()) {
            scope.launch { repository.deleteGoal(goal.id); refresh() }
        } else {
            priorityRequest = PriorityRequest(
                goals = remaining,
                initial = remaining.associate { it.id to (it.priority ?: 0) },
            ) { priorities ->
                repository.deleteGoal(goal.id, priorities)
                null
            }
        }
    }

    fun startDemote(goal: GoalSummary) {
        val remaining = active.filter { it.id != goal.id }
        if (remaining.isEmpty()) {
            scope.launch { repository.demote(goal.id, emptyMap()); refresh() }
        } else {
            priorityRequest = PriorityRequest(
                goals = remaining,
                initial = remaining.associate { it.id to (it.priority ?: 0) },
            ) { priorities ->
                repository.demote(goal.id, priorities)
                null
            }
        }
    }

    fun startPromote(goal: GoalSummary, demote: GoalSummary?) {
        val demoteId = demote?.id
        val after = active.filter { it.id != demoteId } + goal
        priorityRequest = PriorityRequest(
            goals = after,
            initial = GoalRules.seedPromotionPriorities(after, goal.id),
        ) { priorities ->
            repository.promote(goal.id, priorities, demoteId)
            null
        }
    }

    BankContent(
        model = model,
        onNewGoal = { showNewGoal = true },
        onOpenGoal = { actionTarget = it },
        modifier = modifier,
    )

    if (showNewGoal) {
        NewGoalDialog(
            repository = repository,
            onDismiss = { showNewGoal = false },
            onCreated = {
                showNewGoal = false
                scope.launch { refresh() }
            },
        )
    }

    actionTarget?.let { goal ->
        GoalActionsDialog(
            goal = goal,
            onEdit = {
                actionTarget = null
                scope.launch {
                    editReward = repository.rewardFor(goal.id).orEmpty()
                    editTarget = goal
                }
            },
            onAchieve = {
                actionTarget = null
                achieveTarget = goal
            },
            onDelete = {
                actionTarget = null
                deleteTarget = goal
            },
            onPromote = {
                actionTarget = null
                promoteTarget = goal
            },
            onDemote = {
                actionTarget = null
                demoteTarget = goal
            },
            onSetFreeTime = {
                actionTarget = null
                scope.launch { repository.setFreeTime(goal.id); refresh() }
            },
            onSetBank = {
                actionTarget = null
                scope.launch { repository.setBank(goal.id); refresh() }
            },
            onDismiss = { actionTarget = null },
        )
    }

    editTarget?.let { goal ->
        EditGoalDialog(
            goal = goal,
            initialReward = editReward,
            onDismiss = { editTarget = null },
            onSave = { title, reward, windowStart, windowEnd ->
                editTarget = null
                editConfirm = EditDraft(goal, title, reward, windowStart, windowEnd)
            },
        )
    }

    editConfirm?.let { draft ->
        ConfirmDialog(
            title = "Save changes?",
            message = prompts.edit,
            confirmLabel = "Save",
            onConfirm = {
                editConfirm = null
                scope.launch {
                    repository.updateGoalTitle(draft.goal.id, draft.title)
                    repository.setReward(draft.goal.id, draft.reward)
                    repository.updateGoalWindow(draft.goal.id, draft.windowStart, draft.windowEnd)
                    refresh()
                }
            },
            onDismiss = { editConfirm = null },
        )
    }

    achieveTarget?.let { goal ->
        ConfirmDialog(
            title = "Mark achieved?",
            message = prompts.done,
            confirmLabel = "Mark achieved",
            onConfirm = {
                achieveTarget = null
                startAchieve(goal)
            },
            onDismiss = { achieveTarget = null },
        )
    }

    deleteTarget?.let { goal ->
        ConfirmDialog(
            title = "Delete goal?",
            message = prompts.delete,
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                startDelete(goal)
            },
            onDismiss = { deleteTarget = null },
        )
    }

    promoteTarget?.let { goal ->
        ConfirmDialog(
            title = "Promote to Big 3?",
            message = "This goal becomes one of your active priorities.",
            confirmLabel = "Promote",
            onConfirm = {
                promoteTarget = null
                if (active.size >= GoalRules.MAX_ACTIVE) {
                    swapTarget = goal
                } else {
                    startPromote(goal, demote = null)
                }
            },
            onDismiss = { promoteTarget = null },
        )
    }

    demoteTarget?.let { goal ->
        ConfirmDialog(
            title = "Remove from Big 3?",
            message = prompts.demote,
            confirmLabel = "Remove",
            onConfirm = {
                demoteTarget = null
                startDemote(goal)
            },
            onDismiss = { demoteTarget = null },
        )
    }

    swapTarget?.let { goal ->
        SwapDialog(
            activeGoals = active,
            onDismiss = { swapTarget = null },
            onChoose = { demoted ->
                swapTarget = null
                startPromote(goal, demoted)
            },
        )
    }

    priorityRequest?.let { request ->
        PriorityEditorDialog(
            goals = request.goals,
            initial = request.initial,
            onDismiss = { priorityRequest = null },
            onSave = { priorities ->
                priorityRequest = null
                scope.launch {
                    val reward = request.onConfirm(priorities)
                    refresh()
                    if (reward != null) firedReward = reward
                }
            },
        )
    }

    firedReward?.let { reward ->
        AlertDialog(
            onDismissRequest = { firedReward = null },
            title = { Text("Reward") },
            text = { Text(reward) },
            confirmButton = {
                TextButton(onClick = { firedReward = null }) { Text("Nice") }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun GoalRow(goal: GoalSummary, onOpen: (GoalSummary) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(goal) },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    buildString {
                        append(typeLabel(goal.type))
                        append(" · ")
                        append(goal.status)
                        if (goal.parentTitle != null) {
                            append(" · under ")
                            append(goal.parentTitle)
                        }
                        if (goal.timeWindowStart != null && goal.timeWindowEnd != null) {
                            append(" · window ")
                            append(goal.timeWindowStart)
                            append(" → ")
                            append(goal.timeWindowEnd)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                goal.reward?.let { reward ->
                    Text(
                        "Reward: $reward",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text("Manage", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun GoalActionsDialog(
    goal: GoalSummary,
    onEdit: () -> Unit,
    onAchieve: () -> Unit,
    onDelete: () -> Unit,
    onPromote: () -> Unit,
    onDemote: () -> Unit,
    onSetFreeTime: () -> Unit,
    onSetBank: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(goal.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${typeLabel(goal.type)} · ${goal.status}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (goal.parentTitle != null) {
                    Text(
                        "Parent: ${goal.parentTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                goal.reward?.let { reward ->
                    Text(
                        "Reward: $reward",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onEdit) { Text("Edit") }
                if (goal.type == "medium" || goal.type == "small") {
                    when (goal.status) {
                        "active" -> TextButton(onClick = onDemote) { Text("Remove from Big 3") }
                        "bank", "free_time" ->
                            TextButton(onClick = onPromote) { Text("Promote to Big 3") }
                        else -> Unit
                    }
                    if (goal.status == "bank") {
                        TextButton(onClick = onSetFreeTime) { Text("Move to Free time") }
                    }
                    if (goal.status == "free_time") {
                        TextButton(onClick = onSetBank) { Text("Move to Bank") }
                    }
                }
                if (goal.type != "action") {
                    TextButton(onClick = onAchieve) { Text("Mark achieved") }
                }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun EditGoalDialog(
    goal: GoalSummary,
    initialReward: String,
    onDismiss: () -> Unit,
    onSave: (String, String, LocalDate?, LocalDate?) -> Unit,
) {
    var title by remember { mutableStateOf(goal.title) }
    var reward by remember { mutableStateOf(initialReward) }
    var startText by remember { mutableStateOf(goal.timeWindowStart?.toString().orEmpty()) }
    var endText by remember { mutableStateOf(goal.timeWindowEnd?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parseDate(text: String): LocalDate? = text.trim()
        .takeIf { it.isNotEmpty() }
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = reward,
                    onValueChange = { reward = it },
                    label = { Text("Reward (optional)") },
                )
                Text("Time window (optional)", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("Start date (YYYY-MM-DD)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text("End date (YYYY-MM-DD)") },
                    singleLine = true,
                )
                error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val start = parseDate(startText)
                    val end = parseDate(endText)
                    when {
                        startText.isNotBlank() && start == null ->
                            error = "Start date must be YYYY-MM-DD"
                        endText.isNotBlank() && end == null ->
                            error = "End date must be YYYY-MM-DD"
                        (start == null) != (end == null) ->
                            error = "Set both dates, or clear both"
                        start != null && end != null && end.isBefore(start) ->
                            error = "End date must be on or after the start date"
                        else -> {
                            error = null
                            onSave(title, reward, start, end)
                        }
                    }
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SwapDialog(
    activeGoals: List<GoalSummary>,
    onDismiss: () -> Unit,
    onChoose: (GoalSummary) -> Unit,
) {
    var selected by remember { mutableStateOf<Long?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Big 3 is full") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Choose an active goal to move back to the Bank:")
                activeGoals.forEach { goal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = goal.id },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == goal.id,
                            onClick = { selected = goal.id },
                        )
                        Column {
                            Text(goal.title)
                            Text(
                                "Priority ${goal.priority ?: 0}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected != null,
                onClick = {
                    activeGoals.firstOrNull { it.id == selected }?.let(onChoose)
                },
            ) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PriorityEditorDialog(
    goals: List<GoalSummary>,
    initial: Map<Long, Int>,
    onDismiss: () -> Unit,
    onSave: (Map<Long, Int>) -> Unit,
) {
    val values = remember(goals) {
        mutableStateMapOf<Long, Int>().apply {
            goals.forEach { put(it.id, (initial[it.id] ?: 0).coerceIn(0, 10)) }
        }
    }
    val sum = goals.sumOf { values[it.id] ?: 0 }
    val valid = sum == 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set priorities") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                goals.forEach { goal ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(goal.title, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                values[goal.id] = ((values[goal.id] ?: 0) - 1).coerceAtLeast(0)
                            },
                        ) { Text("−") }
                        Text(
                            (values[goal.id] ?: 0).toString(),
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center,
                        )
                        TextButton(
                            onClick = {
                                values[goal.id] = ((values[goal.id] ?: 0) + 1).coerceAtMost(10)
                            },
                        ) { Text("+") }
                    }
                }
                Text(
                    if (valid) "Total: 10" else "Total: $sum (must equal 10)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (valid) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(goals.associate { it.id to (values[it.id] ?: 0) })
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun NewGoalDialog(
    repository: GoalRepository,
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("medium") }
    var parents by remember { mutableStateOf<List<GoalSummary>>(emptyList()) }
    var parentId by remember { mutableStateOf<Long?>(null) }
    var reward by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(type) {
        parents = repository.eligibleParents(type)
        if (parents.none { it.id == parentId }) {
            parentId = null
        }
    }

    val parentType = parents.firstOrNull { it.id == parentId }?.type
    val canCreate = title.isNotBlank() && GoalRules.isValidParent(type, parentType)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = reward,
                    onValueChange = { reward = it },
                    label = { Text("Reward (optional)") },
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                GOAL_TYPES.forEach { candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { type = candidate },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = type == candidate,
                            onClick = { type = candidate },
                        )
                        Text(typeLabel(candidate))
                    }
                }
                if (type != "big") {
                    Text(
                        if (type == "action") "Parent (required)" else "Parent",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        when (type) {
                            "action" -> "Actions sit under a Medium or Small goal."
                            "small" -> "Small goals sit under a Medium goal, or standalone."
                            "medium" -> "Medium goals sit under a Big goal, or standalone."
                            else -> ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (parents.isEmpty()) {
                        Text(
                            "No eligible parents",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (type != "action") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { parentId = null },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = parentId == null,
                                onClick = { parentId = null },
                            )
                            Text("None")
                        }
                    }
                    parents.forEach { parent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { parentId = parent.id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = parentId == parent.id,
                                onClick = { parentId = parent.id },
                            )
                            Column {
                                Text(parent.title)
                                Text(
                                    typeLabel(parent.type),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canCreate,
                onClick = {
                    scope.launch {
                        try {
                            repository.createGoal(title, type, parentId, reward)
                            onCreated()
                        } catch (throwable: Throwable) {
                            error = throwable.message ?: "Could not create goal"
                        }
                    }
                },
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun BankContent(
    model: BankModel?,
    onNewGoal: () -> Unit,
    onOpenGoal: (GoalSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Goals",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onNewGoal) { Text("New goal") }
            }
        }
        item { SectionHeader("Active (Big 3)") }
        if (current.active.isEmpty()) {
            item { Text("No active goals", style = MaterialTheme.typography.bodyMedium) }
        }
        items(current.active, key = { it.id }) { goal ->
            GoalRow(goal, onOpenGoal)
        }
        item { SectionHeader("Bank") }
        if (current.bank.isEmpty()) {
            item { Text("No bank goals", style = MaterialTheme.typography.bodyMedium) }
        }
        items(current.bank, key = { it.id }) { goal ->
            GoalRow(goal, onOpenGoal)
        }
        item { SectionHeader("Free time") }
        if (current.freeTime.isEmpty()) {
            item { Text("No free-time goals", style = MaterialTheme.typography.bodyMedium) }
        }
        items(current.freeTime, key = { it.id }) { goal ->
            GoalRow(goal, onOpenGoal)
        }
    }
}
