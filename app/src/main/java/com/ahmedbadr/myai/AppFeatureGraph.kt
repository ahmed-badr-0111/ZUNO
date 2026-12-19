package com.ahmedbadr.myai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.ahmedbadr.myai.data.local.MyAiDatabase
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiChatRepository
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.security.ApiKeyVault

/**
 * Stable application-scoped dependencies shared by the app's feature hosts.
 * UI state and navigation remain owned by MyAiApp.
 */
internal data class AppFeatureGraph(
    val localData: LocalDataRepository,
    val accountRepository: SecureApiAccountRepository,
    val usageTracker: ModelUsageTracker,
    val smartApiPool: SmartApiPool,
    val apiAccountFeature: ApiAccountFeatureController,
    val imageStore: GeminiImageAttachmentStore,
    val imageFeature: ImageAttachmentFeatureController,
    val backupFeature: ChatBackupFeatureController,
    val conversationManagementFeature: ConversationManagementFeatureController,
    val conversationMaintenanceFeature: ConversationMaintenanceFeatureController,
    val chatRepository: GeminiChatRepository,
    val audioFeature: AudioFeatureController,
    val liveTranscriptionFeature: LiveTranscriptionFeatureController,
    val conversationOutputFeature: ConversationOutputFeatureController,
    val liveVoiceFeature: LiveVoiceFeatureController,
    val ttsFeature: TtsFeatureController,
    val privacyConsentFeature: PrivacyConsentFeatureController,
    val mediaPrivacyFeature: MediaPrivacyFeatureController,
    val memoryFeature: MemoryFeatureController,
    val conversationPreferences: SharedPreferences
)

@Composable
internal fun rememberAppFeatureGraph(context: Context): AppFeatureGraph {
    val database = remember(context) { MyAiDatabase.getInstance(context) }
    val localData = remember(database) { LocalDataRepository(database) }
    val accountRepository = remember(database, context) {
        SecureApiAccountRepository(database, ApiKeyVault(context))
    }
    val usageTracker = remember(context) { ModelUsageTracker(context) }
    val smartApiPool = remember(context) { SmartApiPool(context) }
    val apiAccountFeature = remember(accountRepository, smartApiPool, usageTracker) {
        ApiAccountFeatureController(accountRepository, smartApiPool, usageTracker)
    }
    val imageStore = remember(context) { GeminiImageAttachmentStore(context) }
    val imageFeature = remember(context, imageStore) {
        ImageAttachmentFeatureController(context, imageStore)
    }
    val backupFeature = remember(context, localData, imageStore) {
        ChatBackupFeatureController(context, localData, imageStore)
    }
    val conversationManagementFeature = remember(localData, imageStore) {
        ConversationManagementFeatureController(localData, imageStore)
    }
    val conversationMaintenanceFeature = remember(localData, imageStore) {
        ConversationMaintenanceFeatureController(localData, imageStore)
    }
    val chatRepository = remember(localData, accountRepository, usageTracker, imageStore, smartApiPool) {
        GeminiChatRepository(localData, accountRepository, usageTracker, imageStore = imageStore, apiPool = smartApiPool)
    }
    val transcriptionClient = remember { GeminiTranscriptionClient() }
    val audioUnderstandingClient = remember { GeminiAudioUnderstandingClient() }
    val audioFeature = remember(context, transcriptionClient, audioUnderstandingClient) {
        AudioFeatureController(context, transcriptionClient, audioUnderstandingClient)
    }
    val liveTranscriptionFeature = remember { LiveTranscriptionFeatureController() }
    val conversationOutputFeature = remember(localData, audioFeature, liveTranscriptionFeature) {
        ConversationOutputFeatureController(localData, audioFeature, liveTranscriptionFeature)
    }
    val liveVoiceFeature = remember(context) { LiveVoiceFeatureController(GeminiLiveVoiceClient(context)) }
    val ttsFeature = remember(context) { TtsFeatureController(context) }
    val conversationPreferences = remember(context) {
        context.getSharedPreferences("my_ai_preferences", 0)
    }
    val privacyConsentFeature = remember(conversationPreferences) {
        PrivacyConsentFeatureController(conversationPreferences)
    }
    val mediaPrivacyFeature = remember(privacyConsentFeature, smartApiPool, accountRepository, usageTracker) {
        MediaPrivacyFeatureController(privacyConsentFeature, smartApiPool, accountRepository, usageTracker)
    }
    val memoryFeature = remember(conversationPreferences, localData, accountRepository, usageTracker) {
        MemoryFeatureController(conversationPreferences, localData, accountRepository, usageTracker)
    }

    return AppFeatureGraph(
        localData = localData,
        accountRepository = accountRepository,
        usageTracker = usageTracker,
        smartApiPool = smartApiPool,
        apiAccountFeature = apiAccountFeature,
        imageStore = imageStore,
        imageFeature = imageFeature,
        backupFeature = backupFeature,
        conversationManagementFeature = conversationManagementFeature,
        conversationMaintenanceFeature = conversationMaintenanceFeature,
        chatRepository = chatRepository,
        audioFeature = audioFeature,
        liveTranscriptionFeature = liveTranscriptionFeature,
        conversationOutputFeature = conversationOutputFeature,
        liveVoiceFeature = liveVoiceFeature,
        ttsFeature = ttsFeature,
        privacyConsentFeature = privacyConsentFeature,
        mediaPrivacyFeature = mediaPrivacyFeature,
        memoryFeature = memoryFeature,
        conversationPreferences = conversationPreferences
    )
}
