package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
