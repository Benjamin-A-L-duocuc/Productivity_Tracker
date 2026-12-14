package com.benchmon.productivity.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.ReviewRepository
import com.benchmon.productivity.domain.WeeklyReviewModel
import kotlinx.coroutines.launch

@Composable
fun WeeklyReviewSection(repository: ReviewRepository, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var model by remember { mutableStateOf<WeeklyReviewModel?>(null) }
    var open by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Weekly review",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Declared priorities vs. how you actually showed up over the last 7 days.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = {
                scope.launch {
                    runCatching { repository.loadWeeklyReview() }
                        .onSuccess {
                            model = it
                            error = null
                            open = true
                        }
                        .onFailure { error = it.message ?: "Could not load the review" }
                }
            },
        ) { Text("Open review") }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }

    val current = model
    if (open && current != null) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Weekly review") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "${current.windowStart} to ${current.windowEnd}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${current.actionsChecked} action check(s) in the window",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (current.goals.isEmpty()) {
                        Text("No active Big 3 goals to review.")
                    }
                    current.goals.forEach { goal ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    goal.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row {
                                    Text(
                                        "Declared ${goal.declaredPercent}% · Actual ${goal.actualPercent}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                Text(
                                    if (goal.hasActions) {
                                        "${goal.checkedActions} of ${goal.totalActions} action-days checked"
                                    } else {
                                        "No actions to measure"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (goal.imbalance) {
                                    Text(
                                        "Imbalance",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Close") }
            },
        )
    }
}
