package com.ahmedbadr.myai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.MemoryEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Owns the settings route's data observation, refresh cadence, and feature wiring.
 * The underlying account, model-settings, and memory operations remain in their feature controllers.
 */
@Composable
internal fun SettingsFeatureHost(
    modifier: Modifier,
    localData: LocalDataRepository,
    selectedModelId: String,
    selectedAccountId: String?,
    onAccountSelected: (String) -> Unit,
    smartApiPoolEnabled: Boolean,
    onSmartApiPoolEnabledChange: (Boolean) -> Unit,
    smartApiPool: SmartApiPool,
    usageTracker: ModelUsageTracker,
    modelSettingsFeature: ModelSettingsFeatureController,
    apiAccountFeature: ApiAccountFeatureController,
    accounts: List<ApiAccountEntity>,
    scope: CoroutineScope,
    onBack: () -> Unit,
    isBusy: Boolean,
    memories: List<MemoryEntity>,
    memoryFeature: MemoryFeatureController,
    onOperationSuccess: () -> Unit
) {
    var usageRefreshAt by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(selectedAccountId, selectedModelId) {
        while (true) {
            usageRefreshAt = System.currentTimeMillis()
            delay(1_000)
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
    LaunchedEffect(selectedModelId, modelSettingsEntity?.settingsJson) {
        modelSettingsFeature.load(selectedModelId, modelSettingsEntity?.settingsJson)
    }

    SettingsScreen(
        modifier = modifier,
        accounts = accounts,
        selectedAccountId = selectedAccountId,
        smartApiPoolEnabled = smartApiPoolEnabled,
        smartApiPool = smartApiPool,
        usageTracker = usageTracker,
        modelSettingsErrorText = modelSettingsFeature.errorMessage,
        onSmartApiPoolEnabledChange = onSmartApiPoolEnabledChange,
        onAccountSelected = onAccountSelected,
        onAddAccount = { apiAccountFeature.openAddDialog() },
        onUpdateAccountKey = { apiAccountFeature.openUpdateDialog(selectedAccountId) },
        onDeleteAccount = {
            apiAccountFeature.requestDelete(accounts.firstOrNull { it.id == selectedAccountId })
        },
        capability = selectedCapability,
        usageSnapshot = selectedUsageSnapshot,
        thinkingLevel = modelSettingsFeature.thinkingLevel,
        onThinkingLevelChange = { modelSettingsFeature.thinkingLevel = it },
        maxOutputTokens = modelSettingsFeature.maxOutputTokensText,
        onMaxOutputTokensChange = { modelSettingsFeature.maxOutputTokensText = it },
        temperature = modelSettingsFeature.temperatureText,
        onTemperatureChange = { modelSettingsFeature.temperatureText = it },
        topP = modelSettingsFeature.topPText,
        onTopPChange = { modelSettingsFeature.topPText = it },
        topK = modelSettingsFeature.topKText,
        onTopKChange = { modelSettingsFeature.topKText = it },
        systemInstruction = modelSettingsFeature.systemInstructionText,
        onSystemInstructionChange = { modelSettingsFeature.systemInstructionText = it },
        stopSequences = modelSettingsFeature.stopSequencesText,
        onStopSequencesChange = { modelSettingsFeature.stopSequencesText = it },
        seed = modelSettingsFeature.seedText,
        onSeedChange = { modelSettingsFeature.seedText = it },
        presencePenalty = modelSettingsFeature.presencePenaltyText,
        onPresencePenaltyChange = { modelSettingsFeature.presencePenaltyText = it },
        frequencyPenalty = modelSettingsFeature.frequencyPenaltyText,
        onFrequencyPenaltyChange = { modelSettingsFeature.frequencyPenaltyText = it },
        thinkingBudget = modelSettingsFeature.thinkingBudgetText,
        onThinkingBudgetChange = { modelSettingsFeature.thinkingBudgetText = it },
        creativity = modelSettingsFeature.creativity,
        onCreativityChange = { modelSettingsFeature.creativity = it },
        safetySettings = modelSettingsFeature.safetySettings,
        onSafetySettingsChange = { modelSettingsFeature.safetySettings = it },
        onSaveModelSettings = { settings ->
            scope.launch { modelSettingsFeature.save(selectedModelId, settings) }
        },
        onBack = onBack,
        isBusy = isBusy,
        memories = memories,
        memoryEnabled = memoryFeature.memoryEnabled,
        onMemoryEnabledChange = memoryFeature::setMemoryEnabled,
        suggestionsEnabled = memoryFeature.suggestionsEnabled,
        onSuggestionsEnabledChange = memoryFeature::setSuggestionsEnabled,
        memoryStatus = memoryFeature.status,
        onAddMemory = { title, content -> memoryFeature.addMemory(title, content, scope) },
        onUpdateMemory = { id, title, content -> memoryFeature.updateMemory(id, title, content, scope) },
        onDeleteMemory = { id -> memoryFeature.deleteMemory(id, scope) },
        onAcceptMemory = { id -> memoryFeature.acceptSuggestion(id, scope) },
        onRejectMemory = { id -> memoryFeature.rejectSuggestion(id, scope) },
        onClearMemories = { memoryFeature.clearAllMemories(scope) }
    )
}
