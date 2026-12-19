package com.ahmedbadr.myai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiTtsClient
import com.ahmedbadr.myai.gemini.GeminiTtsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal typealias TtsPooledRequest = suspend (
    preferredAccountId: String,
    modelId: String,
    request: suspend (apiKey: ByteArray, onRequest: () -> Unit) -> ByteArray
) -> ByteArray

/**
 * Owns read-aloud state and coordinates privacy, pooled requests, playback,
 * cancellation, and cleanup. Conversation/UI integration stays in MyAiApp.
 */
internal class TtsFeatureController(
    context: Context,
    private val client: GeminiTtsClient = GeminiTtsClient()
) {
    private val player = TtsAudioPlayer(context)

    var showPrivacyDialog by mutableStateOf(false)
        private set
    var loadingMessageId by mutableStateOf<String?>(null)
        private set
    var playingMessageId by mutableStateOf<String?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private var pendingMessage by mutableStateOf<MessageEntity?>(null)
    private var requestJob: Job? = null

    val isBusy: Boolean
        get() = loadingMessageId != null || playingMessageId != null

    fun requestReadAloud(
        message: MessageEntity,
        suppressPrivacyNotice: Boolean,
        onConfirmWithoutDialog: () -> Unit
    ) {
        pendingMessage = message
        errorMessage = null
        if (suppressPrivacyNotice) onConfirmWithoutDialog() else showPrivacyDialog = true
    }

    fun dismissPrivacyDialog() {
        showPrivacyDialog = false
        pendingMessage = null
    }

    fun confirmPrivacy(
        accountId: String?,
        scope: CoroutineScope,
        savePrivacyNoticeChoice: () -> Unit,
        runPooledRequest: TtsPooledRequest
    ) {
        savePrivacyNoticeChoice()
        showPrivacyDialog = false
        val message = pendingMessage ?: return
        if (accountId == null) return
        pendingMessage = null

        requestJob?.cancel()
        player.stop()
        playingMessageId = null
        loadingMessageId = message.id
        errorMessage = null
        requestJob = scope.launch {
            try {
                // Validate locally before selecting an account or recording usage.
                GeminiTtsClient.validatedText(message.content)
                val audio = runPooledRequest(accountId, GeminiTtsClient.MODEL_ID) { requestKey, onRequest ->
                    onRequest()
                    client.synthesize(apiKey = requestKey, text = message.content)
                }
                player.play(
                    wavBytes = audio,
                    onStarted = {
                        loadingMessageId = null
                        playingMessageId = message.id
                    },
                    onCompleted = {
                        playingMessageId = null
                        loadingMessageId = null
                    },
                    onError = { error ->
                        playingMessageId = null
                        loadingMessageId = null
                        errorMessage = error.message ?: "Audio playback failed"
                    }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                loadingMessageId = null
                playingMessageId = null
                errorMessage = when (error) {
                    is GeminiTtsException -> when (error.httpStatus) {
                        429 -> "Gemini TTS quota or rate limit reached. Check the TTS quota, then try later."
                        403 -> "Google denied TTS access for this project (HTTP 403). Check model and Free Tier eligibility."
                        401 -> "Google rejected the API key. Check the selected account in Settings."
                        503 -> "Gemini TTS is temporarily overloaded. Please try again later."
                        else -> "Speech generation failed (HTTP " + error.httpStatus + "): " + error.message
                    }
                    else -> error.message ?: "Unable to generate speech for this reply"
                }
            }
        }
    }

    fun stopSpeech() {
        requestJob?.cancel()
        requestJob = null
        player.stop()
        loadingMessageId = null
        playingMessageId = null
    }

    fun onConversationChanged() = stopSpeech()

    fun release() {
        stopSpeech()
        player.release()
    }
}
