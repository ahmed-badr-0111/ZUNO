package com.ahmedbadr.myai

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.LiveVoiceSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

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
