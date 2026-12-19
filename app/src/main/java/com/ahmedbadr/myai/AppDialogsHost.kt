package com.ahmedbadr.myai

import androidx.compose.runtime.Composable
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import kotlinx.coroutines.CoroutineScope

@Composable
fun AppDialogsHost(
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
        onConfirmImage = { confirmImagePrivacy() },
        onConfirmAudio = { confirmAudioTranscriptionPrivacy() },
        onConfirmAudioAnalysis = { confirmAudioAnalysisPrivacy() },
        onConfirmLiveVoice = { confirmLiveVoicePrivacy() },
        onConfirmLiveTranscription = { confirmLiveTranscriptionPrivacy() },
        onConfirmTts = { confirmTtsPrivacy() }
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
