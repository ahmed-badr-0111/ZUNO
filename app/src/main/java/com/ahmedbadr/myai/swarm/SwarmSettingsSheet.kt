package com.ahmedbadr.myai.swarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.SettingDropdown
import com.ahmedbadr.myai.gemini.ModelSafetySetting

private val swarmSafetyCategories = listOf(
    "HARM_CATEGORY_HARASSMENT" to "Harassment",
    "HARM_CATEGORY_HATE_SPEECH" to "Hate Speech",
    "HARM_CATEGORY_SEXUALLY_EXPLICIT" to "Sexually Explicit",
    "HARM_CATEGORY_DANGEROUS_CONTENT" to "Dangerous Content"
)
private val swarmSafetyThresholds = listOf(
    "HARM_BLOCK_THRESHOLD_UNSPECIFIED" to "Google default",
    "OFF" to "Off",
    "BLOCK_NONE" to "Block none",
    "BLOCK_ONLY_HIGH" to "Block few · High only",
    "BLOCK_MEDIUM_AND_ABOVE" to "Block some · Medium and high",
    "BLOCK_LOW_AND_ABOVE" to "Block most · Low, medium and high"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwarmSettingsSheet(
    config: SwarmConfig,
    customSafetySettings: List<ModelSafetySetting>,
    availableModels: List<SwarmModelDescriptor>,
    activeChatModelId: String,
    readyKeysCount: Int,
    onUpdateConfig: (SwarmConfig) -> Unit,
    onUpdateCustomSafetySettings: (List<ModelSafetySetting>) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenApiPoolSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val resolved = resolveSwarmModels(config, availableModels, activeChatModelId)
    val effectiveWorkerDescriptor = availableModels.firstOrNull { it.id == resolved.nonSearchWorkerModelId }
    val effectiveWorkerDescriptors = listOfNotNull(effectiveWorkerDescriptor)
    val judgeDescriptor = availableModels.firstOrNull { it.id == resolved.judgeModelId }
    val workerThinkingSupported = effectiveWorkerDescriptors.any {
        it.thinkingLevels.isNotEmpty() || it.thinkingBudgetMin != null
    }
    val workerSupportsXHigh = effectiveWorkerDescriptors.any {
        it.thinkingLevels.any { level -> level.equals("xhigh", true) } || it.thinkingBudgetMin != null
    }
    val judgeThinkingSupported = judgeDescriptor?.let {
        it.thinkingLevels.isNotEmpty() || it.thinkingBudgetMin != null
    } == true
    val judgeSupportsXHigh = judgeDescriptor?.let {
        it.thinkingLevels.any { level -> level.equals("xhigh", true) } || it.thinkingBudgetMin != null
    } == true
    val safetyMap = remember(customSafetySettings) { customSafetySettings.associate { it.category to it.threshold } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF000000),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().imePadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Agent Swarm Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("$readyKeysCount keys ready", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onOpenApiPoolSettings, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 9.dp, vertical = 5.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("API Keys & Pool", maxLines = 1)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            SettingsSection("Quick Presets") {
                SwarmPillStrip {
                    SwarmPill("Turbo", config.preset == SwarmPreset.TURBO) {
                        onUpdateConfig(config.copy(preset = SwarmPreset.TURBO))
                    }
                    SwarmPill("Balanced", config.preset == SwarmPreset.BALANCED) {
                        onUpdateConfig(config.copy(preset = SwarmPreset.BALANCED))
                    }
                    SwarmPill("God Mode", config.preset == SwarmPreset.GOD_MODE) {
                        onUpdateConfig(config.copy(preset = SwarmPreset.GOD_MODE))
                    }
                }
            }

            SettingsSection("Models & Thinking") {
                SettingDropdown(
                    "Worker Model",
                    config.workerModelOverrideId.orEmpty(),
                    listOf("" to "Auto (Workhorse)") + availableModels.map { it.id to it.displayName }
                ) { onUpdateConfig(config.copy(workerModelOverrideId = it.takeIf(String::isNotBlank))) }
                if (config.workerModelOverrideId == null) {
                    Text(
                        "Auto: ${resolved.nonSearchWorkerModelId} (Workhorse)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (workerThinkingSupported) {
                    Text("Worker Thinking", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    ThinkingTierStrip(config.workerThinkingTier, workerSupportsXHigh) {
                        onUpdateConfig(config.copy(workerThinkingTier = it))
                    }
                } else {
                    Text("Thinking controls are not supported by this model.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SettingDropdown(
                    "Judge Model",
                    config.judgeModelOverrideId.orEmpty(),
                    listOf("" to "Auto (Preset)") + availableModels.map { it.id to it.displayName }
                ) { onUpdateConfig(config.copy(judgeModelOverrideId = it.takeIf(String::isNotBlank))) }
                if (config.judgeModelOverrideId == null) {
                    Text(
                        "Auto: ${resolved.judgeModelId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (judgeThinkingSupported) {
                    Text("Judge Thinking", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    ThinkingTierStrip(config.judgeThinkingTier, judgeSupportsXHigh) {
                        onUpdateConfig(config.copy(judgeThinkingTier = it))
                    }
                } else {
                    Text("Thinking controls are not supported by this model.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SettingsSection("Parallelism & Quota Guardrails") {
                Text("Max Parallel Lanes", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                SwarmPillStrip {
                    SwarmPill("Auto", config.manualConcurrencyCap == null) {
                        onUpdateConfig(config.copy(manualConcurrencyCap = null))
                    }
                    (1..6).forEach { count ->
                        SwarmPill(count.toString(), config.manualConcurrencyCap == count) {
                            onUpdateConfig(config.copy(manualConcurrencyCap = count))
                        }
                    }
                }
                Text("Call Budget per Run", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                SwarmPillStrip {
                    listOf(6 to "Light (6)", 12 to "Standard (12)", 20 to "Beast (20)").forEach { (calls, label) ->
                        SwarmPill(label, config.maxCallsPerRun == calls) {
                            onUpdateConfig(config.copy(maxCallsPerRun = calls))
                        }
                    }
                }
                Text("Chat Quota Reserve (15%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                SwarmPillStrip {
                    SwarmPill("Soft (Recommended)", config.reserveMode == SwarmReserveMode.SOFT) {
                        onUpdateConfig(config.copy(reserveMode = SwarmReserveMode.SOFT, reserveFraction = 0.15))
                    }
                    SwarmPill("Strict (Lock 15%)", config.reserveMode == SwarmReserveMode.STRICT) {
                        onUpdateConfig(config.copy(reserveMode = SwarmReserveMode.STRICT, reserveFraction = 0.15))
                    }
                }
                Text(
                    if (config.reserveMode == SwarmReserveMode.SOFT) "Prefer preserving 15% for Chat; Swarm may borrow it when needed."
                    else "Keep 15% of available quota locked for Chat during Swarm runs.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingsSection("Judge Output Style · Kitchen vs Dining Room") {
                SwarmPillStrip {
                    SwarmPill("Clean Neutral", config.judgeStyleMode == SwarmJudgeStyleMode.CLEAN_NEUTRAL) {
                        onUpdateConfig(config.copy(judgeStyleMode = SwarmJudgeStyleMode.CLEAN_NEUTRAL))
                    }
                    SwarmPill("Custom Agent", config.judgeStyleMode == SwarmJudgeStyleMode.CUSTOM_AGENT) {
                        onUpdateConfig(config.copy(judgeStyleMode = SwarmJudgeStyleMode.CUSTOM_AGENT))
                    }
                    SwarmPill("Borrow Chat Style", config.judgeStyleMode == SwarmJudgeStyleMode.BORROW_CHAT_STYLE) {
                        onUpdateConfig(config.copy(judgeStyleMode = SwarmJudgeStyleMode.BORROW_CHAT_STYLE))
                    }
                }
                Text("Workers always run in an isolated clean room without chat system prompts.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (config.judgeStyleMode == SwarmJudgeStyleMode.CUSTOM_AGENT) {
                    OutlinedTextField(
                        value = config.customJudgeInstruction,
                        onValueChange = { onUpdateConfig(config.copy(customJudgeInstruction = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Custom Judge Instruction") },
                        minLines = 3,
                        maxLines = 7,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            SettingsSection("Safety Settings") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp))
                    Text("Safety Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                SwarmPillStrip {
                    SwarmPill("Match Chat Safety", config.safetyMode == SwarmSafetyMode.MATCH_CHAT) {
                        onUpdateConfig(config.copy(safetyMode = SwarmSafetyMode.MATCH_CHAT))
                    }
                    SwarmPill("Custom Agent Safety", config.safetyMode == SwarmSafetyMode.CUSTOM) {
                        onUpdateConfig(config.copy(safetyMode = SwarmSafetyMode.CUSTOM))
                    }
                }
                if (config.safetyMode == SwarmSafetyMode.CUSTOM) {
                    swarmSafetyCategories.forEach { (category, title) ->
                        SettingDropdown(
                            title,
                            safetyMap[category] ?: "HARM_BLOCK_THRESHOLD_UNSPECIFIED",
                            swarmSafetyThresholds
                        ) { selected ->
                            val updated = safetyMap.toMutableMap()
                            if (selected == "HARM_BLOCK_THRESHOLD_UNSPECIFIED") updated.remove(category)
                            else updated[category] = selected
                            onUpdateCustomSafetySettings(updated.map { (key, threshold) ->
                                ModelSafetySetting(key, threshold)
                            })
                        }
                    }
                    Text("Less restrictive settings may be subject to Google review or project restrictions.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SettingsSection("Workflow") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Review Plan Before Launch", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Pause Deep Analysis after Wave 1 to edit, trim, or add angles before workers run.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.requirePlanApproval,
                        onCheckedChange = { onUpdateConfig(config.copy(requirePlanApproval = it)) }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("One-Shot Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Return to Chat automatically after each Swarm run",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = config.oneShotReturnToChat,
                        onCheckedChange = { onUpdateConfig(config.copy(oneShotReturnToChat = it)) })
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onResetDefaults) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text("Reset Defaults")
                }
                Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) { Text("Done") }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
internal fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF080808),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content(this)
        }
    }
}

@Composable
internal fun SwarmPillStrip(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content(this) }
}

@Composable
internal fun SwarmPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color(0xFF101010),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1)
    }
}

@Composable
internal fun ThinkingTierStrip(
    selected: SwarmThinkingTier,
    supportsXHigh: Boolean,
    onSelect: (SwarmThinkingTier) -> Unit
) {
    SwarmPillStrip {
        listOfNotNull(
            SwarmThinkingTier.AUTO,
            SwarmThinkingTier.LOW,
            SwarmThinkingTier.MEDIUM,
            SwarmThinkingTier.HIGH,
            SwarmThinkingTier.XHIGH.takeIf { supportsXHigh }
        ).forEach { tier ->
            SwarmPill(
                when (tier) {
                    SwarmThinkingTier.AUTO -> "Auto"
                    SwarmThinkingTier.LOW -> "Low"
                    SwarmThinkingTier.MEDIUM -> "Medium"
                    SwarmThinkingTier.HIGH -> "High"
                    SwarmThinkingTier.XHIGH -> "XHigh"
                },
                selected == tier
            ) { onSelect(tier) }
        }
    }
}

@Composable
internal fun WarningPill(message: String) {
    Surface(
        color = Color(0xFF332400),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.55f))
    ) {
        Text(message, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCC80),
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
