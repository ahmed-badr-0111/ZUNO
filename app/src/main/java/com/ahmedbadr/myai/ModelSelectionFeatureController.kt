package com.ahmedbadr.myai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.gemini.ModelCapabilityRegistry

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
