package com.ahmedbadr.myai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import com.ahmedbadr.myai.data.backup.ChatBackupArchive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Exposes app-level document and media picker actions while keeping Activity Result launchers
 * registered in one composition host. Feature controllers retain ownership of their operations.
 */
internal class AppPlatformRequests {
    var pickAudio: (() -> Unit)? = null
    var pickImages: (() -> Unit)? = null
    var importBackup: (() -> Unit)? = null
    var exportAllBackup: (() -> Unit)? = null
    var exportConversationBackup: ((conversationId: String, title: String) -> Unit)? = null
}

@Composable
internal fun AppPlatformRuntimeHost(
    requests: AppPlatformRequests,
    audioFeature: AudioFeatureController,
    imageFeature: ImageAttachmentFeatureController,
    backupFeature: ChatBackupFeatureController,
    ttsFeature: TtsFeatureController,
    selectedConversationId: String?,
    scope: CoroutineScope,
    onConversationImported: (String) -> Unit,
    onError: (String?) -> Unit
) {
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        audioFeature.onAudioPicked(uri)
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                try {
                    imageFeature.addImages(uris)
                    onError(null)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    onError(error.message ?: "Unable to add the selected images.")
                }
            }
        }
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ChatBackupArchive.MIME_TYPE)
    ) { uri ->
        if (uri != null) backupFeature.exportAll(uri, scope)
    }
    val exportConversationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ChatBackupArchive.MIME_TYPE)
    ) { uri ->
        if (uri != null) backupFeature.exportConversation(uri, scope)
        else backupFeature.cancelConversationExport()
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupFeature.importBackup(uri, scope) { importedConversationId ->
                if (importedConversationId != null) onConversationImported(importedConversationId)
            }
        }
    }

    SideEffect {
        requests.pickAudio = { audioPicker.launch(arrayOf("audio/*")) }
        requests.pickImages = {
            imagePicker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif"))
        }
        requests.importBackup = {
            importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
        }
        requests.exportAllBackup = {
            exportBackupLauncher.launch("ZUNO-Backup${ChatBackupArchive.FILE_SUFFIX}")
        }
        requests.exportConversationBackup = { conversationId, title ->
            backupFeature.requestConversationExport(conversationId)
            val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(60).ifBlank { "conversation" }
            exportConversationLauncher.launch("$safeName${ChatBackupArchive.FILE_SUFFIX}")
        }
    }
    DisposableEffect(requests) {
        onDispose {
            requests.pickAudio = null
            requests.pickImages = null
            requests.importBackup = null
            requests.exportAllBackup = null
            requests.exportConversationBackup = null
        }
    }

    LaunchedEffect(selectedConversationId) {
        ttsFeature.onConversationChanged()
    }
    DisposableEffect(ttsFeature) {
        onDispose { ttsFeature.release() }
    }
}
