package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelUsageSnapshot
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun ModelUsagePanel(
    capability: ModelCapability,
    snapshot: ModelUsageSnapshot?,
    hasAccount: Boolean,
    selectedAccountLabel: String? = null,
    smartApiPoolEnabled: Boolean = false,
    poolSummary: PoolAggregateUsageSummary? = null
) {
    val number = NumberFormat.getIntegerInstance(Locale.US)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Usage for this model", style = MaterialTheme.typography.titleSmall)
            if (hasAccount && !selectedAccountLabel.isNullOrBlank()) {
                Text(
                    "Selected account: $selectedAccountLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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

            if (smartApiPoolEnabled && poolSummary != null && poolSummary.accountCount > 1) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    "Smart API Pool total (${poolSummary.readyAccountCount}/${poolSummary.accountCount} ready)",
                    style = MaterialTheme.typography.titleSmall
                )
                val combinedRequestsToday = capability.requestsPerDay?.let { dailyLimit ->
                    "${number.format(poolSummary.requestsTodayTotal)} / ~${number.format(dailyLimit.toLong() * poolSummary.accountCount)} across ${poolSummary.accountCount} accounts"
                } ?: number.format(poolSummary.requestsTodayTotal)
                UsageLine(
                    label = "Combined requests today",
                    value = combinedRequestsToday
                )
                UsageLine(
                    label = "Combined requests in the last 60 seconds",
                    value = number.format(poolSummary.requestsLastMinuteTotal)
                )
                if (poolSummary.hasTokenUsageData) {
                    UsageLine(
                        label = "Combined tokens today",
                        value = number.format(poolSummary.tokensTodayTotal)
                    )
                }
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
