package com.benchmon.productivity.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.GateRepository
import com.benchmon.productivity.domain.GateEditorOptions
import com.benchmon.productivity.domain.GateRuleEdit
import com.benchmon.productivity.domain.GateRuleSummary
import com.benchmon.productivity.domain.GateSourceOption
import com.benchmon.productivity.gate.GateAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledApp(val packageName: String, val label: String)

@Composable
fun GateSettingsSection(repository: GateRepository, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rules by remember { mutableStateOf<List<GateRuleSummary>?>(null) }
    var serviceEnabled by remember { mutableStateOf(false) }
    var overlayAllowed by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GateRuleEdit?>(null) }
    var options by remember { mutableStateOf<GateEditorOptions?>(null) }
    var editorError by remember { mutableStateOf<String?>(null) }
    var bypassMinutes by remember { mutableStateOf<Int?>(null) }
    var bypassAttempts by remember { mutableStateOf<Int?>(null) }
    var showBypassDialog by remember { mutableStateOf(false) }

    suspend fun refresh() {
        rules = repository.loadRuleSummaries()
        bypassMinutes = repository.bypassDurationMinutes()
        bypassAttempts = repository.bypassMaxPerDay()
    }

    fun refreshStatus() {
        serviceEnabled = isAccessibilityEnabled(context)
        overlayAllowed = Settings.canDrawOverlays(context)
    }

    LaunchedEffect(Unit) {
        refresh()
        refreshStatus()
    }

    LaunchedEffect(editing) {
        if (editing != null) {
            options = repository.editorOptions()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Gate rules",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Apps that wait for habits, routines, or actions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = { showAppPicker = true }) { Text("Add app") }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (serviceEnabled) "Gate service: on" else "Gate service: off",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    if (overlayAllowed) "Overlay permission: allowed" else "Overlay permission: not allowed",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                    ) { Text("Accessibility settings") }
                    TextButton(
                        onClick = {
                            val uri = Uri.parse("package:${context.packageName}")
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri),
                            )
                        },
                    ) { Text("Overlay permission") }
                }
                TextButton(onClick = { refreshStatus() }) { Text("Refresh status") }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Emergency bypass", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "5 taps unlock the app for " +
                            "${bypassMinutes ?: GateRepository.DEFAULT_BYPASS_DURATION_MINUTES} minutes. " +
                            "${bypassAttempts ?: GateRepository.DEFAULT_BYPASS_MAX_PER_DAY} " +
                            "attempt(s) per day across all apps.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showBypassDialog = true }) { Text("Change") }
            }
        }

        val list = rules
        when {
            list == null -> CircularProgressIndicator()
            list.isEmpty() -> Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No gate rules yet. Add an app to make it wait for a requirement.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            else -> list.forEach { rule ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.appLabel, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                rule.appPackage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${rule.requirementCount} requirement(s)" + scheduleSuffix(rule),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    repository.setEnabled(rule.id, enabled)
                                    refresh()
                                }
                            },
                        )
                        TextButton(
                            onClick = {
                                scope.launch {
                                    editorError = null
                                    editing = repository.loadRuleEdit(rule.id)
                                }
                            },
                        ) { Text("Edit") }
                    }
                }
            }
        }
    }

    if (showBypassDialog) {
        BypassSettingsDialog(
            currentMinutes = bypassMinutes ?: GateRepository.DEFAULT_BYPASS_DURATION_MINUTES,
            currentAttempts = bypassAttempts ?: GateRepository.DEFAULT_BYPASS_MAX_PER_DAY,
            onDismiss = { showBypassDialog = false },
            onSave = { minutes, attempts ->
                showBypassDialog = false
                scope.launch {
                    repository.setBypassDurationMinutes(minutes)
                    repository.setBypassMaxPerDay(attempts)
                    refresh()
                }
            },
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            context = context,
            excludedPackages = rules?.map { it.appPackage }?.toSet().orEmpty(),
            onDismiss = { showAppPicker = false },
            onPick = { app ->
                showAppPicker = false
                editorError = null
                editing = GateRuleEdit(
                    id = 0,
                    appPackage = app.packageName,
                    appLabel = app.label,
                    enabled = true,
                    unlockUntil = null,
                    relockAt = null,
                    requirements = emptyList(),
                )
            },
        )
    }

    editing?.let { edit ->
        RuleEditorDialog(
            edit = edit,
            options = options,
            error = editorError,
            onDismiss = { editing = null },
            onSave = { enabled, unlockUntil, relockAt, requirements ->
                scope.launch {
                    try {
                        if (edit.id == 0L) {
                            repository.createRule(
                                appPackage = edit.appPackage,
                                appLabel = edit.appLabel,
                                requirements = requirements,
                                enabled = enabled,
                                unlockUntil = unlockUntil,
                                relockAt = relockAt,
                            )
                        } else {
                            repository.updateRule(
                                ruleId = edit.id,
                                enabled = enabled,
                                unlockUntil = unlockUntil,
                                relockAt = relockAt,
                                requirements = requirements,
                            )
                        }
                        editorError = null
                        editing = null
                        refresh()
                    } catch (throwable: Throwable) {
                        editorError = throwable.message ?: "Could not save the rule"
                    }
                }
            },
            onDelete = if (edit.id == 0L) {
                null
            } else {
                {
                    scope.launch {
                        repository.deleteRule(edit.id)
                        editing = null
                        refresh()
                    }
                }
            },
        )
    }
}

