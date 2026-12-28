package com.ahmedbadr.myai

import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.swarm.CustomSquad
import com.ahmedbadr.myai.swarm.SwarmAgentRole
import com.ahmedbadr.myai.swarm.SwarmLaneStatus
import com.ahmedbadr.myai.swarm.SwarmRecipe
import com.ahmedbadr.myai.swarm.SwarmRunTrace

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class EscalationPayload(
    val recipe: SwarmRecipe,
    val persistedUserContent: String,
    val engineQuery: String,
    val priorContextTurns: List<Pair<String, String>>,
    val targetQuestionPreview: String,
    val targetReplyPreview: String
)

internal fun buildEscalationPayload(
    messages: List<MessageEntity>,
    targetMessageId: String,
    recipe: SwarmRecipe,
    focusNote: String = "",
    customSquad: CustomSquad? = null
): EscalationPayload? {
    val targetIndex = messages.indexOfFirst { it.id == targetMessageId }
    if (targetIndex < 0 || messages[targetIndex].role == "user" ||
        messages[targetIndex].content.isBlank()
    ) return null

    val targetMessage = messages[targetIndex]
    val targetUserIndex = (targetIndex - 1 downTo 0)
        .firstOrNull { messages[it].role == "user" }
    val priorExclusiveEnd = targetUserIndex ?: targetIndex
    val priorTurnsReversed = mutableListOf<Pair<String, String>>()
    var priorCharacters = 0
    for (index in priorExclusiveEnd - 1 downTo 0) {
        val message = messages[index]
        if (message.content.isBlank()) continue
        if (priorTurnsReversed.size >= 4) break
        val content = message.content.take(600)
        if (priorCharacters + content.length > 2400) break
        priorTurnsReversed += message.role to content
        priorCharacters += content.length
    }
    val priorContextTurns = priorTurnsReversed.asReversed()

    fun singleLine(value: String, maxLength: Int): String {
        val result = StringBuilder()
        var previousWasSpace = true
        value.trim().forEach { character ->
            if (character.isWhitespace()) {
                if (!previousWasSpace) result.append(' ')
                previousWasSpace = true
            } else {
                result.append(character)
                previousWasSpace = false
            }
        }
        return result.toString().trim().take(maxLength)
    }

    val question = targetUserIndex?.let { messages[it].content }
    val targetQuestionPreview = question?.let { singleLine(it, 140) }.orEmpty()
    val targetReplyPreview = singleLine(targetMessage.content, 180)

    val squadLabel = customSquad?.name?.trim()?.ifBlank { null } ?: "Custom Squad"
    val instruction = when (recipe) {
        SwarmRecipe.WAR_ROOM ->
            "Use War Room to verify and stress-test the initial chat reply. Catch errors, blind spots, and calculation flaws, then deliver a verified, corrected final answer in the same language as the user."
        SwarmRecipe.DEEP_RESEARCH ->
            "Use Deep Analysis to go much deeper than the initial chat reply, uncover missed dimensions, and deliver a comprehensive, structured analysis in the same language as the user."
        SwarmRecipe.BEST_OF_N ->
            "Run Best-of-N with independent contestants solving and verifying the original question. Catch flaws and calculation or logic errors in the initial chat reply. The Final Judge must synthesize or select the strongest verified answer in the same language as the user."
        SwarmRecipe.CUSTOM_SQUAD ->
            "Use the $squadLabel custom squad to analyze, verify, and improve the initial chat reply. Each squad member should evaluate the question and reply strictly from their assigned role, and the Final Judge must deliver a verified, well-structured final answer in the same language as the user."
    }
    val engineQuery = buildString {
        append(instruction)
        if (!question.isNullOrBlank()) {
            append("\n\nORIGINAL QUESTION:\n")
            append(question.trim().take(2500))
        }
        append("\n\nINITIAL CHAT REPLY:\n")
        append(targetMessage.content.trim().take(5000))
        if (focusNote.isNotBlank()) {
            append("\n\nUSER FOCUS INSTRUCTION:\n")
            append(focusNote.trim().take(600))
        }
    }

    val prefix = when (recipe) {
        SwarmRecipe.WAR_ROOM -> "Verify in War Room"
        SwarmRecipe.DEEP_RESEARCH -> "Deep Analysis escalation"
        SwarmRecipe.BEST_OF_N -> "Best-of-N escalation"
        SwarmRecipe.CUSTOM_SQUAD -> "Squad ($squadLabel)"
    }
    val persistedUserContent = when {
        focusNote.isNotBlank() -> prefix + ": " + focusNote.trim().take(180)
        !question.isNullOrBlank() -> prefix + " — " + targetQuestionPreview.take(90)
        else -> prefix
    }

    return EscalationPayload(
        recipe = recipe,
        persistedUserContent = persistedUserContent,
        engineQuery = engineQuery,
        priorContextTurns = priorContextTurns,
        targetQuestionPreview = targetQuestionPreview,
        targetReplyPreview = targetReplyPreview
    )
}

