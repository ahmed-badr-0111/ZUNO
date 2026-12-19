package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.repository.LocalDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Owns the handoff of completed audio and live-transcription outputs into chat.
 * Conversation selection remains an explicit integration callback.
 */
internal class ConversationOutputFeatureController(
    private val localData: LocalDataRepository,
    private val audioFeature: AudioFeatureController,
    private val liveTranscriptionFeature: LiveTranscriptionFeatureController
) {
    fun addAudioAnalysisResult(
        result: String,
        instruction: String,
        fileName: String,
        selectedConversationId: String?,
        selectedModelId: String,
        scope: CoroutineScope,
        onConversationSelected: (String) -> Unit
    ) {
        val content = "Audio analysis ($fileName):\n\n$instruction\n\n$result"
        appendUserMessage(
            content = content,
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            scope = scope,
            onConversationSelected = onConversationSelected,
            onSaved = audioFeature::clearAudioAnalysisResult
        )
    }

    fun addTranscriptionResult(
        transcript: String,
        fileName: String,
        selectedConversationId: String?,
        selectedModelId: String,
        scope: CoroutineScope,
        onConversationSelected: (String) -> Unit
    ) {
        val content = "Transcript from $fileName:\n\n$transcript"
        appendUserMessage(
            content = content,
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            scope = scope,
            onConversationSelected = onConversationSelected,
            onSaved = audioFeature::clearTranscriptionResult
        )
    }

    fun addLiveTranscript(
        transcript: String,
        selectedConversationId: String?,
        selectedModelId: String,
        scope: CoroutineScope,
        onConversationSelected: (String) -> Unit
    ) {
        appendUserMessage(
            content = "Live transcript:\n\n$transcript",
            selectedConversationId = selectedConversationId,
            selectedModelId = selectedModelId,
            scope = scope,
            onConversationSelected = onConversationSelected,
            onSaved = liveTranscriptionFeature::clearTranscript
        )
    }

    private fun appendUserMessage(
        content: String,
        selectedConversationId: String?,
        selectedModelId: String,
        scope: CoroutineScope,
        onConversationSelected: (String) -> Unit,
        onSaved: () -> Unit
    ) {
        scope.launch {
            val conversationId = selectedConversationId
                ?: localData.createConversation(selectedModelId = selectedModelId).id
            onConversationSelected(conversationId)
            localData.appendMessage(conversationId, "user", content, selectedModelId)
            onSaved()
        }
    }
}
