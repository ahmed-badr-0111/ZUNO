package com.ahmedbadr.myai.gemini

import android.content.Context
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Local request scheduler for independently configured Google API projects.
 *
 * This is a client-side rotation aid, not a quota bypass: Google may enforce
 * service-, organization-, or account-wide limits across otherwise separate
 * projects. Retry-After is always respected.
 */
data class ApiPoolAccountSnapshot(
    val status: String,
    val successes: Int,
    val failures: Int,
    val lastHttpStatus: Int,
    val blockedUntil: Long
)

class SmartApiPool(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "smart_api_pool", Context.MODE_PRIVATE
    )

    val isEnabled: Boolean
        get() = synchronized(SharedPreferencesMutationLocks.smartApiPool) { preferences.getBoolean(KEY_ENABLED, true) }

    fun setEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

        fun candidates(
        accounts: List<ApiAccountEntity>,
        modelId: String,
        preferredAccountId: String?
    ): List<ApiAccountEntity> {
        synchronized(SharedPreferencesMutationLocks.smartApiPool) {
            synchronized(SharedPreferencesMutationLocks.smartApiPool) {
                        if (accounts.isEmpty()) return emptyList()
                                if (!isEnabled) {
                                    return accounts.firstOrNull { it.id == preferredAccountId }?.let(::listOf)
                                        ?: accounts.firstOrNull { it.isDefault }?.let(::listOf)
                                        ?: listOf(accounts.first())
                                }
                        
                                val now = System.currentTimeMillis()
                                val usable = accounts.filter { account ->
                                    val accountState = readState(account.id, ACCOUNT_SCOPE)
                                    val modelState = readState(account.id, modelId)
                                    accountState.optLong("blockedUntil", 0L) <= now &&
                                        modelState.optLong("blockedUntil", 0L) <= now
                                }
                                val eligible = usable
                                if (eligible.isEmpty()) return emptyList()
                                val lastId = preferences.getString(cursorKey(), null)
                                val start = eligible.indexOfFirst { it.id == lastId }.let { if (it < 0) 0 else (it + 1) % eligible.size }
                                return (eligible.drop(start) + eligible.take(start))
                    }
        }
    }

        fun recordAttempt(accountId: String, modelId: String) {
        val key = cursorKey()
        preferences.edit().putString(key, accountId).apply()
    }

        fun recordSuccess(accountId: String, modelId: String) {
        val state = readState(accountId, modelId)
        state.put("blockedUntil", 0L)
        state.put("lastStatus", 200)
        state.put("successes", state.optInt("successes", 0) + 1)
        state.put("lastSuccessAt", System.currentTimeMillis())
        preferences.edit().putString(stateKey(accountId, modelId), state.toString()).apply()
    }

        fun recordFailure(
        accountId: String,
        modelId: String,
        httpStatus: Int,
        retryAfterSeconds: Long? = null
    ) {
        val now = System.currentTimeMillis()
        val scope = if (httpStatus == 401) ACCOUNT_SCOPE else modelId
        val state = readState(accountId, scope)
        val blockedUntil = apiPoolBlockedUntil(httpStatus, now, retryAfterSeconds)
        if (blockedUntil > 0L) {
            state.put("blockedUntil", blockedUntil)
        }
        state.put("lastStatus", httpStatus)
        state.put("failures", state.optInt("failures", 0) + 1)
        state.put("lastFailureAt", now)
        preferences.edit().putString(stateKey(accountId, scope), state.toString()).apply()
    }

    /**
     * A newly stored credential makes only the account-wide HTTP 401 lock stale.
     * Model-specific cooldowns (including HTTP 429) and counters are preserved.
     */
        fun clearInvalidApiKeyBlock(accountId: String): Boolean {
        synchronized(SharedPreferencesMutationLocks.smartApiPool) {
            synchronized(SharedPreferencesMutationLocks.smartApiPool) {
                        synchronized(SharedPreferencesMutationLocks.smartApiPool) {
                                    synchronized(SharedPreferencesMutationLocks.smartApiPool) {
                                                val state = readState(accountId, ACCOUNT_SCOPE)
                                                        if (!shouldClearInvalidApiKeyBlock(state.optInt("lastStatus"))) return false
                                                        state.remove("blockedUntil")
                                                        state.put("lastStatus", 0)
                                                        state.put("credentialUpdatedAt", System.currentTimeMillis())
                                                        return preferences.edit()
                                                            .putString(stateKey(accountId, ACCOUNT_SCOPE), state.toString())
                                                            .commit()
                                            }
                                }
                    }
        }
    }

    fun status(accountId: String, modelId: String): String {
        synchronized(SharedPreferencesMutationLocks.smartApiPool) {
            val accountState = readState(accountId, ACCOUNT_SCOPE)
                    val modelState = readState(accountId, modelId)
                    val now = System.currentTimeMillis()
                    val accountUntil = accountState.optLong("blockedUntil", 0L)
                    val modelUntil = modelState.optLong("blockedUntil", 0L)
                    return when {
                        accountUntil > now -> "مفتاح غير صالح"
                        modelUntil > now && modelState.optInt("lastStatus") == 429 -> "انتظار الحصة"
                        modelUntil > now -> "تهدئة مؤقتة"
                        else -> "جاهز للمحاولة"
                    }
        }
    }

    fun snapshot(accountId: String, modelId: String): ApiPoolAccountSnapshot {
        synchronized(SharedPreferencesMutationLocks.smartApiPool) {
            val accountState = readState(accountId, ACCOUNT_SCOPE)
                    val modelState = readState(accountId, modelId)
                    val accountBlocked = accountState.optLong("blockedUntil", 0L)
                    val modelBlocked = modelState.optLong("blockedUntil", 0L)
                    return ApiPoolAccountSnapshot(
                        status = status(accountId, modelId),
                        successes = modelState.optInt("successes", 0),
                        failures = modelState.optInt("failures", 0) + accountState.optInt("failures", 0),
                        lastHttpStatus = if (accountBlocked > modelBlocked) accountState.optInt("lastStatus")
                            else modelState.optInt("lastStatus"),
                        blockedUntil = maxOf(accountBlocked, modelBlocked)
                    )
        }
    }

    fun blockedUntil(accountId: String, modelId: String): Long = synchronized(SharedPreferencesMutationLocks.smartApiPool) {
        maxOf(
            readState(accountId, ACCOUNT_SCOPE).optLong("blockedUntil", 0L),
            readState(accountId, modelId).optLong("blockedUntil", 0L)
        )
    }

    private fun readState(accountId: String, scope: String): JSONObject {
        val state = runCatching {
            JSONObject(preferences.getString(stateKey(accountId, scope), null).orEmpty())
        }.getOrDefault(JSONObject())
        if (scope == ACCOUNT_SCOPE) {
            val migratedUntil = migrateLegacy401BlockUntil(
                lastStatus = state.optInt("lastStatus"),
                blockedUntil = state.optLong("blockedUntil", 0L),
                lastFailureAt = state.optLong("lastFailureAt", 0L),
                nowMillis = System.currentTimeMillis()
            )
            if (migratedUntil != null) {
                state.put("blockedUntil", migratedUntil)
                preferences.edit().putString(stateKey(accountId, scope), state.toString()).apply()
            }
        }
        return state
    }

    private fun stateKey(accountId: String, scope: String) = "state_${accountId}_${scope}"
    private fun cursorKey() = "cursor_global"

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val ACCOUNT_SCOPE = "_account"
    }
}

internal fun parseRetryAfterSeconds(header: String?): Long? {
    val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    value.toLongOrNull()?.let { return it.coerceAtLeast(1L) }
    val retryAt = runCatching {
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("GMT")
        }.parse(value)?.time
    }.getOrNull() ?: return null
    return ((retryAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(1L)
}
