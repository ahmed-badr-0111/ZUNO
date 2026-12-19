package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiLiveTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiTtsClient
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool

@Composable
internal fun ApiPoolHealthPanel(
    accounts: List<ApiAccountEntity>,
    capability: ModelCapability,
    smartApiPool: SmartApiPool,
    usageTracker: ModelUsageTracker
) {
    val monitoredModels = listOf(
        "Chat · ${capability.displayName}" to capability.id,
        "Audio transcription" to GeminiTranscriptionClient.MODEL_ID,
        "Audio analysis" to GeminiAudioUnderstandingClient.MODEL_ID,
        "Live transcription" to GeminiLiveTranscriptionClient.MODEL_ID,
        "Live voice" to GeminiLiveVoiceClient.MODEL_ID,
        "Text to speech" to GeminiTtsClient.MODEL_ID
    ).distinctBy { it.second }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("API Pool Health", style = MaterialTheme.typography.titleMedium)
            Text(
                "Status and local request counts are tracked separately for each account and model.",
                style = MaterialTheme.typography.bodySmall
            )
            accounts.forEach { account ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${account.accountLabel} · ${account.projectLabel}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    monitoredModels.forEach { (modelLabel, modelId) ->
                        val health = smartApiPool.snapshot(account.id, modelId)
                        val usage = usageTracker.snapshot(account.id, modelId)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(modelLabel, style = MaterialTheme.typography.bodySmall)
                                Text(health.status, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                "Requests today: ${usage.requestsToday} · Last minute: ${usage.requestsLastMinute} · Success: ${health.successes} · Failures: ${health.failures}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
