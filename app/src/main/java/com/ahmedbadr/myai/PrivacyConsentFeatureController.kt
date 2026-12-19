package com.ahmedbadr.myai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Owns the persisted privacy-notice preference and the transient "don't show again" choice. */
internal class PrivacyConsentFeatureController(
    private val preferences: SharedPreferences
) {
    private var preference by mutableStateOf(
        PrivacyNoticePreferenceState(
            suppressNotices = preferences.getBoolean(PrivacyNoticePreferenceState.KEY, false)
        )
    )

    private var dontShowAgainCheckedState by mutableStateOf(false)

    val dontShowAgainChecked: Boolean
        get() = dontShowAgainCheckedState

    val suppressNotices: Boolean
        get() = preference.suppressNotices

    fun setDontShowAgainChecked(checked: Boolean) {
        dontShowAgainCheckedState = checked
    }

    fun saveChoice() {
        if (dontShowAgainChecked) {
            preference = preference.onContinue(dontShowAgain = true)
            preferences.edit().putBoolean(PrivacyNoticePreferenceState.KEY, true).apply()
        }
        resetCheckbox()
    }

    fun resetCheckbox() {
        dontShowAgainCheckedState = false
    }
}


/**
 * User's global choice for whether privacy disclosures should be shown.
 *
 * The choice changes only after the user confirms a disclosure with
 * "Don't show privacy notices again" checked. Dismissing a disclosure
 * never changes this preference.
 */
internal data class PrivacyNoticePreferenceState(
    val suppressNotices: Boolean = false
) {
    fun onContinue(dontShowAgain: Boolean): PrivacyNoticePreferenceState =
        if (dontShowAgain) copy(suppressNotices = true) else this

    companion object {
        const val KEY = "suppress_privacy_notices"
    }
}
