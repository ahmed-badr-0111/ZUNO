package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.LiveVoiceSession
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.gemini.VoiceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Owns Live Voice privacy/permission flow, session lifecycle, callback state, and API-pool accounting.
 * Conversation creation/selection and message persistence remain explicit app integrations.
 */
internal class LiveVoiceFeatureController(
    private val client: GeminiLiveVoiceClient
) {
    var showPrivacyDialog by mutableStateOf(false)
        private set
    var shouldStartSession by mutableStateOf(false)
        private set
    var isConnecting by mutableStateOf(false)
        private set
    var status by mutableStateOf(VoiceStatus.STOPPED)
        private set
    var inputText by mutableStateOf("")
        private set
    var inputInterim by mutableStateOf("")
        private set
    var assistantText by mutableStateOf("")
        private set
    private var assistantPending by mutableStateOf("")
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var isMuted by mutableStateOf(false)
        private set
    var session by mutableStateOf<LiveVoiceSession?>(null)
        private set
    var conversationId by mutableStateOf<String?>(null)
        private set

    fun requestStart(suppressPrivacyNotice: Boolean, onConfirmWithoutDialog: () -> Unit) {
        if (suppressPrivacyNotice) onConfirmWithoutDialog() else showPrivacyDialog = true
    }

    fun dismissPrivacyDialog() {
        showPrivacyDialog = false
    }

    fun confirmPrivacy(
        savePrivacyNoticeChoice: () -> Unit,
        hasMicrophonePermission: Boolean,
        requestMicrophonePermission: () -> Unit
    ) {
        savePrivacyNoticeChoice()
        showPrivacyDialog = false
        errorMessage = null
        if (hasMicrophonePermission) {
            shouldStartSession = true
        } else {
            requestMicrophonePermission()
        }
    }

    fun onMicrophonePermissionResult(granted: Boolean) {
        if (granted) {
            shouldStartSession = true
        } else {
            errorMessage = "Microphone permission was denied. Allow microphone access to use Live voice."
        }
    }

    fun consumeStartRequest() {
        shouldStartSession = false
    }

    fun startSession(
        accountId: String?,
        selectedConversationId: String?,
        selectedModelId: String,
        scope: CoroutineScope,
        accounts: List<ApiAccountEntity>,
        smartApiPool: SmartApiPool,
        accountRepository: SecureApiAccountRepository,
        usageTracker: ModelUsageTracker,
        isForeground: () -> Boolean,
        createConversation: suspend (String) -> String,
        onConversationSelected: (String) -> Unit,
        onInputTranscriptCommitted: (String, String) -> Unit,
        onAssistantTurnCompleted: (String, String) -> Unit
    ) {
        if (accountId == null) {
            errorMessage = "Select an API account in Settings before starting Live voice."
            return
        }
        // This operation intentionally outlives the LaunchedEffect that consumes the trigger.
        scope.launch {
            if (!isForeground()) {
                errorMessage = "Return to ZUNO before starting a live voice call."
                return@launch
            }
            isConnecting = true
            status = VoiceStatus.CONNECTING
            inputText = ""
            inputInterim = ""
            assistantText = ""
            assistantPending = ""
            errorMessage = null
            isMuted = false
            session?.stop()
            try {
                val activeConversationId = selectedConversationId ?: createConversation(selectedModelId)
                onConversationSelected(activeConversationId)
                conversationId = activeConversationId

                val sessionAccount = smartApiPool.candidates(
                    accounts, GeminiLiveVoiceClient.MODEL_ID, accountId
                ).firstOrNull()
                    ?: throw IllegalStateException("No API account is currently available for Live voice.")
                smartApiPool.recordAttempt(sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID)
                val requestKey = accountRepository.readApiKey(sessionAccount.id)
                try {
                    if (!isForeground()) {
                        errorMessage = "The app left the foreground before the voice connection started."
                        val resetState = LiveVoiceLaunchState(
                            isConnecting = isConnecting,
                            conversationId = conversationId
                        ).afterForegroundExit()
                        isConnecting = resetState.isConnecting
                        status = VoiceStatus.STOPPED
                        conversationId = resetState.conversationId
                        return@launch
                    }
                    session = client.start(
                        requestKey,
                        object : GeminiLiveVoiceClient.Callbacks {
                            override fun onConnecting() {
                                isConnecting = true
                                status = VoiceStatus.CONNECTING
                            }

                            override fun onReady() {
                                isConnecting = false
                                status = VoiceStatus.LISTENING
                                usageTracker.recordRequest(
                                    sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID
                                )
                                smartApiPool.recordSuccess(
                                    sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID
                                )
                            }

                            override fun onStatus(status: VoiceStatus) {
                                this@LiveVoiceFeatureController.status = status
                                isMuted = status == VoiceStatus.MUTED
                            }

                            override fun onInputTranscript(text: String, interim: Boolean) {
                                if (interim) {
                                    inputInterim = text
                                } else if (text.isNotBlank()) {
                                    inputText = if (inputText.isBlank()) text else inputText + "\n" + text
                                    inputInterim = ""
                                    onInputTranscriptCommitted(activeConversationId, text)
                                }
                            }

                            override fun onOutputTranscript(text: String) {
                                if (text.isNotBlank()) {
                                    assistantPending += text
                                    assistantText = assistantPending
                                }
                            }

                            override fun onTurnComplete() {
                                val completedText = assistantPending.trim()
                                assistantPending = ""
                                assistantText = ""
                                if (completedText.isNotBlank()) {
                                    onAssistantTurnCompleted(activeConversationId, completedText)
                                }
                            }

                            override fun onSessionEnding() {
                                errorMessage = "Gemini is ending this connection. The current call will stop safely."
                            }

                            override fun onError(message: String) {
                                onError(message, null, null)
                            }

                            override fun onError(message: String, httpStatus: Int?) {
                                onError(message, httpStatus, null)
                            }

                            override fun onError(
                                message: String,
                                httpStatus: Int?,
                                retryAfterSeconds: Long?
                            ) {
                                if (httpStatus != null) {
                                    smartApiPool.recordFailure(
                                        sessionAccount.id,
                                        GeminiLiveVoiceClient.MODEL_ID,
                                        httpStatus,
                                        retryAfterSeconds
                                    )
                                }
                                errorMessage = message
                                isConnecting = false
                            }

                            override fun onTokenUsage(totalTokens: Int) {
                                usageTracker.recordTokenUsage(
                                    sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID, totalTokens
                                )
                            }

                            override fun onStopped() {
                                isConnecting = false
                                status = VoiceStatus.STOPPED
                                session = null
                                conversationId = null
                                isMuted = false
                                inputInterim = ""
                                assistantPending = ""
                                assistantText = ""
                            }
                        }
                    )
                    if (!isForeground()) {
                        session?.stop()
                    }
                } finally {
                    requestKey.fill(0)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errorMessage = error.message ?: "Unable to start Live voice."
                isConnecting = false
                status = VoiceStatus.STOPPED
                conversationId = null
            }
        }
    }

    fun reportPersistenceError(message: String) {
        errorMessage = message
    }

    fun toggleMute() {
        val nextMuted = !isMuted
        session?.setMuted(nextMuted)
        isMuted = nextMuted
    }

    fun stopSession() {
        session?.stop()
    }

    fun stopIfConversationChanged(selectedConversationId: String?) {
        if (conversationId != null && selectedConversationId != conversationId) {
            session?.stop()
        }
    }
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
