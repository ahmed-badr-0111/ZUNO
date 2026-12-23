package com.ahmedbadr.myai

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.mutableStateOf
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.data.repository.MemorySuggestionGenerator
import com.ahmedbadr.myai.gemini.GeminiChatRepository
import com.ahmedbadr.myai.gemini.GeminiGroundingMetadata
import com.ahmedbadr.myai.gemini.ErrorRecoveryAction
import com.ahmedbadr.myai.gemini.GeminiErrorExplainer
import com.ahmedbadr.myai.gemini.GeminiOperation
import com.ahmedbadr.myai.gemini.GeminiApiException
import com.ahmedbadr.myai.gemini.GeminiTtsException
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.gemini.StoredGeminiDocument
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import com.ahmedbadr.myai.gemini.isRecoverableApiKeyReadFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch


/**
 * Identifies the generation that currently owns shared streaming UI state.
 *
 * A cancelled coroutine may still execute its catch/finally blocks after a newer
 * generation has started. Only the current run is allowed to publish or clear state.
 */
internal class GenerationRunOwnership {
    private val guard = MonotonicOperationGuard()

    fun begin(): Long = guard.begin()

    fun invalidate(): Long = guard.invalidate()

    fun isCurrent(runId: Long): Boolean = guard.isCurrent(runId)

    fun current(): Long = guard.current()
}



/**
 * Returns the latest user turn when a conversation ends with an unanswered
 * user message or an explicitly saved partial model response.
 *
 * A completed model response always closes the latest turn.
 */
internal fun findInterruptedUserMessage(messages: List<MessageEntity>): MessageEntity? {
    val lastMessage = messages.lastOrNull() ?: return null
    return when {
        lastMessage.role == "user" -> lastMessage
        lastMessage.role in setOf("model", "assistant") && lastMessage.status == "partial" ->
            messages.lastOrNull { it.role == "user" }
        else -> null
    }
}


/**
 * UI state for a response that was interrupted and may be saved separately.
 * Only clear the currently displayed text when it is the exact content that
 * was successfully persisted; a newer response must remain untouched.
 */
data class PartialResponseUiState(
    val text: String,
    val isSaved: Boolean
) {
    fun afterSave(success: Boolean, savedContent: String): PartialResponseUiState {
        if (!success || text != savedContent) return this
        return copy(text = "", isSaved = true)
    }
}

