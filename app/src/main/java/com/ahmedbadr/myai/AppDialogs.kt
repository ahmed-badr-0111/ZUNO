package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.ui.theme.MyAiTheme

@Composable
internal fun zunoOutlinedTextFieldColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

@Composable
internal fun ZunoDialogPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        enabled = enabled,
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        )
    ) { Text(text) }
}

@Composable
internal fun ZunoDialogDestructiveButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        enabled = enabled,
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            disabledContentColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.5f)
        )
    ) { Text(text) }
}

@Composable
internal fun ZunoDialogCancelButton(text: String = "Cancel", enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        enabled = enabled,
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
    ) { Text(text) }
}

@Composable
internal fun ZunoAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit
) {
    MyAiTheme {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconContentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            tonalElevation = 0.dp,
            icon = icon?.let { vec -> { Icon(imageVector = vec, contentDescription = null) } },
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton
        )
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

    fun restore(): PrivacyNoticePreferenceState = copy(suppressNotices = false)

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
    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        icon = Icons.Rounded.PrivacyTip,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(disclosure)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                    Text("Don’t show privacy notices again")
                }
            }
        },
        confirmButton = { ZunoDialogPrimaryButton("Continue", onClick = onContinue) },
        dismissButton = { ZunoDialogCancelButton(onClick = onDismiss) }
    )
}

@Composable
internal fun RenameConversationDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = "Rename conversation",
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { onValueChange(it.take(500)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Conversation name") },
                colors = zunoOutlinedTextFieldColors()
            )
        },
        confirmButton = { ZunoDialogPrimaryButton("Save", onClick = onSave) },
        dismissButton = { ZunoDialogCancelButton(onClick = onDismiss) }
    )
}

@Composable
internal fun DeleteConversationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = "Delete conversation?",
        icon = Icons.Rounded.DeleteOutline,
        isDestructive = true,
        text = { Text("This conversation and all its messages will be permanently deleted from this device.") },
        confirmButton = { ZunoDialogDestructiveButton("Delete", onClick = onConfirm) },
        dismissButton = { ZunoDialogCancelButton(onClick = onDismiss) }
    )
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
    ZunoAlertDialog(
        onDismissRequest = onDismiss,
        title = "Delete API account?",
        icon = Icons.Rounded.DeleteOutline,
        isDestructive = true,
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
            ZunoDialogDestructiveButton(
                if (isDeleting) "Deleting…" else "Delete account",
                enabled = !isDeleting,
                onClick = onConfirm
            )
        },
        dismissButton = { ZunoDialogCancelButton(enabled = !isDeleting, onClick = onDismiss) }
    )
}
