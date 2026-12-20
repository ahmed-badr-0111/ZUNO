package com.ahmedbadr.myai.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.ZunoAlertDialog
import com.ahmedbadr.myai.ZunoDialogCancelButton
import com.ahmedbadr.myai.ZunoDialogDestructiveButton
import com.ahmedbadr.myai.ZunoDialogPrimaryButton
import com.ahmedbadr.myai.zunoOutlinedTextFieldColors
import com.ahmedbadr.myai.data.local.entity.MemoryEntity

@Composable
fun MemoryManagerPanel(
    memories: List<MemoryEntity>,
    memoryEnabled: Boolean,
    onMemoryEnabledChange: (Boolean) -> Unit,
    suggestionsEnabled: Boolean,
    onSuggestionsEnabledChange: (Boolean) -> Unit,
    onAdd: (String, String) -> Unit,
    onUpdate: (String, String, String) -> Unit,
    onDelete: (String) -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Memory", style = MaterialTheme.typography.titleLarge)
            Text("Saved information stays on this device. When Memory is off, no memories are added to Gemini requests.", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Enable Memory")
                Switch(checked = memoryEnabled, onCheckedChange = onMemoryEnabledChange)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Suggest memories")
                    Text("ZUNO may suggest stable facts after a completed reply. Nothing is saved without your approval.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = suggestionsEnabled, enabled = memoryEnabled, onCheckedChange = onSuggestionsEnabledChange)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { title = ""; content = ""; adding = true }) { Text("Add memory") }
                OutlinedButton(onClick = { confirmClear = true }, enabled = memories.isNotEmpty()) { Text("Clear all") }
            }
            val pending = memories.filter { it.status == "pending" }
            val saved = memories.filter { it.status == "active" }
            if (pending.isNotEmpty()) {
                Text("Suggestions awaiting approval", style = MaterialTheme.typography.titleMedium)
                pending.forEach { memory ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(memory.title, style = MaterialTheme.typography.titleSmall)
                            Text(memory.content, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onAccept(memory.id) }) { Text("Save") }
                                TextButton(onClick = { onReject(memory.id) }) { Text("Dismiss") }
                            }
                        }
                    }
                }
            }
            Text("Saved memories (${saved.size})", style = MaterialTheme.typography.titleMedium)
            if (saved.isEmpty()) Text("No saved memories yet.", style = MaterialTheme.typography.bodySmall)
            saved.forEach { memory ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(memory.title, style = MaterialTheme.typography.titleSmall)
                        Text(memory.content, style = MaterialTheme.typography.bodyMedium)
                        Text(memory.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { title = memory.title; content = memory.content; editing = memory }) { Text("Edit") }
                            TextButton(onClick = { onDelete(memory.id) }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        ZunoAlertDialog(
            onDismissRequest = { adding = false; editing = null },
            title = if (adding) "Add memory" else "Edit memory",
            icon = Icons.Rounded.EditNote,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = zunoOutlinedTextFieldColors()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it.take(1000) },
                        label = { Text("Information") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = zunoOutlinedTextFieldColors()
                    )
                }
            },
            confirmButton = {
                ZunoDialogPrimaryButton("Save", enabled = title.isNotBlank() && content.isNotBlank(), onClick = {
                    val current = editing
                    if (current == null) onAdd(title.trim(), content.trim())
                    else onUpdate(current.id, title.trim(), content.trim())
                    adding = false; editing = null
                })
            },
            dismissButton = { ZunoDialogCancelButton(onClick = { adding = false; editing = null }) }
        )
    }
    if (confirmClear) {
        ZunoAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = "Delete all memories?",
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
            text = { Text("This permanently deletes saved memories and pending suggestions from this device. Chat history is not affected.") },
            confirmButton = { ZunoDialogDestructiveButton("Delete all", onClick = { onClearAll(); confirmClear = false }) },
            dismissButton = { ZunoDialogCancelButton(onClick = { confirmClear = false }) }
        )
    }
}
