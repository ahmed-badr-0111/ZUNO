package com.ahmedbadr.myai.data.backup

import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

data class BackupConversation(
    val conversation: ConversationEntity,
    val messages: List<MessageEntity>
)

data class ChatBackup(
    val conversations: List<BackupConversation>,
    /** Image file name to raw image bytes. */
    val images: Map<String, ByteArray>
)

/**
 * Versioned, offline-only backup format. API accounts, API keys, and per-model settings
 * are intentionally excluded. Per-message generation-settings snapshots are preserved.
 * Import always generates fresh database and image IDs.
 */
object ChatBackupArchive {
    const val MIME_TYPE = "application/zip"
    const val FILE_SUFFIX = ".myai-backup.zip"
    private const val MANIFEST = "backup.json"
    private const val MAX_ARCHIVE_BYTES = 40L * 1024L * 1024L
    private const val MAX_TOTAL_IMAGE_BYTES = 32L * 1024L * 1024L
    private const val MAX_IMAGE_BYTES = 8L * 1024L * 1024L
    private const val MAX_CONVERSATIONS = 10_000
    private const val MAX_MESSAGES = 100_000
    private const val MAX_IMAGES = 20_000

    fun encode(backup: ChatBackup): ByteArray {
        require(backup.conversations.size <= MAX_CONVERSATIONS) { "Too many conversations to export." }
        require(backup.images.size <= MAX_IMAGES) { "Too many image attachments to export." }
        val referencedImages = linkedSetOf<String>()
        var totalImageBytes = 0L
        backup.images.values.forEach { totalImageBytes += it.size }
        require(totalImageBytes <= MAX_TOTAL_IMAGE_BYTES) { "Image attachments exceed the 32 MB backup limit." }
        var messageCount = 0
        val conversationJson = JSONArray()
        backup.conversations.forEach { item ->
            val c = item.conversation
            val messages = JSONArray()
            item.messages.forEach { message ->
                require(message.conversationId == c.id) { "A message belongs to a different conversation." }
                messageCount++
                require(messageCount <= MAX_MESSAGES) { "Too many messages to export." }
                val attachmentNames = parseAttachmentNames(message.attachmentsJson)
                referencedImages.addAll(attachmentNames)
                messages.put(JSONObject()
                    .put("id", message.id)
                    .put("role", message.role)
                    .put("content", message.content)
                    .put("createdAt", message.createdAt)
                    .put("modelId", message.modelId)
                    .put("status", message.status)
                    .put("attachmentsJson", message.attachmentsJson)
                    .put("generationSettingsJson", message.generationSettingsJson))
            }
            conversationJson.put(JSONObject()
                .put("id", c.id)
                .put("title", c.title)
                .put("createdAt", c.createdAt)
                .put("updatedAt", c.updatedAt)
                .put("selectedModelId", c.selectedModelId)
                .put("isArchived", c.isArchived)
                .put("messages", messages))
        }
        require(referencedImages.all { backup.images.containsKey(it) }) {
            "An image attachment is missing from the export data."
        }
        val manifest = JSONObject()
            .put("format", "my-ai-chat-backup")
            .put("version", 2)
            .put("createdAt", System.currentTimeMillis())
            .put("conversations", conversationJson)
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            referencedImages.forEach { name ->
                val bytes = backup.images.getValue(name)
                require(bytes.isNotEmpty() && bytes.size <= MAX_IMAGE_BYTES) { "An image attachment is empty or too large." }
                require(name.matches(Regex("[0-9a-fA-F-]{36}\\.img"))) { "Invalid image attachment name." }
                zip.putNextEntry(ZipEntry("images/$name"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val result = output.toByteArray()
        require(result.size <= MAX_ARCHIVE_BYTES) { "The backup exceeds the 40 MB export limit." }
        return result
    }

    fun decode(bytes: ByteArray): ChatBackup {
        require(bytes.isNotEmpty() && bytes.size <= MAX_ARCHIVE_BYTES) { "Backup file is empty or exceeds 40 MB." }
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory) { "Unexpected folder in backup archive." }
                val name = entry.name
                require(name == MANIFEST || name.matches(Regex("images/[0-9a-fA-F-]{36}\\.img"))) {
                    "Backup contains an unexpected file path."
                }
                require(!entries.containsKey(name)) { "Backup contains duplicate files." }
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_ARCHIVE_BYTES) { "Backup expands beyond the 40 MB safety limit." }
                    out.write(buffer, 0, count)
                }
                entries[name] = out.toByteArray()
                zip.closeEntry()
                require(entries.size <= MAX_IMAGES + 1) { "Backup contains too many files." }
            }
        }
        val manifestBytes = entries[MANIFEST] ?: throw IllegalArgumentException("This is not a My AI backup.")
        val root = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val version = root.optInt("version", -1)
        require(root.optString("format") == "my-ai-chat-backup" && version in 1..2) {
            "Unsupported or invalid My AI backup format."
        }
        val sourceConversations = root.getJSONArray("conversations")
        require(sourceConversations.length() <= MAX_CONVERSATIONS) { "Backup contains too many conversations." }
        val images = entries.filterKeys { it.startsWith("images/") }
            .mapKeys { it.key.removePrefix("images/") }
        val importedImages = linkedMapOf<String, ByteArray>()
        val imageNameMap = mutableMapOf<String, String>()
        val messageCount = sourceConversations.let { array ->
            (0 until array.length()).sumOf { array.getJSONObject(it).getJSONArray("messages").length() }
        }
        require(messageCount <= MAX_MESSAGES) { "Backup contains too many messages." }
        val result = sourceConversations.let { array ->
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val newConversationId = UUID.randomUUID().toString()
                val sourceMessages = item.getJSONArray("messages")
                val messages = (0 until sourceMessages.length()).map { messageIndex ->
                    val m = sourceMessages.getJSONObject(messageIndex)
                    val role = m.getString("role")
                    val status = m.optString("status", "complete")
                    validateImportedMessageMetadata(role, status)
                    val attachments = m.optString("attachmentsJson").takeIf { it.isNotBlank() && it != "null" }
                    val rewritten = rewriteAttachments(attachments, images, importedImages, imageNameMap)
                    MessageEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = newConversationId,
                        role = role,
                        content = m.getString("content"),
                        createdAt = m.getLong("createdAt"),
                        modelId = m.optString("modelId").takeIf { it.isNotBlank() && it != "null" },
                        status = status,
                        attachmentsJson = rewritten,
                        generationSettingsJson = if (version >= 2) {
                            m.optString("generationSettingsJson").takeIf { it.isNotBlank() && it != "null" }
                        } else null
                    )
                }
                BackupConversation(
                    conversation = ConversationEntity(
                        id = newConversationId,
                        title = item.optString("title", "Imported conversation").take(500),
                        createdAt = item.getLong("createdAt"),
                        updatedAt = item.getLong("updatedAt"),
                        selectedModelId = item.optString("selectedModelId").takeIf { it.isNotBlank() && it != "null" },
                        isArchived = item.optBoolean("isArchived", false)
                    ),
                    messages = messages
                )
            }
        }
        require(imageNameMap.keys == images.keys) {
            "Backup contains invalid image attachments."
        }
        return ChatBackup(result, importedImages)
    }

    private fun parseAttachmentNames(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val name = array.getJSONObject(index).getString("fileName")
            require(name.matches(Regex("[0-9a-fA-F-]{36}\\.img"))) { "Invalid image attachment reference." }
            name
        }
    }

    private fun rewriteAttachments(
        json: String?,
        archiveImages: Map<String, ByteArray>,
        importedImages: MutableMap<String, ByteArray>,
        imageNameMap: MutableMap<String, String>
    ): String? {
        if (json.isNullOrBlank()) return null
        val array = JSONArray(json)
        require(array.length() <= 4) { "A message contains too many image attachments." }
        val rewritten = JSONArray()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val oldName = item.getString("fileName")
            val image = archiveImages[oldName] ?: throw IllegalArgumentException("An image attachment is missing.")
            require(image.isNotEmpty() && image.size <= MAX_IMAGE_BYTES) { "An image attachment is invalid or too large." }
            val newName = imageNameMap.getOrPut(oldName) { "${UUID.randomUUID()}.img" }
            importedImages[newName] = image
            rewritten.put(JSONObject()
                .put("fileName", newName)
                .put("mimeType", item.getString("mimeType"))
                .put("displayName", item.optString("displayName", "image").take(160))
                .put("sizeBytes", image.size.toLong()))
        }
        return rewritten.toString()
    }
}


/** Rejects imported message metadata that the chat UI/repository cannot interpret consistently. */
internal fun validateImportedMessageMetadata(role: String, status: String) {
    require(role in setOf("user", "model", "assistant")) {
        "Backup contains an unsupported message role."
    }
    require(status in setOf("complete", "partial")) {
        "Backup contains an unsupported message status."
    }
}
