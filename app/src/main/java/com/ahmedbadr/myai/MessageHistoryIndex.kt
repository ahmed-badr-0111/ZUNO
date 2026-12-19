package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.local.entity.MessageEntity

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
