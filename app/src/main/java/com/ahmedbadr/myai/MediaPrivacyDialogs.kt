package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.gemini.GeminiAudioUnderstandingClient

@Composable
internal fun MediaPrivacyDialogs(
    showImagePrivacyDialog: Boolean,
    showAudioPrivacyDialog: Boolean,
    showAudioAnalysisPrivacyDialog: Boolean,
    showLiveVoicePrivacyDialog: Boolean,
    showLiveTranscriptionPrivacyDialog: Boolean,
    showTtsPrivacyDialog: Boolean,
    dontShowAgainChecked: Boolean,
    onDontShowAgainCheckedChange: (Boolean) -> Unit,
    onDismissImage: () -> Unit,
    onDismissAudio: () -> Unit,
    onDismissAudioAnalysis: () -> Unit,
    onDismissLiveVoice: () -> Unit,
    onDismissLiveTranscription: () -> Unit,
    onDismissTts: () -> Unit,
    onConfirmImage: () -> Unit,
    onConfirmAudio: () -> Unit,
    onConfirmAudioAnalysis: () -> Unit,
    onConfirmLiveVoice: () -> Unit,
    onConfirmLiveTranscription: () -> Unit,
    onConfirmTts: () -> Unit
) {
    if (showImagePrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissImage,
            title = { Text("Send images to Google Gemini?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected images and your message will be sent to Google Gemini for analysis. On the Free Tier, Google may use submitted content to improve its products. ZUNO keeps local copies in its private app storage for this conversation. Images are removed when you remove them or delete the conversation. Continue only if you are comfortable sharing these images with Google.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmImage) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissImage) { Text("Cancel") } }
        )
    }

    if (showAudioPrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissAudio,
            title = { Text("Upload audio to Google?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected audio will be uploaded to Google Gemini for transcription. On the Free Tier, Google may use submitted content to improve its products. Google stores Files API uploads for up to 48 hours; ZUNO requests deletion immediately after transcription. Continue only if you are comfortable sharing this recording.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmAudio) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissAudio) { Text("Cancel") } }
        )
    }

    if (showAudioAnalysisPrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissAudioAnalysis,
            title = { Text("Upload audio for AI analysis?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(GeminiAudioUnderstandingClient.audioAnalysisPrivacyDisclosure(GeminiAudioUnderstandingClient.MODEL_ID))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmAudioAnalysis) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissAudioAnalysis) { Text("Cancel") } }
        )
    }

    if (showLiveVoicePrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissLiveVoice,
            containerColor = Color(0xFF080B12),
            titleContentColor = Color(0xFFEAF2FF),
            textContentColor = Color(0xFFB9CBE0),
            iconContentColor = Color(0xFF38B6FF),
            shape = RoundedCornerShape(24.dp),
            title = { Text("Start live voice conversation?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZUNO will stream microphone audio to Google Gemini 3.8 Live and play Gemini's spoken replies. On the Free Tier, Google may use submitted content to improve its products. ZUNO does not save raw audio; only finalized speech transcripts are added to the selected chat. Existing messages in this chat are not sent automatically; each Live voice call starts with a fresh Gemini context. The microphone starts only after you confirm and grant permission. Mute stops microphone capture; you can end the call at any time. Direct API-key use is intended for this personal app; Google recommends ephemeral tokens for production client apps.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmLiveVoice, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissLiveVoice, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Cancel") } }
        )
    }

    if (showLiveTranscriptionPrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissLiveTranscription,
            containerColor = Color(0xFF080B12),
            titleContentColor = Color(0xFFEAF2FF),
            textContentColor = Color(0xFFB9CBE0),
            iconContentColor = Color(0xFF38B6FF),
            shape = RoundedCornerShape(24.dp),
            title = { Text("Start live transcription?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZUNO will use your microphone only after you grant permission and confirm here. Live audio will be streamed to Google Gemini Transcribe Live 1 for real-time text transcription. On the Free Tier, Google may use submitted content to improve its products. ZUNO does not save the audio recording. The live session stops when you press Stop, leave the app, or reach the 10-minute connection limit. Continue only if you are comfortable streaming your speech to Google.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmLiveTranscription, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissLiveTranscription, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF))) { Text("Cancel") } }
        )
    }

    if (showTtsPrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismissTts,
            title = { Text("Generate speech for this reply?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The selected assistant reply will be sent to Google Gemini TTS to create audio. Your project dashboard previously showed a limit of 10 TTS requests per day. Free Tier content may be used by Google to improve its products. The generated WAV is kept temporarily in app cache and deleted after playback or when you stop it. Continue only if you are comfortable sharing this reply.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgainChecked, onCheckedChange = onDontShowAgainCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            } },
            confirmButton = { TextButton(onClick = onConfirmTts) { Text("Continue") } },
            dismissButton = { TextButton(onClick = onDismissTts) { Text("Cancel") } }
        )
    }
}
