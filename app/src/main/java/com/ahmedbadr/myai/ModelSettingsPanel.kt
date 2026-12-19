package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSafetySetting
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import java.text.NumberFormat
import java.util.Locale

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
private fun SettingDropdown(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var expanded by remember(label) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = { expanded = true }) { Text(options.firstOrNull { it.first == value }?.second ?: value) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = { onSelect(key); expanded = false })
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
    onSave: (ModelGenerationSettings) -> Unit
) {
    val output = maxOutputTokens.toIntOrNull() ?: ModelCapabilityRegistry.DEFAULT_MAX_OUTPUT_TOKENS
    val safetyMap = safetySettings.associate { it.category to it.threshold }
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings for ${capability.displayName}", style = MaterialTheme.typography.titleMedium)
            capability.availabilityNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (capability.supportsThinking) {
                SettingDropdown("Thinking level", thinkingLevel,
                    capability.thinkingLevels.map { it to it.replaceFirstChar(Char::uppercase) }, onThinkingLevelChange)
            } else Text("Thinking: Google default for this model")

            if (capability.supportsSampling) {
                SettingDropdown("Creativity", creativity,
                    listOf("precise" to "Precise", "balanced" to "Balanced", "creative" to "Creative"),
                    onCreativityChange)
                Text("Creativity maps to the sampling control supported by this model.", style = MaterialTheme.typography.bodySmall)
            } else Text("Creativity: managed automatically by Google for this model.")

            if (capability.supportsSystemInstruction) {
                Text("System Instruction", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = systemInstruction, onValueChange = onSystemInstructionChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Set the assistant's role, tone, and behavior") },
                    minLines = 3, maxLines = 7
                )
            }

            if (capability.supportsSafetySettings) {
                Text("Safety Settings", style = MaterialTheme.typography.titleMedium)
                Text("Choose a filtering threshold independently for each category. Google's core safety protections remain active.",
                    style = MaterialTheme.typography.bodySmall)
                safetyCategories.forEach { (category, title) ->
                    SettingDropdown(title, safetyMap[category] ?: "HARM_BLOCK_THRESHOLD_UNSPECIFIED", safetyThresholds) { selected ->
                        val updated = safetyMap.toMutableMap()
                        if (selected == "HARM_BLOCK_THRESHOLD_UNSPECIFIED") updated.remove(category) else updated[category] = selected
                        onSafetySettingsChange(updated.map { (key, threshold) -> ModelSafetySetting(key, threshold) })
                    }
                }
                Text("Less restrictive settings may be subject to Google review or project restrictions.",
                    style = MaterialTheme.typography.bodySmall)
            } else Text("Custom Gemini safety filters are not exposed for this model.")

            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                enabled = output in 1..capability.maxOutputTokens &&
                    (!capability.supportsThinking || thinkingLevel in capability.thinkingLevels),
                onClick = {
                    val mappedTemperature = when (creativity) { "precise" -> 0.4; "creative" -> 1.5; else -> 1.0 }
                    onSave(ModelGenerationSettings(
                        thinkingLevel = if (capability.supportsThinking) thinkingLevel else "",
                        maxOutputTokens = output,
                        temperature = if (capability.supportsSampling) mappedTemperature else null,
                        topP = capability.defaultTopP,
                        topK = capability.defaultTopK,
                        systemInstruction = systemInstruction,
                        creativity = if (capability.supportsSampling) creativity else "balanced",
                        safetySettings = if (capability.supportsSafetySettings) safetySettings else emptyList()
                    ))
                }
            ) { Text("Save model settings") }
        }
    }
}

@Composable
internal fun ModelUsagePanel(
    capability: ModelCapability,
    snapshot: ModelUsageSnapshot?,
    hasAccount: Boolean
) {
    val number = NumberFormat.getIntegerInstance(Locale.US)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Usage for this model", style = MaterialTheme.typography.titleSmall)
            if (!hasAccount || snapshot == null) {
                Text(
                    "Choose an API account to start tracking this app's usage.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                capability.requestsPerDay?.let { limit ->
                    val remaining = (limit - snapshot.requestsToday).coerceAtLeast(0)
                    UsageLine(
                        label = "Requests remaining today",
                        value = "${number.format(remaining)} left of ${number.format(limit)}"
                    )
                }
                capability.requestsPerMinute?.let { limit ->
                    val remaining = (limit - snapshot.requestsLastMinute).coerceAtLeast(0)
                    UsageLine(
                        label = "App requests in the last 60 seconds",
                        value = "${number.format(snapshot.requestsLastMinute)} / ${number.format(limit)} · ${number.format(remaining)} left"
                    )
                }
                capability.tokensPerMinute?.let { limit ->
                    val tokenValue = if (snapshot.hasTokenUsageData) {
                        "${number.format(snapshot.tokensLastMinute)} / ${number.format(limit)} · ${number.format((limit - snapshot.tokensLastMinute).coerceAtLeast(0))} estimated left"
                    } else {
                        "Waiting for Google's first usage report"
                    }
                    UsageLine(label = "Tokens used in the last 60 seconds", value = tokenValue)
                }
                UsageLine(
                    label = "Tokens used today",
                    value = if (snapshot.hasTokenUsageData) number.format(snapshot.tokensToday) else "Not reported yet"
                )
            }
            Text(
                "App-only estimate: activity from AI Studio or other apps using the same API project is not included. Quotas are based on your 15 Dec 2026 snapshot and may change. Daily requests reset at midnight Pacific time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UsageLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
