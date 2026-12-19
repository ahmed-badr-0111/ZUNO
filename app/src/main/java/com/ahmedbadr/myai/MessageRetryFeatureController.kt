package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSettingsCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns retry and regeneration workflows. GenerationViewModel remains the single owner
 * of streaming execution and its lifecycle.
 */
internal class MessageRetryFeatureController(
    private val localData: LocalDataRepository,
    private val imageStore: GeminiImageAttachmentStore,
    private val generationOwner: GenerationViewModel
) {
    var errorText by mutableStateOf<String?>(null)
        private set

    fun clearError() {
        errorText = null
    }

    fun retryLastGeneration(
        onStartStreaming: (RetryContext, Boolean, Boolean) -> Unit
    ) {
        val context = generationOwner.retryContext.value ?: return
        errorText = null
        onStartStreaming(context, true, false)
    }

    fun retryInterruptedMessage(
        userMessage: MessageEntity,
        accountId: String?,
        isSending: Boolean,
        selectedConversationId: String?,
        selectedModelId: String,
        onStartStreaming: (RetryContext, Boolean, Boolean) -> Unit
    ) {
        val selectedAccount = accountId ?: return
        if (isSending || selectedConversationId != userMessage.conversationId) return
        val modelId = userMessage.modelId
            ?.takeIf { ModelCapabilityRegistry.find(it) != null }
            ?: selectedModelId
        val context = RetryContext(
            conversationId = userMessage.conversationId,
            accountId = selectedAccount,
            modelId = modelId,
            message = userMessage.content,
            settings = ModelSettingsCodec.decode(modelId, userMessage.generationSettingsJson),
            attachmentsJson = userMessage.attachmentsJson
        )
        errorText = null
        generationOwner.retryContext.value = context
        onStartStreaming(context, true, false)
    }

    fun regenerate(
        userMessage: MessageEntity,
        accountId: String?,
        isSending: Boolean,
        selectedConversationId: String?,
        selectedModelId: String,
        currentModelSettings: ModelGenerationSettings?,
        onStartStreaming: (RetryContext, Boolean, Boolean) -> Unit
    ) {
        val selectedAccount = accountId ?: return
        if (isSending || selectedConversationId != userMessage.conversationId) return

        // Regeneration targets the currently selected model, retaining only compatible
        // settings from the original user turn.
        val modelId = selectedModelId
        val settings = userMessage.generationSettingsJson?.let {
            ModelSettingsCodec.decode(modelId, it)
        } ?: currentModelSettings ?: ModelCapabilityRegistry.defaultSettings(modelId)

        errorText = null
        generationOwner.launch {
            try {
                val removed = localData.deleteMessagesAfter(userMessage.id)
                val stillReferencedNames = localData.observeMessages(userMessage.conversationId)
                    .first()
                    .flatMap { stored ->
                        stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                    }
                    .map { it.fileName }
                    .toSet()
                val orphanedImages = removed.flatMap { stored ->
                    stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                }.filterNot { it.fileName in stillReferencedNames }
                imageStore.delete(orphanedImages.distinctBy { it.fileName })

                val context = RetryContext(
                    conversationId = userMessage.conversationId,
                    accountId = selectedAccount,
                    modelId = modelId,
                    message = userMessage.content,
                    settings = settings,
                    attachmentsJson = userMessage.attachmentsJson
                )
                generationOwner.retryContext.value = context
                errorText = null
                onStartStreaming(context, false, true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errorText = error.message ?: "Unable to regenerate this response."
            }
        }
    }
}
