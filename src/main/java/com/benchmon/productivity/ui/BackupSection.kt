package com.benchmon.productivity.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benchmon.productivity.data.BackupRepository
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun BackupSection(repository: BackupRepository, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repository.exportJson()
                    writeText(context, uri, json)
                }.onSuccess {
                    message = "Backup exported."
                }.onFailure {
                    message = it.message ?: "Export failed."
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { readText(context, uri) }
                    .onSuccess { text ->
                        if (text.isNullOrBlank()) {
                            message = "That file is empty."
                        } else {
                            pendingImport = text
                        }
                    }
                    .onFailure { message = it.message ?: "Could not read the file." }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Backup",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Export or restore every table as local JSON. Nothing leaves the device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                val name = "productivity-backup-${LocalDate.now()}.json"
                exportLauncher.launch(name)
            },
        ) { Text("Export JSON") }
        OutlinedButton(
            onClick = {
                message = null
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
        ) { Text("Import JSON") }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
    }

    val importText = pendingImport
    if (importText != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace all data?") },
            text = {
                Text(
                    "Importing replaces the entire database with the file you chose. " +
                        "This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            runCatching { repository.importJson(importText) }
                                .onSuccess { message = "Backup imported. Open a tab to refresh." }
                                .onFailure { message = it.message ?: "Import failed." }
                            pendingImport = null
                        }
                    },
                ) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Cancel") }
            },
        )
    }
}

private fun readText(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }

private fun writeText(context: Context, uri: Uri, text: String) {
    context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(text.toByteArray(Charsets.UTF_8))
    } ?: error("Could not open the selected file")
}
