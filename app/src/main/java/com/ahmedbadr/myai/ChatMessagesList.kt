package com.ahmedbadr.myai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.LiveVoiceSession
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

// Consolidated from ChatMessagesList.kt
@Composable
internal fun ChatMessagesList(
    modifier: Modifier = Modifier,
    messages: List<MessageEntity>,
    selectedConversationId: String?,
    streamingText: String,
    isSending: Boolean,
    partialSaved: Boolean,
    listState: LazyListState,
    imageStore: GeminiImageAttachmentStore,
    hasSelectedAccount: Boolean,
    isTranscribing: Boolean,
    isAnalyzingAudio: Boolean,
    liveVoiceSession: LiveVoiceSession?,
    isLiveVoiceConnecting: Boolean,
    ttsLoadingMessageId: String?,
    ttsPlayingMessageId: String?,
    onCopy: (String) -> Unit,
    onEdit: (MessageEntity) -> Unit,
    onRegenerate: (MessageEntity) -> Unit,
    onShare: (String) -> Unit,
    onReadAloud: (MessageEntity) -> Unit,
    onStopSpeech: () -> Unit
) {
    val previousUserMessages = androidx.compose.runtime.remember(messages) {
        previousUserMessagesByMessageId(messages)
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (messages.isEmpty() && selectedConversationId == null && streamingText.isEmpty()) {
            item(key = "zuno-welcome") {
                Column(
                    modifier = Modifier.fillParentMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.zuno_robot),
                        contentDescription = "ZUNO AI assistant",
                        modifier = Modifier.size(250.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Welcome to ZUNO",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "How can I help you today?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        itemsIndexed(messages, key = { _, item -> item.id }) { _, message ->
            val previousUserMessage = previousUserMessages[message.id]
            MessageBubble(
                message = message,
                imageStore = imageStore,
                canSpeak = message.role != "user" && hasSelectedAccount && !isSending &&
                    !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null,
                isGeneratingSpeech = ttsLoadingMessageId == message.id,
                isPlayingSpeech = ttsPlayingMessageId == message.id,
                canEdit = message.role == "user" && !isSending && hasSelectedAccount &&
                    !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null && !isLiveVoiceConnecting,
                canRegenerate = message.role != "user" && previousUserMessage != null &&
                    !isSending && hasSelectedAccount && !isTranscribing && !isAnalyzingAudio &&
                    liveVoiceSession == null && !isLiveVoiceConnecting,
                onCopy = onCopy,
                onEdit = { onEdit(message) },
                onRegenerate = { previousUserMessage?.let(onRegenerate) },
                onShare = onShare,
                onReadAloud = { onReadAloud(message) },
                onStopSpeech = onStopSpeech
            )
        }
        if (streamingText.isNotEmpty()) {
            item(key = "streaming-response") {
                StreamingBubble(text = streamingText, isStreaming = isSending, isSaved = partialSaved)
            }
        }
    }
    LaunchedEffect(messages.size, streamingText.isNotEmpty()) {
        if (streamingText.isNotEmpty()) {
            snapshotFlow { streamingText.length }
                .distinctUntilChanged()
                .collect {
                    delay(120)
                    listState.scrollToItem(messages.size)
                }
        } else if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
}


/**
 * Builds the preceding-user-turn lookup once in O(n), rather than rescanning
 * every message prefix while LazyColumn composes individual rows.
 */
internal fun previousUserMessagesByMessageId(
    messages: List<MessageEntity>
): Map<String, MessageEntity> {
    val previousUsers = HashMap<String, MessageEntity>()
    var latestUserMessage: MessageEntity? = null

    messages.forEach { message ->
        if (message.role == "user") {
            latestUserMessage = message
        } else {
            latestUserMessage?.let { previousUsers[message.id] = it }
        }
    }
    return previousUsers
}

// Consolidated from ChatMessageComponents.kt
@Composable
internal fun ImageAttachmentThumbnail(image: StoredGeminiImage, store: GeminiImageAttachmentStore) {
    val targetSizePx = (76f * LocalDensity.current.density).toInt().coerceAtLeast(1)
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, image.fileName, targetSizePx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = store.read(image)
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = calculateThumbnailInSampleSize(
                            bounds.outWidth,
                            bounds.outHeight,
                            targetSizePx,
                            targetSizePx
                        )
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                } finally {
                    bytes.fill(0)
                }
            }.getOrNull()
        }
    }
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = image.displayName,
            modifier = Modifier.size(76.dp).clip(MaterialTheme.shapes.small),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
internal fun MessageBubble(
    message: MessageEntity,
    imageStore: GeminiImageAttachmentStore,
    canSpeak: Boolean,
    isGeneratingSpeech: Boolean,
    isPlayingSpeech: Boolean,
    canEdit: Boolean,
    canRegenerate: Boolean,
    onCopy: (String) -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onShare: (String) -> Unit,
    onReadAloud: () -> Unit,
    onStopSpeech: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!message.attachmentsJson.isNullOrBlank()) {
                    val images = remember(message.attachmentsJson) {
                        runCatching { imageStore.decodeMetadata(message.attachmentsJson) }.getOrDefault(emptyList())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        images.forEach { ImageAttachmentThumbnail(it, imageStore) }
                    }
                }
                if (message.content.isNotBlank()) {
                    MarkdownMessage(message.content)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    MessageActionIconButton(
                        imageVector = Icons.Filled.ContentCopy,
                        description = "Copy message",
                        enabled = message.content.isNotBlank(),
                        onClick = { onCopy(message.content) }
                    )
                    if (isUser && canEdit) {
                        MessageActionIconButton(
                            imageVector = Icons.Filled.Edit,
                            description = "Edit message",
                            onClick = onEdit
                        )
                    }
                    if (!isUser && canRegenerate) {
                        MessageActionIconButton(
                            imageVector = Icons.Filled.Refresh,
                            description = "Regenerate response",
                            onClick = onRegenerate
                        )
                    }
                    MessageActionIconButton(
                        imageVector = Icons.Filled.Share,
                        description = "Share message",
                        enabled = message.content.isNotBlank(),
                        onClick = { onShare(message.content) }
                    )
                    if (!isUser) {
                        MessageActionIconButton(
                            imageVector = if (isPlayingSpeech || isGeneratingSpeech) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            description = when {
                                isGeneratingSpeech -> "Stop speech generation"
                                isPlayingSpeech -> "Stop reading"
                                else -> "Read aloud"
                            },
                            enabled = canSpeak || isGeneratingSpeech || isPlayingSpeech,
                            onClick = if (isPlayingSpeech || isGeneratingSpeech) onStopSpeech else onReadAloud
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionIconButton(
    imageVector: ImageVector,
    description: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(description) } },
        state = rememberTooltipState()
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                imageVector = imageVector,
                contentDescription = description,
                tint = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun StreamingBubble(text: String, isStreaming: Boolean, isSaved: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = when { isStreaming -> "Gemini is responding..."; isSaved -> "Partial response saved"; else -> "Partial response (not saved)" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MarkdownMessage(text)
            }
        }
    }
}
