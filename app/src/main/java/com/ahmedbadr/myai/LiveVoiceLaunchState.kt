package com.ahmedbadr.myai

/**
 * UI state to discard when Live Voice cannot proceed to session startup.
 * This does not represent or stop an already-started voice session.
 */
data class LiveVoiceLaunchState(
    val isConnecting: Boolean,
    val conversationId: String?
) {
    fun afterForegroundExit(): LiveVoiceLaunchState =
        copy(isConnecting = false, conversationId = null)
}
