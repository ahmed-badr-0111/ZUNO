package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.graphics.BitmapFactory
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.GeminiGroundingMetadata
import com.ahmedbadr.myai.gemini.GroundingSourceKind
import com.ahmedbadr.myai.gemini.GeminiDocumentAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow

internal fun shouldOfferCompactUserToggle(content: String, maxLines: Int = 8, longCharThreshold: Int = 360): Boolean {
    return if (content.isBlank()) false
    else content.lines().size > maxLines || content.length > longCharThreshold
}

@Composable
internal fun ImageAttachmentThumbnail(
    image: StoredGeminiImage,
    store: GeminiImageAttachmentStore,
    size: Dp = 104.dp,
    cornerRadius: Dp = 12.dp
) {
    val targetSizePx = (size.value * LocalDensity.current.density).toInt().coerceAtLeast(1)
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
        val thumbnailShape = RoundedCornerShape(cornerRadius)
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = image.displayName,
            modifier = Modifier.size(size)
                .clip(thumbnailShape)
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    thumbnailShape
                ),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun GroundingSourcesSection(grounding: GeminiGroundingMetadata, onOpenUrl: (String) -> Unit) {
    if (grounding.sources.isEmpty()) return
    Column(
        Modifier.padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                "Sources (${grounding.sources.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (grounding.searchQueries.isNotEmpty()) {
            Text(
                grounding.searchQueries.take(2).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            grounding.sources.forEach { source ->
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpenUrl(source.uri) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            if (source.kind == GroundingSourceKind.URL_CONTEXT) Icons.Rounded.Link else Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            source.title,
                            modifier = Modifier.widthIn(max = 170.dp),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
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
    onStopSpeech: () -> Unit,
    compactUserMessages: Boolean = true,
    canFork: Boolean = false,
    onFork: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    isSearchMatch: Boolean = false,
    isActiveSearchMatch: Boolean = false
) {
    val isUser = message.role == "user"
    val grounding = if (isUser) null else remember(message.generationSettingsJson) {
        GeminiGroundingMetadata.decodeFromMessageMetadata(message.generationSettingsJson)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = if (isUser) 310.dp else 340.dp),
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
            shape = if (isUser) RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp
            ) else RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp
            ),
            border = when {
                isActiveSearchMatch -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                isSearchMatch -> BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                isUser -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!message.attachmentsJson.isNullOrBlank()) {
                    val images = remember(message.attachmentsJson) {
                        runCatching { imageStore.decodeMetadata(message.attachmentsJson) }.getOrDefault(emptyList())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        images.forEach { ImageAttachmentThumbnail(it, imageStore) }
                    }
                    val documents = remember(message.attachmentsJson) {
                        runCatching { GeminiDocumentAttachmentStore.decodeDocumentMetadata(message.attachmentsJson) }.getOrDefault(emptyList())
                    }
                    if (documents.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            documents.forEach { doc ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                doc.category.badgeLabel,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Text(
                                            doc.displayName,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            formatBytes(doc.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (message.content.isNotBlank()) {
                    if (!isUser || !compactUserMessages) {
                        MarkdownMessage(message.content)
                    } else {
                        var isExpanded by rememberSaveable(message.id) { mutableStateOf(false) }
                        var hasVisualOverflow by remember(message.id, message.content) { mutableStateOf(false) }
                        val canToggle = hasVisualOverflow || shouldOfferCompactUserToggle(message.content)
                        if (!isExpanded) {
                            Text(
                                text = message.content,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                onTextLayout = { result ->
                                    if (result.hasVisualOverflow) hasVisualOverflow = true
                                }
                            )
                        } else {
                            MarkdownMessage(message.content)
                        }
                        if (canToggle) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { isExpanded = !isExpanded }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isExpanded) "Collapse" else "Show all",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                if (grounding != null && grounding.sources.isNotEmpty()) {
                    GroundingSourcesSection(grounding = grounding, onOpenUrl = onOpenUrl)
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MessageActionIconButton(
                imageVector = Icons.Filled.ContentCopy,
                description = "Copy message",
                enabled = message.content.isNotBlank(),
                onClick = { onCopy(message.content) }
            )
            if (isUser) {
                MessageActionIconButton(
                    imageVector = Icons.Filled.Edit,
                    description = "Edit message",
                    enabled = canEdit,
                    onClick = onEdit
                )
            }
            if (!isUser) {
                MessageActionIconButton(
                    imageVector = Icons.Filled.Refresh,
                    description = "Regenerate response",
                    enabled = canRegenerate,
                    onClick = onRegenerate
                )
            }
            MessageActionIconButton(
                imageVector = Icons.Filled.Share,
                description = "Share message",
                enabled = message.content.isNotBlank(),
                onClick = { onShare(message.content) }
            )
            MessageActionIconButton(
                imageVector = Icons.Rounded.CallSplit,
                description = "Branch from here",
                enabled = canFork,
                onClick = onFork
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
                    selected = isPlayingSpeech || isGeneratingSpeech,
                    onClick = if (isPlayingSpeech || isGeneratingSpeech) onStopSpeech else onReadAloud
                )
            }
        }
    }
}

@Composable
internal fun StreamingBubble(
    text: String,
    isStreaming: Boolean,
    isSaved: Boolean,
    grounding: GeminiGroundingMetadata? = null,
    onOpenUrl: (String) -> Unit = {}
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            modifier = Modifier.widthIn(max = 340.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.8.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = when {
                            isStreaming -> "Gemini is responding..."
                            isSaved -> "Partial response saved"
                            else -> "Partial response (not saved)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isStreaming) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (text.isNotEmpty()) {
                    MarkdownMessage(text)
                }
                if (grounding != null && grounding.sources.isNotEmpty()) {
                    GroundingSourcesSection(grounding, onOpenUrl)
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
        IconButton(
            modifier = Modifier.size(34.dp),
            onClick = onClick,
            enabled = enabled
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = description,
                modifier = Modifier.size(17.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.78f else 0.32f)
            )
        }
    }
}

internal fun calculateThumbnailInSampleSize(
    width: Int,
    height: Int,
    requestedWidth: Int,
    requestedHeight: Int
): Int {
    if (width <= 0 || height <= 0) return 1
    val targetWidth = requestedWidth.coerceAtLeast(1)
    val targetHeight = requestedHeight.coerceAtLeast(1)
    var sampleSize = 1
    val halfWidth = width / 2
    val halfHeight = height / 2
    while (
        halfWidth / sampleSize >= targetWidth &&
        halfHeight / sampleSize >= targetHeight &&
        sampleSize <= Int.MAX_VALUE / 2
    ) {
        sampleSize *= 2
    }
    return sampleSize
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