internal class GenerationViewModel(
    private val localData: LocalDataRepository,
    private val chatRepository: GeminiChatRepository,
    private val accountRepository: SecureApiAccountRepository,
    private val usageTracker: ModelUsageTracker,
    private val memorySuggestionGenerator: MemorySuggestionGenerator,
    private val apiPool: SmartApiPool? = null
) : ViewModel() {
    private val generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val selectedConversationId = mutableStateOf<String?>(null)
    val isSending = mutableStateOf(false)
    val isPreparingSend = mutableStateOf(false)
    val isSavingPartial = mutableStateOf(false)
    val streamingText = mutableStateOf("")
    val streamingGrounding = mutableStateOf<GeminiGroundingMetadata?>(null)
    val retryContext = mutableStateOf<RetryContext?>(null)
    val partialSaved = mutableStateOf(false)
    val errorText = mutableStateOf<String?>(null)
    val errorRecoveryAction = mutableStateOf(ErrorRecoveryAction.NONE)
    val errorIsWarning = mutableStateOf(false)
    val memoryStatus = mutableStateOf<String?>(null)
    val editingMessageId = mutableStateOf<String?>(null)
    val editingOriginalImageNames = mutableStateOf<Set<String>>(emptySet())
    val editingOriginalDocumentNames = mutableStateOf<Set<String>>(emptySet())
    val selectedImages = mutableStateOf<List<StoredGeminiImage>>(emptyList())
    val selectedDocuments = mutableStateOf<List<StoredGeminiDocument>>(emptyList())
    val showSharedPresets = mutableStateOf(false)
    val backupBusy = mutableStateOf(false)
    val backupStatus = mutableStateOf<String?>(null)
    val pendingPostBackupImportTarget = mutableStateOf<PostBackupImportTarget?>(null)
    val postBackupImportEventId = mutableStateOf(0L)

    private var activeJob: Job? = null
    private var preparingJob: Job? = null
    private val generationOwnership = GenerationRunOwnership()

    fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        generationScope.launch(block = block)

    fun recordCompletedBackupImport(target: PostBackupImportTarget) {
        pendingPostBackupImportTarget.value = target
        postBackupImportEventId.value += 1L
    }

    fun cancelGeneration() {
        preparingJob?.cancel()
        activeJob?.cancel()
    }

    fun isCurrentRun(runId: Long): Boolean = generationOwnership.isCurrent(runId)

    fun launchPreparation(block: suspend CoroutineScope.(runId: Long) -> Unit): Boolean {
        if (isSending.value || isPreparingSend.value) return false
        val prepRunId = generationOwnership.begin()
        preparingJob?.cancel()
        activeJob?.cancel()
        activeJob = null
        isPreparingSend.value = true
        val job = generationScope.launch(start = CoroutineStart.LAZY) {
            try {
                block(prepRunId)
            } finally {
                if (generationOwnership.isCurrent(prepRunId)) {
                    isPreparingSend.value = false
                    preparingJob = null
                }
            }
        }
        preparingJob = job
        job.start()
        return true
    }

    fun clearError() {
        errorText.value = null
        errorRecoveryAction.value = ErrorRecoveryAction.NONE
        errorIsWarning.value = false
    }

    fun clearRetryContext() {
        generationOwnership.invalidate()
        preparingJob?.cancel()
        preparingJob = null
        activeJob?.cancel()
        activeJob = null
        isPreparingSend.value = false
        isSavingPartial.value = false
        isSending.value = false
        retryContext.value = null
        errorText.value = null
        errorRecoveryAction.value = ErrorRecoveryAction.NONE
        errorIsWarning.value = false
        streamingText.value = ""
        streamingGrounding.value = null
        partialSaved.value = false
    }

    fun startStreaming(
        context: RetryContext,
        retry: Boolean,
        existingMessage: Boolean = false,
        memoryEnabled: Boolean,
        memorySuggestionsEnabled: Boolean,
        expectedRunId: Long? = null
    ) {
        if (expectedRunId != null) {
            if (!generationOwnership.isCurrent(expectedRunId)) return
            preparingJob = null
            isPreparingSend.value = false
        } else {
            preparingJob?.cancel()
            preparingJob = null
            isPreparingSend.value = false
        }
        isSavingPartial.value = false
        val runId = generationOwnership.begin()
        activeJob?.cancel()
        streamingText.value = ""
        streamingGrounding.value = null
        errorText.value = null
        errorRecoveryAction.value = ErrorRecoveryAction.NONE
        errorIsWarning.value = false
        partialSaved.value = false
        retryContext.value = context
        isSending.value = true
        val job = generationScope.launch(start = CoroutineStart.LAZY) {
            var completed = false
            var actualAccountId = context.accountId
            var lastFinishReason: String? = null
            try {
                val memoryContext = if (memoryEnabled) {
                    localData.activeMemories().joinToString("\n") { "- ${it.title}: ${it.content}" }
                } else ""
                val stream = if (retry) {
                    chatRepository.retryLastMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
                        featureFlags = context.featureFlags,
                        memoryContext = memoryContext
                    )
                } else if (existingMessage) {
                    chatRepository.streamExistingMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
                        featureFlags = context.featureFlags,
                        memoryContext = memoryContext
                    )
                } else {
                    chatRepository.streamMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        message = context.message,
                        settings = context.settings,
                        attachmentsJson = context.attachmentsJson,
                        featureFlags = context.featureFlags,
                        memoryContext = memoryContext
                    )
                }
                stream.collect { event ->
                    if (event.finishReason != null) lastFinishReason = event.finishReason
                    event.accountId?.let { actualAccountId = it }
                    if (generationOwnership.isCurrent(runId) && event.text.isNotEmpty()) {
                        streamingText.value += event.text
                    }
                    if (generationOwnership.isCurrent(runId) && event.grounding != null) {
                        streamingGrounding.value = (streamingGrounding.value ?: GeminiGroundingMetadata()).merge(event.grounding)
                    }
                }
                completed = true
                if (generationOwnership.isCurrent(runId) && memoryEnabled && memorySuggestionsEnabled && streamingText.value.isNotBlank()) {
                    val completedReply = streamingText.value
                    generationScope.launch {
                        var suggestionKey: ByteArray? = null
                        try {
                            val exchange = localData.observeMessages(context.conversationId).first()
                            val latestUser = exchange.lastOrNull { it.role == "user" }?.content.orEmpty()
                            if (latestUser.isNotBlank()) {
                                val suggestions = if (apiPool != null) {
                                    val accounts = localData.observeApiAccounts().first()
                                    runPooledApiRequestWithUsage(
                                        pool = apiPool,
                                        accounts = accounts,
                                        preferredAccountId = actualAccountId,
                                        modelId = context.modelId,
                                        accountRepository = accountRepository,
                                        usageTracker = usageTracker
                                    ) { apiKey, onRequestAccepted, onTokenUsage ->
                                        memorySuggestionGenerator.suggest(
                                            modelId = context.modelId,
                                            apiKey = apiKey,
                                            userMessage = latestUser,
                                            assistantReply = completedReply,
                                            onRequestAccepted = onRequestAccepted,
                                            onTokenUsage = onTokenUsage
                                        )
                                    }.first
                                } else {
                                    suggestionKey = accountRepository.readApiKey(actualAccountId)
                                    try {
                                        memorySuggestionGenerator.suggest(
                                            modelId = context.modelId,
                                            apiKey = suggestionKey!!,
                                            userMessage = latestUser,
                                            assistantReply = completedReply,
                                            onRequestAccepted = { usageTracker.recordRequest(actualAccountId, context.modelId) },
                                            onTokenUsage = { tokens -> usageTracker.recordTokenUsage(actualAccountId, context.modelId, tokens) }
                                        )
                                    } finally {
                                        suggestionKey?.fill(0)
                                    }
                                }
                                suggestions.forEach { (title, content) ->
                                    localData.addMemory(title, content, source = "suggested", status = "pending")
                                }
                                if (suggestions.isNotEmpty()) memoryStatus.value = "New memory suggestions are waiting for your approval."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // Memory suggestions are optional and must never turn a successful chat into a failure.
                        } finally {
                            suggestionKey?.fill(0)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                if (generationOwnership.isCurrent(runId)) {
                    errorText.value = if (streamingText.value.isNotBlank()) {
                        "Response stopped. You can save the partial text or retry."
                    } else {
                        "Generation stopped. You can retry the last message."
                    }
                    errorRecoveryAction.value = ErrorRecoveryAction.RETRY
                    errorIsWarning.value = false
                }
                throw cancelled
            } catch (error: Exception) {
                if (generationOwnership.isCurrent(runId)) {
                    val explained = explainGeminiErrorDetails(
                        error,
                        GeminiOperation.CHAT,
                        hasPartialResponse = streamingText.value.isNotBlank()
                    )
                    errorText.value = explained.message
                    errorRecoveryAction.value = explained.action
                    errorIsWarning.value = explained.isWarningOnly
                }
            } finally {
                if (generationOwnership.isCurrent(runId)) {
                    if (completed) {
                        streamingText.value = ""
                        streamingGrounding.value = null
                        retryContext.value = null
                        partialSaved.value = false
                        val abnormalFinish = GeminiErrorExplainer.explainAbnormalFinishReason(lastFinishReason)
                        if (abnormalFinish != null) {
                            errorText.value = abnormalFinish.message
                            errorRecoveryAction.value = abnormalFinish.action
                            errorIsWarning.value = abnormalFinish.isWarningOnly
                        } else {
                            errorText.value = null
                            errorRecoveryAction.value = ErrorRecoveryAction.NONE
                            errorIsWarning.value = false
                        }
                    }
                    isSending.value = false
                    activeJob = null
                }
            }
        }
        activeJob = job
        job.start()
    }

    fun savePartialResponse() {
        if (isSavingPartial.value || partialSaved.value) return
        val context = retryContext.value ?: return
        val content = streamingText.value
        if (content.isBlank()) return
        val expectedRunId = generationOwnership.current()
        isSavingPartial.value = true
        generationScope.launch {
            try {
                chatRepository.savePartialResponse(
                    conversationId = context.conversationId,
                    modelId = context.modelId,
                    content = content
                )
                if (generationOwnership.isCurrent(expectedRunId)) {
                    val savedState = PartialResponseUiState(
                        text = streamingText.value,
                        isSaved = partialSaved.value
                    ).afterSave(success = true, savedContent = content)
                    streamingText.value = savedState.text
                    partialSaved.value = savedState.isSaved
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generationOwnership.isCurrent(expectedRunId)) {
                    errorText.value = error.message ?: "Unable to save partial response"
                }
            } finally {
                if (generationOwnership.isCurrent(expectedRunId)) {
                    isSavingPartial.value = false
                }
            }
        }
    }

    override fun onCleared() {
        generationScope.cancel()
        super.onCleared()
    }
}
