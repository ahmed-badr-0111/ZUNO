package com.ahmedbadr.myai

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.defaultTitleConversationIds
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.deletePersistedRecordThenCleanup
import com.ahmedbadr.myai.ui.theme.MyAiTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns conversation rename/delete dialog state and persistence operations.
 * The app retains navigation, drawer, and selected-conversation integration.
 */
internal class ConversationManagementFeatureController(
    private val localData: LocalDataRepository,
    private val imageStore: GeminiImageAttachmentStore
) {
    var showRenameDialog by mutableStateOf(false)
        private set
    var showDeleteDialog by mutableStateOf(false)
        private set
    var renameDraft by mutableStateOf("")
        private set

    private var activeConversationId: String? = null

    fun requestRename(conversationId: String, currentTitle: String) {
        activeConversationId = conversationId
        renameDraft = currentTitle
        showRenameDialog = true
    }

    fun updateRenameDraft(value: String) {
        renameDraft = value.take(500)
    }

    fun dismissRenameDialog() {
        showRenameDialog = false
    }

    fun saveRename(scope: CoroutineScope, onError: (String) -> Unit) {
        val conversationId = activeConversationId ?: return
        val title = renameDraft
        showRenameDialog = false
        scope.launch {
            try {
                localData.renameConversation(conversationId, title)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError(error.message ?: "Unable to rename conversation.")
            }
        }
    }

    fun requestDelete(conversationId: String) {
        activeConversationId = conversationId
        showDeleteDialog = true
    }

    fun dismissDeleteDialog() {
        showDeleteDialog = false
    }

    fun confirmDelete(
        scope: CoroutineScope,
        selectedConversationId: String?,
        onSelectionChanged: (String?) -> Unit,
        onError: (String) -> Unit
    ) {
        val conversationId = activeConversationId ?: return
        showDeleteDialog = false
        scope.launch {
            try {
                deletePersistedRecordThenCleanup(
                    deleteRecord = { localData.deleteConversation(conversationId) },
                    cleanup = { deletedMessages ->
                        val images = deletedMessages.flatMap { message ->
                            message.attachmentsJson?.let { json ->
                                runCatching { imageStore.decodeMetadata(json) }
                                    .getOrDefault(emptyList())
                            }.orEmpty()
                        }.distinctBy { it.fileName }
                        runCatching { imageStore.delete(images) }
                    }
                )
                val remaining = localData.observeConversations().first()
                val nextSelection = if (selectedConversationId == conversationId) {
                    remaining.firstOrNull { !it.isArchived }?.id ?: remaining.firstOrNull()?.id
                } else {
                    selectedConversationId
                }
                onSelectionChanged(nextSelection)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError(error.message ?: "Unable to delete conversation.")
            }
        }
    }
}

/**
 * Owns local conversation maintenance that is independent of screen presentation:
 * restoring archived chats, generating default titles, and cleaning orphaned images.
 */
internal class ConversationMaintenanceFeatureController(
    private val localData: LocalDataRepository,
    private val imageStore: GeminiImageAttachmentStore
) {
    suspend fun restoreArchivedConversations(onError: (String) -> Unit) {
        runCatching { localData.unarchiveAllConversations() }
            .onFailure { onError(it.message ?: "Unable to restore conversations.") }
    }

    fun titleEligibleConversationIds(conversations: List<ConversationEntity>): List<String> =
        defaultTitleConversationIds(conversations)

    suspend fun ensureGeneratedTitles(conversationIds: List<String>) {
        if (conversationIds.isNotEmpty()) {
            localData.ensureGeneratedConversationTitles(conversationIds)
        }
    }

    suspend fun cleanupOrphanedImages() {
        runCatching {
            val referencedImageNames = localData.snapshotConversations()
                .flatMap { it.messages }
                .flatMap { message ->
                    message.attachmentsJson?.let { json -> imageStore.decodeMetadata(json) }.orEmpty()
                }
                .map { it.fileName }
                .toSet()
            imageStore.cleanupOrphanedImages(referencedImageNames)
        }
    }
}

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

@Composable
internal fun RenameConversationDialog(
    visible: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    if (!visible) return

    MyAiTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Rename conversation") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { onDraftChange(it.take(500)) },
                    singleLine = true,
                    label = { Text("Conversation name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            confirmButton = { TextButton(onClick = onSave) { Text("Save") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun DeleteConversationDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    if (!visible) return

    MyAiTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete conversation?") },
            text = {
                Text("This conversation and all its messages will be permanently deleted from this device.")
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            confirmButton = { TextButton(onClick = onDelete) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}
