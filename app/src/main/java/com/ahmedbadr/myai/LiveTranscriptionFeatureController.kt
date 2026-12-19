package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiLiveTranscriptionClient
import com.ahmedbadr.myai.gemini.LiveTranscriptionSession
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Owns the Live Transcription session, privacy/permission flow, and transcript state.
 * Conversation persistence remains an explicit integration in MyAiApp.
 */
internal class LiveTranscriptionFeatureController(
    private val client: GeminiLiveTranscriptionClient = GeminiLiveTranscriptionClient()
) {
    var showPrivacyDialog by mutableStateOf(false)
        private set
    var shouldStartSession by mutableStateOf(false)
        private set
    var isConnecting by mutableStateOf(false)
        private set
    var isTranscribing by mutableStateOf(false)
        private set
    var transcript by mutableStateOf("")
        private set
    var interimText by mutableStateOf("")
        private set
    var languageCode by mutableStateOf<String?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var diagnostic by mutableStateOf<String?>(null)
        private set
    var session by mutableStateOf<LiveTranscriptionSession?>(null)
        private set

    val isVisible: Boolean
        get() = session != null || transcript.isNotBlank() ||
            errorMessage != null || diagnostic != null

    fun requestStart(suppressPrivacyNotice: Boolean, onConfirmWithoutDialog: () -> Unit) {
        if (suppressPrivacyNotice) onConfirmWithoutDialog() else showPrivacyDialog = true
    }

    fun dismissPrivacyDialog() {
        showPrivacyDialog = false
    }

    fun confirmPrivacy(
        savePrivacyNoticeChoice: () -> Unit,
        requestMicrophonePermission: () -> Unit
    ) {
        savePrivacyNoticeChoice()
        showPrivacyDialog = false
        errorMessage = null
        requestMicrophonePermission()
    }

    fun onMicrophonePermissionResult(granted: Boolean) {
        if (granted) {
            shouldStartSession = true
        } else {
            errorMessage = "Microphone permission was denied. Allow microphone access to use Live transcription."
        }
    }

    fun consumeStartRequest() {
        shouldStartSession = false
    }

    fun startSession(
        accountId: String?,
        scope: CoroutineScope,
        accounts: List<ApiAccountEntity>,
        smartApiPool: SmartApiPool,
        accountRepository: SecureApiAccountRepository,
        usageTracker: ModelUsageTracker
    ) {
        if (accountId == null) {
            errorMessage = "Select an API account in Settings before starting Live transcription."
            return
        }
        // This operation intentionally outlives the LaunchedEffect that consumes the trigger.
        scope.launch {
            isConnecting = true
            isTranscribing = false
            transcript = ""
            interimText = ""
            languageCode = null
            errorMessage = null
            diagnostic = null
            try {
                val sessionAccount = smartApiPool.candidates(
                    accounts, GeminiLiveTranscriptionClient.MODEL_ID, accountId
                ).firstOrNull()
                    ?: throw IllegalStateException("No API account is currently available for Live transcription.")
                smartApiPool.recordAttempt(sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID)
                val requestKey = accountRepository.readApiKey(sessionAccount.id)
                try {
                    session = client.start(
                        requestKey,
                        object : GeminiLiveTranscriptionClient.Callbacks {
                            override fun onConnecting() {
                                isConnecting = true
                            }

                            override fun onDiagnostic(message: String) {
                                diagnostic = message
                            }

                            override fun onReady() {
                                isConnecting = false
                                isTranscribing = true
                                usageTracker.recordRequest(
                                    sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID
                                )
                                smartApiPool.recordSuccess(
                                    sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID
                                )
                            }

                            override fun onInterim(text: String) {
                                interimText = text
                            }

                            override fun onFinal(text: String, languageCode: String?) {
                                if (text.isNotBlank()) {
                                    transcript = appendLiveTranscript(transcript, text)
                                }
                                if (!languageCode.isNullOrBlank()) {
                                    this@LiveTranscriptionFeatureController.languageCode = languageCode
                                }
                                interimText = ""
                            }

                            override fun onStopped() {
                                if (isConnecting && errorMessage == null) {
                                    errorMessage = "Live session ended before microphone capture started. No server or network error was received; please retry while the app stays in the foreground."
                                }
                                isConnecting = false
                                isTranscribing = false
                                session = null
                                interimText = ""
                            }

                            override fun onError(message: String) {
                                onError(message, null)
                            }

                            override fun onError(message: String, httpStatus: Int?) {
                                if (httpStatus != null) {
                                    smartApiPool.recordFailure(
                                        sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID, httpStatus
                                    )
                                }
                                errorMessage = message
                                isConnecting = false
                                isTranscribing = false
                            }
                        }
                    )
                } finally {
                    requestKey.fill(0)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errorMessage = error.message ?: "Unable to start Live transcription."
                isConnecting = false
                isTranscribing = false
            }
        }
    }

    fun stopSession() {
        session?.stop()
    }

    fun clearTranscript() {
        transcript = ""
        languageCode = null
    }
}


internal fun appendLiveTranscript(current: String, next: String): String {
    if (next.isBlank()) return current
    return if (current.isBlank()) next else "$current\n$next"
}
