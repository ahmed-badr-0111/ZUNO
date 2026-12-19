package com.ahmedbadr.myai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.local.entity.MemoryEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import kotlinx.coroutines.flow.flowOf

/**
 * Observed conversation data and its app-level maintenance effects.
 * Selection remains owned by MyAiApp; this host only reports account fallback changes.
 */
internal data class ConversationRuntimeState(
    val conversations: List<ConversationEntity>,
    val accounts: List<ApiAccountEntity>,
    val memories: List<MemoryEntity>,
    val messages: List<MessageEntity>
)

@Composable
internal fun rememberConversationRuntimeState(
    localData: LocalDataRepository,
    maintenanceFeature: ConversationMaintenanceFeatureController,
    selectedConversationId: String?,
    selectedAccountId: String?,
    onSelectedAccountChange: (String?) -> Unit,
    onError: (String) -> Unit
): ConversationRuntimeState {
    val observedConversations by remember(localData) { localData.observeConversations() }
        .collectAsState(initial = null as List<ConversationEntity>?)
    val accounts by remember(localData) { localData.observeApiAccounts() }
        .collectAsState(initial = emptyList())
    val memories by remember(localData) { localData.observeMemories() }
        .collectAsState(initial = emptyList())

    LaunchedEffect(localData) {
        maintenanceFeature.restoreArchivedConversations(onError)
    }

    val conversationList = observedConversations.orEmpty()
    val titleEligibleConversationIds = remember(observedConversations) {
        maintenanceFeature.titleEligibleConversationIds(conversationList)
    }
    LaunchedEffect(titleEligibleConversationIds) {
        maintenanceFeature.ensureGeneratedTitles(titleEligibleConversationIds)
    }
    LaunchedEffect(observedConversations != null) {
        if (observedConversations != null) {
            maintenanceFeature.cleanupOrphanedImages()
        }
    }
    LaunchedEffect(accounts) {
        if (selectedAccountId == null || accounts.none { it.id == selectedAccountId }) {
            onSelectedAccountChange(
                accounts.firstOrNull { it.isDefault }?.id ?: accounts.firstOrNull()?.id
            )
        }
    }

    val messagesFlow = remember(localData, selectedConversationId) {
        selectedConversationId?.let { localData.observeMessages(it) }
            ?: flowOf(emptyList<MessageEntity>())
    }
    val messages by messagesFlow.collectAsState(initial = emptyList())

    return ConversationRuntimeState(
        conversations = conversationList,
        accounts = accounts,
        memories = memories,
        messages = messages
    )
}
