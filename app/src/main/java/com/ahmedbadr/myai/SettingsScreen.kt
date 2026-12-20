package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.MemoryEntity
import com.ahmedbadr.myai.ui.MemoryManagerPanel
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import com.ahmedbadr.myai.gemini.ApiPoolAccountStatus

@Composable
internal fun SettingsScreen(
    modifier: Modifier,
    accounts: List<ApiAccountEntity>,
    selectedAccountId: String?,
    smartApiPoolEnabled: Boolean,
    poolHealthAccounts: List<PoolAccountHealthUi>,
    poolHealthNowMillis: Long,
    poolUsageSummary: PoolAggregateUsageSummary?,
    onResetAccountCooldowns: (String) -> Unit,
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
                    Box {
                        OutlinedButton(
                            enabled = accounts.isNotEmpty() && !isBusy,
                            onClick = { accountMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                        ) {
                            Text("Choose account")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
                        ) {
                            accounts.forEach { account ->
                                val isSelected = account.id == selectedAccountId
                                val label = buildString {
                                    append(account.accountLabel)
                                    if (account.projectLabel.isNotBlank()) {
                                        append(" · ")
                                        append(account.projectLabel)
                                    }
                                    if (account.isDefault) append(" (Default)")
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            label,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = if (!isBusy) 0.55f else 0.25f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f),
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
            hasAccount = selectedAccountId != null,
            selectedAccountLabel = accounts.firstOrNull { it.id == selectedAccountId }
                ?.let { "${it.accountLabel} · ${it.projectLabel}" },
            smartApiPoolEnabled = smartApiPoolEnabled,
            poolSummary = poolUsageSummary
        )

        if (poolHealthAccounts.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("API Pool Health", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (smartApiPoolEnabled) {
                            "Status and local request counts are tracked separately for each account and model."
                        } else {
                            "Smart API Pool is paused. Showing saved account health and local request counts."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    poolHealthAccounts.forEach { account ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text(
                                    "${account.accountLabel} · ${account.projectLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (account.hasActiveCooldown) {
                                    TextButton(
                                        enabled = !isBusy,
                                        onClick = { onResetAccountCooldowns(account.accountId) }
                                    ) { Text("Reset cooldowns") }
                                }
                            }
                            account.rows.forEach { row ->
                                val statusText = formatPoolStatusLabel(row.health, poolHealthNowMillis)
                                val statusColor = when (row.health.state) {
                                    ApiPoolAccountStatus.INVALID_KEY,
                                    ApiPoolAccountStatus.DAILY_QUOTA_EXCEEDED -> MaterialTheme.colorScheme.error
                                    ApiPoolAccountStatus.RATE_LIMITED,
                                    ApiPoolAccountStatus.COOLING_DOWN -> MaterialTheme.colorScheme.tertiary
                                    ApiPoolAccountStatus.READY -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(row.modelLabel, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor
                                        )
                                    }
                                    val lastHttpSuffix =
                                        if (row.health.state == ApiPoolAccountStatus.READY &&
                                            row.health.lastHttpStatus > 0 &&
                                            row.health.lastHttpStatus != 200
                                        ) " · Last HTTP ${row.health.lastHttpStatus}" else ""
                                    Text(
                                        "Requests today: ${row.usage.requestsToday} · Last minute: ${row.usage.requestsLastMinute} · Success: ${row.health.successes} · Failures: ${row.health.failures}$lastHttpSuffix",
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
internal fun AddApiAccountDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var label by rememberSaveable { mutableStateOf("My account") }
    var project by rememberSaveable { mutableStateOf("") }
    var key by remember { mutableStateOf("") }

    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = "Add Gemini Account",
        icon = Icons.Rounded.Key,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Account name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = zunoOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = project,
                    onValueChange = { project = it },
                    label = { Text("Project name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = zunoOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = zunoOutlinedTextFieldColors()
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            ZunoDialogPrimaryButton(
                "Save",
                enabled = label.isNotBlank() && project.isNotBlank() && key.isNotBlank(),
                onClick = {
                    val submittedKey = key
                    key = ""
                    onSave(label, project, submittedKey)
                }
            )
        },
        dismissButton = { ZunoDialogCancelButton(onClick = onDismiss) }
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

    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = "Update API Key",
        icon = Icons.Rounded.Key,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Account: $accountLabel · $projectLabel")
                Text("The existing account and its settings will be kept.")
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("New Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = zunoOutlinedTextFieldColors()
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            ZunoDialogPrimaryButton(
                "Save new key",
                enabled = key.isNotBlank(),
                onClick = {
                    val submittedKey = key
                    key = ""
                    onSave(submittedKey)
                }
            )
        },
        dismissButton = { ZunoDialogCancelButton(onClick = onDismiss) }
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
