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
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject

class ChatBackupArchiveTest {
    @Test
    fun roundTripsConversationsAndMessagesWithoutPreservingDatabaseIds() {
        val conversation = ConversationEntity("old-conversation", "Trip notes", 10L, 20L, "model-a", true)
        val settingsSnapshot = """{"temperature":0.4,"topP":0.8,"topK":32,"systemInstruction":"Keep this role"}"""
        val message = MessageEntity(
            "old-message", conversation.id, "user", "Hello", 15L, "model-a", "complete",
            generationSettingsJson = settingsSnapshot
        )
        val archive = ChatBackupArchive.encode(ChatBackup(listOf(BackupConversation(conversation, listOf(message))), emptyMap()))

        val manifest = ZipInputStream(archive.inputStream()).use { zip ->
            zip.nextEntry
            JSONObject(zip.readBytes().toString(Charsets.UTF_8))
        }
        assertEquals(2, manifest.getInt("version"))

        val restored = ChatBackupArchive.decode(archive)
        val restoredConversation = restored.conversations.single().conversation
        val restoredMessage = restored.conversations.single().messages.single()

        assertEquals("Trip notes", restoredConversation.title)
        assertEquals(true, restoredConversation.isArchived)
        assertEquals("Hello", restoredMessage.content)
        assertEquals(settingsSnapshot, restoredMessage.generationSettingsJson)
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

    @Test
    fun importsLegacyVersionOneBackupWithoutMessageSettings() {
        val legacyMessage = JSONObject().put("id", "legacy-message").put("role", "user").put("content", "Legacy message").put("createdAt", 2L)
        val legacyConversation = JSONObject().put("id", "legacy-conversation").put("title", "Legacy").put("createdAt", 1L).put("updatedAt", 2L).put("messages", JSONArray().put(legacyMessage))
        val manifest = JSONObject().put("format", "my-ai-chat-backup").put("version", 1).put("createdAt", 3L).put("conversations", JSONArray().put(legacyConversation))
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val restored = ChatBackupArchive.decode(output.toByteArray())
        val message = restored.conversations.single().messages.single()

        assertEquals("Legacy message", message.content)
        assertEquals(null, message.generationSettingsJson)
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonBackupZip() {
        ChatBackupArchive.decode("not a zip".toByteArray())
    }
}
