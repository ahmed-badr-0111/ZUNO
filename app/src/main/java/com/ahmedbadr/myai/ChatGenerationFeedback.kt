package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun InterruptedResponseNotice(
    visible: Boolean,
    canRetry: Boolean,
    onRetry: () -> Unit
) {
    if (visible) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Response interrupted", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "The last reply was not completed. Retry the saved message without duplicating it.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(enabled = canRetry, onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

@Composable
internal fun ChatGenerationFeedback(
    showRetryActions: Boolean,
    hasPartialResponse: Boolean,
    partialSaved: Boolean,
    ttsError: String?,
    generationErrorText: String?,
    errorText: String?,
    onSavePartial: () -> Unit,
    onRetry: () -> Unit
) {
    ttsError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

    if (showRetryActions) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasPartialResponse && !partialSaved) {
                OutlinedButton(onClick = onSavePartial) { Text("Save partial") }
            }
            Button(onClick = onRetry) { Text("Retry") }
        }
    }

    generationErrorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