@Composable
private fun BypassSettingsDialog(
    currentMinutes: Int,
    currentAttempts: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
) {
    var minutesText by remember { mutableStateOf(currentMinutes.toString()) }
    var attemptsText by remember { mutableStateOf(currentAttempts.toString()) }
    val minutes = minutesText.trim().toIntOrNull()
    val attempts = attemptsText.trim().toIntOrNull()
    val valid = minutes != null &&
        minutes in GateRepository.MIN_BYPASS_DURATION_MINUTES..GateRepository.MAX_BYPASS_DURATION_MINUTES &&
        attempts != null &&
        attempts in GateRepository.MIN_BYPASS_MAX_PER_DAY..GateRepository.MAX_BYPASS_MAX_PER_DAY

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emergency bypass") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { value -> minutesText = value.filter { it.isDigit() } },
                    label = { Text("Unlocked minutes") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            "${GateRepository.MIN_BYPASS_DURATION_MINUTES}-" +
                                "${GateRepository.MAX_BYPASS_DURATION_MINUTES} minutes",
                        )
                    },
                )
                OutlinedTextField(
                    value = attemptsText,
                    onValueChange = { value -> attemptsText = value.filter { it.isDigit() } },
                    label = { Text("Attempts per day") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            "Shared across all gated apps. " +
                                "${GateRepository.MIN_BYPASS_MAX_PER_DAY}-" +
                                "${GateRepository.MAX_BYPASS_MAX_PER_DAY} per day.",
                        )
                    },
                )
                Text(
                    "The gate stays unlocked for this long after a 5-tap emergency bypass, " +
                        "then re-locks. Each bypass uses one attempt, and the overlay shows " +
                        "how many attempts are left today.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (minutes != null && attempts != null) onSave(minutes, attempts)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun scheduleSuffix(rule: GateRuleSummary): String {
    val parts = mutableListOf<String>()
    rule.unlockUntil?.let { parts += "until $it" }
    rule.relockAt?.let { parts += "relock $it" }
    return if (parts.isEmpty()) "" else " · " + parts.joinToString(", ")
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    val full = "${context.packageName}/${GateAccessibilityService::class.java.name}"
    val short = "${context.packageName}/.gate.GateAccessibilityService"
    return enabled.contains(full) || enabled.contains(short)
}

