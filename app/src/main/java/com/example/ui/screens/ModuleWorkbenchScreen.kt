package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*

/**
 * Interactive persistent workbench rendered for specialized modules (and workflow rules),
 * providing structured checklists, editable persistent notes, status tracking, and pin control.
 */
@Composable
fun ModuleWorkbenchScreen(
    module: ModuleDefinition,
    state: ModuleStateEntity?,
    items: List<ModuleItemEntity>,
    workflows: List<WorkflowEntity>,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onSaveNotes: (String, String) -> Unit,
    onAddItem: (String, String, String) -> Unit,
    onToggleItem: (ModuleItemEntity) -> Unit,
    onDeleteItem: (ModuleItemEntity) -> Unit,
    onToggleWorkflow: (WorkflowEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var notesText by remember(module.id, state?.notes) { mutableStateOf(state?.notes.orEmpty()) }
    var statusTag by remember(module.id, state?.statusOverride) {
        mutableStateOf(state?.statusOverride.orEmpty().ifBlank { "ACTIVE" })
    }
    var newTitle by remember { mutableStateOf("") }
    var newDetail by remember { mutableStateOf("") }
    val isPinned = state?.isPinned ?: module.defaultPinned
    val completedCount = items.count { it.isCompleted }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("module_workbench_screen")
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("workbench_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = BgsIceBlue
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${module.code} • ${module.domain.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BgsGold
                )
                Text(
                    module.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = BgsTextPrimary
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = stringResource(R.string.cd_pin_module),
                    tint = if (isPinned) BgsGold else BgsTextMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BgsCard(accentColor = BgsIceBlue) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(text = statusTag, tone = when (statusTag) {
                            "COMPLETE" -> BadgeTone.SUCCESS
                            "BLOCKED" -> BadgeTone.ERROR
                            "REVIEW" -> BadgeTone.GOLD
                            else -> BadgeTone.ICE
                        })
                        if (state?.lastOpenedAt != null && state.lastOpenedAt > 0L) {
                            Text(
                                "Opened ${formatTimestamp(state.lastOpenedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BgsTextMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        module.purpose,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BgsTextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ACTIVE", "REVIEW", "BLOCKED", "COMPLETE").forEach { option ->
                            FilterChip(
                                selected = statusTag == option,
                                onClick = {
                                    statusTag = option
                                    onSaveNotes(notesText, option)
                                },
                                label = { Text(option, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BgsGoldContainer,
                                    selectedLabelColor = BgsGold,
                                    labelColor = BgsTextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // If this module is Workflows, expose real persistent Workflow Automation toggles
            if (module.route == ModuleRoute.WORKFLOWS) {
                item {
                    SectionHeader(
                        title = "Automation Rules",
                        subtitle = "Persistent studio workflow toggles"
                    )
                }
                items(workflows, key = { it.id }) { wf ->
                    BgsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(wf.name, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                Text(wf.conditionNote, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(text = wf.triggerType, tone = BadgeTone.ICE)
                                    StatusPill(text = wf.lastRunStatus, tone = BadgeTone.GOLD)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = wf.enabled,
                                onCheckedChange = { onToggleWorkflow(wf) }
                            )
                        }
                    }
                }
            }

            // Structured Checklist / Records section
            item {
                SectionHeader(
                    title = "Actionable Checklist & Records",
                    subtitle = "$completedCount of ${items.size} completed • persisted locally"
                )
            }

            item {
                BgsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("New checklist item or record") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workbench_new_item_input"),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BgsIceBlue,
                                unfocusedBorderColor = BgsBorder,
                                focusedTextColor = BgsTextPrimary,
                                unfocusedTextColor = BgsTextPrimary
                            )
                        )
                        OutlinedTextField(
                            value = newDetail,
                            onValueChange = { newDetail = it },
                            label = { Text("Optional context / owner / spec") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BgsIceBlue,
                                unfocusedBorderColor = BgsBorder,
                                focusedTextColor = BgsTextPrimary,
                                unfocusedTextColor = BgsTextPrimary
                            )
                        )
                        Button(
                            onClick = {
                                if (newTitle.isNotBlank()) {
                                    onAddItem(newTitle, newDetail, "ITEM")
                                    newTitle = ""
                                    newDetail = ""
                                }
                            },
                            enabled = newTitle.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BgsIceBlue,
                                contentColor = BgsGraphiteBg
                            ),
                            modifier = Modifier.testTag("workbench_add_item_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add to ${module.code}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Checklist,
                        title = "No items recorded yet",
                        message = "Add structured tasks, specs, or verification steps above."
                    )
                }
            } else {
                items(items, key = { it.id }) { item ->
                    BgsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isCompleted,
                                onCheckedChange = { onToggleItem(item) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BgsSuccess,
                                    checkmarkColor = BgsGraphiteBg
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (item.isCompleted) BgsTextMuted else BgsTextPrimary,
                                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (item.detail.isNotBlank()) {
                                    Text(
                                        item.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BgsTextSecondary
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    tint = BgsTextMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Persistent Engineering Notes
            item {
                SectionHeader(title = "Module Notes", subtitle = "Saved locally in Room database")
                Spacer(Modifier.height(8.dp))
                BgsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp),
                            placeholder = { Text("Write architecture decisions, owners, or links…", color = BgsTextMuted) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BgsGold,
                                unfocusedBorderColor = BgsBorder,
                                focusedTextColor = BgsTextPrimary,
                                unfocusedTextColor = BgsTextPrimary
                            )
                        )
                        Button(
                            onClick = { onSaveNotes(notesText, statusTag) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BgsGold,
                                contentColor = BgsGraphiteBg
                            ),
                            modifier = Modifier.testTag("workbench_save_notes")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Notes", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
