package com.ahmedbadr.myai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Modifier
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ahmedbadr.myai.data.local.entity.ConversationEntity

/**
 * Owns the app's navigation drawer, back handling, and scaffold shell.
 * Navigation state and feature actions remain owned by MyAiApp and feature controllers.
 */
@Composable
internal fun AppNavigationHost(
    drawerState: DrawerState,
    gesturesEnabled: Boolean,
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
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet {
                ChatHistoryDrawerContent(
                    conversations = conversations,
                    selectedConversationId = selectedConversationId,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onNewChat = onNewChat,
                    onImportBackup = onImportBackup,
                    onExportAll = onExportAll,
                    onSelect = onSelect,
                    onRename = onRename,
                    onExport = onExport,
                    onDelete = onDelete
                )
            }
        }
    ) {
        BackHandler(enabled = true, onBack = onBack)
        Scaffold(modifier = Modifier.imePadding(), content = content)
    }
}
