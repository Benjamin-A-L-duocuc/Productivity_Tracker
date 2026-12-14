package com.benchmon.productivity.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.benchmon.productivity.data.BackupRepository
import com.benchmon.productivity.data.GateRepository
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.data.ReviewRepository
import com.benchmon.productivity.notify.DailyReminderController
import kotlinx.coroutines.launch

private data class MessageContext(val key: String, val label: String)

private val CONTEXTS = listOf(
    MessageContext("general", "General (Today tile)"),
    MessageContext("morning", "Morning"),
    MessageContext("night", "Night"),
    MessageContext("done_prompt", "Don't-bullshit modal"),
    MessageContext("edit_prompt", "Edit confirmation"),
    MessageContext("delete_prompt", "Delete confirmation"),
    MessageContext("demote_prompt", "Demote confirmation"),
    MessageContext("bypass_screen", "Gate overlay"),
    MessageContext("hiatus", "Re-entry / hiatus"),
)

@Composable
fun SettingsScreen(
    repository: GoalRepository,
    gateRepository: GateRepository,
    reviewRepository: ReviewRepository,
    backupRepository: BackupRepository,
    reminderController: DailyReminderController,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    val values = remember { mutableStateMapOf<String, String>() }
    var savedContext by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val templates = repository.loadMessageTemplates()
        CONTEXTS.forEach { context ->
            values[context.key] = templates[context.key] ?: "Edit me"
        }
        loaded = true
    }

    if (!loaded) {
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
            GateSettingsSection(gateRepository)
        }
        item {
            WeeklyReviewSection(reviewRepository)
        }
        item {
            Column {
                Text(
                    "Self-messages",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Every message is yours to edit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(CONTEXTS, key = { it.key }) { context ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(context.label, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = values[context.key].orEmpty(),
                        onValueChange = {
                            values[context.key] = it
                            if (savedContext == context.key) savedContext = null
                        },
                        label = { Text("Message") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            enabled = values[context.key].orEmpty().isNotBlank(),
                            onClick = {
                                val body = values[context.key].orEmpty()
                                scope.launch {
                                    repository.updateMessageTemplate(context.key, body)
                                    savedContext = context.key
                                }
                            },
                        ) {
                            Text(if (savedContext == context.key) "Saved" else "Save")
                        }
                    }
                }
            }
        }
        item {
            NotificationSection(reminderController)
        }
        item {
            BackupSection(backupRepository)
        }
    }
}
