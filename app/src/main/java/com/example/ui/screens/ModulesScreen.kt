package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ModulesScreen(
    searchQuery: String,
    selectedDomain: ModuleDomain?,
    moduleStates: Map<Int, ModuleStateEntity>,
    moduleItems: Map<Int, List<ModuleItemEntity>>,
    onSearchChange: (String) -> Unit,
    onDomainChange: (ModuleDomain?) -> Unit,
    onOpenModule: (Int) -> Unit,
    onTogglePin: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered by remember(searchQuery, selectedDomain) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            ModuleCatalog.all.filter { def ->
                val domainOk = selectedDomain == null || def.domain == selectedDomain
                val searchOk = q.isEmpty() ||
                    def.title.lowercase().contains(q) ||
                    def.code.lowercase().contains(q) ||
                    def.subtitle.lowercase().contains(q) ||
                    def.domain.label.lowercase().contains(q)
                domainOk && searchOk
            }
        }
    }

    val pinnedCount = moduleStates.values.count { it.isPinned }.let { saved ->
        if (moduleStates.isEmpty()) ModuleCatalog.all.count { it.defaultPinned } else saved
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("modules_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Module Directory",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BgsTextPrimary
                        )
                        Text(
                            "${ModuleCatalog.all.size} functional modules • 12 domains • $pinnedCount pinned",
                            style = MaterialTheme.typography.bodySmall,
                            color = BgsTextSecondary
                        )
                    }
                    StatusPill(text = "${filtered.size} SHOWN", tone = BadgeTone.ICE)
                }
                Spacer(Modifier.height(4.dp))
                BgsSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search BGS-001..102, GitHub, GDD, build…",
                    testTag = "module_search_input"
                )
            }
        }

        // Domain filter chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    DomainChip(
                        label = "All (${ModuleCatalog.all.size})",
                        selected = selectedDomain == null,
                        onClick = { onDomainChange(null) }
                    )
                }
                items(ModuleDomain.entries) { domain ->
                    val count = ModuleCatalog.countByDomain(domain)
                    DomainChip(
                        label = "${domain.shortLabel} ($count)",
                        selected = selectedDomain == domain,
                        onClick = { onDomainChange(if (selectedDomain == domain) null else domain) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.SearchOff,
                    title = "No matching modules",
                    message = "Try searching by module code (e.g. BGS-036), domain, or clear the filter.",
                    actionLabel = "Reset Filter",
                    onAction = {
                        onSearchChange("")
                        onDomainChange(null)
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { mod ->
                val state = moduleStates[mod.id]
                val isPinned = state?.isPinned ?: mod.defaultPinned
                val itemsForMod = moduleItems[mod.id].orEmpty()
                val doneCount = itemsForMod.count { it.isCompleted }
                val routeBadge = when (mod.route) {
                    ModuleRoute.WORKBENCH -> "WORKBENCH"
                    ModuleRoute.BUILD_CENTER -> "BUILD"
                    ModuleRoute.ARTIFACTS -> "VAULT"
                    ModuleRoute.INTEGRATIONS_GITHUB,
                    ModuleRoute.INTEGRATIONS_ONEDRIVE,
                    ModuleRoute.INTEGRATIONS_NOTION -> "LIVE API"
                    ModuleRoute.VAULT -> "SECURITY"
                    else -> "LIVE VIEW"
                }
                val tone = when (mod.route) {
                    ModuleRoute.BUILD_CENTER, ModuleRoute.ARTIFACTS -> BadgeTone.GOLD
                    ModuleRoute.INTEGRATIONS_GITHUB,
                    ModuleRoute.INTEGRATIONS_ONEDRIVE,
                    ModuleRoute.INTEGRATIONS_NOTION -> BadgeTone.ICE
                    ModuleRoute.VAULT -> BadgeTone.SUCCESS
                    else -> BadgeTone.NEUTRAL
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenModule(mod.id) }
                        .testTag("module_card_${mod.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = BgsSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isPinned) BgsGold.copy(alpha = 0.45f) else BgsBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Code chip
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgsSurfaceHigh)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mod.code.removePrefix("BGS-"),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isPinned) BgsGold else BgsIceBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = mod.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BgsTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Text(
                                text = mod.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = BgsTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(text = routeBadge, tone = tone)
                                if (itemsForMod.isNotEmpty()) {
                                    Text(
                                        "$doneCount/${itemsForMod.size} checks",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BgsTextMuted
                                    )
                                } else {
                                    Text(
                                        mod.domain.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BgsTextMuted
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onTogglePin(mod.id) },
                            modifier = Modifier.testTag("pin_module_${mod.id}")
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = stringResource(R.string.cd_pin_module),
                                tint = if (isPinned) BgsGold else BgsTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BgsGoldContainer else BgsSurface,
        border = BorderStroke(1.dp, if (selected) BgsGold else BgsBorderSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) BgsGold else BgsTextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
