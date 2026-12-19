package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Composes the complete chat workspace. Feature controllers remain the owners
 * of their state and operations; app-level navigation and lifecycle stay in MyAiApp.
 */
@Composable
internal fun ChatWorkspaceHost(
    hasSelectedAccount: Boolean,
    modifier: Modifier,
    selectedModelId: String,
    modelMenuExpanded: Boolean,
    onModelMenuExpandedChange: (Boolean) -> Unit,
    onModelSelected: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    backupFeature: ChatBackupFeatureController,
    accounts: List<ApiAccountEntity>,
    isSending: Boolean,
    composerFeature: ChatComposerFeatureController,
    audioFeature: AudioFeatureController,
    liveVoiceFeature: LiveVoiceFeatureController,
    interruptedNoticeVisible: Boolean,
    canRetryInterrupted: Boolean,
    onRetryInterrupted: () -> Unit,
    messages: List<MessageEntity>,
    selectedConversationId: String?,
    streamingText: String,
    partialSaved: Boolean,
    listState: LazyListState,
    imageStore: GeminiImageAttachmentStore,
    ttsFeature: TtsFeatureController,
    mediaPrivacyFeature: MediaPrivacyFeatureController,
    onConfirmTtsPrivacy: () -> Unit,
    generationRetryVisible: Boolean,
    generationErrorText: String?,
    errorText: String?,
    onSavePartial: () -> Unit,
    onRetryGeneration: () -> Unit,
    selectedImages: List<StoredGeminiImage>,
    imageFeature: ImageAttachmentFeatureController,
    scope: CoroutineScope,
    audioInstruction: String,
    onAudioInstructionChange: (String) -> Unit,
    onConfirmAudioTranscriptionPrivacy: () -> Unit,
    onConfirmAudioAnalysisPrivacy: () -> Unit,
    conversationOutputFeature: ConversationOutputFeatureController,
    liveTranscriptionFeature: LiveTranscriptionFeatureController,
    onSelectedConversationChange: (String?) -> Unit,
    onPickImage: () -> Unit,
    onPickAudio: () -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    supportsImageInput: Boolean,
    hasCurrentModelSettings: Boolean,
    onStartLiveTranscription: () -> Unit,
    onStartLiveVoice: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onEditMessage: (MessageEntity) -> Unit,
    onRegenerate: (MessageEntity) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChatScreenHeader(
            hasSelectedAccount = hasSelectedAccount,
            selectedModelId = selectedModelId,
            modelMenuExpanded = modelMenuExpanded,
            onModelMenuExpandedChange = onModelMenuExpandedChange,
            onModelSelected = onModelSelected,
            backupStatus = backupFeature.status,
            hasApiAccounts = accounts.isNotEmpty(),
            isSending = isSending,
            isPreparingSend = composerFeature.isPreparingSend,
            isTranscribing = audioFeature.isTranscribing,
            isAnalyzingAudio = audioFeature.isAnalyzingAudio,
            hasLiveVoiceSession = liveVoiceFeature.session != null,
            isLiveVoiceConnecting = liveVoiceFeature.isConnecting,
            onOpenDrawer = onOpenDrawer,
            onOpenSettings = onOpenSettings
        )
        InterruptedResponseNotice(
            visible = interruptedNoticeVisible,
            canRetry = canRetryInterrupted,
            onRetry = onRetryInterrupted
        )
        ChatMessagesList(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            messages = messages,
            selectedConversationId = selectedConversationId,
            streamingText = streamingText,
            isSending = isSending,
            partialSaved = partialSaved,
            listState = listState,
            imageStore = imageStore,
            hasSelectedAccount = hasSelectedAccount,
            isTranscribing = audioFeature.isTranscribing,
            isAnalyzingAudio = audioFeature.isAnalyzingAudio,
            liveVoiceSession = liveVoiceFeature.session,
            isLiveVoiceConnecting = liveVoiceFeature.isConnecting,
            ttsLoadingMessageId = ttsFeature.loadingMessageId,
            ttsPlayingMessageId = ttsFeature.playingMessageId,
            onCopy = onCopy,
            onEdit = onEditMessage,
            onRegenerate = onRegenerate,
            onShare = onShare,
            onReadAloud = { message ->
                ttsFeature.requestReadAloud(
                    message = message,
                    suppressPrivacyNotice = mediaPrivacyFeature.suppressNotices,
                    onConfirmWithoutDialog = onConfirmTtsPrivacy
                )
            },
            onStopSpeech = { ttsFeature.stopSpeech() }
        )
        ChatGenerationFeedback(
            showRetryActions = generationRetryVisible,
            hasPartialResponse = streamingText.isNotBlank(),
            partialSaved = partialSaved,
            ttsError = ttsFeature.errorMessage,
            generationErrorText = generationErrorText,
            errorText = errorText,
            onSavePartial = onSavePartial,
            onRetry = onRetryGeneration
        )
        SelectedImagesPanel(
            images = selectedImages,
            imageStore = imageStore,
            onRemove = { index, _ ->
                val removedImages = imageFeature.removeImage(index)
                if (removedImages.isNotEmpty()) {
                    scope.launch { imageStore.delete(removedImages) }
                }
            }
        )
        SelectedAudioPanel(
            audioFile = audioFeature.selectedAudioFile,
            audioInstruction = audioInstruction,
            isTranscribing = audioFeature.isTranscribing,
            isAnalyzingAudio = audioFeature.isAnalyzingAudio,
            isSending = isSending,
            hasSelectedAccount = hasSelectedAccount,
            isLiveVoiceActive = liveVoiceFeature.session != null,
            isLiveVoiceConnecting = liveVoiceFeature.isConnecting,
            onAudioInstructionChange = onAudioInstructionChange,
            onTranscribe = {
                if (mediaPrivacyFeature.suppressNotices) onConfirmAudioTranscriptionPrivacy()
                else audioFeature.showTranscriptionPrivacyDialog = true
            },
            onAnalyze = {
                if (mediaPrivacyFeature.suppressNotices) onConfirmAudioAnalysisPrivacy()
                else audioFeature.showAnalysisPrivacyDialog = true
            },
            onRemove = { audioFeature.removeSelectedAudio() }
        )
        AudioAnalysisResultPanel(
            isTranscribing = audioFeature.isTranscribing,
            isAnalyzingAudio = audioFeature.isAnalyzingAudio,
            errorMessage = audioFeature.audioAnalysisError,
            result = audioFeature.audioAnalysisResult,
            isSending = isSending,
            onAddToChat = { result ->
                conversationOutputFeature.addAudioAnalysisResult(
                    result = result,
                    instruction = audioInstruction,
                    fileName = audioFeature.transcriptionFileName
                        ?: audioFeature.selectedAudioFile?.name
                        ?: "recording",
                    selectedConversationId = selectedConversationId,
                    selectedModelId = selectedModelId,
                    scope = scope,
                    onConversationSelected = onSelectedConversationChange
                )
            },
            onDiscard = { audioFeature.clearAudioAnalysisResult() }
        )
        LiveTranscriptionPanel(
            isVisible = liveTranscriptionFeature.isVisible,
            isActive = liveTranscriptionFeature.session != null,
            isConnecting = liveTranscriptionFeature.isConnecting,
            isTranscribing = liveTranscriptionFeature.isTranscribing,
            languageCode = liveTranscriptionFeature.languageCode,
            interimText = liveTranscriptionFeature.interimText,
            transcript = liveTranscriptionFeature.transcript,
            diagnostic = liveTranscriptionFeature.diagnostic,
            errorMessage = liveTranscriptionFeature.errorMessage,
            isSending = isSending,
            onStop = { liveTranscriptionFeature.stopSession() },
            onAddToChat = { transcript ->
                conversationOutputFeature.addLiveTranscript(
                    transcript = transcript,
                    selectedConversationId = selectedConversationId,
                    selectedModelId = selectedModelId,
                    scope = scope,
                    onConversationSelected = onSelectedConversationChange
                )
            },
            onDiscard = { liveTranscriptionFeature.clearTranscript() }
        )
        LiveVoicePanel(
            isVisible = liveVoiceFeature.session != null || liveVoiceFeature.inputText.isNotBlank() ||
                liveVoiceFeature.assistantText.isNotBlank() || liveVoiceFeature.errorMessage != null,
            isConnecting = liveVoiceFeature.isConnecting,
            status = liveVoiceFeature.status,
            isMuted = liveVoiceFeature.isMuted,
            interimInput = liveVoiceFeature.inputInterim,
            inputText = liveVoiceFeature.inputText,
            assistantText = liveVoiceFeature.assistantText,
            errorMessage = liveVoiceFeature.errorMessage,
            isActive = liveVoiceFeature.session != null,
            onToggleMute = { liveVoiceFeature.toggleMute() },
            onEndCall = { liveVoiceFeature.stopSession() }
        )
        TranscriptionPreviewPanel(
            errorMessage = audioFeature.transcriptionError,
            transcript = audioFeature.transcriptionResult,
            isSending = isSending,
            isTranscribing = audioFeature.isTranscribing,
            onAddToChat = { transcript ->
                conversationOutputFeature.addTranscriptionResult(
                    transcript = transcript,
                    fileName = audioFeature.transcriptionFileName ?: "audio file",
                    selectedConversationId = selectedConversationId,
                    selectedModelId = selectedModelId,
                    scope = scope,
                    onConversationSelected = onSelectedConversationChange
                )
            },
            onDiscard = { audioFeature.clearTranscriptionResult() }
        )
        ChatComposer(
            draft = composerFeature.draft,
            onDraftChange = composerFeature::updateDraft,
            selectedImages = selectedImages,
            isEditingMessage = composerFeature.isEditingMessage,
            isSending = isSending,
            isTranscribing = audioFeature.isTranscribing,
            isAnalyzingAudio = audioFeature.isAnalyzingAudio,
            isLiveTranscriptionActive = liveTranscriptionFeature.session != null,
            isLiveTranscriptionConnecting = liveTranscriptionFeature.isConnecting,
            isLiveVoiceActive = liveVoiceFeature.session != null,
            isLiveVoiceConnecting = liveVoiceFeature.isConnecting,
            hasSelectedAccount = hasSelectedAccount,
            supportsImageInput = supportsImageInput,
            hasCurrentModelSettings = hasCurrentModelSettings,
            isTtsBusy = ttsFeature.isBusy,
            isStreaming = isSending,
            composerToolsExpanded = composerFeature.composerToolsExpanded,
            onComposerToolsExpandedChange = composerFeature::setComposerToolsExpanded,
            onCancelEditing = { composerFeature.cancelEditing(scope) },
            onStartLiveTranscription = onStartLiveTranscription,
            onStartLiveVoice = onStartLiveVoice,
            onPickImage = onPickImage,
            onPickAudio = onPickAudio,
            onSend = onSend,
            onStopGeneration = onStopGeneration
        )
    }
}
