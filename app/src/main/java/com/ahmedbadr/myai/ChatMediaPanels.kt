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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import com.ahmedbadr.myai.gemini.VoiceStatus

internal fun appendLiveTranscript(current: String, next: String): String {
    if (next.isBlank()) return current
    return if (current.isBlank()) next else "$current\n$next"
}

/**
 * UI state to discard when Live Voice cannot proceed to session startup.
 * This does not represent or stop an already-started voice session.
 */
data class LiveVoiceLaunchState(
    val isConnecting: Boolean,
    val conversationId: String?
) {
    fun afterForegroundExit(): LiveVoiceLaunchState =
        copy(isConnecting = false, conversationId = null)
}

@Composable
internal fun SelectedImagesPanel(
    selectedImages: List<StoredGeminiImage>,
    imageStore: GeminiImageAttachmentStore,
    onRemoveImage: (Int, StoredGeminiImage) -> Unit
) {
    if (selectedImages.isNotEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Images to send", style = MaterialTheme.typography.titleSmall)
                selectedImages.forEachIndexed { index, image ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageAttachmentThumbnail(image, imageStore)
                        Text(image.displayName + " · " + formatBytes(image.sizeBytes), modifier = Modifier.weight(1f))
                        TextButton(onClick = { onRemoveImage(index, image) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SelectedAudioPanel(
    selectedAudioFile: AudioFileSelection?,
    audioInstruction: String,
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    isSending: Boolean,
    isLiveVoiceConnecting: Boolean,
    hasLiveVoiceSession: Boolean,
    hasSelectedAccount: Boolean,
    audioAnalysisError: String?,
    audioAnalysisResult: String?,
    onAudioInstructionChange: (String) -> Unit,
    onTranscribe: () -> Unit,
    onAnalyze: () -> Unit,
    onRemoveAudio: () -> Unit,
    onAddAnalysisToChat: (String) -> Unit,
    onDiscardAnalysis: () -> Unit
) {
    if (selectedAudioFile != null) {
        val audioFile = selectedAudioFile
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Selected audio: " + audioFile.name, style = MaterialTheme.typography.bodyMedium)
                Text(formatBytes(audioFile.size) + " · " + audioFile.mimeType + " · up to 8 hours", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = audioInstruction,
                    onValueChange = { onAudioInstructionChange(it.take(GeminiAudioUnderstandingClient.MAX_INSTRUCTION_CHARS)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isAnalyzingAudio && !isTranscribing && !hasLiveVoiceSession && !isLiveVoiceConnecting,
                    label = { Text("What should ZUNO do with this audio?") },
                    supportingText = { Text("Ask a question, request a summary, translation, or key points.") },
                    maxLines = 3
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = hasSelectedAccount && !isTranscribing && !isAnalyzingAudio && !isSending && !hasLiveVoiceSession && !isLiveVoiceConnecting,
                        onClick = onTranscribe) { Text("Transcribe") }
                    Button(enabled = hasSelectedAccount && !isTranscribing && !isAnalyzingAudio && !isSending && !hasLiveVoiceSession && !isLiveVoiceConnecting && audioInstruction.isNotBlank(),
                        onClick = onAnalyze) { Text("Analyze audio") }
                    TextButton(enabled = !isTranscribing && !isAnalyzingAudio, onClick = onRemoveAudio) { Text("Remove") }
                }
            }
        }
    }
    if (isTranscribing) Text("Uploading audio and transcribing with Gemini Transcribe 1...", style = MaterialTheme.typography.labelSmall)
    if (isAnalyzingAudio) Text("Uploading audio and analyzing with Gemini 3.5 Flash-Lite...", style = MaterialTheme.typography.labelSmall)
    audioAnalysisError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    audioAnalysisResult?.let { result ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Audio analysis", style = MaterialTheme.typography.titleSmall)
                Text(result, maxLines = 24)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !isSending, onClick = { onAddAnalysisToChat(result) }) { Text("Add to chat") }
                    TextButton(onClick = onDiscardAnalysis) { Text("Discard") }
                }
            }
        }
    }
}

