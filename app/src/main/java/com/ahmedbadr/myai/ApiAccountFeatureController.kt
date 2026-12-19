package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient
import com.ahmedbadr.myai.gemini.GeminiLiveTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiLiveVoiceClient
import com.ahmedbadr.myai.gemini.GeminiTranscriptionClient
import com.ahmedbadr.myai.gemini.GeminiTtsClient
import com.ahmedbadr.myai.gemini.ModelCapability
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Consolidated from ApiAccountFeatureController.kt
/**
 * Owns API-account dialog state and account lifecycle operations.
 * Account selection remains in MyAiApp because it is shared by chat and media features.
 */
internal class ApiAccountFeatureController(
    private val accountRepository: SecureApiAccountRepository,
    private val smartApiPool: SmartApiPool,
    private val usageTracker: ModelUsageTracker
) {
    var addDialogState by mutableStateOf(SettingsDialogState())
        private set
    var updateDialogState by mutableStateOf(SettingsDialogState())
        private set
    var updateAccountId by mutableStateOf<String?>(null)
        private set
    var accountToDelete by mutableStateOf<ApiAccountEntity?>(null)
        private set
    var deleteError by mutableStateOf<String?>(null)
        private set
    var isDeleting by mutableStateOf(false)
        private set

    fun openAddDialog() {
        addDialogState = addDialogState.open()
    }

    fun dismissAddDialog() {
        addDialogState = addDialogState.dismiss()
    }

    fun addAccount(
        accountLabel: String,
        projectLabel: String,
        apiKey: String,
        accounts: List<ApiAccountEntity>,
        scope: CoroutineScope,
        onSuccess: () -> Unit
    ) {
        addDialogState = addDialogState.copy(errorMessage = null)
        scope.launch {
            try {
                accountRepository.addAccount(
                    accountLabel = accountLabel,
                    projectLabel = projectLabel,
                    apiKey = apiKey.toCharArray(),
                    makeDefault = accounts.isEmpty()
                )
                addDialogState = addDialogState.succeeded()
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                addDialogState = addDialogState.failed(error.message, "Unable to save the account")
            }
        }
    }

    fun openUpdateDialog(accountId: String?) {
        if (accountId == null) return
        updateAccountId = accountId
        updateDialogState = updateDialogState.open()
    }

    fun dismissUpdateDialog() {
        updateDialogState = updateDialogState.dismiss()
        updateAccountId = null
    }

    fun updateApiKey(
        apiKey: String,
        scope: CoroutineScope,
        onSuccess: () -> Unit
    ) {
        val targetAccountId = updateAccountId ?: return
        updateDialogState = updateDialogState.copy(errorMessage = null)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    accountRepository.updateApiKey(targetAccountId, apiKey.toCharArray())
                    smartApiPool.clearInvalidApiKeyBlock(targetAccountId)
                }
                updateDialogState = updateDialogState.succeeded()
                updateAccountId = null
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                updateDialogState = updateDialogState.failed(
                    error.message, "Unable to update the API key"
                )
            }
        }
    }

    fun requestDelete(account: ApiAccountEntity?) {
        accountToDelete = account
        deleteError = null
    }

    fun dismissDelete() {
        if (isDeleting) return
        accountToDelete = null
        deleteError = null
    }

    fun confirmDelete(
        accounts: List<ApiAccountEntity>,
        selectedAccountId: String?,
        scope: CoroutineScope,
        onSelectedAccountChange: (String?) -> Unit
    ) {
        val targetAccount = accountToDelete ?: return
        if (isDeleting) return
        isDeleting = true
        deleteError = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    accountRepository.deleteAccount(targetAccount.id)
                }
                smartApiPool.clearAccountState(targetAccount.id)
                usageTracker.clearAccount(targetAccount.id)
                if (selectedAccountId == targetAccount.id) {
                    val remaining = accounts.filterNot { it.id == targetAccount.id }
                    onSelectedAccountChange(
                        remaining.firstOrNull { it.isDefault }?.id ?: remaining.firstOrNull()?.id
                    )
                }
                if (updateAccountId == targetAccount.id) dismissUpdateDialog()
                accountToDelete = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                deleteError = error.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to delete the API account"
            } finally {
                isDeleting = false
            }
        }
    }
}

@Composable
internal fun DeleteApiAccountDialog(
    account: ApiAccountEntity,
    errorMessage: String?,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete API account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Delete ${account.accountLabel} · ${account.projectLabel}? " +
                        "Its encrypted API key, pool health, and local usage history will be removed. " +
                        "Your conversations and messages will not be deleted."
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isDeleting,
                onClick = onConfirm
            ) { Text(if (isDeleting) "Deleting…" else "Delete account") }
        },
        dismissButton = {
            TextButton(
                enabled = !isDeleting,
                onClick = onDismiss
            ) { Text("Cancel") }
        }
    )
}

// Consolidated from ApiPoolHealthPanel.kt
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
