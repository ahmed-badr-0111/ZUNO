package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatScreenHeader(
    hasSelectedAccount: Boolean,
    selectedModelId: String,
    modelMenuExpanded: Boolean,
    onModelMenuExpandedChange: (Boolean) -> Unit,
    onModelSelected: (String) -> Unit,
    backupStatus: String?,
    hasApiAccounts: Boolean,
    isSending: Boolean,
    isPreparingSend: Boolean,
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    hasLiveVoiceSession: Boolean,
    isLiveVoiceConnecting: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            enabled = !isSending && !isPreparingSend && !isTranscribing && !isAnalyzingAudio &&
                !hasLiveVoiceSession && !isLiveVoiceConnecting,
            onClick = onOpenDrawer
        ) { Text("☰") }
        Column(modifier = Modifier.weight(1f)) {
            Text("ZUNO", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = if (!hasSelectedAccount) "No API account configured" else "Ready to chat",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                enabled = !isSending && !isPreparingSend && !isTranscribing && !isAnalyzingAudio &&
                    !hasLiveVoiceSession && !isLiveVoiceConnecting,
                onClick = onOpenSettings
            ) { Text("Settings") }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Chat Model", style = MaterialTheme.typography.titleSmall)
            ModelPicker(
                selectedModelId = selectedModelId,
                expanded = modelMenuExpanded,
                onExpandedChange = onModelMenuExpandedChange,
                onSelect = onModelSelected
            )
        }
    }

    if (backupStatus != null) {
        Text(backupStatus, style = MaterialTheme.typography.bodySmall)
    }

    if (!hasApiAccounts) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Add a Gemini API key to get started")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Open Settings to add an API account and choose a model.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    enabled = !isSending,
                    onClick = onOpenSettings
                ) { Text("Open Settings") }
            }
        }
    }
}
