package com.ahmedbadr.myai

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.backup.BackupConversation
import com.ahmedbadr.myai.data.backup.ChatBackup
import com.ahmedbadr.myai.data.backup.ChatBackupArchive
import com.ahmedbadr.myai.data.backup.cleanupAfterBackupImportFailure
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns chat backup export/import state, archive work, image restoration, and failure cleanup.
 * Android document pickers and post-import conversation selection remain UI integration callbacks.
 */
internal class ChatBackupFeatureController(
    context: Context,
    private val localData: LocalDataRepository,
    private val imageStore: GeminiImageAttachmentStore
) {
    private val appContext = context.applicationContext

    var isBusy by mutableStateOf(false)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var pendingConversationExportId by mutableStateOf<String?>(null)
        private set

    fun requestConversationExport(conversationId: String) {
        pendingConversationExportId = conversationId
    }

    fun cancelConversationExport() {
        pendingConversationExportId = null
    }

    fun exportAll(uri: Uri, scope: CoroutineScope) {
        if (isBusy) return
        isBusy = true
        status = null
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { localData.snapshotConversations() }
                writeArchive(uri, snapshot)
                status = "Backup exported successfully."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Unable to export chats."
            } finally {
                isBusy = false
            }
        }
    }

    fun exportConversation(uri: Uri, scope: CoroutineScope) {
        val targetId = pendingConversationExportId ?: return
        if (isBusy) return
        isBusy = true
        status = null
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    localData.snapshotConversations().filter { it.conversation.id == targetId }
                }
                require(snapshot.isNotEmpty()) { "Conversation no longer exists." }
                writeArchive(uri, snapshot)
                status = "Conversation exported successfully."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Unable to export this conversation."
            } finally {
                pendingConversationExportId = null
                isBusy = false
            }
        }
    }

    fun importBackup(uri: Uri, scope: CoroutineScope, onImported: (String?) -> Unit) {
        if (isBusy) return
        isBusy = true
        status = null
        scope.launch {
            var raw: ByteArray? = null
            var backup: ChatBackup? = null
            val restoredImages = mutableListOf<StoredGeminiImage>()
            try {
                raw = withContext(Dispatchers.IO) {
                    val input = appContext.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Unable to open the selected backup.")
                    input.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_BACKUP_BYTES) {
                                "Backup file exceeds the 40 MB limit."
                            }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                }
                backup = withContext(Dispatchers.IO) { ChatBackupArchive.decode(raw!!) }
                raw?.fill(0)
                raw = null

                val decodedBackup = backup ?: error("Unable to decode the selected backup.")
                val metadataByName = decodedBackup.conversations.flatMap { it.messages }
                    .flatMap { message ->
                        if (message.attachmentsJson.isNullOrBlank()) emptyList()
                        else imageStore.decodeMetadata(message.attachmentsJson)
                    }.associateBy { it.fileName }

                try {
                    decodedBackup.images.forEach { (fileName, bytes) ->
                        val metadata = metadataByName[fileName]
                            ?: throw IllegalArgumentException("Backup image metadata is missing.")
                        restoredImages += withContext(Dispatchers.IO) {
                            imageStore.restoreBackupImage(
                                fileName, metadata.mimeType, metadata.displayName, bytes
                            )
                        }
                    }
                    withContext(Dispatchers.IO) { localData.importConversations(decodedBackup) }
                    onImported(decodedBackup.conversations.firstOrNull()?.conversation?.id)
                    status = "Imported ${decodedBackup.conversations.size} conversations successfully."
                } catch (cancelled: CancellationException) {
                    cleanupRestoredImages(restoredImages)
                    throw cancelled
                } catch (error: Exception) {
                    cleanupRestoredImages(restoredImages)
                    throw error
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Unable to import this backup."
            } finally {
                raw?.fill(0)
                backup?.images?.values?.forEach { it.fill(0) }
                isBusy = false
            }
        }
    }

    private suspend fun writeArchive(uri: Uri, snapshot: List<BackupConversation>) {
        val imageBytes = linkedMapOf<String, ByteArray>()
        var archive: ByteArray? = null
        try {
            var totalImageBytes = 0L
            snapshot.flatMap { it.messages }.forEach { message ->
                if (!message.attachmentsJson.isNullOrBlank()) {
                    imageStore.decodeMetadata(message.attachmentsJson).forEach { image ->
                        if (!imageBytes.containsKey(image.fileName)) {
                            totalImageBytes += image.sizeBytes
                            require(totalImageBytes <= MAX_IMAGE_BYTES) {
                                "Image attachments exceed the 32 MB backup limit."
                            }
                            imageBytes[image.fileName] = withContext(Dispatchers.IO) {
                                imageStore.read(image)
                            }
                        }
                    }
                }
            }
            archive = withContext(Dispatchers.IO) {
                ChatBackupArchive.encode(ChatBackup(snapshot, imageBytes))
            }
            withContext(Dispatchers.IO) {
                val output = appContext.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Unable to create the selected backup file.")
                output.use { it.write(archive!!) }
            }
        } finally {
            archive?.fill(0)
            imageBytes.values.forEach { it.fill(0) }
        }
    }

    private suspend fun cleanupRestoredImages(images: List<StoredGeminiImage>) {
        runCatching {
            cleanupAfterBackupImportFailure { imageStore.delete(images) }
        }
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 40L * 1024L * 1024L
        const val MAX_IMAGE_BYTES = 32L * 1024L * 1024L
    }
}
