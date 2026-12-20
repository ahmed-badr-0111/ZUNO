package com.ahmedbadr.myai

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatTopBar(accountStatus: String, controlsEnabled: Boolean, onOpenDrawer: () -> Unit, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(enabled = controlsEnabled, onClick = onOpenDrawer) { Text("☰") }
        Column(Modifier.weight(1f)) {
            Text("ZUNO", style = MaterialTheme.typography.headlineSmall)
            Text(text = accountStatus, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(enabled = controlsEnabled, onClick = onOpenSettings) { Text("Settings") }
        }
    }
}

@Composable
internal fun ChatModelCard(selectedModelId: String, expanded: Boolean, onExpandedChange: (Boolean) -> Unit, onSelect: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Chat Model", style = MaterialTheme.typography.titleSmall)
            ModelPicker(selectedModelId = selectedModelId, expanded = expanded, onExpandedChange = onExpandedChange, onSelect = onSelect)
        }
    }
}

@Composable
internal fun NoApiAccountCard(enabled: Boolean, onOpenSettings: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Add a Gemini API key to get started")
            Spacer(Modifier.height(6.dp))
            Text("Open Settings to add an API account and choose a model.", style = MaterialTheme.typography.bodySmall)
            Button(enabled = enabled, onClick = onOpenSettings) { Text("Open Settings") }
        }
    }
}

@Composable
internal fun InterruptedResponseCard(enabled: Boolean, onRetry: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Response interrupted", style = MaterialTheme.typography.titleSmall)
                Text("The last reply was not completed. Retry the saved message without duplicating it.", style = MaterialTheme.typography.bodySmall)
            }
            Button(enabled = enabled, onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
internal fun ChatWelcomeEmptyState(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painter = painterResource(id = R.drawable.zuno_robot), contentDescription = "ZUNO AI assistant", modifier = Modifier.size(250.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.height(12.dp))
        Text("Welcome to ZUNO", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text("How can I help you today?", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
internal fun RetryAndPartialActionsRow(showSavePartial: Boolean, onSavePartial: () -> Unit, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showSavePartial) OutlinedButton(onClick = onSavePartial) { Text("Save partial") }
        Button(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
internal fun ChatComposer(
    isEditing: Boolean, onCancelEdit: () -> Unit,
    toolsExpanded: Boolean, onToolsExpandedChange: (Boolean) -> Unit,
    canOpenTools: Boolean, canStartLiveTranscription: Boolean, canStartLiveVoice: Boolean,
    supportsImageInput: Boolean, canAddImage: Boolean, canUseAudioToText: Boolean,
    onLiveTranscription: () -> Unit, onLiveVoice: () -> Unit, onAddImage: () -> Unit, onAudioToText: () -> Unit,
    draft: String, onDraftChange: (String) -> Unit, canEditText: Boolean,
    canSend: Boolean, isSending: Boolean, onSendOrStop: () -> Unit
) {
    if (isEditing) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Editing message · later messages will be replaced", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onCancelEdit) { Text("Cancel") }
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Surface(Modifier.size(42.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    IconButton(modifier = Modifier.fillMaxSize(), enabled = canOpenTools, onClick = { onToolsExpandedChange(true) }) {
                        Text("＋", style = MaterialTheme.typography.titleLarge)
                    }
                }
                DropdownMenu(expanded = toolsExpanded, onDismissRequest = { onToolsExpandedChange(false) }) {
                    DropdownMenuItem(text = { Text("Live transcription") }, enabled = canStartLiveTranscription, onClick = onLiveTranscription)
                    DropdownMenuItem(text = { Text("Live voice") }, enabled = canStartLiveVoice, onClick = onLiveVoice)
                    if (supportsImageInput) DropdownMenuItem(text = { Text("Add image") }, enabled = canAddImage, onClick = onAddImage)
                    DropdownMenuItem(text = { Text("Audio to text") }, enabled = canUseAudioToText, onClick = onAudioToText)
                }
            }
            Box(Modifier.weight(1f).padding(horizontal = 5.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) Text("Type your message...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BasicTextField(value = draft, onValueChange = onDraftChange, modifier = Modifier.fillMaxWidth(), enabled = canEditText, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), minLines = 1, maxLines = 5)
            }
            Surface(Modifier.size(44.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                IconButton(modifier = Modifier.fillMaxSize(), enabled = canSend, onClick = onSendOrStop) {
                    Text(if (isSending) "■" else "↑", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
    if (isSending) Text("Streaming response...", style = MaterialTheme.typography.labelSmall)
}
