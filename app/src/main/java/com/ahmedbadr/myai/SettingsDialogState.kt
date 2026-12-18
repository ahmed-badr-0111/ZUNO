package com.ahmedbadr.myai

internal data class SettingsDialogState(
    val isVisible: Boolean = false,
    val errorMessage: String? = null
) {
    fun open(): SettingsDialogState = copy(isVisible = true, errorMessage = null)

    fun dismiss(): SettingsDialogState = copy(isVisible = false, errorMessage = null)

    fun failed(message: String?, fallback: String): SettingsDialogState =
        copy(
            isVisible = true,
            errorMessage = message?.takeIf { it.isNotBlank() } ?: fallback
        )

    fun succeeded(): SettingsDialogState = copy(isVisible = false, errorMessage = null)
}
