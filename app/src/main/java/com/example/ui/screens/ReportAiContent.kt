package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ReportAiContent(report: suspend (String) -> Boolean) {
    var opened by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("Harmful or offensive") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reasons = listOf("Harmful or offensive", "Misleading or incorrect", "Copyright or impersonation", "Other safety concern")
    TextButton(onClick = { opened = true }) {
        Icon(Icons.Rounded.Flag, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp)); Text("Report AI content")
    }
    if (opened) {
        AlertDialog(onDismissRequest = { if (!busy) opened = false }, title = { Text("Report generated content") },
            text = { Column {
                Text("Send the selected generated text and reason to DukaanPost for review. Your original photo will not be included.")
                reasons.forEach { item ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = reason == item, onClick = { reason = item }, enabled = !busy)
                        Text(item)
                    }
                }
            } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    val success = report(reason)
                    busy = false
                    if (success) opened = false
                }
            }) { Text(if (busy) "Sending…" else "Submit report") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { opened = false }) { Text("Cancel") } })
    }
}
