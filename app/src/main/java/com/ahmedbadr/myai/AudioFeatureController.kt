package com.ahmedbadr.myai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Consolidated from AudioFeatureController.kt
internal data class AudioFileSelection(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val size: Long
)

internal typealias AudioPooledRequest = suspend (
    modelId: String,
    request: suspend (apiKey: ByteArray, onRequest: () -> Unit) -> String
) -> String

/**
 * Owns the selected-file, transcription, and one-shot audio-analysis feature state and work.
 * Chat persistence remains an explicit integration callback in MyAiApp.
 */
internal class AudioFeatureController(
    context: Context,
    private val transcriptionClient: GeminiTranscriptionClient,
    private val audioUnderstandingClient: GeminiAudioUnderstandingClient
) {
    private val appContext = context.applicationContext

    var selectedAudioFile by mutableStateOf<AudioFileSelection?>(null)
        private set
    var showTranscriptionPrivacyDialog by mutableStateOf(false)
    var showAnalysisPrivacyDialog by mutableStateOf(false)
    var isTranscribing by mutableStateOf(false)
        private set
    var transcriptionResult by mutableStateOf<String?>(null)
        private set
    var transcriptionFileName by mutableStateOf<String?>(null)
        private set
    var transcriptionError by mutableStateOf<String?>(null)
        private set
    var isAnalyzingAudio by mutableStateOf(false)
        private set
    var audioAnalysisResult by mutableStateOf<String?>(null)
        private set
    var audioAnalysisError by mutableStateOf<String?>(null)
        private set

    fun onAudioPicked(uri: Uri?) {
        if (uri == null) return
        val metadata = readAudioMetadata(uri)
        when {
            metadata == null -> transcriptionError =
                "Unable to read this audio file's name, type, or size. Choose another file."
            metadata.size <= 0L || metadata.size > GeminiTranscriptionClient.MAX_FILE_BYTES ->
                transcriptionError = "Audio file must be larger than 0 bytes and no larger than 2 GB."
            !metadata.mimeType.startsWith("audio/") ->
                transcriptionError = "This file is not recognized as audio. Choose an audio file."
            else -> {
                selectedAudioFile = metadata
                transcriptionError = null
                transcriptionResult = null
            }
        }
    }

    fun removeSelectedAudio() {
        selectedAudioFile = null
    }

    fun clearTranscriptionResult() {
        transcriptionResult = null
        transcriptionFileName = null
    }

    fun clearAudioAnalysisResult() {
        audioAnalysisResult = null
    }

    fun confirmTranscription(
        accountId: String?,
        scope: CoroutineScope,
        savePrivacyNoticeChoice: () -> Unit,
        runPooledRequest: AudioPooledRequest
    ) {
        savePrivacyNoticeChoice()
        showTranscriptionPrivacyDialog = false
        val file = selectedAudioFile ?: return
        if (accountId == null) return
        isTranscribing = true
        transcriptionError = null
        scope.launch {
            try {
                val transcript = runPooledRequest(GeminiTranscriptionClient.MODEL_ID) { requestKey, onRequest ->
                    val audioInput = appContext.contentResolver.openInputStream(file.uri)
                        ?: throw IllegalStateException("Unable to open the selected audio file")
                    audioInput.use {
                        transcriptionClient.transcribe(
                            apiKey = requestKey,
                            input = it,
                            fileSize = file.size,
                            fileName = file.name,
                            mimeType = file.mimeType,
                            languageCode = null,
                            onTranscriptionRequest = onRequest
                        )
                    }
                }
                transcriptionResult = transcript
                transcriptionFileName = file.name
                selectedAudioFile = null
            } catch (error: Exception) {
                transcriptionError = when (error) {
                    is GeminiTranscriptionException -> when (error.httpStatus) {
                        429 -> "Gemini transcription quota or rate limit reached. Check the Transcribe 1 quota, then try later."
                        503 -> "Gemini transcription is temporarily overloaded. Please try again later."
                        401 -> "Google rejected the API key. Check the selected account in Settings."
                        else -> "Transcription failed (HTTP ${error.httpStatus}): ${error.message}"
                    }
                    else -> error.message ?: "Unable to transcribe this audio file"
                }
            } finally {
                isTranscribing = false
            }
        }
    }

    fun confirmAnalysis(
        accountId: String?,
        instruction: String,
        scope: CoroutineScope,
        savePrivacyNoticeChoice: () -> Unit,
        runPooledRequest: AudioPooledRequest
    ) {
        savePrivacyNoticeChoice()
        showAnalysisPrivacyDialog = false
        val file = selectedAudioFile ?: return
        if (accountId == null) return
        val requestInstruction = instruction.trim()
        isAnalyzingAudio = true
        audioAnalysisError = null
        audioAnalysisResult = null
        scope.launch {
            try {
                val result = runPooledRequest(GeminiAudioUnderstandingClient.MODEL_ID) { requestKey, onRequest ->
                    val audioInput = appContext.contentResolver.openInputStream(file.uri)
                        ?: throw IllegalStateException("Unable to open the selected audio file")
                    audioInput.use {
                        audioUnderstandingClient.analyze(
                            apiKey = requestKey,
                            input = it,
                            fileSize = file.size,
                            fileName = file.name,
                            mimeType = file.mimeType,
                            instruction = requestInstruction,
                            onModelRequest = onRequest
                        )
                    }
                }
                audioAnalysisResult = result
                transcriptionFileName = file.name
                selectedAudioFile = null
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                audioAnalysisError = when (error) {
                    is GeminiTranscriptionException -> when (error.httpStatus) {
                        429 -> "Gemini 3.5 Flash-Lite quota or rate limit reached. Check the model quota, then try later."
                        403 -> "Google denied access to Gemini 3.5 Flash-Lite for this project (HTTP 403)."
                        401 -> "Google rejected the API key. Check the selected account in Settings."
                        503 -> "Gemini is temporarily overloaded. Please try again later."
                        else -> "Audio analysis failed (HTTP ${error.httpStatus}): ${error.message}"
                    }
                    else -> error.message ?: "Unable to analyze this audio file"
                }
            } finally {
                isAnalyzingAudio = false
            }
        }
    }

    private fun readAudioMetadata(uri: Uri): AudioFileSelection? {
        var name = "audio-file"
        var size = -1L
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val mime = appContext.contentResolver.getType(uri) ?: return null
        if (size <= 0L) return null
        return AudioFileSelection(uri, name, mime, size)
    }
}

// Consolidated from AudioToolPanels.kt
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
