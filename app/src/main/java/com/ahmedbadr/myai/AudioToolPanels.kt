package com.ahmedbadr.myai

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class AudioFileSelection(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val size: Long
)

@Composable
internal fun SelectedAudioPanel(
    audioFile: AudioFileSelection?,
    audioInstruction: String,
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    isSending: Boolean,
    hasSelectedAccount: Boolean,
    isLiveVoiceActive: Boolean,
    isLiveVoiceConnecting: Boolean,
    onAudioInstructionChange: (String) -> Unit,
    onTranscribe: () -> Unit,
    onAnalyze: () -> Unit,
    onRemove: () -> Unit
) {
    if (audioFile != null) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Selected audio: ${audioFile.name}", style = MaterialTheme.typography.bodyMedium)
                Text("${formatAudioBytes(audioFile.size)} · ${audioFile.mimeType} · up to 8 hours", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = audioInstruction,
                    onValueChange = onAudioInstructionChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isAnalyzingAudio && !isTranscribing && !isLiveVoiceActive && !isLiveVoiceConnecting,
                    label = { Text("What should ZUNO do with this audio?") },
                    supportingText = { Text("Ask a question, request a summary, translation, or key points.") },
                    maxLines = 3
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = hasSelectedAccount && !isTranscribing && !isAnalyzingAudio &&
                            !isSending && !isLiveVoiceActive && !isLiveVoiceConnecting,
                        onClick = onTranscribe
                    ) { Text("Transcribe") }
                    Button(
                        enabled = hasSelectedAccount && !isTranscribing && !isAnalyzingAudio &&
                            !isSending && !isLiveVoiceActive && !isLiveVoiceConnecting && audioInstruction.isNotBlank(),
                        onClick = onAnalyze
                    ) { Text("Analyze audio") }
                    TextButton(
                        enabled = !isTranscribing && !isAnalyzingAudio,
                        onClick = onRemove
                    ) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
internal fun AudioAnalysisResultPanel(
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    errorMessage: String?,
    result: String?,
    isSending: Boolean,
    onAddToChat: (String) -> Unit,
    onDiscard: () -> Unit
) {
    if (isTranscribing) {
        Text("Uploading audio and transcribing with Gemini Transcribe 1...", style = MaterialTheme.typography.labelSmall)
    }
    if (isAnalyzingAudio) {
        Text("Uploading audio and analyzing with Gemini 3.5 Flash-Lite...", style = MaterialTheme.typography.labelSmall)
    }
    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    result?.let { analysis ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Audio analysis", style = MaterialTheme.typography.titleSmall)
                Text(analysis, maxLines = 24)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !isSending, onClick = { onAddToChat(analysis) }) { Text("Add to chat") }
                    TextButton(onClick = onDiscard) { Text("Discard") }
                }
            }
        }
    }
}

@Composable
internal fun TranscriptionPreviewPanel(
    errorMessage: String?,
    transcript: String?,
    isSending: Boolean,
    isTranscribing: Boolean,
    onAddToChat: (String) -> Unit,
    onDiscard: () -> Unit
) {
    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    transcript?.let { text ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Transcription preview", style = MaterialTheme.typography.titleSmall)
                Text(text, maxLines = 10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !isSending && !isTranscribing, onClick = { onAddToChat(text) }) {
                        Text("Add to chat")
                    }
                    TextButton(onClick = onDiscard) { Text("Discard") }
                }
            }
        }
    }
}

private fun formatAudioBytes(size: Long): String = when {
    size >= 1024L * 1024L -> "%.1f MB".format(size / (1024.0 * 1024.0))
    size >= 1024L -> "%.1f KB".format(size / 1024.0)
    else -> "$size bytes"
}
