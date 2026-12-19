package com.ahmedbadr.myai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahmedbadr.myai.data.local.entity.ConversationEntity

@Composable
internal fun ChatHistoryDrawerContent(
    conversations: List<ConversationEntity>,
    selectedConversationId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onImportBackup: () -> Unit,
    onExportAll: () -> Unit,
    onSelect: (String) -> Unit,
    onRename: (String) -> Unit,
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val filtered = conversations.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
    val active = filtered
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("ZUNO", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) { Text("＋  New chat") }
        OutlinedButton(onClick = onImportBackup, modifier = Modifier.fillMaxWidth()) { Text("Import backup") }
        TextButton(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) { Text("Export all chats") }
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search conversations") }
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item { Text("Recent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 6.dp)) }
            if (active.isEmpty()) {
                item { Text("No conversations found", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(active, key = { it.id }) { conversation ->
                    ConversationDrawerRow(
                        conversation = conversation,
                        selected = conversation.id == selectedConversationId,
                        onSelect = { onSelect(conversation.id) },
                        onRename = { onRename(conversation.id) },
                        onExport = { onExport(conversation.id) },
                        onDelete = { onDelete(conversation.id) }
                    )
                }
            }
        }
        Text(
            text = "${conversations.size} conversations",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConversationDrawerRow(
    conversation: ConversationEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(conversation.id) { mutableStateOf(false) }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        NavigationDrawerItem(
            label = {
                Text(
                    conversation.title.ifBlank { "New conversation" },
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            },
            selected = selected,
            onClick = onSelect,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { menuExpanded = true }) { Text("⋮") }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
            DropdownMenuItem(text = { Text("Export conversation") }, onClick = { menuExpanded = false; onExport() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { menuExpanded = false; onDelete() })
        }
    }
}

@Composable
internal fun ChatConversationHistorySelector(
    conversations: List<ConversationEntity>,
    selectedConversationId: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    val selectedTitle = conversations.firstOrNull { it.id == selectedConversationId }?.title
        ?: "Conversations"
    Column {
        OutlinedButton(
            enabled = conversations.isNotEmpty(),
            onClick = { onExpandedChange(true) }
        ) {
            Text(selectedTitle)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            conversations.forEach { conversation ->
                DropdownMenuItem(
                    text = { Text(conversation.title.ifBlank { "New conversation" }) },
                    onClick = {
                        onSelect(conversation.id)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

