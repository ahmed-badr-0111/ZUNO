package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import kotlinx.coroutines.CoroutineScope

/**
 * Coordinates chat send/retry workflows and media-consent confirmations at the app boundary.
 *
 * Feature controllers retain ownership of their state and operations. This coordinator
 * supplies the current screen selections and connects their callbacks without changing
 * request payloads, persistence ordering, or session permission behavior.
 */
internal class AppInteractionCoordinator(
    private val generationOwner: GenerationViewModel,
    private val memoryFeature: MemoryFeatureController,
    private val composerFeature: ChatComposerFeatureController,
    private val retryFeature: MessageRetryFeatureController,
    private val mediaPrivacyFeature: MediaPrivacyFeatureController,
    private val audioFeature: AudioFeatureController,
    private val liveVoiceFeature: LiveVoiceFeatureController,
    private val liveTranscriptionFeature: LiveTranscriptionFeatureController,
    private val ttsFeature: TtsFeatureController
) {
    fun startStreaming(
        context: RetryContext,
        retry: Boolean,
        existingMessage: Boolean = false
    ) {
        generationOwner.startStreaming(
            context = context,
            retry = retry,
            existingMessage = existingMessage,
            memoryEnabled = memoryFeature.memoryEnabled,
            memorySuggestionsEnabled = memoryFeature.suggestionsEnabled
        )
    }

    fun startSendingDraft(
        accountId: String?,
        selectedConversationId: String?,
        selectedModelId: String,
        currentModelSettings: ModelGenerationSettings?,
        messages: List<MessageEntity>,
        onConversationSelected: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        composerFeature.startSendingDraft(
            accountId = accountId,
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            currentModelSettings = currentModelSettings,
            messages = messages,
            onConversationSelected = onConversationSelected,
            onStartStreaming = ::startStreaming,
            onError = onError
        )
    }

    fun confirmImagePrivacy(onConfirmed: () -> Unit) {
        mediaPrivacyFeature.confirmImagePrivacy(onConfirmed)
    }

    fun confirmAudioTranscriptionPrivacy(
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        scope: CoroutineScope
    ) {
        mediaPrivacyFeature.confirmAudioTranscriptionPrivacy(audioFeature, accountId, accounts, scope)
    }

    fun confirmAudioAnalysisPrivacy(
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        instruction: String,
        scope: CoroutineScope
    ) {
        mediaPrivacyFeature.confirmAudioAnalysisPrivacy(audioFeature, accountId, accounts, instruction, scope)
    }

    fun confirmLiveVoicePrivacy(
        hasMicrophonePermission: Boolean,
        requestMicrophonePermission: () -> Unit
    ) {
        mediaPrivacyFeature.confirmLiveVoicePrivacy(
            liveVoiceFeature,
            hasMicrophonePermission,
            requestMicrophonePermission
        )
    }

    fun confirmLiveTranscriptionPrivacy(requestMicrophonePermission: () -> Unit) {
        mediaPrivacyFeature.confirmLiveTranscriptionPrivacy(
            liveTranscriptionFeature,
            requestMicrophonePermission
        )
    }

    fun confirmTtsPrivacy(
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        scope: CoroutineScope
    ) {
        mediaPrivacyFeature.confirmTtsPrivacy(ttsFeature, accountId, accounts, scope)
    }

    fun startRegenerating(
        userMessage: MessageEntity,
        accountId: String?,
        isSending: Boolean,
        selectedConversationId: String?,
        selectedModelId: String,
        currentModelSettings: ModelGenerationSettings?
    ) {
        retryFeature.regenerate(
            userMessage = userMessage,
            accountId = accountId,
            isSending = isSending,
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            currentModelSettings = currentModelSettings,
            onStartStreaming = ::startStreaming
        )
    }

    fun retryInterruptedMessage(
        userMessage: MessageEntity,
        accountId: String?,
        isSending: Boolean,
        selectedConversationId: String?,
        selectedModelId: String
    ) {
        retryFeature.retryInterruptedMessage(
            userMessage = userMessage,
            accountId = accountId,
            isSending = isSending,
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            onStartStreaming = ::startStreaming
        )
    }

    fun retryLastGeneration() {
        retryFeature.retryLastGeneration(::startStreaming)
    }
}
