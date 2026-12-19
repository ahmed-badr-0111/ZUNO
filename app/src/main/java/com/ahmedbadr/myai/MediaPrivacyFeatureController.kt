package com.ahmedbadr.myai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.repository.SecureApiAccountRepository
import com.ahmedbadr.myai.gemini.GeminiApiException
import com.ahmedbadr.myai.gemini.GeminiTranscriptionException
import com.ahmedbadr.myai.gemini.GeminiTtsException
import com.ahmedbadr.myai.gemini.ModelUsageTracker
import com.ahmedbadr.myai.gemini.SmartApiPool
import com.ahmedbadr.myai.gemini.isRecoverableApiKeyReadFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

/**
 * Coordinates the complete media privacy-consent flow across image sending,
 * recorded audio, live audio sessions, and text-to-speech.
 *
 * Feature-specific controllers still own their request/session state; this
 * controller owns consent decisions, dialog dismissal, and pooled API execution.
 */
internal class MediaPrivacyFeatureController(
    private val consent: PrivacyConsentFeatureController,
    private val smartApiPool: SmartApiPool,
    private val accountRepository: SecureApiAccountRepository,
    private val usageTracker: ModelUsageTracker
) {
    var showImagePrivacyDialog by mutableStateOf(false)
        private set

    val suppressNotices: Boolean
        get() = consent.suppressNotices

    val dontShowAgainChecked: Boolean
        get() = consent.dontShowAgainChecked

    fun setDontShowAgainChecked(checked: Boolean) {
        consent.setDontShowAgainChecked(checked)
    }

    private fun saveChoice() {
        consent.saveChoice()
    }

    fun requestImagePrivacyDialog() {
        showImagePrivacyDialog = true
    }

    fun dismissImagePrivacyDialog() {
        showImagePrivacyDialog = false
        consent.resetCheckbox()
    }

    fun confirmImagePrivacy(onConfirmed: () -> Unit) {
        saveChoice()
        showImagePrivacyDialog = false
        onConfirmed()
    }

    fun confirmAudioTranscriptionPrivacy(
        audioFeature: AudioFeatureController,
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        scope: CoroutineScope
    ) {
        audioFeature.confirmTranscription(
            accountId = accountId,
            scope = scope,
            savePrivacyNoticeChoice = ::saveChoice,
            runPooledRequest = { modelId, request ->
                runPooledApiRequest(accounts, accountId, modelId, request).first
            }
        )
    }

    fun confirmAudioAnalysisPrivacy(
        audioFeature: AudioFeatureController,
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        instruction: String,
        scope: CoroutineScope
    ) {
        audioFeature.confirmAnalysis(
            accountId = accountId,
            instruction = instruction,
            scope = scope,
            savePrivacyNoticeChoice = ::saveChoice,
            runPooledRequest = { modelId, request ->
                runPooledApiRequest(accounts, accountId, modelId, request).first
            }
        )
    }

    fun confirmLiveVoicePrivacy(
        feature: LiveVoiceFeatureController,
        hasMicrophonePermission: Boolean,
        requestMicrophonePermission: () -> Unit
    ) {
        feature.confirmPrivacy(
            savePrivacyNoticeChoice = ::saveChoice,
            hasMicrophonePermission = hasMicrophonePermission,
            requestMicrophonePermission = requestMicrophonePermission
        )
    }

    fun confirmLiveTranscriptionPrivacy(
        feature: LiveTranscriptionFeatureController,
        requestMicrophonePermission: () -> Unit
    ) {
        feature.confirmPrivacy(
            savePrivacyNoticeChoice = ::saveChoice,
            requestMicrophonePermission = requestMicrophonePermission
        )
    }

    fun confirmTtsPrivacy(
        feature: TtsFeatureController,
        accountId: String?,
        accounts: List<ApiAccountEntity>,
        scope: CoroutineScope
    ) {
        feature.confirmPrivacy(
            accountId = accountId,
            scope = scope,
            savePrivacyNoticeChoice = ::saveChoice,
            runPooledRequest = { preferredAccountId, modelId, request ->
                runPooledApiRequest(accounts, preferredAccountId, modelId, request).first
            }
        )
    }

    fun dismissAudioTranscriptionPrivacy(feature: AudioFeatureController) {
        feature.showTranscriptionPrivacyDialog = false
        consent.resetCheckbox()
    }

    fun dismissAudioAnalysisPrivacy(feature: AudioFeatureController) {
        feature.showAnalysisPrivacyDialog = false
        consent.resetCheckbox()
    }

    fun dismissLiveVoicePrivacy(feature: LiveVoiceFeatureController) {
        feature.dismissPrivacyDialog()
        consent.resetCheckbox()
    }

    fun dismissLiveTranscriptionPrivacy(feature: LiveTranscriptionFeatureController) {
        feature.dismissPrivacyDialog()
        consent.resetCheckbox()
    }

    fun dismissTtsPrivacy(feature: TtsFeatureController) {
        feature.dismissPrivacyDialog()
        consent.resetCheckbox()
    }

    private suspend fun <T> runPooledApiRequest(
        accounts: List<ApiAccountEntity>,
        preferredAccountId: String?,
        modelId: String,
        request: suspend (ByteArray, () -> Unit) -> T
    ): Pair<T, String> {
        val candidates = smartApiPool.candidates(accounts, modelId, preferredAccountId)
        if (candidates.isEmpty()) {
            throw IllegalStateException(
                "All API accounts are cooling down or unavailable for $modelId. Please wait and try again."
            )
        }
        var lastError: Exception? = null
        for (account in candidates) {
            val apiKey = try {
                accountRepository.readApiKey(account.id)
            } catch (error: Exception) {
                if (!isRecoverableApiKeyReadFailure(error)) throw error
                lastError = error
                continue
            }
            var requestRecorded = false
            val onRequest = {
                if (!requestRecorded) {
                    usageTracker.recordRequest(account.id, modelId)
                    requestRecorded = true
                }
            }
            try {
                smartApiPool.recordAttempt(account.id, modelId)
                val result = request(apiKey, onRequest)
                smartApiPool.recordSuccess(account.id, modelId)
                return result to account.id
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val status = when (error) {
                    is GeminiTranscriptionException -> error.httpStatus
                    is GeminiTtsException -> error.httpStatus
                    is GeminiApiException -> error.httpStatus
                    else -> null
                }
                val retryAfter = when (error) {
                    is GeminiTranscriptionException -> error.retryAfterSeconds
                    is GeminiTtsException -> error.retryAfterSeconds
                    is GeminiApiException -> error.retryAfterSeconds
                    else -> null
                }
                if (status == null) throw error
                smartApiPool.recordFailure(account.id, modelId, status, retryAfter)
                if (status !in setOf(401, 403, 429, 500, 502, 503, 504)) throw error
                lastError = error
            } finally {
                apiKey.fill(0)
            }
        }
        throw (lastError ?: IllegalStateException("No eligible API account is available."))
    }
}
