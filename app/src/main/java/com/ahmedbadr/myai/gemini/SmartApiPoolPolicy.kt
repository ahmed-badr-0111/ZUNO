package com.ahmedbadr.myai.gemini

internal const val INVALID_API_KEY_COOLDOWN_MILLIS = 24L * 60L * 60L * 1000L

internal fun apiPoolBlockedUntil(
    httpStatus: Int,
    nowMillis: Long,
    retryAfterSeconds: Long? = null
): Long {
    val cooldownSeconds = when (httpStatus) {
        401 -> 24L * 60L * 60L
        403 -> 30L * 60L
        429 -> (retryAfterSeconds ?: 60L).coerceIn(1L, 24L * 60L * 60L)
        500, 502, 503, 504 -> 30L
        else -> 0L
    }
    return if (cooldownSeconds > 0L) nowMillis + cooldownSeconds * 1000L else 0L
}

internal fun shouldClearInvalidApiKeyBlock(lastStatus: Int): Boolean =
    lastStatus == 401

internal fun migrateLegacy401BlockUntil(
    lastStatus: Int,
    blockedUntil: Long,
    lastFailureAt: Long,
    nowMillis: Long
): Long? {
    if (lastStatus != 401 || blockedUntil != Long.MAX_VALUE) return null
    val failureTime = lastFailureAt.takeIf { it > 0L } ?: nowMillis
    return failureTime + INVALID_API_KEY_COOLDOWN_MILLIS
}