internal fun buildSafeMarkdownFileName(
    rawTitle: String?,
    fallbackPrefix: String = "zuno-export",
    timestampMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): String {
    var source = rawTitle?.trim().orEmpty()
    if (source.endsWith(".md", ignoreCase = true)) source = source.dropLast(3)

    val cleaned = buildString {
        var previousWasHyphen = false
        source.forEach { character ->
            val allowed = character.isLetter() || character.isDigit() ||
                character == '_' || character == '-'
            val replacement = if (allowed) character else '-'
            if (replacement == '-') {
                if (!previousWasHyphen) append('-')
                previousWasHyphen = true
            } else {
                append(replacement)
                previousWasHyphen = false
            }
        }
    }.trim('-', '.').take(50).trim('-', '.')

    val baseName = cleaned.ifBlank {
        val formatter = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).apply {
            this.timeZone = timeZone
        }
        fallbackPrefix + "-" + formatter.format(Date(timestampMillis))
    }
    return baseName + ".md"
}

internal fun formatSwarmRecipeDisplayLabel(recipe: SwarmRecipe, customSquadName: String? = null): String =
    when (recipe) {
        SwarmRecipe.DEEP_RESEARCH -> "Deep Analysis"
        SwarmRecipe.WAR_ROOM -> "War Room"
        SwarmRecipe.BEST_OF_N -> "Best-of-N"
        SwarmRecipe.CUSTOM_SQUAD -> customSquadName?.trim()?.ifBlank { null }?.let { "Squad · $it" } ?: "Custom Squad"
    }

internal fun formatSwarmRoleDisplayLabel(role: SwarmAgentRole): String =
    when (role) {
        SwarmAgentRole.PLANNER -> "PLANNER"
        SwarmAgentRole.WEB_SEARCHER -> "ANALYST"
        SwarmAgentRole.GAP_DETECTOR -> "GAP DETECTOR"
        SwarmAgentRole.VERIFIER -> "VERIFIER"
        SwarmAgentRole.ARCHITECT -> "ARCHITECT"
        SwarmAgentRole.CRITIC -> "CRITIC"
        SwarmAgentRole.JUDGE -> "JUDGE"
        SwarmAgentRole.CONTESTANT -> "CONTESTANT"
        SwarmAgentRole.SPECIALIST -> "SPECIALIST"
    }

private fun escapeDetailsCloseTag(text: String): String {
    val lowered = text.lowercase(Locale.US)
    return buildString(text.length) {
        var index = 0
        while (index < text.length) {
            if (lowered.startsWith("</details", index)) {
                append("&lt;")
                index++
            } else {
                append(text[index])
                index++
            }
        }
    }
}

