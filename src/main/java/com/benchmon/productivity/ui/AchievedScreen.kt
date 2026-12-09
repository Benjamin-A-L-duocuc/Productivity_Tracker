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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.benchmon.productivity.data.GoalRepository
import com.benchmon.productivity.domain.AchievedModel
import com.benchmon.productivity.domain.GoalSummary
import kotlinx.coroutines.launch

@Composable
fun AchievedScreen(repository: GoalRepository, modifier: Modifier = Modifier) {
    var model by remember { mutableStateOf<AchievedModel?>(null) }
    var target by remember { mutableStateOf<GoalSummary?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        model = repository.loadAchieved()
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                "Achieved",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (current.achieved.isEmpty()) {
            item { Text("Nothing achieved yet", style = MaterialTheme.typography.bodyMedium) }
        }
        items(current.achieved, key = { it.id }) { goal ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(goal.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append(goal.type.replaceFirstChar { it.uppercase() })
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
                    TextButton(onClick = { target = goal }) { Text("Un-archive") }
                }
            }
        }
    }

    target?.let { goal ->
        AlertDialog(
            onDismissRequest = { target = null },
            title = { Text("Return to Bank?") },
            text = { Text("\"${goal.title}\" will go back to the Bank with no priority.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        target = null
                        scope.launch {
                            repository.unarchive(goal.id)
                            refresh()
                        }
                    },
                ) {
                    Text("Un-archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { target = null }) { Text("Cancel") }
            },
        )
    }
}