@Composable
internal fun LiveTranscriptionPanel(
    hasLiveSession: Boolean,
    liveTranscript: String,
    liveTranscriptionError: String?,
    liveTranscriptionDiagnostic: String?,
    isLiveConnecting: Boolean,
    isLiveTranscribing: Boolean,
    liveLanguageCode: String?,
    liveInterim: String,
    isSending: Boolean,
    onStop: () -> Unit,
    onAddToChat: (String) -> Unit,
    onDiscard: () -> Unit
) {
    if (hasLiveSession || liveTranscript.isNotBlank() || liveTranscriptionError != null || liveTranscriptionDiagnostic != null) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live transcription", style = MaterialTheme.typography.titleSmall)
                when {
                    isLiveConnecting -> Text("Connecting to Gemini Transcribe Live 1...")
                    isLiveTranscribing -> Text("Listening · Speak now · " + (liveLanguageCode ?: "detecting language"))
                    else -> Text("Stopped")
                }
                liveInterim.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.secondary)
                }
                liveTranscript.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 16) }
                liveTranscriptionDiagnostic?.let { Text("Connection diagnostics: $it", style = MaterialTheme.typography.bodySmall) }
                liveTranscriptionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasLiveSession) {
                        Button(onClick = onStop) { Text("Stop") }
                    }
                    if (liveTranscript.isNotBlank() && !hasLiveSession) {
                        Button(enabled = !isSending, onClick = { onAddToChat(liveTranscript) }) { Text("Add to chat") }
                        TextButton(onClick = onDiscard) { Text("Discard") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveVoicePanel(
    hasLiveVoiceSession: Boolean,
    liveVoiceInputText: String,
    liveVoiceAssistantText: String,
    liveVoiceError: String?,
    isLiveVoiceConnecting: Boolean,
    liveVoiceStatus: VoiceStatus,
    liveVoiceInputInterim: String,
    liveVoiceMuted: Boolean,
    onToggleMute: () -> Unit,
    onEndCall: () -> Unit
) {
    if (hasLiveVoiceSession || liveVoiceInputText.isNotBlank() || liveVoiceAssistantText.isNotBlank() || liveVoiceError != null) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live voice · Gemini 3.8 Live", style = MaterialTheme.typography.titleSmall)
                Text(
                    when {
                        isLiveVoiceConnecting -> "Connecting..."
                        liveVoiceStatus == VoiceStatus.LISTENING -> "Listening · Speak naturally"
                        liveVoiceStatus == VoiceStatus.SPEAKING -> "Gemini is speaking"
                        liveVoiceStatus == VoiceStatus.MUTED -> "Microphone muted"
                        liveVoiceStatus == VoiceStatus.STOPPING -> "Ending call..."
                        else -> "Stopped"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                liveVoiceInputInterim.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.secondary)
                }
                liveVoiceInputText.takeIf { it.isNotBlank() }?.let {
                    Text("You: " + it.takeLast(900), maxLines = 5)
                }
                liveVoiceAssistantText.takeIf { it.isNotBlank() }?.let {
                    Text("Gemini: " + it.takeLast(900), maxLines = 5)
                }
                liveVoiceError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasLiveVoiceSession) {
                        OutlinedButton(onClick = onToggleMute) { Text(if (liveVoiceMuted) "Unmute" else "Mute") }
                        Button(onClick = onEndCall) { Text("End call") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TranscriptionResultPanel(
    transcriptionError: String?,
    transcriptionResult: String?,
    isSending: Boolean,
    isTranscribing: Boolean,
    onAddToChat: (String) -> Unit,
    onDiscard: () -> Unit
) {
    transcriptionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    transcriptionResult?.let { transcript ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Transcription preview", style = MaterialTheme.typography.titleSmall)
                Text(transcript, maxLines = 10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !isSending && !isTranscribing, onClick = { onAddToChat(transcript) }) { Text("Add to chat") }
                    TextButton(onClick = onDiscard) { Text("Discard") }
                }
            }
        }
    }
}
