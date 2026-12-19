package com.ahmedbadr.myai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.ahmedbadr.myai.data.local.MyAiDatabase
import com.ahmedbadr.myai.data.backup.ChatBackup
import com.ahmedbadr.myai.data.backup.ChatBackupArchive
import com.ahmedbadr.myai.data.backup.cleanupAfterBackupImportFailure
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.local.entity.MemoryEntity
import com.ahmedbadr.myai.data.repository.MemorySuggestionGenerator
import com.ahmedbadr.myai.ui.MemoryManagerPanel
import com.ahmedbadr.myai.ui.theme.MyAiTheme
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.data.repository.defaultTitleConversationIds
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiChatRepository
import com.ahmedbadr.myai.gemini.isRecoverableApiKeyReadFailure
import com.ahmedbadr.myai.gemini.GeminiGenerateContentClient
import com.ahmedbadr.myai.gemini.GeminiApiException
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiTtsClient
import com.ahmedbadr.myai.gemini.GeminiTtsException
import com.ahmedbadr.myai.gemini.GeminiLiveTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.LiveVoiceSession
import com.ahmedbadr.myai.gemini.VoiceStatus
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSettingsCodec
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.imagesToDeleteWhenDraftIsDiscarded
import com.ahmedbadr.myai.gemini.deletePersistedRecordThenCleanup
import com.ahmedbadr.myai.gemini.imagesToDeleteAfterEditSave
import com.ahmedbadr.myai.gemini.shouldDeleteImageWhenRemovedFromDraft
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import com.ahmedbadr.myai.security.ApiKeyVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun MyAiApp() {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val database = remember(context) { MyAiDatabase.getInstance(context) }
    val localData = remember(database) { LocalDataRepository(database) }
    val accountRepository = remember(database, context) {
        SecureApiAccountRepository(database, ApiKeyVault(context))
    }
    val usageTracker = remember(context) { ModelUsageTracker(context) }
    val smartApiPool = remember(context) { SmartApiPool(context) }
    val imageStore = remember(context) { GeminiImageAttachmentStore(context) }
    val chatRepository = remember(localData, accountRepository, usageTracker, imageStore, smartApiPool) {
        GeminiChatRepository(localData, accountRepository, usageTracker, imageStore = imageStore, apiPool = smartApiPool)
    }
    val transcriptionClient = remember { GeminiTranscriptionClient() }
    val audioUnderstandingClient = remember { GeminiAudioUnderstandingClient() }
    val ttsClient = remember { GeminiTtsClient() }
    val liveTranscriptionClient = remember { GeminiLiveTranscriptionClient() }
    val liveVoiceClient = remember(context) { GeminiLiveVoiceClient(context) }
    val ttsPlayer = remember(context) { TtsAudioPlayer(context) }
    val conversations by remember(localData) { localData.observeConversations() }
        .collectAsState(initial = null as List<ConversationEntity>?)
    val conversationList = conversations.orEmpty()
    val conversationPreferences = remember(context) {
        context.getSharedPreferences("my_ai_preferences", 0)
    }
    var privacyNoticePreference by remember(conversationPreferences) {
        mutableStateOf(PrivacyNoticePreferenceState(
            suppressNotices = conversationPreferences.getBoolean(PrivacyNoticePreferenceState.KEY, false)
        ))
    }
    var dontShowPrivacyAgainChecked by remember { mutableStateOf(false) }
    val accounts by remember(localData) { localData.observeApiAccounts() }
        .collectAsState(initial = emptyList())
    val memories by remember(localData) { localData.observeMemories() }
        .collectAsState(initial = emptyList())
    val memorySuggestionGenerator = remember { MemorySuggestionGenerator() }

    val activity = remember(context) { context.findActivity() }
        ?: error("ZUNO requires an Activity context.")
    val viewModelStoreOwner = activity as? ViewModelStoreOwner
        ?: error("ZUNO requires a ViewModelStoreOwner Activity.")
    val generationOwner = remember(viewModelStoreOwner, localData, chatRepository, accountRepository, usageTracker, memorySuggestionGenerator) {
        ViewModelProvider.create(viewModelStoreOwner, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (!modelClass.isAssignableFrom(GenerationViewModel::class.java)) {
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
                return GenerationViewModel(
                    localData = localData,
                    chatRepository = chatRepository,
                    accountRepository = accountRepository,
                    usageTracker = usageTracker,
                    memorySuggestionGenerator = memorySuggestionGenerator
                ) as T
            }
        })[GenerationViewModel::class.java]
    }

    // A fresh app launch always starts without an active conversation. Saved chats remain in the drawer.
    var selectedConversationId by generationOwner.selectedConversationId
    var selectedAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var smartApiPoolEnabled by remember(smartApiPool) { mutableStateOf(smartApiPool.isEnabled) }
    // Keep the last explicitly selected chat model across process death and app restarts.
    var selectedModelId by remember {
        mutableStateOf(
            conversationPreferences.getString("selected_model_id", null)
                ?.takeIf { ModelCapabilityRegistry.find(it) != null }
                ?: ModelCapabilityRegistry.chatModels.first().id
        )
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var memoryEnabled by remember(conversationPreferences) { mutableStateOf(conversationPreferences.getBoolean("memory_enabled", false)) }
    var memorySuggestionsEnabled by remember(conversationPreferences) { mutableStateOf(conversationPreferences.getBoolean("memory_suggestions_enabled", true)) }
    var memoryStatus by generationOwner.memoryStatus
    var draft by rememberSaveable { mutableStateOf("") }
    var composerToolsExpanded by rememberSaveable { mutableStateOf(false) }
    val isSending by generationOwner.isSending
    var isPreparingSend by remember { mutableStateOf(false) }
    val streamingText by generationOwner.streamingText
    var retryContext by generationOwner.retryContext
    val partialSaved by generationOwner.partialSaved
    val generationErrorText by generationOwner.errorText
    var errorText by remember { mutableStateOf<String?>(null) }
    var modelSettingsErrorText by remember { mutableStateOf<String?>(null) }
    var editingMessageId by remember { mutableStateOf<String?>(null) }
    var editingOriginalImageNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var addAccountDialogState by remember { mutableStateOf(SettingsDialogState()) }
    var updateApiKeyDialogState by remember { mutableStateOf(SettingsDialogState()) }
    var apiKeyUpdateAccountId by remember { mutableStateOf<String?>(null) }
    var accountToDelete by remember { mutableStateOf<ApiAccountEntity?>(null) }
    var deleteApiAccountError by remember { mutableStateOf<String?>(null) }
    var isDeletingApiAccount by remember { mutableStateOf(false) }
    var showDeleteConversationDialog by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var showRenameConversationDialog by remember { mutableStateOf(false) }
    var conversationActionId by remember { mutableStateOf<String?>(null) }
    var exportConversationId by remember { mutableStateOf<String?>(null) }
    var conversationSearchQuery by rememberSaveable { mutableStateOf("") }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var renameConversationDraft by rememberSaveable { mutableStateOf("") }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var conversationMenuExpanded by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var selectedAudioFile by remember { mutableStateOf<AudioFileSelection?>(null) }
    var selectedImages by remember { mutableStateOf<List<StoredGeminiImage>>(emptyList()) }
    var showImagePrivacyDialog by remember { mutableStateOf(false) }
    var showAudioPrivacyDialog by remember { mutableStateOf(false) }
    var isTranscribing by remember { mutableStateOf(false) }
    var transcriptionResult by remember { mutableStateOf<String?>(null) }
    var transcriptionFileName by remember { mutableStateOf<String?>(null) }
    var transcriptionError by remember { mutableStateOf<String?>(null) }
    var audioInstruction by rememberSaveable { mutableStateOf("Summarize this recording and list its key points.") }
    var showAudioAnalysisPrivacyDialog by remember { mutableStateOf(false) }
    var isAnalyzingAudio by remember { mutableStateOf(false) }
    var audioAnalysisResult by remember { mutableStateOf<String?>(null) }
    var audioAnalysisError by remember { mutableStateOf<String?>(null) }
    var showTtsPrivacyDialog by remember { mutableStateOf(false) }
    var pendingTtsMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var ttsLoadingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsPlayingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsError by remember { mutableStateOf<String?>(null) }
    var ttsJob by remember { mutableStateOf<Job?>(null) }
    var showLivePrivacyDialog by remember { mutableStateOf(false) }
    var shouldStartLiveSession by remember { mutableStateOf(false) }
    var isLiveConnecting by remember { mutableStateOf(false) }
    var isLiveTranscribing by remember { mutableStateOf(false) }
    var liveTranscript by remember { mutableStateOf("") }
    var liveInterim by remember { mutableStateOf("") }
    var liveLanguageCode by remember { mutableStateOf<String?>(null) }
    var liveTranscriptionError by remember { mutableStateOf<String?>(null) }
    var liveTranscriptionDiagnostic by remember { mutableStateOf<String?>(null) }
    var liveSession by remember { mutableStateOf<com.ahmedbadr.myai.gemini.LiveTranscriptionSession?>(null) }
    var showLiveVoicePrivacyDialog by remember { mutableStateOf(false) }
    var shouldStartLiveVoiceSession by remember { mutableStateOf(false) }
    var isLiveVoiceConnecting by remember { mutableStateOf(false) }
    var liveVoiceStatus by remember { mutableStateOf(VoiceStatus.STOPPED) }
    var liveVoiceInputText by remember { mutableStateOf("") }
    var liveVoiceInputInterim by remember { mutableStateOf("") }
    var liveVoiceAssistantText by remember { mutableStateOf("") }
    var liveVoiceAssistantPending by remember { mutableStateOf("") }
    var liveVoiceError by remember { mutableStateOf<String?>(null) }
    var liveVoiceMuted by remember { mutableStateOf(false) }
    var liveVoiceSession by remember { mutableStateOf<LiveVoiceSession?>(null) }
    var liveVoiceConversationId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(localData) {
        runCatching { localData.unarchiveAllConversations() }
            .onFailure { errorText = it.message ?: "Unable to restore conversations." }
    }
    LaunchedEffect(selectedConversationId) {
        ttsJob?.cancel()
        ttsPlayer.stop()
        ttsLoadingMessageId = null
        ttsPlayingMessageId = null
    }
    DisposableEffect(ttsPlayer) { onDispose { ttsPlayer.release() } }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val metadata = readAudioMetadata(context, uri)
            if (metadata == null) {
                transcriptionError = "Unable to read this audio file's name, type, or size. Choose another file."
            } else if (metadata.size <= 0L || metadata.size > GeminiTranscriptionClient.MAX_FILE_BYTES) {
                transcriptionError = "Audio file must be larger than 0 bytes and no larger than 2 GB."
            } else if (!metadata.mimeType.startsWith("audio/")) {
                transcriptionError = "This file is not recognized as audio. Choose an audio file."
            } else {
                selectedAudioFile = metadata
                transcriptionError = null
                transcriptionResult = null
            }
        }
    }
    val scope = rememberCoroutineScope()
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ChatBackupArchive.MIME_TYPE)
    ) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            backupStatus = null
            val imageBytes = linkedMapOf<String, ByteArray>()
            var archive: ByteArray? = null
            try {
                val snapshot = withContext(Dispatchers.IO) { localData.snapshotConversations() }
                var totalImageBytes = 0L
                snapshot.flatMap { it.messages }.forEach { message ->
                    if (!message.attachmentsJson.isNullOrBlank()) {
                        imageStore.decodeMetadata(message.attachmentsJson).forEach { image ->
                            if (!imageBytes.containsKey(image.fileName)) {
                                totalImageBytes += image.sizeBytes
                                require(totalImageBytes <= 32L * 1024L * 1024L) { "Image attachments exceed the 32 MB backup limit." }
                                imageBytes[image.fileName] = withContext(Dispatchers.IO) { imageStore.read(image) }
                            }
                        }
                    }
                }
                archive = withContext(Dispatchers.IO) {
                    ChatBackupArchive.encode(ChatBackup(snapshot, imageBytes))
                }
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Unable to create the selected backup file.")
                    output.use { it.write(archive!!) }
                }
                backupStatus = "Backup exported successfully."
            } catch (error: Exception) {
                backupStatus = error.message ?: "Unable to export chats."
            } finally {
                archive?.fill(0)
                imageBytes.values.forEach { it.fill(0) }
                backupBusy = false
            }
        }
    }
    val exportConversationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ChatBackupArchive.MIME_TYPE)
    ) { uri ->
        val targetId = exportConversationId
        if (uri != null && targetId != null) scope.launch {
            backupBusy = true
            backupStatus = null
            val imageBytes = linkedMapOf<String, ByteArray>()
            var archive: ByteArray? = null
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    localData.snapshotConversations().filter { it.conversation.id == targetId }
                }
                require(snapshot.isNotEmpty()) { "Conversation no longer exists." }
                snapshot.flatMap { it.messages }.forEach { message ->
                    if (!message.attachmentsJson.isNullOrBlank()) {
                        imageStore.decodeMetadata(message.attachmentsJson).forEach { image ->
                            if (!imageBytes.containsKey(image.fileName)) {
                                require(imageBytes.values.sumOf { it.size.toLong() } + image.sizeBytes <= 32L * 1024L * 1024L) {
                                    "Image attachments exceed the 32 MB backup limit."
                                }
                                imageBytes[image.fileName] = withContext(Dispatchers.IO) { imageStore.read(image) }
                            }
                        }
                    }
                }
                archive = withContext(Dispatchers.IO) { ChatBackupArchive.encode(ChatBackup(snapshot, imageBytes)) }
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Unable to create the selected backup file.")
                    output.use { it.write(archive!!) }
                }
                backupStatus = "Conversation exported successfully."
            } catch (error: Exception) {
                backupStatus = error.message ?: "Unable to export this conversation."
            } finally {
                archive?.fill(0)
                imageBytes.values.forEach { it.fill(0) }
                backupBusy = false
                exportConversationId = null
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            backupStatus = null
            val restoredImages = mutableListOf<StoredGeminiImage>()
            try {
                val raw = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Unable to open the selected backup.")
                    input.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 40L * 1024L * 1024L) { "Backup file exceeds the 40 MB limit." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                }
                val backup = withContext(Dispatchers.IO) { ChatBackupArchive.decode(raw) }
                raw.fill(0)
                val metadataByName = backup.conversations.flatMap { it.messages }
                    .flatMap { message ->
                        if (message.attachmentsJson.isNullOrBlank()) emptyList()
                        else imageStore.decodeMetadata(message.attachmentsJson)
                    }.associateBy { it.fileName }
                try {
                    backup.images.forEach { (fileName, bytes) ->
                        val metadata = metadataByName[fileName]
                            ?: throw IllegalArgumentException("Backup image metadata is missing.")
                        restoredImages += withContext(Dispatchers.IO) {
                            imageStore.restoreBackupImage(fileName, metadata.mimeType, metadata.displayName, bytes)
                        }
                    }
                    withContext(Dispatchers.IO) { localData.importConversations(backup) }
                    selectedConversationId = backup.conversations.firstOrNull()?.conversation?.id
                        ?: selectedConversationId
                    backupStatus = "Imported ${backup.conversations.size} conversations successfully."
                } catch (cancelled: CancellationException) {
                    runCatching {
                        cleanupAfterBackupImportFailure { imageStore.delete(restoredImages) }
                    }
                    throw cancelled
                } catch (error: Exception) {
                    runCatching {
                        cleanupAfterBackupImportFailure { imageStore.delete(restoredImages) }
                    }
                    throw error
                } finally {
                    backup.images.values.forEach { it.fill(0) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                backupStatus = error.message ?: "Unable to import this backup."
            } finally {
                backupBusy = false
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                try {
                    require(selectedImages.size + uris.size <= GeminiGenerateContentClient.MAX_IMAGES_PER_REQUEST) {
                        "Choose up to four images in one message."
                    }
                    val imported = mutableListOf<StoredGeminiImage>()
                    try {
                        uris.forEach { imported += imageStore.saveFromUri(context, it) }
                        require((selectedImages + imported).sumOf { it.sizeBytes } <= GeminiGenerateContentClient.MAX_TOTAL_IMAGE_BYTES) {
                            "The combined images must not exceed 12 MB."
                        }
                        selectedImages = selectedImages + imported
                        errorText = null
                    } catch (error: Exception) {
                        imageStore.delete(imported)
                        throw error
                    }
                } catch (error: Exception) {
                    errorText = error.message ?: "Unable to add the selected images."
                }
            }
        }
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            shouldStartLiveSession = true
        } else {
            liveTranscriptionError = "Microphone permission was denied. Allow microphone access to use Live transcription."
        }
    }
    val liveVoicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            shouldStartLiveVoiceSession = true
        } else {
            liveVoiceError = "Microphone permission was denied. Allow microphone access to use Live voice."
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(shouldStartLiveSession) {
        if (shouldStartLiveSession) {
            shouldStartLiveSession = false
            val accountId = selectedAccountId
            if (accountId == null) {
                liveTranscriptionError = "Select an API account in Settings before starting Live transcription."
                return@LaunchedEffect
            }
            // The start operation must outlive this effect: resetting the trigger state
            // causes this LaunchedEffect to be cancelled immediately.
            lifecycleOwner.lifecycleScope.launch {
                isLiveConnecting = true
                isLiveTranscribing = false
                liveTranscript = ""
                liveInterim = ""
                liveLanguageCode = null
                liveTranscriptionError = null
                liveTranscriptionDiagnostic = null
                try {
                    val sessionAccount = smartApiPool.candidates(
                        accounts, GeminiLiveTranscriptionClient.MODEL_ID, accountId
                    ).firstOrNull() ?: throw IllegalStateException("No API account is currently available for Live transcription.")
                    smartApiPool.recordAttempt(sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID)
                    val requestKey = accountRepository.readApiKey(sessionAccount.id)
                    try {
                        liveSession = liveTranscriptionClient.start(requestKey,
                            object : GeminiLiveTranscriptionClient.Callbacks {
                                override fun onConnecting() { isLiveConnecting = true }
                                override fun onDiagnostic(message: String) { liveTranscriptionDiagnostic = message }
                                override fun onReady() {
                                    isLiveConnecting = false
                                    isLiveTranscribing = true
                                    usageTracker.recordRequest(sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID)
                                    smartApiPool.recordSuccess(sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID)
                                }
                                override fun onInterim(text: String) { liveInterim = text }
                                override fun onFinal(text: String, languageCode: String?) {
                                    if (text.isNotBlank()) {
                                        liveTranscript = appendLiveTranscript(liveTranscript, text)
                                    }
                                    if (!languageCode.isNullOrBlank()) liveLanguageCode = languageCode
                                    liveInterim = ""
                                }
                                override fun onStopped() {
                                    if (isLiveConnecting && liveTranscriptionError == null) {
                                        liveTranscriptionError = "Live session ended before microphone capture started. No server or network error was received; please retry while the app stays in the foreground."
                                    }
                                    isLiveConnecting = false
                                    isLiveTranscribing = false
                                    liveSession = null
                                    liveInterim = ""
                                }
                                override fun onError(message: String) {
                                    onError(message, null)
                                }
                                override fun onError(message: String, httpStatus: Int?) {
                                    if (httpStatus != null) {
                                        smartApiPool.recordFailure(
                                            sessionAccount.id, GeminiLiveTranscriptionClient.MODEL_ID, httpStatus
                                        )
                                    }
                                    liveTranscriptionError = message
                                    isLiveConnecting = false
                                    isLiveTranscribing = false
                                }
                            }
                        )
                    } finally {
                        requestKey.fill(0)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    liveTranscriptionError = error.message ?: "Unable to start Live transcription."
                    isLiveConnecting = false
                    isLiveTranscribing = false
                }
            }
        }
    }
    LaunchedEffect(shouldStartLiveVoiceSession) {
        if (shouldStartLiveVoiceSession) {
            shouldStartLiveVoiceSession = false
            val accountId = selectedAccountId
            if (accountId == null) {
                liveVoiceError = "Select an API account in Settings before starting Live voice."
                return@LaunchedEffect
            }
            lifecycleOwner.lifecycleScope.launch {
                if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    liveVoiceError = "Return to ZUNO before starting a live voice call."
                    return@launch
                }
                isLiveVoiceConnecting = true
                liveVoiceStatus = VoiceStatus.CONNECTING
                liveVoiceInputText = ""
                liveVoiceInputInterim = ""
                liveVoiceAssistantText = ""
                liveVoiceAssistantPending = ""
                liveVoiceError = null
                liveVoiceMuted = false
                liveVoiceSession?.stop()
                try {
                    val conversationId = selectedConversationId
                        ?: localData.createConversation(selectedModelId = selectedModelId).id
                    selectedConversationId = conversationId
                    liveVoiceConversationId = conversationId
                    val sessionAccount = smartApiPool.candidates(
                        accounts, GeminiLiveVoiceClient.MODEL_ID, accountId
                    ).firstOrNull() ?: throw IllegalStateException("No API account is currently available for Live voice.")
                    smartApiPool.recordAttempt(sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID)
                    val requestKey = accountRepository.readApiKey(sessionAccount.id)
                    try {
                        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            liveVoiceError = "The app left the foreground before the voice connection started."
                            val resetState = LiveVoiceLaunchState(
                                isConnecting = isLiveVoiceConnecting,
                                conversationId = liveVoiceConversationId
                            ).afterForegroundExit()
                            isLiveVoiceConnecting = resetState.isConnecting
                            liveVoiceStatus = VoiceStatus.STOPPED
                            liveVoiceConversationId = resetState.conversationId
                            return@launch
                        }
                        liveVoiceSession = liveVoiceClient.start(
                            requestKey,
                            object : GeminiLiveVoiceClient.Callbacks {
                                override fun onConnecting() {
                                    isLiveVoiceConnecting = true
                                    liveVoiceStatus = VoiceStatus.CONNECTING
                                }
                                override fun onReady() {
                                    isLiveVoiceConnecting = false
                                    liveVoiceStatus = VoiceStatus.LISTENING
                                    usageTracker.recordRequest(sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID)
                                    smartApiPool.recordSuccess(sessionAccount.id, GeminiLiveVoiceClient.MODEL_ID)
                                }
                                override fun onStatus(status: VoiceStatus) {
                                    liveVoiceStatus = status
                                    liveVoiceMuted = status == VoiceStatus.MUTED
                                }
                                override fun onInputTranscript(text: String, interim: Boolean) {
                                    if (interim) {
                                        liveVoiceInputInterim = text
                                    } else if (text.isNotBlank()) {
                                        liveVoiceInputText = if (liveVoiceInputText.isBlank()) text
                                            else liveVoiceInputText + "\n" + text
                                        liveVoiceInputInterim = ""
                                        scope.launch {
                                            runCatching {
                                                localData.appendMessage(
                                                    conversationId,
                                                    "user",
                                                    text,
                                                    GeminiLiveVoiceClient.MODEL_ID
                                                )
                                            }.onFailure {
                                                liveVoiceError = "Could not save the recognized speech to this conversation."
                                            }
                                        }
                                    }
                                }
                                override fun onOutputTranscript(text: String) {
                                    if (text.isNotBlank()) {
                                        liveVoiceAssistantPending += text
                                        liveVoiceAssistantText = liveVoiceAssistantPending
                                    }
                                }
                                override fun onTurnComplete() {
                                    val assistantText = liveVoiceAssistantPending.trim()
                                    liveVoiceAssistantPending = ""
                                    liveVoiceAssistantText = ""
                                    if (assistantText.isNotBlank()) {
                                        scope.launch {
                                            runCatching {
                                                localData.appendMessage(
                                                    conversationId,
                                                    "model",
                                                    assistantText,
                                                    GeminiLiveVoiceClient.MODEL_ID
                                                )
                                            }.onFailure {
                                                liveVoiceError = "Could not save Gemini's reply to this conversation."
                                            }
                                        }
                                    }
                                }
                                override fun onSessionEnding() {
                                    liveVoiceError = "Gemini is ending this connection. The current call will stop safely."
                                }
                                override fun onError(message: String) {
                                    onError(message, null, null)
                                }
                                override fun onError(message: String, httpStatus: Int?) {
                                    onError(message, httpStatus, null)
                                }
                                override fun onError(
                                    message: String,
                                    httpStatus: Int?,
                                    retryAfterSeconds: Long?
                                ) {
                                    if (httpStatus != null) {
                                        smartApiPool.recordFailure(
                                            sessionAccount.id,
                                            GeminiLiveVoiceClient.MODEL_ID,
                                            httpStatus,
                                            retryAfterSeconds
                                        )
                                    }
                                    liveVoiceError = message
                                    isLiveVoiceConnecting = false
                                }
                                override fun onTokenUsage(totalTokens: Int) {
                                    usageTracker.recordTokenUsage(
                                        sessionAccount.id,
                                        GeminiLiveVoiceClient.MODEL_ID,
                                        totalTokens
                                    )
                                }
                                override fun onStopped() {
                                    isLiveVoiceConnecting = false
                                    liveVoiceStatus = VoiceStatus.STOPPED
                                    liveVoiceSession = null
                                    liveVoiceConversationId = null
                                    liveVoiceMuted = false
                                    liveVoiceInputInterim = ""
                                    liveVoiceAssistantPending = ""
                                    liveVoiceAssistantText = ""
                                }
                            }
                        )
                        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            liveVoiceSession?.stop()
                        }
                    } finally {
                        requestKey.fill(0)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    liveVoiceError = error.message ?: "Unable to start Live voice."
                    isLiveVoiceConnecting = false
                    liveVoiceStatus = VoiceStatus.STOPPED
                    liveVoiceConversationId = null
                }
            }
        }
    }
    // Keep this effect stable for the screen lifetime. Keying it by liveSession
    // disposes the previous effect as soon as a session is assigned; its onDispose
    // would then stop the very session that has just been created.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                liveSession?.stop()
                liveVoiceSession?.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            liveSession?.stop()
            liveVoiceSession?.stop()
        }
    }
    LaunchedEffect(selectedConversationId) {
        liveSession?.stop()
        if (liveVoiceConversationId != null && selectedConversationId != liveVoiceConversationId) {
            liveVoiceSession?.stop()
        }
    }
    var usageRefreshAt by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(showSettings, selectedAccountId, selectedModelId) {
        if (showSettings) {
            while (true) {
                usageRefreshAt = System.currentTimeMillis()
                delay(1_000)
            }
        }
    }
    val selectedUsageSnapshot = remember(selectedAccountId, selectedModelId, usageRefreshAt) {
        selectedAccountId?.let { usageTracker.snapshot(it, selectedModelId) }
    }

    val selectedCapability = remember(selectedModelId) {
        ModelCapabilityRegistry.require(selectedModelId)
    }
    val modelSettingsEntity by remember(localData, selectedModelId) {
        localData.observeModelSettings(selectedModelId)
    }.collectAsState(initial = null)
    val persistedModelSettings = remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        ModelSettingsCodec.decode(selectedModelId, modelSettingsEntity?.settingsJson)
    }
    var thinkingLevel by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.thinkingLevel)
    }
    var maxOutputTokensText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.maxOutputTokens.toString())
    }
    var temperatureText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.temperature?.toString().orEmpty())
    }
    var topPText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.topP?.toString().orEmpty())
    }
    var topKText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.topK?.toString().orEmpty())
    }
    var systemInstructionText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.systemInstruction)
    }
    var stopSequencesText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.stopSequences.joinToString("\n"))
    }
    var seedText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.seed?.toString().orEmpty())
    }
    var presencePenaltyText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.presencePenalty?.toString().orEmpty())
    }
    var frequencyPenaltyText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.frequencyPenalty?.toString().orEmpty())
    }
    var thinkingBudgetText by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.thinkingBudget?.toString().orEmpty())
    }
    var includeThoughts by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.includeThoughts)
    }
    var creativity by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.creativity)
    }
    var safetySettings by remember(selectedModelId, modelSettingsEntity?.settingsJson) {
        mutableStateOf(persistedModelSettings.safetySettings)
    }
    val currentModelSettings = maxOutputTokensText.toIntOrNull()?.let { outputLimit ->
        runCatching {
            ModelCapabilityRegistry.validate(
                selectedModelId,
                ModelGenerationSettings(
                    thinkingLevel = if (selectedCapability.supportsThinking) thinkingLevel else "",
                    maxOutputTokens = outputLimit,
                    temperature = if (selectedCapability.supportsSampling) temperatureText.toDoubleOrNull() else null,
                    topP = if (selectedCapability.supportsSampling) topPText.toDoubleOrNull() else null,
                    topK = if (selectedCapability.supportsSampling) topKText.toIntOrNull() else null,
                    systemInstruction = if (selectedCapability.supportsSystemInstruction) systemInstructionText else "",
                    stopSequences = if (selectedCapability.supportsStopSequences) stopSequencesText.lines().map { it.trim() }.filter { it.isNotEmpty() } else emptyList(),
                    seed = if (selectedCapability.supportsSeed) {
                        if (seedText.isBlank()) null else seedText.toIntOrNull() ?: -1
                    } else null,
                    presencePenalty = if (selectedCapability.supportsPenalties) {
                        if (presencePenaltyText.isBlank()) null else presencePenaltyText.toDoubleOrNull() ?: -3.0
                    } else null,
                    frequencyPenalty = if (selectedCapability.supportsPenalties) {
                        if (frequencyPenaltyText.isBlank()) null else frequencyPenaltyText.toDoubleOrNull() ?: -3.0
                    } else null,
                    thinkingBudget = if (selectedCapability.supportsThinkingBudget) {
                        if (thinkingBudgetText.isBlank()) null else thinkingBudgetText.toIntOrNull() ?: -1
                    } else null,
                    includeThoughts = selectedCapability.supportsIncludeThoughts && includeThoughts,
                    creativity = if (selectedCapability.supportsSampling) creativity else "balanced",
                    safetySettings = if (selectedCapability.supportsSafetySettings) safetySettings else emptyList()
                )
            )
        }.getOrNull()
    }

    LaunchedEffect(selectedModelId) {
        conversationPreferences.edit().putString("selected_model_id", selectedModelId).apply()
    }

    val titleEligibleConversationIds = remember(conversations) {
        defaultTitleConversationIds(conversations.orEmpty())
    }
    LaunchedEffect(titleEligibleConversationIds) {
        if (titleEligibleConversationIds.isNotEmpty()) {
            localData.ensureGeneratedConversationTitles(titleEligibleConversationIds)
        }
    }

    LaunchedEffect(conversations != null) {
        if (conversations != null) {
            runCatching {
                val referencedImageNames = localData.snapshotConversations()
                    .flatMap { it.messages }
                    .flatMap { message ->
                        message.attachmentsJson?.let { json -> imageStore.decodeMetadata(json) }.orEmpty()
                    }
                    .map { it.fileName }
                    .toSet()
                imageStore.cleanupOrphanedImages(referencedImageNames)
            }
        }
    }
    LaunchedEffect(accounts) {
        if (selectedAccountId == null) {
            selectedAccountId = accounts.firstOrNull { it.isDefault }?.id
                ?: accounts.firstOrNull()?.id
        } else if (accounts.none { it.id == selectedAccountId }) {
            selectedAccountId = accounts.firstOrNull { it.isDefault }?.id
                ?: accounts.firstOrNull()?.id
        }
    }

    val messagesFlow = remember(localData, selectedConversationId) {
        selectedConversationId?.let { localData.observeMessages(it) }
            ?: flowOf(emptyList<MessageEntity>())
    }
    val messages by messagesFlow.collectAsState(initial = emptyList())
    val interruptedUserMessage = findInterruptedUserMessage(messages)
    val listState = rememberLazyListState()

    fun startStreaming(context: RetryContext, retry: Boolean, existingMessage: Boolean = false) {
        generationOwner.startStreaming(
            context = context,
            retry = retry,
            existingMessage = existingMessage,
            memoryEnabled = memoryEnabled,
            memorySuggestionsEnabled = memorySuggestionsEnabled
        )
    }

    fun startSendingDraft() {
        val message = draft.trim()
        val accountId = selectedAccountId ?: return
        val editingId = editingMessageId
        if (message.isBlank() && selectedImages.isEmpty()) return
        val sourceMessage = editingId?.let { id -> messages.firstOrNull { it.id == id } }
        val modelId = if (editingId != null) {
            ModelCapabilityRegistry.resolveChatModelId(sourceMessage?.modelId, selectedModelId)
        } else selectedModelId
        val settings = if (modelId == selectedModelId) currentModelSettings
            ?: ModelCapabilityRegistry.defaultSettings(modelId)
            else ModelCapabilityRegistry.defaultSettings(modelId)
        val attachmentsJson = selectedImages.takeIf { it.isNotEmpty() }?.let(imageStore::encodeMetadata)
        val imagesBeingSent = selectedImages.toList()
        val retainedNames = imagesBeingSent.map { it.fileName }.toSet()
        draft = ""
        selectedImages = emptyList()
        isPreparingSend = true
        generationOwner.launch {
            try {
                val conversationId = selectedConversationId
                    ?: localData.createConversation(selectedModelId = modelId).id
                selectedConversationId = conversationId
                val retry = RetryContext(
                    conversationId = conversationId,
                    accountId = accountId,
                    modelId = modelId,
                    message = message,
                    settings = settings,
                    attachmentsJson = attachmentsJson
                )
                if (editingId != null) {
                    try {
                        val oldImages = sourceMessage?.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                        val removed = localData.replaceMessageAndDeleteFollowing(
                            editingId, message, attachmentsJson, ModelSettingsCodec.encode(settings)
                        )
                        val stillReferencedNames = localData.observeMessages(conversationId).first().flatMap { stored ->
                            stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                        }.map { it.fileName }.toSet() + retainedNames
                        val noLongerOwnedImages = removed.flatMap { stored ->
                            stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                        } + oldImages
                        imageStore.delete(imagesToDeleteAfterEditSave(
                            saveSucceeded = true,
                            candidates = noLongerOwnedImages,
                            stillReferencedNames = stillReferencedNames
                        ))
                        editingMessageId = null
                        editingOriginalImageNames = emptySet()
                        retryContext = retry
                        startStreaming(retry, retry = false, existingMessage = true)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        draft = message
                        selectedImages = imagesBeingSent
                        errorText = error.message ?: "Unable to edit this message."
                    }
                } else {
                    retryContext = retry
                    startStreaming(retry, retry = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
    

            draft = message
                selectedImages = imagesBeingSent
                errorText = error.message ?: "Unable to send this message."
            } finally {
                isPreparingSend = false
            }
        }
    }

    fun savePrivacyNoticeChoice() {
        if (dontShowPrivacyAgainChecked) {
            privacyNoticePreference = privacyNoticePreference.onContinue(dontShowAgain = true)
            conversationPreferences.edit().putBoolean(PrivacyNoticePreferenceState.KEY, true).apply()
        }
        dontShowPrivacyAgainChecked = false
    }

    fun confirmImagePrivacy() {
        savePrivacyNoticeChoice()
        showImagePrivacyDialog = false
        startSendingDraft()
    }

    fun confirmAudioTranscriptionPrivacy() {
        savePrivacyNoticeChoice()
        showAudioPrivacyDialog = false
        val file = selectedAudioFile ?: return
                            val accountId = selectedAccountId ?: return
                            isTranscribing = true
                            transcriptionError = null
                            scope.launch {
                                try {
                                    val (transcript, _) = runPooledApiRequest(
                                        pool = smartApiPool,
                                        accounts = accounts,
                                        preferredAccountId = accountId,
                                        modelId = GeminiTranscriptionClient.MODEL_ID,
                                        accountRepository = accountRepository,
                                        usageTracker = usageTracker
                                    ) { requestKey, onRequest ->
                                        val audioInput = context.contentResolver.openInputStream(file.uri)
                                            ?: throw IllegalStateException("Unable to open the selected audio file")
                                        audioInput.use {
                                            transcriptionClient.transcribe(
                                                apiKey = requestKey,
                                                input = it,
                                                fileSize = file.size,
                                                fileName = file.name,
                                                mimeType = file.mimeType,
                                                languageCode = null,
                                                onTranscriptionRequest = onRequest
                                            )
                                        }
                                    }
                                    transcriptionResult = transcript
                                    transcriptionFileName = file.name
                                    selectedAudioFile = null
                                } catch (error: Exception) {
                                    transcriptionError = when (error) {
                                        is com.ahmedbadr.myai.gemini.GeminiTranscriptionException -> when (error.httpStatus) {
                                            429 -> "Gemini transcription quota or rate limit reached. Check the Transcribe 1 quota, then try later."
                                            503 -> "Gemini transcription is temporarily overloaded. Please try again later."
                                            401 -> "Google rejected the API key. Check the selected account in Settings."
                                            else -> "Transcription failed (HTTP ${error.httpStatus}): ${error.message}"
                                        }
                                        else -> error.message ?: "Unable to transcribe this audio file"
                                    }
                                } finally {
                                    isTranscribing = false
                                }
                            }
    }

    fun confirmAudioAnalysisPrivacy() {
        savePrivacyNoticeChoice()
        showAudioAnalysisPrivacyDialog = false
        val file = selectedAudioFile ?: return
                            val accountId = selectedAccountId ?: return
                            val instruction = audioInstruction.trim()
                            isAnalyzingAudio = true
                            audioAnalysisError = null
                            audioAnalysisResult = null
                            scope.launch {
                                try {
                                    val (result, _) = runPooledApiRequest(
                                        pool = smartApiPool,
                                        accounts = accounts,
                                        preferredAccountId = accountId,
                                        modelId = GeminiAudioUnderstandingClient.MODEL_ID,
                                        accountRepository = accountRepository,
                                        usageTracker = usageTracker
                                    ) { requestKey, onRequest ->
                                        val audioInput = context.contentResolver.openInputStream(file.uri)
                                            ?: throw IllegalStateException("Unable to open the selected audio file")
                                        audioInput.use {
                                            audioUnderstandingClient.analyze(
                                                apiKey = requestKey,
                                                input = it,
                                                fileSize = file.size,
                                                fileName = file.name,
                                                mimeType = file.mimeType,
                                                instruction = instruction,
                                                onModelRequest = onRequest
                                            )
                                        }
                                    }
                                    audioAnalysisResult = result
                                    transcriptionFileName = file.name
                                    selectedAudioFile = null
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    audioAnalysisError = when (error) {
                                        is com.ahmedbadr.myai.gemini.GeminiTranscriptionException -> when (error.httpStatus) {
                                            429 -> "Gemini 3.5 Flash-Lite quota or rate limit reached. Check the model quota, then try later."
                                            403 -> "Google denied access to Gemini 3.5 Flash-Lite for this project (HTTP 403)."
                                            401 -> "Google rejected the API key. Check the selected account in Settings."
                                            503 -> "Gemini is temporarily overloaded. Please try again later."
                                            else -> "Audio analysis failed (HTTP ${error.httpStatus}): ${error.message}"
                                        }
                                        else -> error.message ?: "Unable to analyze this audio file"
                                    }
                                } finally {
                                    isAnalyzingAudio = false
                                }
                            }
    }

    fun confirmLiveVoicePrivacy() {
        savePrivacyNoticeChoice()
        showLiveVoicePrivacyDialog = false
        liveVoiceError = null
                            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                shouldStartLiveVoiceSession = true
                            } else {
                                liveVoicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
    }

    fun confirmLiveTranscriptionPrivacy() {
        savePrivacyNoticeChoice()
        showLivePrivacyDialog = false
        liveTranscriptionError = null
                            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                shouldStartLiveSession = true
                            } else {
                                microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
    }

    fun confirmTtsPrivacy() {
        savePrivacyNoticeChoice()
        showTtsPrivacyDialog = false
        val message = pendingTtsMessage ?: return
                            val accountId = selectedAccountId ?: return
                            pendingTtsMessage = null
                            ttsJob?.cancel()
                            ttsPlayer.stop()
                            ttsPlayingMessageId = null
                            ttsLoadingMessageId = message.id
                            ttsError = null
                            ttsJob = scope.launch {
                                try {
                                    // Validate locally before selecting an account or recording usage.
                                    GeminiTtsClient.validatedText(message.content)
                                    val (audio, _) = runPooledApiRequest(
                                        pool = smartApiPool,
                                        accounts = accounts,
                                        preferredAccountId = accountId,
                                        modelId = GeminiTtsClient.MODEL_ID,
                                        accountRepository = accountRepository,
                                        usageTracker = usageTracker
                                    ) { requestKey, onRequest ->
                                        onRequest()
                                        ttsClient.synthesize(apiKey = requestKey, text = message.content)
                                    }
                                    ttsPlayer.play(
                                        wavBytes = audio,
                                        onStarted = {
                                            ttsLoadingMessageId = null
                                            ttsPlayingMessageId = message.id
                                        },
                                        onCompleted = {
                                            ttsPlayingMessageId = null
                                            ttsLoadingMessageId = null
                                        },
                                        onError = { error ->
                                            ttsPlayingMessageId = null
                                            ttsLoadingMessageId = null
                                            ttsError = error.message ?: "Audio playback failed"
                                        }
                                    )
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    ttsLoadingMessageId = null
                                    ttsPlayingMessageId = null
                                    ttsError = when (error) {
                                        is GeminiTtsException -> when (error.httpStatus) {
                                            429 -> "Gemini TTS quota or rate limit reached. Check the TTS quota, then try later."
                                            403 -> "Google denied TTS access for this project (HTTP 403). Check model and Free Tier eligibility."
                                            401 -> "Google rejected the API key. Check the selected account in Settings."
                                            503 -> "Gemini TTS is temporarily overloaded. Please try again later."
                                            else -> "Speech generation failed (HTTP ${error.httpStatus}): ${error.message}"
                                        }
                                        else -> error.message ?: "Unable to generate speech for this reply"
                                    }
                                } finally {
                                    // Request keys are cleared by the Smart API Pool after each attempt.
                                }
                            }
    }

    fun startRegenerating(userMessage: MessageEntity) {
        val accountId = selectedAccountId ?: return
        if (isSending || selectedConversationId != userMessage.conversationId) return
        // Regeneration always targets the model currently selected by the user.
        // Decode the original snapshot against that model so compatible original settings survive,
        // while unsupported options fall back to the selected model's safe defaults.
        val modelId = selectedModelId
        val settings = userMessage.generationSettingsJson?.let { ModelSettingsCodec.decode(modelId, it) }
            ?: currentModelSettings ?: ModelCapabilityRegistry.defaultSettings(modelId)
        generationOwner.launch {
            try {
                val removed = localData.deleteMessagesAfter(userMessage.id)
                val stillReferencedNames = localData.observeMessages(userMessage.conversationId).first().flatMap { stored ->
                    stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                }.map { it.fileName }.toSet()
                val orphanedImages = removed.flatMap { stored ->
                    stored.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                }.filterNot { it.fileName in stillReferencedNames }
                imageStore.delete(orphanedImages.distinctBy { it.fileName })
                val retry = RetryContext(
                    conversationId = userMessage.conversationId,
                    accountId = accountId,
                    modelId = modelId,
                    message = userMessage.content,
                    settings = settings,
                    attachmentsJson = userMessage.attachmentsJson
                )
                retryContext = retry
                errorText = null
                startStreaming(retry, retry = false, existingMessage = true)
            } catch (error: Exception) {
                errorText = error.message ?: "Unable to regenerate this response."
            }
        }
    }

    fun retryInterruptedMessage(userMessage: MessageEntity) {
        val accountId = selectedAccountId ?: return
        if (isSending || selectedConversationId != userMessage.conversationId) return
        val modelId = userMessage.modelId
            ?.takeIf { ModelCapabilityRegistry.find(it) != null }
            ?: selectedModelId
        val retry = RetryContext(
            conversationId = userMessage.conversationId,
            accountId = accountId,
            modelId = modelId,
            message = userMessage.content,
            settings = ModelSettingsCodec.decode(modelId, userMessage.generationSettingsJson),
            attachmentsJson = userMessage.attachmentsJson
        )
        retryContext = retry
        errorText = null
        startStreaming(retry, retry = true)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        MyAiTheme {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isSending && !isPreparingSend && !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null && !isLiveVoiceConnecting,
                drawerContent = {
                    ModalDrawerSheet {
                        ChatHistoryDrawerContent(
                            conversations = conversationList,
                            selectedConversationId = selectedConversationId,
                            searchQuery = conversationSearchQuery,
                            onSearchQueryChange = { conversationSearchQuery = it },
                            onNewChat = {
                                val discardedImages = imagesToDeleteWhenDraftIsDiscarded(selectedImages, editingOriginalImageNames)
                                scope.launch { imageStore.delete(discardedImages) }
                                selectedConversationId = null
                                draft = ""
                                selectedImages = emptyList()
                                editingMessageId = null
                                editingOriginalImageNames = emptySet()
                                generationOwner.clearRetryContext()
                                errorText = null
                                scope.launch { drawerState.close() }
                            },
                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            onExportAll = { exportBackupLauncher.launch("ZUNO-Backup${ChatBackupArchive.FILE_SUFFIX}") },
                            onSelect = { id ->
                                val discardedImages = imagesToDeleteWhenDraftIsDiscarded(selectedImages, editingOriginalImageNames)
                                scope.launch { imageStore.delete(discardedImages) }
                                draft = ""
                                selectedImages = emptyList()
                                editingMessageId = null
                                editingOriginalImageNames = emptySet()
                                generationOwner.clearRetryContext()
                                errorText = null
                                selectedConversationId = id
                                scope.launch { drawerState.close() }
                            },
                            onRename = { id ->
                                conversationActionId = id
                                renameConversationDraft = conversationList.firstOrNull { it.id == id }?.title.orEmpty()
                                showRenameConversationDialog = true
                                scope.launch { drawerState.close() }
                            },
                            onExport = { id ->
                                exportConversationId = id
                                val title = conversationList.firstOrNull { it.id == id }?.title.orEmpty()
                                val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60).ifBlank { "conversation" }
                                exportConversationLauncher.launch("$safeName${ChatBackupArchive.FILE_SUFFIX}")
                            },
                            onDelete = { id ->
                                conversationActionId = id
                                showDeleteConversationDialog = true
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
            BackHandler(enabled = true) {
                when {
                    drawerState.isOpen -> scope.launch { drawerState.close() }
                    showSettings -> showSettings = false
                    else -> context.findActivity()?.moveTaskToBack(true)
                }
            }
            Scaffold(modifier = Modifier.imePadding()) { innerPadding ->
                if (showSettings) {
                    SettingsScreen(
                        modifier = Modifier.fillMaxSize().padding(innerPadding)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        accounts = accounts,
                        selectedAccountId = selectedAccountId,
                        smartApiPoolEnabled = smartApiPoolEnabled,
                        smartApiPool = smartApiPool,
                        usageTracker = usageTracker,
                        modelSettingsErrorText = modelSettingsErrorText,
                        onSmartApiPoolEnabledChange = { enabled ->
                            smartApiPool.setEnabled(enabled)
                            smartApiPoolEnabled = enabled
                        },
                        onAccountSelected = { selectedAccountId = it },
                        onAddAccount = { addAccountDialogState = addAccountDialogState.open() },
                        onUpdateAccountKey = {
                            selectedAccountId?.let { accountId ->
                                apiKeyUpdateAccountId = accountId
                                updateApiKeyDialogState = updateApiKeyDialogState.open()
                            }
                        },
                        onDeleteAccount = {
                            accountToDelete = accounts.firstOrNull { it.id == selectedAccountId }
                            deleteApiAccountError = null
                        },
                        capability = selectedCapability,
                        usageSnapshot = selectedUsageSnapshot,
                        thinkingLevel = thinkingLevel,
                        onThinkingLevelChange = { thinkingLevel = it },
                        maxOutputTokens = maxOutputTokensText,
                        onMaxOutputTokensChange = { maxOutputTokensText = it },
                        temperature = temperatureText,
                        onTemperatureChange = { temperatureText = it },
                        topP = topPText,
                        onTopPChange = { topPText = it },
                        topK = topKText,
                        onTopKChange = { topKText = it },
                        systemInstruction = systemInstructionText,
                        onSystemInstructionChange = { systemInstructionText = it },
                        stopSequences = stopSequencesText,
                        onStopSequencesChange = { stopSequencesText = it },
                        seed = seedText,
                        onSeedChange = { seedText = it },
                        presencePenalty = presencePenaltyText,
                        onPresencePenaltyChange = { presencePenaltyText = it },
                        frequencyPenalty = frequencyPenaltyText,
                        onFrequencyPenaltyChange = { frequencyPenaltyText = it },
                        thinkingBudget = thinkingBudgetText,
                        onThinkingBudgetChange = { thinkingBudgetText = it },
                        creativity = creativity,
                        onCreativityChange = { creativity = it },
                        safetySettings = safetySettings,
                        onSafetySettingsChange = { safetySettings = it },
                        onSaveModelSettings = { settings ->
                            modelSettingsErrorText = null
                            scope.launch {
                                try {
                                    val preservedSettings = settings.copy(
                                        topP = persistedModelSettings.topP ?: settings.topP,
                                        topK = persistedModelSettings.topK ?: settings.topK,
                                        stopSequences = persistedModelSettings.stopSequences,
                                        seed = persistedModelSettings.seed,
                                        presencePenalty = persistedModelSettings.presencePenalty,
                                        frequencyPenalty = persistedModelSettings.frequencyPenalty,
                                        thinkingBudget = persistedModelSettings.thinkingBudget,
                                        includeThoughts = persistedModelSettings.includeThoughts
                                    )
                                    localData.saveModelSettings(
                                        selectedModelId,
                                        ModelSettingsCodec.encode(preservedSettings)
                                    )
                                    modelSettingsErrorText = null
                                } catch (error: Exception) {
                                    modelSettingsErrorText = error.message?.takeIf { it.isNotBlank() }
                                        ?: "Unable to save model settings"
                                }
                            }
                        },
                        onBack = { showSettings = false },
                        isBusy = isSending || isPreparingSend || isTranscribing || isAnalyzingAudio ||
                            liveSession != null || liveVoiceSession != null || isLiveConnecting || isLiveVoiceConnecting,
                        memories = memories,
                        memoryEnabled = memoryEnabled,
                        onMemoryEnabledChange = { enabled ->
                            memoryEnabled = enabled
                            conversationPreferences.edit().putBoolean("memory_enabled", enabled).apply()
                        },
                        suggestionsEnabled = memorySuggestionsEnabled,
                        onSuggestionsEnabledChange = { enabled ->
                            memorySuggestionsEnabled = enabled
                            conversationPreferences.edit().putBoolean("memory_suggestions_enabled", enabled).apply()
                        },
                        memoryStatus = memoryStatus,
                        onAddMemory = { title, content -> scope.launch { runCatching { localData.addMemory(title, content) }.onFailure { memoryStatus = it.message } } },
                        onUpdateMemory = { id, title, content -> scope.launch { runCatching { localData.updateMemory(id, title, content) }.onFailure { memoryStatus = it.message } } },
                        onDeleteMemory = { id -> scope.launch { localData.deleteMemory(id) } },
                        onAcceptMemory = { id -> scope.launch { localData.acceptMemorySuggestion(id) } },
                        onRejectMemory = { id -> scope.launch { localData.deleteMemory(id) } },
                        onClearMemories = { scope.launch { localData.deleteAllMemories(); memoryStatus = "All memories deleted." } }
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                enabled = !isSending && !isPreparingSend && !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null && !isLiveVoiceConnecting,
                                onClick = { scope.launch { drawerState.open() } }
                            ) { Text("☰") }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ZUNO", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    text = if (selectedAccountId == null) "No API account configured"
                                        else "Ready to chat",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    enabled = !isSending && !isPreparingSend && !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null && !isLiveVoiceConnecting,
                                    onClick = { showSettings = true }
                                ) { Text("Settings") }
                            }
                        }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Chat Model", style = MaterialTheme.typography.titleSmall)
                                ModelPicker(
                                    selectedModelId = selectedModelId,
                                    expanded = modelMenuExpanded,
                                    onExpandedChange = { modelMenuExpanded = it },
                                    onSelect = {
                                        selectedModelId = it
                                        modelMenuExpanded = false
                                    }
                                )
                            }
                        }

                        if (backupStatus != null) Text(backupStatus!!, style = MaterialTheme.typography.bodySmall)

                        if (accounts.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Add a Gemini API key to get started")
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Open Settings to add an API account and choose a model.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(
                                        enabled = !isSending,
                                        onClick = { showSettings = true }
                                    ) { Text("Open Settings") }
                                }
                            }
                        }

                        if (!isSending && interruptedUserMessage != null &&
                            retryContext?.conversationId != interruptedUserMessage.conversationId
                        ) {
                            val interrupted = interruptedUserMessage
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Response interrupted", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "The last reply was not completed. Retry the saved message without duplicating it.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Button(
                                        enabled = selectedAccountId != null && !isSending,
                                        onClick = { retryInterruptedMessage(interrupted) }
                                    ) { Text("Retry") }
                                }
                            }
                        }

                        val previousUserMessages = remember(messages) {
                            previousUserMessagesByMessageId(messages)
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (messages.isEmpty() && selectedConversationId == null && streamingText.isEmpty()) {
                                item(key = "zuno-welcome") {
                                    Column(
                                        modifier = Modifier.fillParentMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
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
                            itemsIndexed(messages, key = { _, item -> item.id }) { index, message ->
                                val previousUserMessage = previousUserMessages[message.id]
                                MessageBubble(
                                    message = message,
                                    imageStore = imageStore,
                                    canSpeak = message.role != "user" && selectedAccountId != null && !isSending && !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null,
                                    isGeneratingSpeech = ttsLoadingMessageId == message.id,
                                    isPlayingSpeech = ttsPlayingMessageId == message.id,
                                    canEdit = message.role == "user" && !isSending && selectedAccountId != null &&
                                        !isTranscribing && !isAnalyzingAudio && liveVoiceSession == null && !isLiveVoiceConnecting,
                                    canRegenerate = message.role != "user" && previousUserMessage != null &&
                                        !isSending && selectedAccountId != null && !isTranscribing && !isAnalyzingAudio &&
                                        liveVoiceSession == null && !isLiveVoiceConnecting,
                                    onCopy = { copiedText ->
                                        clipboardManager.setText(AnnotatedString(copiedText))
                                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                    },
                                    onEdit = {
                                        val discardedImages = imagesToDeleteWhenDraftIsDiscarded(selectedImages, editingOriginalImageNames)
                                        scope.launch { imageStore.delete(discardedImages) }
                                        val originalImages = message.attachmentsJson?.let(imageStore::decodeMetadata).orEmpty()
                                        editingMessageId = message.id
                                        draft = message.content
                                        selectedImages = originalImages
                                        editingOriginalImageNames = originalImages.map { it.fileName }.toSet()
                                    },
                                    onRegenerate = { previousUserMessage?.let(::startRegenerating) },
                                    onShare = { sharedText ->
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, sharedText)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share message"))
                                    },
                                    onReadAloud = {
                                        pendingTtsMessage = message
                                        ttsError = null
                                        if (privacyNoticePreference.suppressNotices) confirmTtsPrivacy() else showTtsPrivacyDialog = true
                                    },
                                    onStopSpeech = {
                                        ttsJob?.cancel()
                                        ttsJob = null
                                        ttsPlayer.stop()
                                        ttsLoadingMessageId = null
                                        ttsPlayingMessageId = null
                                    }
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

                        ttsError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (!isSending && retryContext != null && (generationErrorText != null || errorText != null)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (streamingText.isNotBlank() && !partialSaved) {
                                    OutlinedButton(onClick = {
                                        generationOwner.savePartialResponse()
                                    }) { Text("Save partial") }
                                }
                                Button(onClick = {
                                    retryContext?.let { startStreaming(it, retry = true) }
                                }) { Text("Retry") }
                            }
                        }

                        generationErrorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                        if (selectedImages.isNotEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Images to send", style = MaterialTheme.typography.titleSmall)
                                    selectedImages.forEachIndexed { index, image ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ImageAttachmentThumbnail(image, imageStore)
                                            Text(image.displayName + " · " + formatBytes(image.sizeBytes), modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                if (shouldDeleteImageWhenRemovedFromDraft(image, editingOriginalImageNames)) {
                                                    scope.launch { imageStore.delete(listOf(image)) }
                                                }
                                                selectedImages = selectedImages.filterIndexed { itemIndex, _ -> itemIndex != index }
                                            }) { Text("Remove") }
                                        }
                                    }
                                }
                            }
                        }

                        if (selectedAudioFile != null) {
                            val audioFile = selectedAudioFile!!
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Selected audio: ${audioFile.name}", style = MaterialTheme.typography.bodyMedium)
                                    Text("${formatBytes(audioFile.size)} · ${audioFile.mimeType} · up to 8 hours", style = MaterialTheme.typography.bodySmall)
                                    OutlinedTextField(
                                        value = audioInstruction,
                                        onValueChange = { audioInstruction = it.take(GeminiAudioUnderstandingClient.MAX_INSTRUCTION_CHARS) },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isAnalyzingAudio && !isTranscribing && liveVoiceSession == null && !isLiveVoiceConnecting,
                                        label = { Text("What should ZUNO do with this audio?") },
                                        supportingText = { Text("Ask a question, request a summary, translation, or key points.") },
                                        maxLines = 3
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(enabled = selectedAccountId != null && !isTranscribing && !isAnalyzingAudio && !isSending && liveVoiceSession == null && !isLiveVoiceConnecting,
                                            onClick = { if (privacyNoticePreference.suppressNotices) confirmAudioTranscriptionPrivacy() else showAudioPrivacyDialog = true }) { Text("Transcribe") }
                                        Button(enabled = selectedAccountId != null && !isTranscribing && !isAnalyzingAudio && !isSending && liveVoiceSession == null && !isLiveVoiceConnecting && audioInstruction.isNotBlank(),
                                            onClick = { if (privacyNoticePreference.suppressNotices) confirmAudioAnalysisPrivacy() else showAudioAnalysisPrivacyDialog = true }) { Text("Analyze audio") }
                                        TextButton(enabled = !isTranscribing && !isAnalyzingAudio, onClick = { selectedAudioFile = null }) { Text("Remove") }
                                    }
                                }
                            }
                        }
                        if (isTranscribing) Text("Uploading audio and transcribing with Gemini Transcribe 1...", style = MaterialTheme.typography.labelSmall)
                        if (isAnalyzingAudio) Text("Uploading audio and analyzing with Gemini 3.5 Flash-Lite...", style = MaterialTheme.typography.labelSmall)
                        audioAnalysisError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        audioAnalysisResult?.let { result ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Audio analysis", style = MaterialTheme.typography.titleSmall)
                                    Text(result, maxLines = 24)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(enabled = !isSending, onClick = {
                                            val content = "Audio analysis (${transcriptionFileName ?: selectedAudioFile?.name ?: "recording"}):\n\n$audioInstruction\n\n$result"
                                            scope.launch {
                                                val conversationId = selectedConversationId ?: localData.createConversation(selectedModelId = selectedModelId).id
                                                selectedConversationId = conversationId
                                                localData.appendMessage(conversationId, "user", content, selectedModelId)
                                                audioAnalysisResult = null
                                            }
                                        }) { Text("Add to chat") }
                                        TextButton(onClick = { audioAnalysisResult = null }) { Text("Discard") }
                                    }
                                }
                            }
                        }
                        if (liveSession != null || liveTranscript.isNotBlank() || liveTranscriptionError != null || liveTranscriptionDiagnostic != null) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Live transcription", style = MaterialTheme.typography.titleSmall)
                                    when {
                                        isLiveConnecting -> Text("Connecting to Gemini Transcribe Live 1...")
                                        isLiveTranscribing -> Text("Listening · Speak now · " + (liveLanguageCode ?: "detecting language"))
                                        else -> Text("Stopped")
                                    }
                                    liveInterim.takeIf { it.isNotBlank() }?.let {
                                        Text(it, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    liveTranscript.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 16) }
                                    liveTranscriptionDiagnostic?.let { Text("Connection diagnostics: $it", style = MaterialTheme.typography.bodySmall) }
                                    liveTranscriptionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (liveSession != null) {
                                            Button(onClick = { liveSession?.stop() }) { Text("Stop") }
                                        }
                                        if (liveTranscript.isNotBlank() && liveSession == null) {
                                            Button(enabled = !isSending, onClick = {
                                                val transcript = liveTranscript
                                                scope.launch {
                                                    val conversationId = selectedConversationId
                                                        ?: localData.createConversation(selectedModelId = selectedModelId).id
                                                    selectedConversationId = conversationId
                                                    localData.appendMessage(conversationId, "user", "Live transcript:\n\n" + transcript, selectedModelId)
                                                    liveTranscript = ""
                                                    liveLanguageCode = null
                                                }
                                            }) { Text("Add to chat") }
                                            TextButton(onClick = { liveTranscript = ""; liveLanguageCode = null }) { Text("Discard") }
                                        }
                                    }
                                }
                            }
                        }
                        if (liveVoiceSession != null || liveVoiceInputText.isNotBlank() || liveVoiceAssistantText.isNotBlank() || liveVoiceError != null) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Live voice · Gemini 3.8 Live", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        when {
                                            isLiveVoiceConnecting -> "Connecting..."
                                            liveVoiceStatus == VoiceStatus.LISTENING -> "Listening · Speak naturally"
                                            liveVoiceStatus == VoiceStatus.SPEAKING -> "Gemini is speaking"
                                            liveVoiceStatus == VoiceStatus.MUTED -> "Microphone muted"
                                            liveVoiceStatus == VoiceStatus.STOPPING -> "Ending call..."
                                            else -> "Stopped"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    liveVoiceInputInterim.takeIf { it.isNotBlank() }?.let {
                                        Text(it, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    liveVoiceInputText.takeIf { it.isNotBlank() }?.let {
                                        Text("You: " + it.takeLast(900), maxLines = 5)
                                    }
                                    liveVoiceAssistantText.takeIf { it.isNotBlank() }?.let {
                                        Text("Gemini: " + it.takeLast(900), maxLines = 5)
                                    }
                                    liveVoiceError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (liveVoiceSession != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    val nextMuted = !liveVoiceMuted
                                                    liveVoiceSession?.setMuted(nextMuted)
                                                    liveVoiceMuted = nextMuted
                                                }
                                            ) { Text(if (liveVoiceMuted) "Unmute" else "Mute") }
                                            Button(onClick = { liveVoiceSession?.stop() }) { Text("End call") }
                                        }
                                    }
                                }
                            }
                        }
                        transcriptionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        transcriptionResult?.let { transcript ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Transcription preview", style = MaterialTheme.typography.titleSmall)
                                    Text(transcript, maxLines = 10)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(enabled = !isSending && !isTranscribing, onClick = {
                                            val content = "Transcript from ${transcriptionFileName ?: "audio file"}:\n\n$transcript"
                                            scope.launch {
                                                val conversationId = selectedConversationId
                                                    ?: localData.createConversation(selectedModelId = selectedModelId).id
                                                selectedConversationId = conversationId
                                                localData.appendMessage(conversationId, "user", content, selectedModelId)
                                                transcriptionResult = null
                                                transcriptionFileName = null
                                            }
                                        }) { Text("Add to chat") }
                                        TextButton(onClick = { transcriptionResult = null; transcriptionFileName = null }) { Text("Discard") }
                                    }
                                }
                            }
                        }
                        if (editingMessageId != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text("Editing message · later messages will be replaced", style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = {
                                    val discardedImages = imagesToDeleteWhenDraftIsDiscarded(selectedImages, editingOriginalImageNames)
                                    scope.launch { imageStore.delete(discardedImages) }
                                    editingMessageId = null
                                    editingOriginalImageNames = emptySet()
                                    draft = ""
                                    selectedImages = emptyList()
                                }) { Text("Cancel") }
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
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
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
                                                liveSession == null && liveVoiceSession == null && !isLiveVoiceConnecting,
                                            onClick = { composerToolsExpanded = true }
                                        ) {
                                            Text("＋", style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = composerToolsExpanded,
                                        onDismissRequest = { composerToolsExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Live transcription") },
                                            enabled = !isSending && !isTranscribing && !isAnalyzingAudio &&
                                                ttsLoadingMessageId == null && ttsPlayingMessageId == null &&
                                                liveSession == null && !isLiveConnecting && liveVoiceSession == null &&
                                                !isLiveVoiceConnecting && selectedAccountId != null,
                                            onClick = {
                                                composerToolsExpanded = false
                                                if (privacyNoticePreference.suppressNotices) confirmLiveTranscriptionPrivacy() else showLivePrivacyDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Live voice") },
                                            enabled = !isSending && !isTranscribing && !isAnalyzingAudio &&
                                                ttsLoadingMessageId == null && ttsPlayingMessageId == null &&
                                                liveSession == null && !isLiveConnecting && liveVoiceSession == null &&
                                                !isLiveVoiceConnecting && selectedAccountId != null,
                                            onClick = {
                                                composerToolsExpanded = false
                                                if (privacyNoticePreference.suppressNotices) confirmLiveVoicePrivacy() else showLiveVoicePrivacyDialog = true
                                            }
                                        )
                                        if (selectedCapability.inputTypes.contains("image")) {
                                            DropdownMenuItem(
                                                text = { Text("Add image") },
                                                enabled = !isSending && !isTranscribing && !isAnalyzingAudio &&
                                                    liveSession == null && liveVoiceSession == null &&
                                                    !isLiveVoiceConnecting &&
                                                    selectedImages.size < GeminiGenerateContentClient.MAX_IMAGES_PER_REQUEST,
                                                onClick = {
                                                    composerToolsExpanded = false
                                                    imagePicker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif"))
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Audio to text") },
                                            enabled = !isTranscribing && !isAnalyzingAudio && liveSession == null &&
                                                liveVoiceSession == null && !isLiveVoiceConnecting,
                                            onClick = {
                                                composerToolsExpanded = false
                                                audioPicker.launch(arrayOf("audio/*"))
                                            }
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 5.dp, vertical = 8.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.CenterStart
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
                                        onValueChange = { draft = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isSending && !isTranscribing &&
                                            liveVoiceSession == null && !isLiveVoiceConnecting,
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
                                            (draft.isNotBlank() || selectedImages.isNotEmpty()) && selectedAccountId != null &&
                                            currentModelSettings != null && !isTranscribing && !isAnalyzingAudio &&
                                            liveSession == null && !isLiveConnecting && liveVoiceSession == null &&
                                            !isLiveVoiceConnecting,
                                        onClick = {
                                            if (isSending) {
                                                generationOwner.cancelGeneration()
                                            } else if (selectedImages.isNotEmpty()) {
                                                if (privacyNoticePreference.suppressNotices) confirmImagePrivacy() else showImagePrivacyDialog = true
                                            } else {
                                                startSendingDraft()
                                            }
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
                        if (isSending) {
                            Text("Streaming response...", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            }
        }
    }

    if (showImagePrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showImagePrivacyDialog = false; dontShowPrivacyAgainChecked = false },
            title = { Text("Send images to Google Gemini?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected images and your message will be sent to Google Gemini for analysis. On the Free Tier, Google may use submitted content to improve its products. ZUNO keeps local copies in its private app storage for this conversation. Images are removed when you remove them or delete the conversation. Continue only if you are comfortable sharing these images with Google.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmImagePrivacy() }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showImagePrivacyDialog = false; dontShowPrivacyAgainChecked = false }) { Text("Cancel") } }
        )
    }

    if (showAudioPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showAudioPrivacyDialog = false; dontShowPrivacyAgainChecked = false },
            title = { Text("Upload audio to Google?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected audio will be uploaded to Google Gemini for transcription. On the Free Tier, Google may use submitted content to improve its products. Google stores Files API uploads for up to 48 hours; ZUNO requests deletion immediately after transcription. Continue only if you are comfortable sharing this recording.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmAudioTranscriptionPrivacy() }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showAudioPrivacyDialog = false; dontShowPrivacyAgainChecked = false }) { Text("Cancel") } }
        )
    }

    if (showAudioAnalysisPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showAudioAnalysisPrivacyDialog = false; dontShowPrivacyAgainChecked = false },
            title = { Text("Upload audio for AI analysis?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(GeminiAudioUnderstandingClient.audioAnalysisPrivacyDisclosure(GeminiAudioUnderstandingClient.MODEL_ID))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmAudioAnalysisPrivacy() }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showAudioAnalysisPrivacyDialog = false; dontShowPrivacyAgainChecked = false }) { Text("Cancel") } }
        )
    }

    if (showLiveVoicePrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showLiveVoicePrivacyDialog = false; dontShowPrivacyAgainChecked = false },
            containerColor = Color(0xFF080B12),
            titleContentColor = Color(0xFFEAF2FF),
            textContentColor = Color(0xFFB9CBE0),
            iconContentColor = Color(0xFF38B6FF),
            shape = RoundedCornerShape(24.dp),
            title = { Text("Start live voice conversation?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZUNO will stream microphone audio to Google Gemini 3.8 Live and play Gemini's spoken replies. On the Free Tier, Google may use submitted content to improve its products. ZUNO does not save raw audio; only finalized speech transcripts are added to the selected chat. Existing messages in this chat are not sent automatically; each Live voice call starts with a fresh Gemini context. The microphone starts only after you confirm and grant permission. Mute stops microphone capture; you can end the call at any time. Direct API-key use is intended for this personal app; Google recommends ephemeral tokens for production client apps.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmLiveVoicePrivacy() }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showLiveVoicePrivacyDialog = false; dontShowPrivacyAgainChecked = false }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Cancel") } }
        )
    }

    if (showLivePrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showLivePrivacyDialog = false; dontShowPrivacyAgainChecked = false },
            containerColor = Color(0xFF080B12),
            titleContentColor = Color(0xFFEAF2FF),
            textContentColor = Color(0xFFB9CBE0),
            iconContentColor = Color(0xFF38B6FF),
            shape = RoundedCornerShape(24.dp),
            title = { Text("Start live transcription?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZUNO will use your microphone only after you grant permission and confirm here. Live audio will be streamed to Google Gemini Transcribe Live 1 for real-time text transcription. On the Free Tier, Google may use submitted content to improve its products. ZUNO does not save the audio recording. The live session stops when you press Stop, leave the app, or reach the 10-minute connection limit. Continue only if you are comfortable streaming your speech to Google.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmLiveTranscriptionPrivacy() }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showLivePrivacyDialog = false; dontShowPrivacyAgainChecked = false }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Cancel") } }
        )
    }

    if (showTtsPrivacyDialog) {
        AlertDialog(
            onDismissRequest = {
                showTtsPrivacyDialog = false
                pendingTtsMessage = null
                dontShowPrivacyAgainChecked = false
            },
            title = { Text("Generate speech for this reply?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected assistant reply will be sent to Google Gemini TTS to create audio. Your project dashboard previously showed a limit of 10 TTS requests per day. Free Tier content may be used by Google to improve its products. The generated WAV is kept temporarily in app cache and deleted after playback or when you stop it. Continue only if you are comfortable sharing this reply.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dontShowPrivacyAgainChecked, onCheckedChange = { dontShowPrivacyAgainChecked = it })
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = {
                TextButton(onClick = { confirmTtsPrivacy() }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTtsPrivacyDialog = false
                    pendingTtsMessage = null
                    dontShowPrivacyAgainChecked = false
                }) { Text("Cancel") }
            }
        )
    }

    if (showRenameConversationDialog) {
        MyAiTheme {
            AlertDialog(
                onDismissRequest = { showRenameConversationDialog = false },
                title = { Text("Rename conversation") },
                text = {
                    OutlinedTextField(
                        value = renameConversationDraft,
                        onValueChange = { renameConversationDraft = it.take(500) },
                        singleLine = true,
                        label = { Text("Conversation name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = MaterialTheme.colorScheme.primary,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                confirmButton = {
                    TextButton(onClick = {
                        val renamingId = conversationActionId
                        showRenameConversationDialog = false
                        if (renamingId != null) scope.launch {
                            runCatching { localData.renameConversation(renamingId, renameConversationDraft) }
                                .onFailure { errorText = it.message ?: "Unable to rename conversation." }
                        }
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameConversationDialog = false }) { Text("Cancel") }
                }
            )
        }
    }

    if (showDeleteConversationDialog) {
        MyAiTheme {
            AlertDialog(
                onDismissRequest = { showDeleteConversationDialog = false },
                title = { Text("Delete conversation?") },
                text = { Text("This conversation and all its messages will be permanently deleted from this device.") },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                confirmButton = {
                    TextButton(onClick = {
                        val deletingId = conversationActionId
                        showDeleteConversationDialog = false
                        if (deletingId != null) {
                            scope.launch {
                                deletePersistedRecordThenCleanup(
                                    deleteRecord = { localData.deleteConversation(deletingId) },
                                    cleanup = { deletedMessages ->
                                        val images = deletedMessages.flatMap { stored ->
                                            stored.attachmentsJson?.let { json ->
                                                runCatching { imageStore.decodeMetadata(json) }.getOrDefault(emptyList())
                                            }.orEmpty()
                                        }.distinctBy { it.fileName }
                                        runCatching { imageStore.delete(images) }
                                    }
                                )
                                val remaining = localData.observeConversations().first()
                                selectedConversationId = if (selectedConversationId == deletingId) remaining.firstOrNull { !it.isArchived }?.id ?: remaining.firstOrNull()?.id else selectedConversationId
                            }
                        }
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConversationDialog = false }) { Text("Cancel") }
                }
            )
        }
    }

    if (updateApiKeyDialogState.isVisible) {
        val accountToUpdate = accounts.firstOrNull { it.id == apiKeyUpdateAccountId }
        if (accountToUpdate != null) {
            UpdateApiKeyDialog(
                accountLabel = accountToUpdate.accountLabel,
                projectLabel = accountToUpdate.projectLabel,
                errorMessage = updateApiKeyDialogState.errorMessage,
                onDismiss = {
                    updateApiKeyDialogState = updateApiKeyDialogState.dismiss()
                    apiKeyUpdateAccountId = null
                },
                onSave = { key ->
                    val targetAccountId = accountToUpdate.id
                    updateApiKeyDialogState = updateApiKeyDialogState.copy(errorMessage = null)
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                accountRepository.updateApiKey(targetAccountId, key.toCharArray())
                                smartApiPool.clearInvalidApiKeyBlock(targetAccountId)
                            }
                            updateApiKeyDialogState = updateApiKeyDialogState.succeeded()
                            apiKeyUpdateAccountId = null
                            errorText = null
                        } catch (error: Exception) {
                            updateApiKeyDialogState = updateApiKeyDialogState.failed(
                                error.message, "Unable to update the API key"
                            )
                        }
                    }
                }
            )
        }
    }

    if (accountToDelete != null) {
        val targetAccount = accountToDelete
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingApiAccount) {
                    accountToDelete = null
                    deleteApiAccountError = null
                }
            },
            title = { Text("Delete API account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Delete ${targetAccount?.accountLabel} · ${targetAccount?.projectLabel}? " +
                            "Its encrypted API key, pool health, and local usage history will be removed. " +
                            "Your conversations and messages will not be deleted."
                    )
                    deleteApiAccountError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingApiAccount,
                    onClick = {
                        val deleting = targetAccount ?: return@TextButton
                        isDeletingApiAccount = true
                        deleteApiAccountError = null
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    accountRepository.deleteAccount(deleting.id)
                                }
                                smartApiPool.clearAccountState(deleting.id)
                                usageTracker.clearAccount(deleting.id)
                                if (selectedAccountId == deleting.id) {
                                    val remaining = accounts.filterNot { it.id == deleting.id }
                                    selectedAccountId = remaining.firstOrNull { it.isDefault }?.id
                                        ?: remaining.firstOrNull()?.id
                                }
                                if (apiKeyUpdateAccountId == deleting.id) {
                                    apiKeyUpdateAccountId = null
                                    updateApiKeyDialogState = updateApiKeyDialogState.dismiss()
                                }
                                accountToDelete = null
                            } catch (error: Exception) {
                                deleteApiAccountError = error.message?.takeIf { it.isNotBlank() }
                                    ?: "Unable to delete the API account"
                            } finally {
                                isDeletingApiAccount = false
                            }
                        }
                    }
                ) { Text(if (isDeletingApiAccount) "Deleting…" else "Delete account") }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingApiAccount,
                    onClick = {
                        accountToDelete = null
                        deleteApiAccountError = null
                    }
                ) { Text("Cancel") }
            }
        )
    }

    if (addAccountDialogState.isVisible) {
        AddApiAccountDialog(
            errorMessage = addAccountDialogState.errorMessage,
            onDismiss = { addAccountDialogState = addAccountDialogState.dismiss() },
            onSave = { label, project, key ->
                addAccountDialogState = addAccountDialogState.copy(errorMessage = null)
                scope.launch {
                    try {
                        accountRepository.addAccount(
                            accountLabel = label,
                            projectLabel = project,
                            apiKey = key.toCharArray(),
                            makeDefault = accounts.isEmpty()
                        )
                        addAccountDialogState = addAccountDialogState.succeeded()
                        errorText = null
                    } catch (error: Exception) {
                        addAccountDialogState = addAccountDialogState.failed(
                            error.message, "Unable to save the account"
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    accounts: List<ApiAccountEntity>,
    selectedAccountId: String?,
    smartApiPoolEnabled: Boolean,
    smartApiPool: SmartApiPool,
    usageTracker: ModelUsageTracker,
    modelSettingsErrorText: String?,
    onSmartApiPoolEnabledChange: (Boolean) -> Unit,
    onAccountSelected: (String) -> Unit,
    onAddAccount: () -> Unit,
    onUpdateAccountKey: () -> Unit,
    onDeleteAccount: () -> Unit,
    capability: com.ahmedbadr.myai.gemini.ModelCapability,
    usageSnapshot: ModelUsageSnapshot?,
    thinkingLevel: String,
    onThinkingLevelChange: (String) -> Unit,
    maxOutputTokens: String,
    onMaxOutputTokensChange: (String) -> Unit,
    temperature: String,
    onTemperatureChange: (String) -> Unit,
    topP: String,
    onTopPChange: (String) -> Unit,
    topK: String,
    onTopKChange: (String) -> Unit,
    systemInstruction: String,
    onSystemInstructionChange: (String) -> Unit,
    stopSequences: String,
    onStopSequencesChange: (String) -> Unit,
    seed: String,
    onSeedChange: (String) -> Unit,
    presencePenalty: String,
    onPresencePenaltyChange: (String) -> Unit,
    frequencyPenalty: String,
    onFrequencyPenaltyChange: (String) -> Unit,
    thinkingBudget: String,
    onThinkingBudgetChange: (String) -> Unit,
    creativity: String,
    onCreativityChange: (String) -> Unit,
    safetySettings: List<com.ahmedbadr.myai.gemini.ModelSafetySetting>,
    onSafetySettingsChange: (List<com.ahmedbadr.myai.gemini.ModelSafetySetting>) -> Unit,
    onSaveModelSettings: (ModelGenerationSettings) -> Unit,
    onBack: () -> Unit,
    isBusy: Boolean,
    memories: List<MemoryEntity>,
    memoryEnabled: Boolean,
    onMemoryEnabledChange: (Boolean) -> Unit,
    suggestionsEnabled: Boolean,
    onSuggestionsEnabledChange: (Boolean) -> Unit,
    memoryStatus: String?,
    onAddMemory: (String, String) -> Unit,
    onUpdateMemory: (String, String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onAcceptMemory: (String) -> Unit,
    onRejectMemory: (String) -> Unit,
    onClearMemories: () -> Unit
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
                Text("Manage your API accounts and model behavior", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = onBack) { Text("Back to Chat") }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Smart API Pool", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (smartApiPoolEnabled) "Automatically rotates eligible accounts for each new request."
                        else "Uses the manually selected API account.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = smartApiPoolEnabled, onCheckedChange = onSmartApiPoolEnabledChange)
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("API Accounts", style = MaterialTheme.typography.titleMedium)
                Text(
                    accounts.firstOrNull { it.id == selectedAccountId }?.let {
                        "Selected: ${it.accountLabel} · ${it.projectLabel}"
                    } ?: "No API account selected",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column {
                        OutlinedButton(
                            enabled = accounts.isNotEmpty() && !isBusy,
                            onClick = { accountMenuExpanded = true }
                        ) { Text("Choose account") }
                        DropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false }
                        ) {
                            accounts.forEach { account ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (account.isDefault) "${account.accountLabel} (Default)"
                                            else account.accountLabel
                                        )
                                    },
                                    onClick = {
                                        onAccountSelected(account.id)
                                        accountMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(enabled = !isBusy, onClick = onAddAccount) {
                        Text("Add API Account")
                    }
                }
                if (selectedAccountId != null) {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isBusy,
                        onClick = onUpdateAccountKey
                    ) {
                        Text("Update selected API key")
                    }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isBusy,
                        onClick = onDeleteAccount,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete selected API account")
                    }
                }
            }
        }

        ModelUsagePanel(
            capability = capability,
            snapshot = usageSnapshot,
            hasAccount = selectedAccountId != null
        )

        if (smartApiPoolEnabled) {
            val monitoredModels = listOf(
                "Chat · ${capability.displayName}" to capability.id,
                "Audio transcription" to GeminiTranscriptionClient.MODEL_ID,
                "Audio analysis" to GeminiAudioUnderstandingClient.MODEL_ID,
                "Live transcription" to GeminiLiveTranscriptionClient.MODEL_ID,
                "Live voice" to GeminiLiveVoiceClient.MODEL_ID,
                "Text to speech" to GeminiTtsClient.MODEL_ID
            ).distinctBy { it.second }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("API Pool Health", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Status and local request counts are tracked separately for each account and model.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    accounts.forEach { account ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${account.accountLabel} · ${account.projectLabel}", style = MaterialTheme.typography.titleSmall)
                            monitoredModels.forEach { (modelLabel, modelId) ->
                                val health = smartApiPool.snapshot(account.id, modelId)
                                val usage = usageTracker.snapshot(account.id, modelId)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(modelLabel, style = MaterialTheme.typography.bodySmall)
                                        Text(health.status, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(
                                        "Requests today: ${usage.requestsToday} · Last minute: ${usage.requestsLastMinute} · Success: ${health.successes} · Failures: ${health.failures}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MemoryManagerPanel(
            memories = memories,
            memoryEnabled = memoryEnabled,
            onMemoryEnabledChange = onMemoryEnabledChange,
            suggestionsEnabled = suggestionsEnabled,
            onSuggestionsEnabledChange = onSuggestionsEnabledChange,
            onAdd = onAddMemory,
            onUpdate = onUpdateMemory,
            onDelete = onDeleteMemory,
            onAccept = onAcceptMemory,
            onReject = onRejectMemory,
            onClearAll = onClearMemories
        )
        memoryStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Generation settings", style = MaterialTheme.typography.titleMedium)
            ModelSettingsPanel(
                capability = capability,
                thinkingLevel = thinkingLevel,
                onThinkingLevelChange = onThinkingLevelChange,
                maxOutputTokens = maxOutputTokens,
                systemInstruction = systemInstruction,
                onSystemInstructionChange = onSystemInstructionChange,
                creativity = creativity,
                onCreativityChange = onCreativityChange,
                safetySettings = safetySettings,
                onSafetySettingsChange = onSafetySettingsChange,
                errorMessage = modelSettingsErrorText,
                onSave = onSaveModelSettings
            )
        }
    }
}

@Composable
private fun ChatHistoryDrawerContent(
    conversations: List<ConversationEntity>,
    selectedConversationId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onImportBackup: () -> Unit,
    onExportAll: () -> Unit,
    onSelect: (String) -> Unit,
    onRename: (String) -> Unit,
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val filtered = conversations.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
    val active = filtered
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("ZUNO", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) { Text("＋  New chat") }
        OutlinedButton(onClick = onImportBackup, modifier = Modifier.fillMaxWidth()) { Text("Import backup") }
        TextButton(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) { Text("Export all chats") }
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search conversations") }
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item { Text("Recent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 6.dp)) }
            if (active.isEmpty()) {
                item { Text("No conversations found", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(active, key = { it.id }) { conversation ->
                    ConversationDrawerRow(
                        conversation = conversation,
                        selected = conversation.id == selectedConversationId,
                        onSelect = { onSelect(conversation.id) },
                        onRename = { onRename(conversation.id) },
                        onExport = { onExport(conversation.id) },
                        onDelete = { onDelete(conversation.id) }
                    )
                }
            }
        }
        Text(
            text = "${conversations.size} conversations",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConversationDrawerRow(
    conversation: ConversationEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(conversation.id) { mutableStateOf(false) }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        NavigationDrawerItem(
            label = {
                Text(
                    conversation.title.ifBlank { "New conversation" },
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            },
            selected = selected,
            onClick = onSelect,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { menuExpanded = true }) { Text("⋮") }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
            DropdownMenuItem(text = { Text("Export conversation") }, onClick = { menuExpanded = false; onExport() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { menuExpanded = false; onDelete() })
        }
    }
}

@Composable
private fun ChatConversationHistorySelector(
    conversations: List<ConversationEntity>,
    selectedConversationId: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    val selectedTitle = conversations.firstOrNull { it.id == selectedConversationId }?.title
        ?: "Conversations"
    Column {
        OutlinedButton(
            enabled = conversations.isNotEmpty(),
            onClick = { onExpandedChange(true) }
        ) {
            Text(selectedTitle)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            conversations.forEach { conversation ->
                DropdownMenuItem(
                    text = { Text(conversation.title.ifBlank { "New conversation" }) },
                    onClick = {
                        onSelect(conversation.id)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun ModelPicker(
    selectedModelId: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    Column {
        val selectedModel = ModelCapabilityRegistry.find(selectedModelId)
        OutlinedButton(onClick = { onExpandedChange(true) }) {
            Text(selectedModel?.displayName ?: selectedModelId)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            ModelCapabilityRegistry.chatModels.forEach { model ->
                DropdownMenuItem(
                    text = { Text(model.displayName) },
                    onClick = { onSelect(model.id) }
                )
            }
        }
    }
}


@Composable
private fun ImageAttachmentThumbnail(image: StoredGeminiImage, store: GeminiImageAttachmentStore) {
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
private fun MessageBubble(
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
private fun StreamingBubble(text: String, isStreaming: Boolean, isSaved: Boolean) {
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

@Composable
private fun AddApiAccountDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var label by rememberSaveable { mutableStateOf("My account") }
    var project by rememberSaveable { mutableStateOf("") }
    var key by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Gemini Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Account name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = project,
                    onValueChange = { project = it },
                    label = { Text("Project name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                enabled = label.isNotBlank() && project.isNotBlank() && key.isNotBlank(),
                onClick = {
                    val submittedKey = key
                    key = ""
                    onSave(label, project, submittedKey)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


@Composable
private fun UpdateApiKeyDialog(
    accountLabel: String,
    projectLabel: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var key by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update API Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Account: $accountLabel · $projectLabel")
                Text("The existing account and its settings will be kept.")
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("New Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                enabled = key.isNotBlank(),
                onClick = {
                    val submittedKey = key
                    key = ""
                    onSave(submittedKey)
                }
            ) {
                Text("Save new key")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private data class AudioFileSelection(val uri: Uri, val name: String, val mimeType: String, val size: Long)

private fun readAudioMetadata(context: android.content.Context, uri: Uri): AudioFileSelection? {
    var name = "audio-file"
    var size = -1L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }
    val mime = context.contentResolver.getType(uri) ?: return null
    if (size <= 0L) return null
    return AudioFileSelection(uri, name, mime, size)
}

private fun formatBytes(size: Long): String = when {
    size >= 1024L * 1024L -> "%.1f MB".format(size / (1024.0 * 1024.0))
    size >= 1024L -> "%.1f KB".format(size / 1024.0)
    else -> "$size bytes"
}

private data class RetryContext(
    val conversationId: String,
    val accountId: String,
    val modelId: String,
    val message: String,
    val settings: ModelGenerationSettings,
    val attachmentsJson: String? = null
)


private suspend fun <T> runPooledApiRequest(
    pool: SmartApiPool,
    accounts: List<ApiAccountEntity>,
    preferredAccountId: String?,
    modelId: String,
    accountRepository: SecureApiAccountRepository,
    usageTracker: ModelUsageTracker,
    request: suspend (ByteArray, () -> Unit) -> T
): Pair<T, String> {
    val candidates = pool.candidates(accounts, modelId, preferredAccountId)
    if (candidates.isEmpty()) {
        throw IllegalStateException("All API accounts are cooling down or unavailable for $modelId. Please wait and try again.")
    }
    var lastError: Exception? = null
    for (account in candidates) {
        val apiKey = try {
            accountRepository.readApiKey(account.id)
        } catch (error: Exception) {
            if (!isRecoverableApiKeyReadFailure(error)) {
                throw error
            }
            lastError = error
            continue
        }
        var requestRecorded = false
        val onRequest = {
            if (!requestRecorded) {
                usageTracker.recordRequest(account.id, modelId)
                requestRecorded = true
            }
        }
        try {
            pool.recordAttempt(account.id, modelId)
            val result = request(apiKey, onRequest)
            pool.recordSuccess(account.id, modelId)
            return result to account.id
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val status = when (error) {
                is com.ahmedbadr.myai.gemini.GeminiTranscriptionException -> error.httpStatus
                is GeminiTtsException -> error.httpStatus
                is GeminiApiException -> error.httpStatus
                else -> null
            }
            val retryAfter = when (error) {
                is com.ahmedbadr.myai.gemini.GeminiTranscriptionException -> error.retryAfterSeconds
                is GeminiTtsException -> error.retryAfterSeconds
                is GeminiApiException -> error.retryAfterSeconds
                else -> null
            }
            if (status == null) throw error
            pool.recordFailure(account.id, modelId, status, retryAfter)
            if (status !in setOf(401, 403, 429, 500, 502, 503, 504)) throw error
            lastError = error
        } finally {
            apiKey.fill(0)
        }
    }
    throw (lastError ?: IllegalStateException("No eligible API account is available."))
}

private fun explainGeminiError(error: Exception): String {
    val raw = error.message.orEmpty()
    val normalized = raw.lowercase()
    return when {
        error is GeminiApiException && error.httpStatus == 429 ->
            "Gemini usage limit or request-rate limit reached. Check this model's quota, then retry later."
        error is GeminiApiException && error.httpStatus == 503 ->
            "Gemini is temporarily overloaded. Your partial response is kept here; please retry shortly."
        error is GeminiApiException && error.httpStatus in 500..599 ->
            "Gemini is temporarily unavailable (HTTP ${error.httpStatus}). Your partial response is kept here; please retry."
        error is GeminiApiException && error.httpStatus == 401 ->
            "Gemini rejected the API key (HTTP 401). Check the API account in Settings."
        error is GeminiApiException && error.httpStatus == 403 ->
            "Gemini denied this request (HTTP 403). Check API access, model availability, and project restrictions."
        "high demand" in normalized || "overloaded" in normalized ->
            "Gemini is currently experiencing high demand. Your partial response is kept here; please retry shortly."
        "unable to resolve host" in normalized || "timeout" in normalized || "network" in normalized ->
            "Network connection problem. Your partial response is kept here; check your connection and retry."
        else -> raw.ifBlank { "Unable to complete the Gemini response. Your partial response is kept here; please retry." }
    }
}


private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (true) {
        if (current is Activity) return current
        val wrapper = current as? ContextWrapper ?: return null
        val next = wrapper.baseContext
        if (next === current) return null
        current = next
    }
}


private class GenerationViewModel(
    private val localData: LocalDataRepository,
    private val chatRepository: GeminiChatRepository,
    private val accountRepository: SecureApiAccountRepository,
    private val usageTracker: ModelUsageTracker,
    private val memorySuggestionGenerator: MemorySuggestionGenerator
) : ViewModel() {
    private val generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val selectedConversationId = mutableStateOf<String?>(null)
    val isSending = mutableStateOf(false)
    val streamingText = mutableStateOf("")
    val retryContext = mutableStateOf<RetryContext?>(null)
    val partialSaved = mutableStateOf(false)
    val errorText = mutableStateOf<String?>(null)
    val memoryStatus = mutableStateOf<String?>(null)

    private var activeJob: Job? = null
    private val generationOwnership = GenerationRunOwnership()

    fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        generationScope.launch(block = block)

    fun cancelGeneration() {
        activeJob?.cancel()
    }

    fun clearRetryContext() {
        generationOwnership.invalidate()
        activeJob?.cancel()
        activeJob = null
        isSending.value = false
        retryContext.value = null
        errorText.value = null
        streamingText.value = ""
        partialSaved.value = false
    }

    fun startStreaming(
        context: RetryContext,
        retry: Boolean,
        existingMessage: Boolean = false,
        memoryEnabled: Boolean,
        memorySuggestionsEnabled: Boolean
    ) {
        val runId = generationOwnership.begin()
        activeJob?.cancel()
        streamingText.value = ""
        errorText.value = null
        partialSaved.value = false
        retryContext.value = context
        isSending.value = true
        val job = generationScope.launch(start = CoroutineStart.LAZY) {
            var completed = false
            var actualAccountId = context.accountId
            try {
                val memoryContext = if (memoryEnabled) {
                    localData.activeMemories().joinToString("\\n") { "- ${it.title}: ${it.content}" }
                } else ""
                val stream = if (retry) {
                    chatRepository.retryLastMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
                        memoryContext = memoryContext
                    )
                } else if (existingMessage) {
                    chatRepository.streamExistingMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        settings = context.settings,
                        memoryContext = memoryContext
                    )
                } else {
                    chatRepository.streamMessage(
                        conversationId = context.conversationId,
                        accountId = context.accountId,
                        modelId = context.modelId,
                        message = context.message,
                        settings = context.settings,
                        attachmentsJson = context.attachmentsJson,
                        memoryContext = memoryContext
                    )
                }
                stream.collect { event ->
                    event.accountId?.let { actualAccountId = it }
                    if (generationOwnership.isCurrent(runId) && event.text.isNotEmpty()) {
                        streamingText.value += event.text
                    }
                }
                completed = true
                if (generationOwnership.isCurrent(runId) && memoryEnabled && memorySuggestionsEnabled && streamingText.value.isNotBlank()) {
                    val completedReply = streamingText.value
                    generationScope.launch {
                        var suggestionKey: ByteArray? = null
                        try {
                            val exchange = localData.observeMessages(context.conversationId).first()
                            val latestUser = exchange.lastOrNull { it.role == "user" }?.content.orEmpty()
                            if (latestUser.isNotBlank()) {
                                suggestionKey = accountRepository.readApiKey(actualAccountId)
                                usageTracker.recordRequest(actualAccountId, context.modelId)
                                val suggestions = memorySuggestionGenerator.suggest(
                                    context.modelId, suggestionKey!!, latestUser, completedReply
                                )
                                suggestions.forEach { (title, content) ->
                                    localData.addMemory(title, content, source = "suggested", status = "pending")
                                }
                                if (suggestions.isNotEmpty()) memoryStatus.value = "New memory suggestions are waiting for your approval."
                            }
                        } catch (_: Exception) {
                            // Memory suggestions are optional and must never turn a successful chat into a failure.
                        } finally {
                            suggestionKey?.fill(0)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                if (generationOwnership.isCurrent(runId)) {
                    errorText.value = if (streamingText.value.isNotBlank()) {
                        "Response stopped. You can save the partial text or retry."
                    } else {
                        "Generation stopped. You can retry the last message."
                    }
                }
                throw cancelled
            } catch (error: Exception) {
                if (generationOwnership.isCurrent(runId)) {
                    errorText.value = explainGeminiError(error)
                }
            } finally {
                if (generationOwnership.isCurrent(runId)) {
                    if (completed) {
                        streamingText.value = ""
                        retryContext.value = null
                        partialSaved.value = false
                        errorText.value = null
                    }
                    isSending.value = false
                    activeJob = null
                }
            }
        }
        activeJob = job
        job.start()
    }

    fun savePartialResponse() {
        val context = retryContext.value ?: return
        val content = streamingText.value
        if (content.isBlank() || partialSaved.value) return
        generationScope.launch {
            try {
                chatRepository.savePartialResponse(
                    conversationId = context.conversationId,
                    modelId = context.modelId,
                    content = content
                )
                val savedState = PartialResponseUiState(
                    text = streamingText.value,
                    isSaved = partialSaved.value
                ).afterSave(success = true, savedContent = content)
                streamingText.value = savedState.text
                partialSaved.value = savedState.isSaved
            } catch (error: Exception) {
                errorText.value = error.message ?: "Unable to save partial response"
            }
        }
    }

    override fun onCleared() {
        generationScope.cancel()
        super.onCleared()
    }
}
