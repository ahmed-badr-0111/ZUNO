package com.ahmedbadr.myai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Holds permission-launch actions created by the Compose Activity Result APIs.
 * The launchers themselves stay owned by the composition that registers them.
 */
internal class LiveSessionPermissionRequests {
    var requestLiveTranscription: (() -> Unit)? = null
    var requestLiveVoice: (() -> Unit)? = null
}

/**
 * Coordinates Live Voice and Live Transcription startup, permissions, lifecycle cleanup,
 * and persistence of completed voice turns without taking ownership away from their feature controllers.
 */
@Composable
internal fun LiveSessionRuntimeHost(
    liveTranscriptionFeature: LiveTranscriptionFeatureController,
    liveVoiceFeature: LiveVoiceFeatureController,
    selectedAccountId: String?,
    selectedConversationId: String?,
    selectedModelId: String,
    accounts: List<ApiAccountEntity>,
    smartApiPool: SmartApiPool,
    accountRepository: SecureApiAccountRepository,
    usageTracker: ModelUsageTracker,
    localData: LocalDataRepository,
    scope: CoroutineScope,
    permissionRequests: LiveSessionPermissionRequests,
    onConversationSelected: (String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val transcriptionPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        liveTranscriptionFeature.onMicrophonePermissionResult(granted)
    }
    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        liveVoiceFeature.onMicrophonePermissionResult(granted)
    }

    SideEffect {
        permissionRequests.requestLiveTranscription = {
            transcriptionPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
        permissionRequests.requestLiveVoice = {
            voicePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(permissionRequests) {
        onDispose {
            permissionRequests.requestLiveTranscription = null
            permissionRequests.requestLiveVoice = null
        }
    }

    LaunchedEffect(liveTranscriptionFeature.shouldStartSession) {
        if (liveTranscriptionFeature.shouldStartSession) {
            liveTranscriptionFeature.consumeStartRequest()
            liveTranscriptionFeature.startSession(
                accountId = selectedAccountId,
                scope = lifecycleOwner.lifecycleScope,
                accounts = accounts,
                smartApiPool = smartApiPool,
                accountRepository = accountRepository,
                usageTracker = usageTracker
            )
        }
    }

    LaunchedEffect(liveVoiceFeature.shouldStartSession) {
        if (liveVoiceFeature.shouldStartSession) {
            liveVoiceFeature.consumeStartRequest()
            liveVoiceFeature.startSession(
                accountId = selectedAccountId,
                selectedConversationId = selectedConversationId,
                selectedModelId = selectedModelId,
                scope = lifecycleOwner.lifecycleScope,
                accounts = accounts,
                smartApiPool = smartApiPool,
                accountRepository = accountRepository,
                usageTracker = usageTracker,
                isForeground = {
                    lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                },
                createConversation = { modelId ->
                    localData.createConversation(selectedModelId = modelId).id
                },
                onConversationSelected = onConversationSelected,
                onInputTranscriptCommitted = { conversationId, text ->
                    scope.launch {
                        runCatching {
                            localData.appendMessage(
                                conversationId, "user", text, GeminiLiveVoiceClient.MODEL_ID
                            )
                        }.onFailure {
                            liveVoiceFeature.reportPersistenceError(
                                "Could not save the recognized speech to this conversation."
                            )
                        }
                    }
                },
                onAssistantTurnCompleted = { conversationId, text ->
                    scope.launch {
                        runCatching {
                            localData.appendMessage(
                                conversationId, "model", text, GeminiLiveVoiceClient.MODEL_ID
                            )
                        }.onFailure {
                            liveVoiceFeature.reportPersistenceError(
                                "Could not save Gemini's reply to this conversation."
                            )
                        }
                    }
                }
            )
        }
    }

    // Keep this effect stable for the screen lifetime. Keying it by session state would
    // dispose the effect immediately after assigning a session and stop that new session.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                liveTranscriptionFeature.stopSession()
                liveVoiceFeature.stopSession()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            liveTranscriptionFeature.stopSession()
            liveVoiceFeature.stopSession()
        }
    }

    LaunchedEffect(selectedConversationId) {
        liveTranscriptionFeature.stopSession()
        liveVoiceFeature.stopIfConversationChanged(selectedConversationId)
    }
}
