package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.deletePersistedRecordThenCleanup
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
