package com.ahmedbadr.myai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
