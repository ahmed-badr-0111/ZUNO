package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.MemoryEntity
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSafetySetting
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.ui.MemoryManagerPanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SettingsScreen(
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
    capability: ModelCapability,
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
    safetySettings: List<ModelSafetySetting>,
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
            ApiPoolHealthPanel(
                accounts = accounts,
                capability = capability,
                smartApiPool = smartApiPool,
                usageTracker = usageTracker
            )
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
internal fun ModelPicker(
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
internal fun AddApiAccountDialog(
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
internal fun UpdateApiKeyDialog(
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

internal data class SettingsDialogState(
    val isVisible: Boolean = false,
    val errorMessage: String? = null
) {
    fun open(): SettingsDialogState = copy(isVisible = true, errorMessage = null)

    fun dismiss(): SettingsDialogState = copy(isVisible = false, errorMessage = null)

    fun failed(message: String?, fallback: String): SettingsDialogState =
        copy(errorMessage = message?.takeIf { it.isNotBlank() } ?: fallback)

    fun succeeded(): SettingsDialogState = copy(isVisible = false, errorMessage = null)
}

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
    memoryFeature: MemoryFeatureController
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
