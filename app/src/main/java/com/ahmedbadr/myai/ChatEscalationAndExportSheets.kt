package com.ahmedbadr.myai

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.ahmedbadr.myai.ui.components.ZunoPrimaryButton
import com.ahmedbadr.myai.ui.components.ZunoSecondaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ahmedbadr.myai.swarm.CustomSquad
import com.ahmedbadr.myai.swarm.SwarmRecipe
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EscalateToAgentSheet(
    targetMessageId: String,
    targetQuestionPreview: String,
    targetReplyPreview: String,
    priorTurnsCount: Int,
    defaultRecipe: SwarmRecipe,
    canLaunch: Boolean,
    availableCustomSquads: List<CustomSquad> = emptyList(),
    defaultCustomSquadId: String? = null,
    onDismiss: () -> Unit,
    onLaunch: (SwarmRecipe, String, CustomSquad?) -> Unit
) {
    var selectedRecipe by remember(targetMessageId, defaultRecipe) { mutableStateOf(defaultRecipe) }
    var selectedCustomSquadId by remember(targetMessageId, defaultCustomSquadId) {
        mutableStateOf(defaultCustomSquadId ?: availableCustomSquads.firstOrNull()?.id)
    }
    val activeSquad = availableCustomSquads.firstOrNull { it.id == selectedCustomSquadId }
        ?: availableCustomSquads.firstOrNull()
    var focusNote by remember(targetMessageId) { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().imePadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Escalate to Agent", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (targetQuestionPreview.isNotBlank()) {
                    Text(targetQuestionPreview, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(targetReplyPreview, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedRecipe == SwarmRecipe.WAR_ROOM,
                    onClick = { selectedRecipe = SwarmRecipe.WAR_ROOM },
                    label = { Text("War Room") }
                )
                FilterChip(
                    selected = selectedRecipe == SwarmRecipe.DEEP_RESEARCH,
                    onClick = { selectedRecipe = SwarmRecipe.DEEP_RESEARCH },
                    label = { Text("Deep Analysis") }
                )
                FilterChip(
                    selected = selectedRecipe == SwarmRecipe.BEST_OF_N,
                    onClick = { selectedRecipe = SwarmRecipe.BEST_OF_N },
                    label = { Text("Best-of-N") }
                )
                FilterChip(
                    selected = selectedRecipe == SwarmRecipe.CUSTOM_SQUAD,
                    onClick = { selectedRecipe = SwarmRecipe.CUSTOM_SQUAD },
                    enabled = availableCustomSquads.isNotEmpty(),
                    label = { Text("My Squad") }
                )
            }
            if (selectedRecipe == SwarmRecipe.CUSTOM_SQUAD && availableCustomSquads.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    availableCustomSquads.forEach { squad ->
                        FilterChip(
                            selected = squad.id == activeSquad?.id,
                            onClick = { selectedCustomSquadId = squad.id },
                            label = { Text(squad.name) }
                        )
                    }
                }
            }
            Text(
                when (selectedRecipe) {
                    SwarmRecipe.WAR_ROOM -> "Challenge the reply, verify claims, and correct weak points."
                    SwarmRecipe.DEEP_RESEARCH -> "Explore the topic deeply and uncover missed dimensions."
                    SwarmRecipe.BEST_OF_N -> "Compare parallel solvers & pick the strongest answer"
                    SwarmRecipe.CUSTOM_SQUAD -> activeSquad?.description?.ifBlank { null }
                        ?: "Run your custom multi-agent squad on this reply."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = focusNote, onValueChange = { if (it.length <= 600) focusNote = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Focus instruction (optional)") },
                placeholder = { Text("What should the agents pay special attention to?") },
                minLines = 1, maxLines = 3, shape = MaterialTheme.shapes.medium
            )
            Text(
                "Includes original question + target reply" +
                    if (priorTurnsCount > 0) " · $priorTurnsCount prior turns" else "",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ZunoPrimaryButton(
                onClick = { onLaunch(selectedRecipe, focusNote.trim(), if (selectedRecipe == SwarmRecipe.CUSTOM_SQUAD) activeSquad else null) },
                enabled = canLaunch,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when (selectedRecipe) {
                        SwarmRecipe.WAR_ROOM -> "Launch War Room"
                        SwarmRecipe.DEEP_RESEARCH -> "Launch Deep Analysis"
                        SwarmRecipe.BEST_OF_N -> "Launch Best-of-N"
                        SwarmRecipe.CUSTOM_SQUAD -> activeSquad?.let { "Launch ${it.name}" } ?: "Launch Custom Squad"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium) { Text("Cancel") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MarkdownExportSheet(
    fileName: String, subtitle: String, hasTrace: Boolean, traceCount: Int,
    onDismiss: () -> Unit, onSaveFile: (includeTrace: Boolean) -> Unit,
    onShareFile: (includeTrace: Boolean) -> Unit
) {
    var includeTrace by remember(fileName, hasTrace) { mutableStateOf(true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF000000),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().imePadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Export Markdown (.md)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (hasTrace) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Include Agent Swarm Trace", style = MaterialTheme.typography.bodyMedium)
                        Text("Collapsible <details> section for Obsidian & Notion · $traceCount trace(s)",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = includeTrace, onCheckedChange = { includeTrace = it })
                }
            }
            ZunoPrimaryButton(text = "Save .md file", onClick = { onSaveFile(includeTrace) },
                modifier = Modifier.fillMaxWidth())
            ZunoSecondaryButton(onClick = { onShareFile(includeTrace) }, modifier = Modifier.fillMaxWidth()) {
                Text("Share .md file")
            }
        }
    }
}

internal fun writeMarkdownFileToCache(context: Context, fileName: String, markdownContent: String): Uri {
    val safeName = buildSafeMarkdownFileName(fileName)
    val exportDirectory = File(context.cacheDir, "exports")
    if (!exportDirectory.exists() && !exportDirectory.mkdirs()) {
        throw IllegalStateException("Unable to create Markdown export cache.")
    }
    runCatching {
        val cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
        exportDirectory.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
    }
    val targetFile = File(exportDirectory, safeName)
    require(targetFile.canonicalFile.parentFile == exportDirectory.canonicalFile) {
        "Invalid Markdown export file name."
    }
    targetFile.writeBytes(markdownContent.toByteArray(Charsets.UTF_8))
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
}

internal fun launchShareMarkdownIntent(context: Context, fileName: String, uri: Uri) {
    val safeName = buildSafeMarkdownFileName(fileName)
    runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            clipData = ClipData.newRawUri(safeName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Markdown file"))
    }.onFailure { error ->
        Toast.makeText(context, error.message ?: "Unable to share Markdown file.", Toast.LENGTH_LONG).show()
    }
}
