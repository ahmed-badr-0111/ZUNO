package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.GeminiGenerateContentClient
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage

// Consolidated from ChatComposer.kt
@Composable
internal fun ChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    selectedImages: List<StoredGeminiImage>,
    isEditingMessage: Boolean,
    isSending: Boolean,
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    isLiveTranscriptionActive: Boolean,
    isLiveTranscriptionConnecting: Boolean,
    isLiveVoiceActive: Boolean,
    isLiveVoiceConnecting: Boolean,
    hasSelectedAccount: Boolean,
    supportsImageInput: Boolean,
    hasCurrentModelSettings: Boolean,
    isTtsBusy: Boolean,
    isStreaming: Boolean,
    composerToolsExpanded: Boolean,
    onComposerToolsExpandedChange: (Boolean) -> Unit,
    onCancelEditing: () -> Unit,
    onStartLiveTranscription: () -> Unit,
    onStartLiveVoice: () -> Unit,
    onPickImage: () -> Unit,
    onPickAudio: () -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
) {
    if (isEditingMessage) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Editing message · later messages will be replaced", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onCancelEditing) { Text("Cancel") }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    IconButton(
                        modifier = Modifier.fillMaxSize(),
                        enabled = !isSending && !isTranscribing && !isAnalyzingAudio &&
                            !isLiveTranscriptionActive && !isLiveVoiceActive && !isLiveVoiceConnecting,
                        onClick = { onComposerToolsExpandedChange(true) }
                    ) {
                        Text("＋", style = MaterialTheme.typography.titleLarge)
                    }
                }
                DropdownMenu(
                    expanded = composerToolsExpanded,
                    onDismissRequest = { onComposerToolsExpandedChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("Live transcription") },
                        enabled = !isSending && !isTranscribing && !isAnalyzingAudio && !isTtsBusy &&
                            !isLiveTranscriptionActive && !isLiveTranscriptionConnecting &&
                            !isLiveVoiceActive && !isLiveVoiceConnecting && hasSelectedAccount,
                        onClick = {
                            onComposerToolsExpandedChange(false)
                            onStartLiveTranscription()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Live voice") },
                        enabled = !isSending && !isTranscribing && !isAnalyzingAudio && !isTtsBusy &&
                            !isLiveTranscriptionActive && !isLiveTranscriptionConnecting &&
                            !isLiveVoiceActive && !isLiveVoiceConnecting && hasSelectedAccount,
                        onClick = {
                            onComposerToolsExpandedChange(false)
                            onStartLiveVoice()
                        }
                    )
                    if (supportsImageInput) {
                        DropdownMenuItem(
                            text = { Text("Add image") },
                            enabled = !isSending && !isTranscribing && !isAnalyzingAudio &&
                                !isLiveTranscriptionActive && !isLiveVoiceActive && !isLiveVoiceConnecting &&
                                selectedImages.size < GeminiGenerateContentClient.MAX_IMAGES_PER_REQUEST,
                            onClick = {
                                onComposerToolsExpandedChange(false)
                                onPickImage()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Audio to text") },
                        enabled = !isTranscribing && !isAnalyzingAudio &&
                            !isLiveTranscriptionActive && !isLiveVoiceActive && !isLiveVoiceConnecting,
                        onClick = {
                            onComposerToolsExpandedChange(false)
                            onPickAudio()
                        }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 5.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (draft.isEmpty()) {
                    Text(
                        "Type your message...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSending && !isTranscribing &&
                        !isLiveVoiceActive && !isLiveVoiceConnecting,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    minLines = 1,
                    maxLines = 5
                )
            }
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                IconButton(
                    modifier = Modifier.fillMaxSize(),
                    enabled = if (isSending) true else
                        (draft.isNotBlank() || selectedImages.isNotEmpty()) && hasSelectedAccount &&
                            hasCurrentModelSettings && !isTranscribing && !isAnalyzingAudio &&
                            !isLiveTranscriptionActive && !isLiveTranscriptionConnecting &&
                            !isLiveVoiceActive && !isLiveVoiceConnecting,
                    onClick = {
                        if (isSending) onStopGeneration() else onSend()
                    }
                ) {
                    Text(
                        if (isSending) "■" else "↑",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }
    }
    if (isStreaming) {
        Text("Streaming response...", style = MaterialTheme.typography.labelSmall)
    }
}

// Consolidated from SelectedImagesPanel.kt
@Composable
internal fun SelectedImagesPanel(
    images: List<StoredGeminiImage>,
    imageStore: GeminiImageAttachmentStore,
    onRemove: (index: Int, image: StoredGeminiImage) -> Unit
) {
    if (images.isNotEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Images to send", style = MaterialTheme.typography.titleSmall)
                images.forEachIndexed { index, image ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageAttachmentThumbnail(image, imageStore)
                        Text(
                            image.displayName + " · " + formatSelectedImageBytes(image.sizeBytes),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRemove(index, image) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}

private fun formatSelectedImageBytes(size: Long): String = when {
    size >= 1024L * 1024L -> "%.1f MB".format(size / (1024.0 * 1024.0))
    size >= 1024L -> "%.1f KB".format(size / 1024.0)
    else -> "$size bytes"
}
