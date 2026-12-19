package com.ahmedbadr.myai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.ahmedbadr.myai.gemini.VoiceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Consolidated from LiveSessionRuntimeHost.kt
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

// Consolidated from LiveSessionPanels.kt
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
