package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.defaultTitleConversationIds
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore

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
