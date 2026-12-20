package com.ahmedbadr.myai.gemini

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

internal data class ParsedGeminiApiError(
    val reason: String? = null,
    val service: String? = null,
    val retryDelaySeconds: Long? = null,
    val isDailyQuotaExceeded: Boolean = false
)

internal fun parseRetryDelaySeconds(retryDelay: String?): Long? {
    val value = retryDelay?.trim()?.takeIf { it.endsWith("s", ignoreCase = false) } ?: return null
    val seconds = value.dropLast(1).toDoubleOrNull() ?: return null
    if (!seconds.isFinite() || seconds <= 0.0) return null
    return ceil(seconds).toLong().coerceAtLeast(1L)
}

internal fun parseGeminiApiError(responseText: String): ParsedGeminiApiError {
    val details = runCatching {
        JSONObject(responseText).optJSONObject("error")?.optJSONArray("details") ?: JSONArray()
    }.getOrDefault(JSONArray())

    var reason: String? = null
    var service: String? = null
    var retryDelaySeconds: Long? = null
    var dailyQuotaExceeded = false

    for (index in 0 until details.length()) {
        val detail = details.optJSONObject(index) ?: continue

        if (reason == null) {
            val candidateReason = detail.optString("reason").takeIf { it.isNotBlank() }
            val candidateService = detail.optJSONObject("metadata")
                ?.optString("service")?.takeIf { it.isNotBlank() }
            if (candidateReason != null && candidateService != null) {
                reason = candidateReason
                service = candidateService
            }
        }

        if (retryDelaySeconds == null) {
            retryDelaySeconds = parseRetryDelaySeconds(
                detail.optString("retryDelay").takeIf { it.isNotBlank() }
            )
        }

        if (!dailyQuotaExceeded) {
            val violations = detail.optJSONArray("violations") ?: continue
            dailyQuotaExceeded = (0 until violations.length()).any { violationIndex ->
                val violation = violations.optJSONObject(violationIndex) ?: return@any false
                listOf("quotaId", "quotaMetric").any { key ->
                    val value = violation.optString(key).lowercase()
                    value.contains("perday") || value.contains("per_day") || value.contains("daily")
                }
            }
        }
    }

    return ParsedGeminiApiError(reason, service, retryDelaySeconds, dailyQuotaExceeded)
}

internal fun isInvalidApiKeyError(
    httpStatus: Int,
    errorReason: String?,
    errorService: String?
): Boolean = httpStatus == 401 ||
    (httpStatus == 400 && errorReason == "API_KEY_INVALID" &&
        errorService == "generativelanguage.googleapis.com")

internal fun isSafeGeminiFailover(
    httpStatus: Int,
    errorReason: String?,
    errorService: String?
): Boolean = httpStatus in setOf(401, 403, 429, 500, 502, 503, 504) ||
    isInvalidApiKeyError(httpStatus, errorReason, errorService)
