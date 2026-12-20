package com.ahmedbadr.myai

import com.ahmedbadr.myai.gemini.ApiPoolAccountSnapshot
import com.ahmedbadr.myai.gemini.ApiPoolAccountStatus
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoolHealthUiStateTest {
    @Test
    fun formatCooldownRemainingRoundsUpAcrossUnits() {
        assertEquals("0s", formatCooldownRemaining(0L))
        assertEquals("0s", formatCooldownRemaining(-1L))
        assertEquals("2s", formatCooldownRemaining(1_500L))
        assertEquals("42s", formatCooldownRemaining(42_000L))
        assertEquals("1m", formatCooldownRemaining(60_000L))
        assertEquals("1m 30s", formatCooldownRemaining(90_000L))
        assertEquals("1h", formatCooldownRemaining(3_600_000L))
        assertEquals("1h 1m", formatCooldownRemaining(3_660_000L))
    }

    @Test
    fun formatPoolStatusLabelUsesEnglishLabelsCountdownsAndHttpCodes() {
        val now = 1_000_000L
        fun health(
            state: ApiPoolAccountStatus,
            lastHttpStatus: Int = 0,
            blockedUntil: Long = 0L
        ) = ApiPoolAccountSnapshot(
            status = "ignored localized status",
            successes = 0,
            failures = 0,
            lastHttpStatus = lastHttpStatus,
            blockedUntil = blockedUntil,
            state = state
        )

        assertEquals("Ready", formatPoolStatusLabel(health(ApiPoolAccountStatus.READY), now))
        assertEquals(
            "Invalid key · HTTP 401 · 42s left",
            formatPoolStatusLabel(health(ApiPoolAccountStatus.INVALID_KEY, 401, now + 42_000L), now)
        )
        assertEquals(
            "Rate limited · 42s left · HTTP 429",
            formatPoolStatusLabel(health(ApiPoolAccountStatus.RATE_LIMITED, 429, now + 42_000L), now)
        )
        assertEquals(
            "Daily quota reached · 42s left",
            formatPoolStatusLabel(health(ApiPoolAccountStatus.DAILY_QUOTA_EXCEEDED, 429, now + 42_000L), now)
        )
        assertEquals(
            "Cooling down · 42s left · HTTP 503",
            formatPoolStatusLabel(health(ApiPoolAccountStatus.COOLING_DOWN, 503, now + 42_000L), now)
        )
        assertFalse(formatPoolStatusLabel(health(ApiPoolAccountStatus.READY), now).any { it.code > 127 })
    }

    @Test
    fun aggregatePoolUsageSumsAccountsAndTracksReadyAndTokenData() {
        val snapshots = listOf(
            ApiPoolAccountSnapshot(
                status = "Ready", successes = 3, failures = 0, lastHttpStatus = 200,
                blockedUntil = 0L, state = ApiPoolAccountStatus.READY
            ) to ModelUsageSnapshot(
                requestsLastMinute = 4, requestsToday = 20,
                tokensLastMinute = 400L, tokensToday = 2_000L, hasTokenUsageData = true
            ),
            ApiPoolAccountSnapshot(
                status = "Cooling down", successes = 1, failures = 2, lastHttpStatus = 429,
                blockedUntil = 9_000L, state = ApiPoolAccountStatus.RATE_LIMITED
            ) to ModelUsageSnapshot(
                requestsLastMinute = 6, requestsToday = 30,
                tokensLastMinute = 600L, tokensToday = 3_000L, hasTokenUsageData = false
            ),
            ApiPoolAccountSnapshot(
                status = "Ready", successes = 8, failures = 1, lastHttpStatus = 200,
                blockedUntil = 0L, state = ApiPoolAccountStatus.READY
            ) to ModelUsageSnapshot(
                requestsLastMinute = 2, requestsToday = 10,
                tokensLastMinute = 200L, tokensToday = 1_000L, hasTokenUsageData = false
            )
        )

        val summary = aggregatePoolUsage(snapshots)

        assertEquals(3, summary.accountCount)
        assertEquals(2, summary.readyAccountCount)
        assertEquals(60, summary.requestsTodayTotal)
        assertEquals(12, summary.requestsLastMinuteTotal)
        assertEquals(6_000L, summary.tokensTodayTotal)
        assertEquals(1_200L, summary.tokensLastMinuteTotal)
        assertTrue(summary.hasTokenUsageData)
        assertFalse(aggregatePoolUsage(snapshots.drop(1)).hasTokenUsageData)
    }
}
