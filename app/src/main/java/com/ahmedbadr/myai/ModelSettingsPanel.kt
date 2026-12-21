package com.ahmedbadr.myai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSafetySetting

internal fun maxOutputTokenOptions(
    capability: ModelCapability,
    currentValue: Int? = null
): List<Pair<String, String>> {
    val values = (listOf(2048, 4096, 8192, 16384, 32768, 65536)
        .filter { it <= capability.maxOutputTokens } +
        listOfNotNull(currentValue?.takeIf { it in 1..capability.maxOutputTokens }))
        .distinct()
        .sorted()
    return values.map { value ->
        val formatted = String.format(java.util.Locale.US, "%,d", value)
        val label = when (value) {
            ModelCapabilityRegistry.DEFAULT_MAX_OUTPUT_TOKENS -> "$formatted (Default)"
            capability.maxOutputTokens -> "$formatted (Max)"
            else -> formatted
        }
        value.toString() to label
    }
}

internal fun thinkingBudgetOptions(
    capability: ModelCapability,
    currentValue: Int? = null
): List<Pair<String, String>> {
    if (!capability.supportsThinkingBudget) return emptyList()
    val min = capability.thinkingBudgetMin ?: 0
    val max = capability.thinkingBudgetMax ?: return emptyList()
    val presets = listOf(
        0 to "Off (0 tokens)",
        2048 to "Low (2,048 tokens)",
        8192 to "Medium (8,192 tokens)",
        24576 to "High (24,576 tokens)"
    )
    return buildList {
        add("" to "Auto (Google default)")
        addAll(presets.filter { (value, _) -> value in min..max }.map { (value, label) -> value.toString() to label })
        if (currentValue != null && currentValue in min..max && presets.none { it.first == currentValue }) {
            add(currentValue.toString() to "${String.format(java.util.Locale.US, "%,d", currentValue)} tokens")
        }
    }
}

private val safetyCategories = listOf(
    "HARM_CATEGORY_HARASSMENT" to "Harassment",
    "HARM_CATEGORY_HATE_SPEECH" to "Hate Speech",
    "HARM_CATEGORY_SEXUALLY_EXPLICIT" to "Sexually Explicit",
    "HARM_CATEGORY_DANGEROUS_CONTENT" to "Dangerous Content"
)
private val safetyThresholds = listOf(
    "HARM_BLOCK_THRESHOLD_UNSPECIFIED" to "Google default",
    "OFF" to "Off",
    "BLOCK_NONE" to "Block none",
    "BLOCK_ONLY_HIGH" to "Block few · High only",
    "BLOCK_MEDIUM_AND_ABOVE" to "Block some · Medium and high",
    "BLOCK_LOW_AND_ABOVE" to "Block most · Low, medium and high"
)

