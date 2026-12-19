package com.ahmedbadr.myai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
