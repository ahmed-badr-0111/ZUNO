package com.ahmedbadr.myai

import com.ahmedbadr.myai.ui.theme.MyAiTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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

@Composable
internal fun PrivacyNoticeDialog(
    title: String,
    disclosure: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
    darkStyle: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (darkStyle) Color(0xFF080B12) else AlertDialogDefaults.containerColor,
        titleContentColor = if (darkStyle) Color(0xFFEAF2FF) else AlertDialogDefaults.titleContentColor,
        textContentColor = if (darkStyle) Color(0xFFB9CBE0) else AlertDialogDefaults.textContentColor,
        iconContentColor = if (darkStyle) Color(0xFF38B6FF) else AlertDialogDefaults.iconContentColor,
        shape = if (darkStyle) RoundedCornerShape(24.dp) else AlertDialogDefaults.shape,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(disclosure)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onContinue,
                colors = if (darkStyle) ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF)) else ButtonDefaults.textButtonColors()
            ) { Text("Continue") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = if (darkStyle) ButtonDefaults.textButtonColors(contentColor = Color(0xFF38B6FF)) else ButtonDefaults.textButtonColors()
            ) { Text("Cancel") }
        }
    )
}

@Composable
internal fun RenameConversationDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    MyAiTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Rename conversation") },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { onValueChange(it.take(500)) },
                    singleLine = true,
                    label = { Text("Conversation name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            confirmButton = { TextButton(onClick = onSave) { Text("Save") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun DeleteConversationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    MyAiTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete conversation?") },
            text = { Text("This conversation and all its messages will be permanently deleted from this device.") },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun DeleteApiAccountDialog(
    accountLabel: String,
    projectLabel: String,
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
                    "Delete $accountLabel · $projectLabel? " +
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
