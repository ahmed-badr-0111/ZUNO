package com.ahmedbadr.myai

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import com.ahmedbadr.myai.data.backup.ChatBackupArchive
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Consolidated from AppPlatformRuntimeHost.kt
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

// Consolidated from AppDialogsHost.kt
@Composable
internal fun AppDialogsHost(
    mediaPrivacyFeature: MediaPrivacyFeatureController,
    audioFeature: AudioFeatureController,
    liveVoiceFeature: LiveVoiceFeatureController,
    liveTranscriptionFeature: LiveTranscriptionFeatureController,
    ttsFeature: TtsFeatureController,
    conversationManagementFeature: ConversationManagementFeatureController,
    apiAccountFeature: ApiAccountFeatureController,
    accounts: List<ApiAccountEntity>,
    selectedAccountId: String?,
    selectedConversationId: String?,
    scope: CoroutineScope,
    onSelectedAccountChange: (String?) -> Unit,
    onSelectedConversationChange: (String?) -> Unit,
    onError: (String?) -> Unit,
    onConfirmImage: () -> Unit,
    onConfirmAudio: () -> Unit,
    onConfirmAudioAnalysis: () -> Unit,
    onConfirmLiveVoice: () -> Unit,
    onConfirmLiveTranscription: () -> Unit,
    onConfirmTts: () -> Unit
) {
    MediaPrivacyDialogs(
        showImagePrivacyDialog = mediaPrivacyFeature.showImagePrivacyDialog,
        showAudioPrivacyDialog = audioFeature.showTranscriptionPrivacyDialog,
        showAudioAnalysisPrivacyDialog = audioFeature.showAnalysisPrivacyDialog,
        showLiveVoicePrivacyDialog = liveVoiceFeature.showPrivacyDialog,
        showLiveTranscriptionPrivacyDialog = liveTranscriptionFeature.showPrivacyDialog,
        showTtsPrivacyDialog = ttsFeature.showPrivacyDialog,
        dontShowAgainChecked = mediaPrivacyFeature.dontShowAgainChecked,
        onDontShowAgainCheckedChange = mediaPrivacyFeature::setDontShowAgainChecked,
        onDismissImage = { mediaPrivacyFeature.dismissImagePrivacyDialog() },
        onDismissAudio = { mediaPrivacyFeature.dismissAudioTranscriptionPrivacy(audioFeature) },
        onDismissAudioAnalysis = { mediaPrivacyFeature.dismissAudioAnalysisPrivacy(audioFeature) },
        onDismissLiveVoice = { mediaPrivacyFeature.dismissLiveVoicePrivacy(liveVoiceFeature) },
        onDismissLiveTranscription = { mediaPrivacyFeature.dismissLiveTranscriptionPrivacy(liveTranscriptionFeature) },
        onDismissTts = { mediaPrivacyFeature.dismissTtsPrivacy(ttsFeature) },
        onConfirmImage = onConfirmImage,
        onConfirmAudio = onConfirmAudio,
        onConfirmAudioAnalysis = onConfirmAudioAnalysis,
        onConfirmLiveVoice = onConfirmLiveVoice,
        onConfirmLiveTranscription = onConfirmLiveTranscription,
        onConfirmTts = onConfirmTts
    )

    RenameConversationDialog(
        visible = conversationManagementFeature.showRenameDialog,
        draft = conversationManagementFeature.renameDraft,
        onDraftChange = conversationManagementFeature::updateRenameDraft,
        onDismiss = conversationManagementFeature::dismissRenameDialog,
        onSave = {
            conversationManagementFeature.saveRename(scope) { message ->
                onError(message)
            }
        }
    )

    DeleteConversationDialog(
        visible = conversationManagementFeature.showDeleteDialog,
        onDismiss = conversationManagementFeature::dismissDeleteDialog,
        onDelete = {
            conversationManagementFeature.confirmDelete(
                scope = scope,
                selectedConversationId = selectedConversationId,
                onSelectionChanged = { onSelectedConversationChange(it) },
                onError = { message -> onError(message) }
            )
        }
    )

    if (apiAccountFeature.updateDialogState.isVisible) {
        val accountToUpdate = accounts.firstOrNull { it.id == apiAccountFeature.updateAccountId }
        if (accountToUpdate != null) {
            UpdateApiKeyDialog(
                accountLabel = accountToUpdate.accountLabel,
                projectLabel = accountToUpdate.projectLabel,
                errorMessage = apiAccountFeature.updateDialogState.errorMessage,
                onDismiss = { apiAccountFeature.dismissUpdateDialog() },
                onSave = { key ->
                    apiAccountFeature.updateApiKey(key, scope) { onError(null) }
                }
            )
        }
    }

    apiAccountFeature.accountToDelete?.let { targetAccount ->
        DeleteApiAccountDialog(
            account = targetAccount,
            errorMessage = apiAccountFeature.deleteError,
            isDeleting = apiAccountFeature.isDeleting,
            onDismiss = { apiAccountFeature.dismissDelete() },
            onConfirm = {
                apiAccountFeature.confirmDelete(
                    accounts = accounts,
                    selectedAccountId = selectedAccountId,
                    scope = scope,
                    onSelectedAccountChange = { onSelectedAccountChange(it) }
                )
            }
        )
    }

    if (apiAccountFeature.addDialogState.isVisible) {
        AddApiAccountDialog(
            errorMessage = apiAccountFeature.addDialogState.errorMessage,
            onDismiss = { apiAccountFeature.dismissAddDialog() },
            onSave = { label, project, key ->
                apiAccountFeature.addAccount(
                    accountLabel = label,
                    projectLabel = project,
                    apiKey = key,
                    accounts = accounts,
                    scope = scope,
                    onSuccess = { onError(null) }
                )
            }
        )
    }
}

// Consolidated from AppNavigationHost.kt
/**
 * Owns the app's navigation drawer, back handling, and scaffold shell.
 * Navigation state and feature actions remain owned by MyAiApp and feature controllers.
 */
@Composable
internal fun AppNavigationHost(
    drawerState: DrawerState,
    gesturesEnabled: Boolean,
    conversations: List<ConversationEntity>,
    selectedConversationId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onImportBackup: () -> Unit,
    onExportAll: () -> Unit,
    onSelect: (String) -> Unit,
    onRename: (String) -> Unit,
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet {
                ChatHistoryDrawerContent(
                    conversations = conversations,
                    selectedConversationId = selectedConversationId,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onNewChat = onNewChat,
                    onImportBackup = onImportBackup,
                    onExportAll = onExportAll,
                    onSelect = onSelect,
                    onRename = onRename,
                    onExport = onExport,
                    onDelete = onDelete
                )
            }
        }
    ) {
        BackHandler(enabled = true, onBack = onBack)
        Scaffold(modifier = Modifier.imePadding(), content = content)
    }
}
