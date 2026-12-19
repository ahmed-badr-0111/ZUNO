package com.ahmedbadr.myai

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.GeminiApiException
import com.ahmedbadr.myai.gemini.GeminiChatRepository
import com.ahmedbadr.myai.gemini.GeminiTtsException
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

internal data class RetryContext(
    val conversationId: String,
    val accountId: String,
    val modelId: String,
    val message: String,
    val settings: ModelGenerationSettings,
    val attachmentsJson: String? = null
)

internal fun explainGeminiError(error: Exception): String {
    val raw = error.message.orEmpty()
    val normalized = raw.lowercase()
    return when {
        error is GeminiApiException && error.httpStatus == 429 ->
            "Gemini usage limit or request-rate limit reached. Check this model's quota, then retry later."
        error is GeminiApiException && error.httpStatus == 503 ->
            "Gemini is temporarily overloaded. Your partial response is kept here; please retry shortly."
        error is GeminiApiException && error.httpStatus in 500..599 ->
            "Gemini is temporarily unavailable (HTTP ${error.httpStatus}). Your partial response is kept here; please retry."
        error is GeminiApiException && error.httpStatus == 401 ->
            "Gemini rejected the API key (HTTP 401). Check the API account in Settings."
        error is GeminiApiException && error.httpStatus == 403 ->
            "Gemini denied this request (HTTP 403). Check API access, model availability, and project restrictions."
        "high demand" in normalized || "overloaded" in normalized ->
            "Gemini is currently experiencing high demand. Your partial response is kept here; please retry shortly."
        "unable to resolve host" in normalized || "timeout" in normalized || "network" in normalized ->
            "Network connection problem. Your partial response is kept here; check your connection and retry."
        else -> raw.ifBlank { "Unable to complete the Gemini response. Your partial response is kept here; please retry." }
    }
}

internal class GenerationViewModel(
    private val localData: LocalDataRepository,
    private val chatRepository: GeminiChatRepository,
    private val memoryFeature: MemoryFeatureController
) : ViewModel() {
    private val generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val selectedConversationId = mutableStateOf<String?>(null)
    val isSending = mutableStateOf(false)
    val streamingText = mutableStateOf("")
    val retryContext = mutableStateOf<RetryContext?>(null)
    val partialSaved = mutableStateOf(false)
    val errorText = mutableStateOf<String?>(null)
    private var activeJob: Job? = null
    private val generationOwnership = GenerationRunOwnership()

    fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        generationScope.launch(block = block)

    fun cancelGeneration() {
        activeJob?.cancel()
    }

    fun clearRetryContext() {
        generationOwnership.invalidate()
        activeJob?.cancel()
        activeJob = null
        isSending.value = false
        retryContext.value = null
        errorText.value = null
        streamingText.value = ""
        partialSaved.value = false
    }

    fun startStreaming(
        context: RetryContext,
        retry: Boolean,
        existingMessage: Boolean = false,
        memoryEnabled: Boolean,
        memorySuggestionsEnabled: Boolean
    ) {
        val runId = generationOwnership.begin()
        activeJob?.cancel()
        streamingText.value = ""
        errorText.value = null
        partialSaved.value = false
        retryContext.value = context
        isSending.value = true
        val job = generationScope.launch(start = CoroutineStart.LAZY) {
            var completed = false
            var actualAccountId = context.accountId
            try {
                val memoryContext = if (memoryEnabled) {
                    localData.activeMemories().joinToString("\\n") { "- ${it.title}: ${it.content}" }
                } else ""
                val stream = if (retry) {
                    chatRepository.retryLastMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
                        memoryContext = memoryContext
                    )
                } else if (existingMessage) {
                    chatRepository.streamExistingMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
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
                        memoryContext = memoryContext
                    )
                }
                stream.collect { event ->
                    event.accountId?.let { actualAccountId = it }
                    if (generationOwnership.isCurrent(runId) && event.text.isNotEmpty()) {
                        streamingText.value += event.text
                    }
                }
                completed = true
                if (generationOwnership.isCurrent(runId) && memoryEnabled && memorySuggestionsEnabled && streamingText.value.isNotBlank()) {
                    val completedReply = streamingText.value
                    generationScope.launch {
                        memoryFeature.suggestAfterReply(
                            conversationId = context.conversationId,
                            accountId = actualAccountId,
                            modelId = context.modelId,
                            assistantReply = completedReply
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                if (generationOwnership.isCurrent(runId)) {
                    errorText.value = if (streamingText.value.isNotBlank()) {
                        "Response stopped. You can save the partial text or retry."
                    } else {
                        "Generation stopped. You can retry the last message."
                    }
                }
                throw cancelled
            } catch (error: Exception) {
                if (generationOwnership.isCurrent(runId)) {
                    errorText.value = explainGeminiError(error)
                }
            } finally {
                if (generationOwnership.isCurrent(runId)) {
                    if (completed) {
                        streamingText.value = ""
                        retryContext.value = null
                        partialSaved.value = false
                        errorText.value = null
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
        val context = retryContext.value ?: return
        val content = streamingText.value
        if (content.isBlank() || partialSaved.value) return
        generationScope.launch {
            try {
                chatRepository.savePartialResponse(
                    conversationId = context.conversationId,
                    modelId = context.modelId,
                    content = content
                )
                val savedState = PartialResponseUiState(
                    text = streamingText.value,
                    isSaved = partialSaved.value
                ).afterSave(success = true, savedContent = content)
                streamingText.value = savedState.text
                partialSaved.value = savedState.isSaved
            } catch (error: Exception) {
                errorText.value = error.message ?: "Unable to save partial response"
            }
        }
    }

    override fun onCleared() {
        generationScope.cancel()
        super.onCleared()
    }
}


/**
 * Identifies the generation that currently owns shared streaming UI state.
 *
 * A cancelled coroutine may still execute its catch/finally blocks after a newer
 * generation has started. Only the current run is allowed to publish or clear state.
 */
internal class GenerationRunOwnership {
    private var currentRunId = 0L

    fun begin(): Long {
        currentRunId += 1
        return currentRunId
    }

    fun invalidate(): Long {
        currentRunId += 1
        return currentRunId
    }

    fun isCurrent(runId: Long): Boolean = runId == currentRunId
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
