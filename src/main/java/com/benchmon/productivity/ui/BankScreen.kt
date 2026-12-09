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
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.domain.BankModel
import com.benchmon.productivity.domain.GoalRules
import com.benchmon.productivity.domain.GoalSummary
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

private sealed interface Confirm {
    data class Edit(val goal: GoalSummary, val title: String) : Confirm
    data class Promote(
        val goal: GoalSummary,
        val swapOut: GoalSummary?,
        val actives: List<GoalSummary>,
    ) : Confirm
    data class Demote(val goal: GoalSummary) : Confirm
    data class Achieve(val goal: GoalSummary) : Confirm
    data class Delete(val goal: GoalSummary) : Confirm
}

private data class SwapRequest(
    val goal: GoalSummary,
    val actives: List<GoalSummary>,
)

private data class Rebalance(
    val transition: Confirm,
    val goals: List<GoalSummary>,
)

@Composable
fun BankScreen(repository: GoalRepository, modifier: Modifier = Modifier) {
    var model by remember { mutableStateOf<BankModel?>(null) }
    var prompts by remember { mutableStateOf(BankPrompts("", "", "", "")) }
    var showNewGoal by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var editTarget by remember { mutableStateOf<GoalSummary?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var swapRequest by remember { mutableStateOf<SwapRequest?>(null) }
    var rebalance by remember { mutableStateOf<Rebalance?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        model = repository.loadBank()
    }

    LaunchedEffect(Unit) {
        prompts = BankPrompts(
            done = repository.donePrompt(),
            edit = repository.editPrompt(),
            delete = repository.deletePrompt(),
            demote = repository.demotePrompt(),
        )
        refresh()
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
                editTarget = goal
            },
            onPromote = {
                actionTarget = null
                scope.launch {
                    val actives = repository.loadActive()
                    if (actives.size >= GoalRules.MAX_ACTIVE) {
                        swapRequest = SwapRequest(goal, actives)
                    } else {
                        confirm = Confirm.Promote(goal, swapOut = null, actives = actives)
                    }
                }
            },
            onDemote = {
                actionTarget = null
                confirm = Confirm.Demote(goal)
            },
            onAchieve = {
                actionTarget = null
                confirm = Confirm.Achieve(goal)
            },
            onDelete = {
                actionTarget = null
                confirm = Confirm.Delete(goal)
            },
            onDismiss = { actionTarget = null },
        )
    }

    swapRequest?.let { request ->
        SwapDialog(
            target = request.goal,
            actives = request.actives,
            onChoose = { chosen ->
                swapRequest = null
                confirm = Confirm.Promote(request.goal, swapOut = chosen, actives = request.actives)
            },
            onDismiss = { swapRequest = null },
        )
    }

    editTarget?.let { goal ->
        EditGoalDialog(
            goal = goal,
            onDismiss = { editTarget = null },
            onSave = { title ->
                editTarget = null
                confirm = Confirm.Edit(goal, title)
            },
        )
    }

    confirm?.let { current ->
        when (current) {
            is Confirm.Edit -> ConfirmDialog(
                title = "Save changes?",
                body = prompts.edit,
                confirmLabel = "Save",
                onConfirm = {
                    confirm = null
                    scope.launch {
                        repository.updateTitle(current.goal.id, current.title)
                        refresh()
                    }
                },
                onDismiss = { confirm = null },
            )

            is Confirm.Achieve -> ConfirmDialog(
                title = "Don't bullshit yourself",
                body = prompts.done,
                confirmLabel = "Mark achieved",
                onConfirm = {
                    confirm = null
                    scope.launch {
                        val remaining = if (current.goal.status == "active") {
                            repository.loadActive().filter { it.id != current.goal.id }
                        } else {
                            emptyList()
                        }
                        if (current.goal.status == "active" && remaining.isNotEmpty()) {
                            rebalance = Rebalance(current, remaining)
                        } else {
                            repository.markAchieved(current.goal.id)
                            refresh()
                        }
                    }
                },
                onDismiss = { confirm = null },
            )

            is Confirm.Delete -> ConfirmDialog(
                title = "Delete goal?",
                body = prompts.delete,
                confirmLabel = "Delete",
                onConfirm = {
                    confirm = null
                    scope.launch {
                        val remaining = if (current.goal.status == "active") {
                            repository.loadActive().filter { it.id != current.goal.id }
                        } else {
                            emptyList()
                        }
                        if (current.goal.status == "active" && remaining.isNotEmpty()) {
                            rebalance = Rebalance(current, remaining)
                        } else {
                            repository.deleteGoal(current.goal.id)
                            refresh()
                        }
                    }
                },
                onDismiss = { confirm = null },
            )

            is Confirm.Promote -> ConfirmDialog(
                title = "Promote to Big 3?",
                body = "Add \"${current.goal.title}\" to the Big 3? You'll set the priorities next." +
                    if (current.swapOut != null) "\n\n\"${current.swapOut.title}\" will move back to the Bank." else "",
                confirmLabel = "Promote",
                onConfirm = {
                    confirm = null
                    rebalance = Rebalance(current, current.actives.filter { it.id != current.swapOut?.id } + current.goal)
                },
                onDismiss = { confirm = null },
            )

            is Confirm.Demote -> ConfirmDialog(
                title = "Demote from Big 3?",
                body = prompts.demote,
                confirmLabel = "Demote",
                onConfirm = {
                    confirm = null
                    scope.launch {
                        val remaining = repository.loadActive().filter { it.id != current.goal.id }
                        if (remaining.isEmpty()) {
                            repository.demote(current.goal.id)
                            refresh()
                        } else {
                            rebalance = Rebalance(current, remaining)
                        }
                    }
                },
                onDismiss = { confirm = null },
            )
        }
    }

    rebalance?.let { request ->
        PriorityEditorDialog(
            goals = request.goals,
            onDismiss = { rebalance = null },
            onSave = { priorities ->
                val transition = request.transition
                rebalance = null
                scope.launch {
                    when (transition) {
                        is Confirm.Achieve -> repository.markAchieved(transition.goal.id, priorities)
                        is Confirm.Delete -> repository.deleteGoal(transition.goal.id, priorities)
                        is Confirm.Promote -> repository.promote(transition.goal.id, priorities, transition.swapOut?.id)
                        is Confirm.Demote -> repository.demote(transition.goal.id, priorities)
                        else -> Unit
                    }
                    refresh()
                }
            },
        )
    }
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
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("Manage", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun GoalActionsDialog(
    goal: GoalSummary,
    onEdit: () -> Unit,
    onPromote: () -> Unit,
    onDemote: () -> Unit,
    onAchieve: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(goal.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onEdit) { Text("Edit") }
                if (goal.type != "action") {
                    TextButton(onClick = onAchieve) { Text("Mark achieved") }
                }
                if (goal.type in setOf("medium", "small") && (goal.status == "bank" || goal.status == "free_time")) {
                    TextButton(onClick = onPromote) { Text("Promote to Big 3") }
                }
                if (goal.status == "active") {
                    TextButton(onClick = onDemote) { Text("Demote to Bank") }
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
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var title by remember { mutableStateOf(goal.title) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit goal") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onSave(title) }) {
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
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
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
                    if (parents.isEmpty()) {
                        Text(
                            "No eligible parents",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
)
}

@Composable
private fun SwapDialog(
    target: GoalSummary,
    actives: List<GoalSummary>,
    onChoose: (GoalSummary?) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by remember { mutableStateOf<GoalSummary?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Big 3 is full") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    "\"${target.title}\" needs a slot. Choose one active goal to send back to the Bank.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                actives.forEach { active ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = chosen?.id == active.id,
                            onClick = { chosen = active },
                        )
                        Text(active.title, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosen != null,
                onClick = {
                    onChoose(chosen)
                    onDismiss()
                },
            ) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onDismiss) {
                Text("Cancel")
            }
        },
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
                            repository.createGoal(title, type, parentId)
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
private fun PriorityEditorDialog(
    goals: List<GoalSummary>,
    onDismiss: () -> Unit,
    onSave: (Map<Long, Int>) -> Unit,
) {
    val values = remember {
        mutableStateMapOf<Long, Int>().apply {
            goals.forEach { goal ->
                put(goal.id, if (goals.size == 1) 10 else (goal.priority ?: 0).coerceIn(0, 10))
            }
        }
    }
    val sum = values.values.sum()
    val valid = values.size == goals.size && sum == 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rebalance priorities") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Active priorities must sum to 10.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                goals.forEach { goal ->
                    val value = values[goal.id] ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            goal.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { values[goal.id] = (value - 1).coerceAtLeast(0) }) {
                            Text("-")
                        }
                        Text("$value")
                        TextButton(onClick = { values[goal.id] = (value + 1).coerceAtMost(10) }) {
                            Text("+")
                        }
                    }
                }
                Text(
                    "Sum: $sum / 10",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (valid) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(values.toMap()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