@Composable
internal fun SettingDropdown(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var expanded by remember(label) { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(end = 10.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface)
            ) {
                Text(options.firstOrNull { it.first == value }?.second ?: value, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 165.dp))
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
            ) {
                options.forEach { (key, title) ->
                    val isSelected = key == value
                    DropdownMenuItem(
                        text = {
                            Text(title, color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                        },
                        trailingIcon = if (isSelected) ({
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }) else null,
                        onClick = { onSelect(key); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
internal fun ModelSettingsPanel(
    capability: ModelCapability,
    thinkingLevel: String,
    onThinkingLevelChange: (String) -> Unit,
    maxOutputTokens: String,
    systemInstruction: String,
    onSystemInstructionChange: (String) -> Unit,
    creativity: String,
    onCreativityChange: (String) -> Unit,
    safetySettings: List<ModelSafetySetting>,
    onSafetySettingsChange: (List<ModelSafetySetting>) -> Unit,
    errorMessage: String?,
    onSave: (ModelGenerationSettings) -> Unit,
    onDismissError: (() -> Unit)? = null,
    onMaxOutputTokensChange: (String) -> Unit = {},
    thinkingBudget: String = "",
    onThinkingBudgetChange: (String) -> Unit = {},
    onResetToDefaults: (() -> Unit)? = null
) {
    val output = maxOutputTokens.toIntOrNull() ?: ModelCapabilityRegistry.DEFAULT_MAX_OUTPUT_TOKENS
    val safetyMap = safetySettings.associate { it.category to it.threshold }
    ZunoSettingsCard {
        ZunoSectionHeader(icon = Icons.Rounded.Tune, title = "Generation settings", subtitle = capability.displayName)
        capability.availabilityNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (capability.supportsThinking) {
            SettingDropdown("Thinking level", thinkingLevel, capability.thinkingLevels.map { it to it.replaceFirstChar(Char::uppercase) }, onThinkingLevelChange)
        } else if (capability.supportsThinkingBudget) {
            val budgetValue = thinkingBudget.trim()
            val selectedBudget = budgetValue.takeIf {
                it.toIntOrNull()?.let { value ->
                    value in (capability.thinkingBudgetMin ?: 0)..(capability.thinkingBudgetMax ?: 0)
                } == true
            }.orEmpty()
            SettingDropdown(
                "Thinking budget",
                selectedBudget,
                thinkingBudgetOptions(capability, budgetValue.toIntOrNull()),
                onThinkingBudgetChange
            )
            Text(
                "Controls how many reasoning tokens ${capability.displayName} may use. Auto lets Google decide.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text("Thinking: Google default for this model", style = MaterialTheme.typography.bodySmall)
        }
        SettingDropdown("Max output tokens", output.toString(), maxOutputTokenOptions(capability, output), onMaxOutputTokensChange)
        Text(
            "Higher limits help prevent long or reasoning replies from cutting off (MAX_TOKENS).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (capability.supportsSampling) {
            SettingDropdown("Creativity", creativity, listOf("precise" to "Precise", "balanced" to "Balanced", "creative" to "Creative"), onCreativityChange)
            Text("Creativity maps to the sampling control supported by this model.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else Text("Creativity: managed automatically by Google for this model.", style = MaterialTheme.typography.bodySmall)
        if (capability.supportsSystemInstruction) {
            Text("System Instruction", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = systemInstruction, onValueChange = onSystemInstructionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Set the assistant's role, tone, and behavior") },
                minLines = 3, maxLines = 7,
                shape = RoundedCornerShape(14.dp),
                colors = zunoOutlinedTextFieldColors()
            )
        }
        if (capability.supportsSafetySettings) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Safety Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text("Choose a filtering threshold independently for each category. Google's core safety protections remain active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            safetyCategories.forEach { (category, title) ->
                SettingDropdown(title, safetyMap[category] ?: "HARM_BLOCK_THRESHOLD_UNSPECIFIED", safetyThresholds) { selected ->
                    val updated = safetyMap.toMutableMap()
                    if (selected == "HARM_BLOCK_THRESHOLD_UNSPECIFIED") updated.remove(category) else updated[category] = selected
                    onSafetySettingsChange(updated.map { (key, threshold) -> ModelSafetySetting(key, threshold) })
                }
            }
            Text("Less restrictive settings may be subject to Google review or project restrictions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else Text("Custom Gemini safety filters are not exposed for this model.", style = MaterialTheme.typography.bodySmall)
        errorMessage?.let { ZunoStatusBanner(message = it, tone = ZunoBannerTone.ERROR, onDismiss = onDismissError) }
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = output in 1..capability.maxOutputTokens &&
                (!capability.supportsThinking || thinkingLevel in capability.thinkingLevels) &&
                (!capability.supportsThinkingBudget || thinkingBudget.isBlank() ||
                    (thinkingBudget.trim().toIntOrNull()?.let {
                        it in (capability.thinkingBudgetMin ?: 0)..(capability.thinkingBudgetMax ?: 0)
                    } == true)),
            onClick = {
                val mappedTemperature = when (creativity) { "precise" -> 0.4; "creative" -> 1.5; else -> 1.0 }
                val parsedThinkingBudget = if (capability.supportsThinkingBudget) {
                    thinkingBudget.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                } else null
                onSave(ModelGenerationSettings(
                    thinkingLevel = if (capability.supportsThinking) thinkingLevel else "",
                    maxOutputTokens = output,
                    thinkingBudget = parsedThinkingBudget,
                    temperature = if (capability.supportsSampling) mappedTemperature else null,
                    topP = capability.defaultTopP,
                    topK = capability.defaultTopK,
                    systemInstruction = systemInstruction,
                    creativity = if (capability.supportsSampling) creativity else "balanced",
                    safetySettings = if (capability.supportsSafetySettings) safetySettings else emptyList()
                ))
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save model settings")
        }
        if (onResetToDefaults != null) {
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onResetToDefaults,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset model to defaults")
            }
        }
    }
}
