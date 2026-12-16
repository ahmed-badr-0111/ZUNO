package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.backup.BackupConversation
import com.ahmedbadr.myai.data.backup.ChatBackup
import com.ahmedbadr.myai.data.backup.ChatBackupArchive
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ChatBackupArchiveTest {
    @Test
    fun roundTripsConversationsAndMessagesWithoutPreservingDatabaseIds() {
        val conversation = ConversationEntity("old-conversation", "Trip notes", 10L, 20L, "model-a", true)
        val message = MessageEntity("old-message", conversation.id, "user", "Hello", 15L, "model-a", "complete")
        val archive = ChatBackupArchive.encode(ChatBackup(listOf(BackupConversation(conversation, listOf(message))), emptyMap()))

        val restored = ChatBackupArchive.decode(archive)
        val restoredConversation = restored.conversations.single().conversation
        val restoredMessage = restored.conversations.single().messages.single()

        assertEquals("Trip notes", restoredConversation.title)
        assertEquals(true, restoredConversation.isArchived)
        assertEquals("Hello", restoredMessage.content)
        assertEquals(restoredConversation.id, restoredMessage.conversationId)
        assertNotEquals(conversation.id, restoredConversation.id)
        assertNotEquals(message.id, restoredMessage.id)
    }

    @Test
    fun roundTripsImageBytesAndRewritesAttachmentReferences() {
        val originalName = "${UUID.randomUUID()}.img"
        val attachment = """[{"fileName":"$originalName","mimeType":"image/png","displayName":"photo.png","sizeBytes":3}]"""
        val conversation = ConversationEntity("old", "Images", 1L, 2L)
        val message = MessageEntity("message", "old", "user", "What is this?", 2L, attachmentsJson = attachment)
        val bytes = byteArrayOf(1, 2, 3)
        val encoded = ChatBackupArchive.encode(ChatBackup(
            listOf(BackupConversation(conversation, listOf(message))),
            mapOf(originalName to bytes)
        ))

        val restored = ChatBackupArchive.decode(encoded)
        val restoredMessage = restored.conversations.single().messages.single()
        val newName = org.json.JSONArray(restoredMessage.attachmentsJson).getJSONObject(0).getString("fileName")
        assertNotEquals(originalName, newName)
        assertTrue(restored.images[newName]!!.contentEquals(bytes))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonBackupZip() {
        ChatBackupArchive.decode("not a zip".toByteArray())
    }
}
