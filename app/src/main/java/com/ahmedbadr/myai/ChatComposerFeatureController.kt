package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSettingsCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Consolidated from ChatComposerFeatureController.kt
/**
 * Owns the chat composer draft, edit lifecycle, and send orchestration.
 * GenerationViewModel remains responsible for streaming execution.
 */
internal class ChatComposerFeatureController(
    private val localData: LocalDataRepository,
    private val imageStore: GeminiImageAttachmentStore,
    private val imageFeature: ImageAttachmentFeatureController,
    private val generationOwner: GenerationViewModel,
    private val retryFeature: MessageRetryFeatureController
) {
    var draft by mutableStateOf("")
        private set

    private var composerToolsExpandedState by mutableStateOf(false)
    val composerToolsExpanded: Boolean
        get() = composerToolsExpandedState

    var isPreparingSend by mutableStateOf(false)
        private set

    var editingMessageId by mutableStateOf<String?>(null)
        private set

    val isEditingMessage: Boolean
        get() = editingMessageId != null

    fun updateDraft(value: String) {
        draft = value
    }

    fun setComposerToolsExpanded(expanded: Boolean) {
        composerToolsExpandedState = expanded
    }

    fun resetDraft(scope: CoroutineScope) {
        discardCurrentDraft(scope)
    }

    fun cancelEditing(scope: CoroutineScope) {
        discardCurrentDraft(scope)
    }

    fun beginEditing(message: MessageEntity, scope: CoroutineScope) {
        discardCurrentDraft(scope)
        val originalImages = message.attachmentsJson
            ?.let(imageStore::decodeMetadata)
            .orEmpty()
        editingMessageId = message.id
        draft = message.content
        imageFeature.beginEditing(originalImages)
    }

    fun startSendingDraft(
        accountId: String?,
        selectedConversationId: String?,
        selectedModelId: String,
        currentModelSettings: ModelGenerationSettings?,
        messages: List<MessageEntity>,
        onConversationSelected: (String) -> Unit,
        onStartStreaming: (RetryContext, Boolean, Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val message = draft.trim()
        val selectedAccountId = accountId ?: return
        val editingId = editingMessageId
        if (message.isBlank() && imageFeature.selectedImages.isEmpty()) return

        retryFeature.clearError()
        val sourceMessage = editingId?.let { id -> messages.firstOrNull { it.id == id } }
        val modelId = if (editingId != null) {
            ModelCapabilityRegistry.resolveChatModelId(sourceMessage?.modelId, selectedModelId)
        } else {
            selectedModelId
        }
        val settings = if (modelId == selectedModelId) {
            currentModelSettings ?: ModelCapabilityRegistry.defaultSettings(modelId)
        } else {
            ModelCapabilityRegistry.defaultSettings(modelId)
        }
        val (imagesBeingSent, attachmentsJson) = imageFeature.takeForSend()
        val retainedNames = imagesBeingSent.map { it.fileName }.toSet()
        draft = ""
        isPreparingSend = true

        generationOwner.launch {
            try {
                val conversationId = selectedConversationId
                    ?: localData.createConversation(selectedModelId = modelId).id
                onConversationSelected(conversationId)
                val retry = RetryContext(
                    conversationId = conversationId,
                    accountId = selectedAccountId,
                    modelId = modelId,
                    message = message,
                    settings = settings,
                    attachmentsJson = attachmentsJson
                )

                if (editingId != null) {
                    try {
                        val oldImages = sourceMessage?.attachmentsJson
                            ?.let(imageStore::decodeMetadata)
                            .orEmpty()
                        val removed = localData.replaceMessageAndDeleteFollowing(
                            editingId,
                            message,
                            attachmentsJson,
                            ModelSettingsCodec.encode(settings)
                        )
                        val stillReferencedNames = localData.observeMessages(conversationId)
                            .first()
                            .flatMap { stored ->
                                stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                            }
                            .map { it.fileName }
                            .toSet() + retainedNames
                        val noLongerOwnedImages = removed.flatMap { stored ->
                            stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                        } + oldImages

                        imageFeature.completeEditSave(
                            candidates = noLongerOwnedImages,
                            stillReferencedNames = stillReferencedNames
                        )
                        editingMessageId = null
                        generationOwner.retryContext.value = retry
                        onStartStreaming(retry, false, true)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        draft = message
                        imageFeature.restoreAfterFailedSend(imagesBeingSent)
                        onError(error.message ?: "Unable to edit this message.")
                    }
                } else {
                    generationOwner.retryContext.value = retry
                    onStartStreaming(retry, false, false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                draft = message
                imageFeature.restoreAfterFailedSend(imagesBeingSent)
                onError(error.message ?: "Unable to send this message.")
            } finally {
                isPreparingSend = false
            }
        }
    }

    private fun restoreSavedState(savedDraft: String, toolsExpanded: Boolean) {
        draft = savedDraft
        composerToolsExpandedState = toolsExpanded
    }

    companion object {
        fun saver(create: () -> ChatComposerFeatureController): Saver<ChatComposerFeatureController, Any> =
            listSaver(
                save = { controller -> listOf(controller.draft, controller.composerToolsExpanded) },
                restore = { saved ->
                    create().also { controller ->
                        controller.restoreSavedState(
                            savedDraft = saved[0] as String,
                            toolsExpanded = saved[1] as Boolean
                        )
                    }
                }
            )
    }

    private fun discardCurrentDraft(scope: CoroutineScope) {
        val discardedImages = imageFeature.discardDraft()
        scope.launch { imageStore.delete(discardedImages) }
        editingMessageId = null
        draft = ""
    }
}

// Consolidated from MessageRetryFeatureController.kt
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