internal fun formatSwarmTraceDetailsMarkdown(trace: SwarmRunTrace): String = buildString {
    append("<details>\n")
    append("<summary>Agent Swarm Trace — ")
    append(formatSwarmRecipeDisplayLabel(trace.recipe, trace.customSquadName))
    append(" (")
    append(trace.preset.name.replace('_', ' '))
    append(" · ")
    append(trace.totalCalls)
    append(" calls · ")
    append(trace.totalTokens)
    append(" tokens)</summary>\n\n")

    if (trace.lanes.isEmpty()) {
        append("_No lane details recorded._\n")
    } else {
        trace.lanes.groupBy { it.waveIndex }.toSortedMap().forEach { (waveIndex, lanes) ->
            append("### Wave ")
            append(waveIndex)
            append("\n\n")
            lanes.forEach { lane ->
                append("#### ")
                append(formatSwarmRoleDisplayLabel(lane.role))
                append(" — ")
                append(lane.title)
                append("\n\n")
                append("- Model: ")
                append(lane.modelId)
                append("\n- Status: ")
                append(lane.status.name)
                append("\n- Duration: ")
                append(String.format(Locale.US, "%.1fs", lane.durationMillis / 1000.0))
                append("\n- Tokens: ")
                append(lane.totalTokens)
                append("\n\n")
                val laneText = if (lane.status == SwarmLaneStatus.FAILED ||
                    lane.status == SwarmLaneStatus.SKIPPED
                ) {
                    lane.errorNote?.takeIf { it.isNotBlank() } ?: lane.outputText
                } else {
                    lane.outputText
                }
                if (laneText.isNotBlank()) {
                    append(escapeDetailsCloseTag(laneText))
                    append("\n\n")
                }
            }
        }
    }
    append("</details>")
}

internal fun formatMessageToMarkdown(
    conversationTitle: String?,
    message: MessageEntity,
    trace: SwarmRunTrace? = null,
    includeTrace: Boolean = true,
    timeZone: TimeZone = TimeZone.getDefault()
): String = buildString {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
        this.timeZone = timeZone
    }
    append("# ")
    append(conversationTitle?.trim()?.ifBlank { null } ?: "ZUNO Report")
    append("\n\n")
    append("- Date: ")
    append(formatter.format(Date(message.createdAt)))
    append('\n')
    message.modelId?.takeIf { it.isNotBlank() }?.let {
        append("- Model: ")
        append(it)
        append('\n')
    }
    append("- Mode: ")
    append(if (trace != null) {
        "Agent · " + formatSwarmRecipeDisplayLabel(trace.recipe, trace.customSquadName)
    } else {
        "Chat"
    })
    append('\n')
    if (message.status == "partial") append("- Status: Partial\n")
    append("\n---\n\n")
    append(message.content.trim())
    if (includeTrace && trace != null) {
        append("\n\n---\n\n")
        append(formatSwarmTraceDetailsMarkdown(trace))
    }
}

internal fun formatConversationToMarkdown(
    conversation: ConversationEntity,
    messages: List<MessageEntity>,
    tracesByMessageId: Map<String, SwarmRunTrace> = emptyMap(),
    attachmentLabelsByMessageId: Map<String, List<String>> = emptyMap(),
    includeTraces: Boolean = true,
    exportedAtMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): String = buildString {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
        this.timeZone = timeZone
    }
    append("# ")
    append(conversation.title.trim().ifBlank { "ZUNO Conversation" })
    append("\n\n")
    append("- Exported: ")
    append(formatter.format(Date(exportedAtMillis)))
    append('\n')
    append("- Messages: ")
    append(messages.size)
    append('\n')
    conversation.selectedModelId?.takeIf { it.isNotBlank() }?.let {
        append("- Default model: ")
        append(it)
        append('\n')
    }
    if (messages.isEmpty()) {
        append("\n---\n\n_No messages in this conversation._")
    } else {
        messages.forEach { message ->
            append("\n---\n\n")
            append(if (message.role == "user") "## User" else "## Assistant")
            append(" — ")
            append(formatter.format(Date(message.createdAt)))
            if (message.role != "user" && !message.modelId.isNullOrBlank()) {
                append(" · ")
                append(message.modelId)
            }
            append("\n\n")
            attachmentLabelsByMessageId[message.id]?.takeIf { it.isNotEmpty() }?.let { labels ->
                append("> Attachments: ")
                append(labels.joinToString(", "))
                append("\n\n")
            }
            append(message.content.trim())
            if (includeTraces) {
                tracesByMessageId[message.id]?.let { trace ->
                    append("\n\n")
                    append(formatSwarmTraceDetailsMarkdown(trace))
                }
            }
            append('\n')
        }
    }
}
