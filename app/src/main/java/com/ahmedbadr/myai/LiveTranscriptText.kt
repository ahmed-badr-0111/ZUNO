package com.ahmedbadr.myai

internal fun appendLiveTranscript(current: String, next: String): String {
    if (next.isBlank()) return current
    return if (current.isBlank()) next else "$current\n$next"
}