@Composable
private fun AppPickerDialog(
    context: Context,
    excludedPackages: Set<String>,
    onDismiss: () -> Unit,
    onPick: (InstalledApp) -> Unit,
) {
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            loadLauncherApps(context, excludedPackages)
        }
    }

    val filtered = apps?.filter {
        query.isBlank() ||
            it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose an app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search") },
                    singleLine = true,
                )
                val list = filtered
                when {
                    list == null -> Spacer(Modifier.heightIn(min = 64.dp))
                    list.isEmpty() -> Text("No other launchable apps found.")
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(list, key = { it.packageName }) { app ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(app) }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun loadLauncherApps(
    context: Context,
    excludedPackages: Set<String>,
): List<InstalledApp> {
    val manager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = manager.queryIntentActivities(intent, 0)
    return resolved
        .mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            if (packageName == context.packageName || packageName in excludedPackages) {
                return@mapNotNull null
            }
            InstalledApp(packageName, info.loadLabel(manager).toString())
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

@Composable
private fun RuleEditorDialog(
    edit: GateRuleEdit,
    options: GateEditorOptions?,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (Boolean, String?, String?, List<GateSourceOption>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var enabled by remember { mutableStateOf(edit.enabled) }
    var unlockUntil by remember { mutableStateOf(edit.unlockUntil.orEmpty()) }
    var relockAt by remember { mutableStateOf(edit.relockAt.orEmpty()) }
    var requirements by remember { mutableStateOf(edit.requirements) }
    var addOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(edit.appLabel) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    edit.appPackage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (error != null) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(
                    value = unlockUntil,
                    onValueChange = { unlockUntil = it },
                    label = { Text("Unlock until") },
                    supportingText = { Text("end_of_day or HH:MM. Blank = end of day.") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = relockAt,
                    onValueChange = { relockAt = it },
                    label = { Text("Relock at") },
                    supportingText = { Text("HH:MM. Blank = no relock.") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Requirements",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = options != null, onClick = { addOpen = true }) {
                        Text("Add")
                    }
                }
                if (requirements.isEmpty()) {
                    Text("Add at least one requirement.")
                }
                requirements.forEachIndexed { index, requirement ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(requirement.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                requirement.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                requirements = requirements.filterIndexed { i, _ -> i != index }
                            },
                        ) { Text("Remove") }
                    }
                }
                Text(
                    "Only actions under an active Big 3 goal can be gate requirements.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = requirements.isNotEmpty(),
                onClick = {
                    onSave(
                        enabled,
                        unlockUntil.takeIf { it.isNotBlank() },
                        relockAt.takeIf { it.isNotBlank() },
                        requirements,
                    )
                },
            ) { Text("Save") }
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

    if (addOpen && options != null) {
        RequirementPickerDialog(
            options = options,
            existing = requirements,
            onDismiss = { addOpen = false },
            onPick = { picked ->
                requirements = requirements + picked
                addOpen = false
            },
        )
    }
}

@Composable
private fun RequirementPickerDialog(
    options: GateEditorOptions,
    existing: List<GateSourceOption>,
    onDismiss: () -> Unit,
    onPick: (GateSourceOption) -> Unit,
) {
    var type by remember { mutableStateOf("habit") }
    val candidates = when (type) {
        "routine" -> options.routines
        "action" -> options.actions
        else -> options.habits
    }.filter { candidate ->
        existing.none { it.sourceType == candidate.sourceType && it.sourceId == candidate.sourceId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add requirement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "habit" to "Habit",
                        "routine" to "Routine",
                        "action" to "Action",
                    ).forEach { (key, label) ->
                        TextButton(onClick = { type = key }) {
                            Text(
                                label,
                                fontWeight = if (type == key) FontWeight.Bold else FontWeight.Normal,
                                color = if (type == key) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
                when {
                    candidates.isEmpty() -> Text(
                        when (type) {
                            "routine" -> "No routines yet. Create one on the Habits tab."
                            "action" -> "No eligible actions. Actions need an active Big 3 parent."
                            else -> "No habits yet. Create one on the Habits tab."
                        },
                    )

                    else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(candidates) { candidate ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(candidate) }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(candidate.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    candidate.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
