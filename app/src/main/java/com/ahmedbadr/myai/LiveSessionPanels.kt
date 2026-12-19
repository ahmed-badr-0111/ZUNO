package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.VoiceStatus

@Composable
internal fun LiveTranscriptionPanel(
    isVisible: Boolean,
    isActive: Boolean,
    isConnecting: Boolean,
    isTranscribing: Boolean,
    languageCode: String?,
    interimText: String,
    transcript: String,
    diagnostic: String?,
    errorMessage: String?,
    isSending: Boolean,
    onStop: () -> Unit,
    onAddToChat: (String) -> Unit,
    onDiscard: () -> Unit
) {
    if (isVisible) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live transcription", style = MaterialTheme.typography.titleSmall)
                when {
                    isConnecting -> Text("Connecting to Gemini Transcribe Live 1...")
                    isTranscribing -> Text("Listening · Speak now · " + (languageCode ?: "detecting language"))
                    else -> Text("Stopped")
                }
                interimText.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.secondary)
                }
                transcript.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 16) }
                diagnostic?.let {
                    Text("Connection diagnostics: $it", style = MaterialTheme.typography.bodySmall)
                }
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isActive) {
                        Button(onClick = onStop) { Text("Stop") }
                    }
                    if (transcript.isNotBlank() && !isActive) {
                        Button(enabled = !isSending, onClick = { onAddToChat(transcript) }) {
                            Text("Add to chat")
                        }
                        TextButton(onClick = onDiscard) { Text("Discard") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveVoicePanel(
    isVisible: Boolean,
    isConnecting: Boolean,
    status: VoiceStatus,
    isMuted: Boolean,
    interimInput: String,
    inputText: String,
    assistantText: String,
    errorMessage: String?,
    isActive: Boolean,
    onToggleMute: () -> Unit,
    onEndCall: () -> Unit
) {
    if (isVisible) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live voice · Gemini 3.8 Live", style = MaterialTheme.typography.titleSmall)
                Text(
                    when {
                        isConnecting -> "Connecting..."
                        status == VoiceStatus.LISTENING -> "Listening · Speak naturally"
                        status == VoiceStatus.SPEAKING -> "Gemini is speaking"
                        status == VoiceStatus.MUTED -> "Microphone muted"
                        status == VoiceStatus.STOPPING -> "Ending call..."
                        else -> "Stopped"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                interimInput.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.secondary)
                }
                inputText.takeIf { it.isNotBlank() }?.let {
                    Text("You: " + it.takeLast(900), maxLines = 5)
                }
                assistantText.takeIf { it.isNotBlank() }?.let {
                    Text("Gemini: " + it.takeLast(900), maxLines = 5)
                }
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isActive) {
                        OutlinedButton(onClick = onToggleMute) {
                            Text(if (isMuted) "Unmute" else "Mute")
                        }
                        Button(onClick = onEndCall) { Text("End call") }
                    }
                }
            }
        }
    }
}
