package com.ahmedbadr.myai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.MemorySuggestionGenerator
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns memory preferences, CRUD operations, suggestion generation, and user-visible status.
 * Chat generation only decides when memory context and post-reply suggestions are applicable.
 */
internal class MemoryFeatureController(
    private val preferences: SharedPreferences,
    private val localData: LocalDataRepository,
    private val accountRepository: SecureApiAccountRepository,
    private val usageTracker: ModelUsageTracker,
    private val suggestionGenerator: MemorySuggestionGenerator = MemorySuggestionGenerator()
) {
    private var memoryEnabledState by mutableStateOf(preferences.getBoolean(MEMORY_ENABLED_KEY, false))
    val memoryEnabled: Boolean get() = memoryEnabledState

    private var suggestionsEnabledState by mutableStateOf(preferences.getBoolean(MEMORY_SUGGESTIONS_ENABLED_KEY, true))
    val suggestionsEnabled: Boolean get() = suggestionsEnabledState

    var status by mutableStateOf<String?>(null)
        private set

    fun setMemoryEnabled(enabled: Boolean) {
        memoryEnabledState = enabled
        preferences.edit().putBoolean(MEMORY_ENABLED_KEY, enabled).apply()
    }

    fun setSuggestionsEnabled(enabled: Boolean) {
        suggestionsEnabledState = enabled
        preferences.edit().putBoolean(MEMORY_SUGGESTIONS_ENABLED_KEY, enabled).apply()
    }

    fun addMemory(title: String, content: String, scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to add this memory."
    ) {
        localData.addMemory(title, content)
    }

    fun updateMemory(id: String, title: String, content: String, scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to update this memory."
    ) {
        localData.updateMemory(id, title, content)
    }

    fun deleteMemory(id: String, scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to delete this memory."
    ) {
        localData.deleteMemory(id)
    }

    fun acceptSuggestion(id: String, scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to save this memory suggestion."
    ) {
        localData.acceptMemorySuggestion(id)
    }

    fun rejectSuggestion(id: String, scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to dismiss this memory suggestion."
    ) {
        localData.deleteMemory(id)
    }

    fun clearAllMemories(scope: CoroutineScope) = launchOperation(
        scope,
        fallbackMessage = "Unable to delete memories."
    ) {
        localData.deleteAllMemories()
        status = "All memories deleted."
    }

    suspend fun suggestAfterReply(
        conversationId: String,
        accountId: String,
        modelId: String,
        assistantReply: String
    ) {
        var suggestionKey: ByteArray? = null
        try {
            val exchange = localData.observeMessages(conversationId).first()
            val latestUser = exchange.lastOrNull { it.role == "user" }?.content.orEmpty()
            if (latestUser.isNotBlank()) {
                suggestionKey = accountRepository.readApiKey(accountId)
                usageTracker.recordRequest(accountId, modelId)
                val suggestions = suggestionGenerator.suggest(
                    modelId, suggestionKey!!, latestUser, assistantReply
                )
                suggestions.forEach { (title, content) ->
                    localData.addMemory(title, content, source = "suggested", status = "pending")
                }
                if (suggestions.isNotEmpty()) {
                    status = "New memory suggestions are waiting for your approval."
                }
            }
        } catch (_: Exception) {
            // Suggestions are optional and must never turn a successful chat into a failure.
        } finally {
            suggestionKey?.fill(0)
        }
    }

    private fun launchOperation(
        scope: CoroutineScope,
        fallbackMessage: String,
        operation: suspend () -> Unit
    ) {
        scope.launch {
            try {
                operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message?.takeIf { it.isNotBlank() } ?: fallbackMessage
            }
        }
    }

    private companion object {
        const val MEMORY_ENABLED_KEY = "memory_enabled"
        const val MEMORY_SUGGESTIONS_ENABLED_KEY = "memory_suggestions_enabled"
    }
}