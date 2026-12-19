package com.ahmedbadr.myai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.repository.LocalDataRepository
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry
import com.ahmedbadr.myai.gemini.ModelGenerationSettings
import com.ahmedbadr.myai.gemini.ModelSafetySetting
import com.ahmedbadr.myai.gemini.ModelSettingsCodec
import kotlinx.coroutines.CancellationException

/**
 * Owns editable model-generation preferences, validation, and persistence.
 * Compose screens only render the state and forward user changes.
 */
internal class ModelSettingsFeatureController(
    private val localData: LocalDataRepository,
    initialModelId: String
) {
    private var persistedSettings = ModelCapabilityRegistry.defaultSettings(initialModelId)

    var thinkingLevel by mutableStateOf(persistedSettings.thinkingLevel)
    var maxOutputTokensText by mutableStateOf(persistedSettings.maxOutputTokens.toString())
    var temperatureText by mutableStateOf(persistedSettings.temperature?.toString().orEmpty())
    var topPText by mutableStateOf(persistedSettings.topP?.toString().orEmpty())
    var topKText by mutableStateOf(persistedSettings.topK?.toString().orEmpty())
    var systemInstructionText by mutableStateOf(persistedSettings.systemInstruction)
    var stopSequencesText by mutableStateOf(persistedSettings.stopSequences.joinToString("\n"))
    var seedText by mutableStateOf(persistedSettings.seed?.toString().orEmpty())
    var presencePenaltyText by mutableStateOf(persistedSettings.presencePenalty?.toString().orEmpty())
    var frequencyPenaltyText by mutableStateOf(persistedSettings.frequencyPenalty?.toString().orEmpty())
    var thinkingBudgetText by mutableStateOf(persistedSettings.thinkingBudget?.toString().orEmpty())
    var includeThoughts by mutableStateOf(persistedSettings.includeThoughts)
    var creativity by mutableStateOf(persistedSettings.creativity)
    var safetySettings by mutableStateOf(persistedSettings.safetySettings)
    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun load(modelId: String, settingsJson: String?) {
        persistedSettings = ModelSettingsCodec.decode(modelId, settingsJson)
        thinkingLevel = persistedSettings.thinkingLevel
        maxOutputTokensText = persistedSettings.maxOutputTokens.toString()
        temperatureText = persistedSettings.temperature?.toString().orEmpty()
        topPText = persistedSettings.topP?.toString().orEmpty()
        topKText = persistedSettings.topK?.toString().orEmpty()
        systemInstructionText = persistedSettings.systemInstruction
        stopSequencesText = persistedSettings.stopSequences.joinToString("\n")
        seedText = persistedSettings.seed?.toString().orEmpty()
        presencePenaltyText = persistedSettings.presencePenalty?.toString().orEmpty()
        frequencyPenaltyText = persistedSettings.frequencyPenalty?.toString().orEmpty()
        thinkingBudgetText = persistedSettings.thinkingBudget?.toString().orEmpty()
        includeThoughts = persistedSettings.includeThoughts
        creativity = persistedSettings.creativity
        safetySettings = persistedSettings.safetySettings
    }

    fun currentSettings(modelId: String): ModelGenerationSettings? {
        val capability = ModelCapabilityRegistry.require(modelId)
        val outputLimit = maxOutputTokensText.toIntOrNull() ?: return null
        return runCatching {
            ModelCapabilityRegistry.validate(
                modelId,
                ModelGenerationSettings(
                    thinkingLevel = if (capability.supportsThinking) thinkingLevel else "",
                    maxOutputTokens = outputLimit,
                    temperature = if (capability.supportsSampling) temperatureText.toDoubleOrNull() else null,
                    topP = if (capability.supportsSampling) topPText.toDoubleOrNull() else null,
                    topK = if (capability.supportsSampling) topKText.toIntOrNull() else null,
                    systemInstruction = if (capability.supportsSystemInstruction) systemInstructionText else "",
                    stopSequences = if (capability.supportsStopSequences) {
                        stopSequencesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    } else emptyList(),
                    seed = if (capability.supportsSeed) {
                        if (seedText.isBlank()) null else seedText.toIntOrNull() ?: -1
                    } else null,
                    presencePenalty = if (capability.supportsPenalties) {
                        if (presencePenaltyText.isBlank()) null else presencePenaltyText.toDoubleOrNull() ?: -3.0
                    } else null,
                    frequencyPenalty = if (capability.supportsPenalties) {
                        if (frequencyPenaltyText.isBlank()) null else frequencyPenaltyText.toDoubleOrNull() ?: -3.0
                    } else null,
                    thinkingBudget = if (capability.supportsThinkingBudget) {
                        if (thinkingBudgetText.isBlank()) null else thinkingBudgetText.toIntOrNull() ?: -1
                    } else null,
                    includeThoughts = capability.supportsIncludeThoughts && includeThoughts,
                    creativity = if (capability.supportsSampling) creativity else "balanced",
                    safetySettings = if (capability.supportsSafetySettings) safetySettings else emptyList()
                )
            )
        }.getOrNull()
    }

    suspend fun save(modelId: String, settings: ModelGenerationSettings) {
        errorMessage = null
        try {
            val preservedSettings = settings.copy(
                topP = persistedSettings.topP ?: settings.topP,
                topK = persistedSettings.topK ?: settings.topK,
                stopSequences = persistedSettings.stopSequences,
                seed = persistedSettings.seed,
                presencePenalty = persistedSettings.presencePenalty,
                frequencyPenalty = persistedSettings.frequencyPenalty,
                thinkingBudget = persistedSettings.thinkingBudget,
                includeThoughts = persistedSettings.includeThoughts
            )
            localData.saveModelSettings(modelId, ModelSettingsCodec.encode(preservedSettings))
            errorMessage = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorMessage = error.message?.takeIf { it.isNotBlank() } ?: "Unable to save model settings"
        }
    }
}

/** Owns selected chat-model state and persistence; model configuration stays in its own feature. */
internal class ModelSelectionFeatureController(
    private val preferences: SharedPreferences
) {
    var selectedModelId by mutableStateOf(
        preferences.getString(KEY_SELECTED_MODEL_ID, null)
            ?.takeIf { ModelCapabilityRegistry.find(it) != null }
            ?: ModelCapabilityRegistry.chatModels.first().id
    )
        private set

    fun select(modelId: String) {
        if (ModelCapabilityRegistry.find(modelId) == null) return
        selectedModelId = modelId
        preferences.edit().putString(KEY_SELECTED_MODEL_ID, modelId).apply()
    }

    private companion object {
        const val KEY_SELECTED_MODEL_ID = "selected_model_id"
    }
}
