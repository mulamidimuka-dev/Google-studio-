package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.*
import com.example.data.remote.ConnectionState
import com.example.data.remote.IntegrationStatus
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.BgsUiState
import com.example.viewmodel.BuildSection
import com.example.viewmodel.OpsSection
import com.example.viewmodel.PrimaryTab

@Composable
fun DashboardScreen(
    uiState: BgsUiState,
    projects: List<ProjectEntity>,
    artifacts: List<ArtifactEntity>,
    missions: List<MissionEntity>,
    agents: List<AgentEntity>,
    moduleStates: Map<Int, ModuleStateEntity>,
    auditEvents: List<AuditEventEntity>,
    onOpenModule: (Int) -> Unit,
    onNavigateTab: (PrimaryTab) -> Unit,
    onOpenCreateProject: () -> Unit,
    onOpenBuildSection: (BuildSection) -> Unit,
    onOpenOpsSection: (OpsSection) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pinnedModules = ModuleCatalog.all.filter { def ->
        moduleStates[def.id]?.isPinned ?: def.defaultPinned
    }
    val openMissions = missions.count { it.status != "DONE" }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Command Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(BgsGold.copy(alpha = 0.5f), BgsIceBlue.copy(alpha = 0.45f))
                        ),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dashboard_hero),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    BgsBlack.copy(alpha = 0.90f),
                                    BgsGraphiteBg.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BgsEmblemBadge(size = 40.dp)
                            Column {
                                Text(
                                    text = stringResource(R.string.studio_name),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                                    color = BgsGold
                                )
                                Text(
                                    text = "COMMAND CORE",
                                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.8.sp),
                                    color = BgsTextPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefreshDiagnostics,
                            modifier = Modifier.testTag("dashboard_refresh_button")
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                                tint = BgsIceBlue
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.slogan),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.8.sp),
                                color = BgsIceBlue
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(
                                    text = if (uiState.networkDiagnostics.hasValidatedInternet) {
                                        uiState.networkDiagnostics.transportLabel.uppercase()
                                    } else {
                                        "OFFLINE"
                                    },
                                    tone = if (uiState.networkDiagnostics.hasValidatedInternet) BadgeTone.SUCCESS else BadgeTone.WARNING
                                )
                                StatusPill(
                                    text = "${ModuleCatalog.all.size} MODULES",
                                    tone = BadgeTone.GOLD
                                )
                            }
                        }
                    }
                }
            }
        }

        // Core Telemetry Grid (Real Room & OS metrics)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Projects",
                        value = "${projects.size}",
                        sublabel = "Local Room portfolio",
                        icon = Icons.Outlined.Apps,
                        accent = BgsIceBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(PrimaryTab.PROJECTS) }
                    )
                    MetricTile(
                        label = "Artifacts",
                        value = "${artifacts.size}",
                        sublabel = if (artifacts.isEmpty()) "None imported yet" else "SHA-256 verified",
                        icon = Icons.Outlined.Inventory2,
                        accent = BgsGold,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateTab(PrimaryTab.BUILD)
                            onOpenBuildSection(BuildSection.ARTIFACTS)
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Open Missions",
                        value = "$openMissions",
                        sublabel = "${agents.size} agents registered",
                        icon = Icons.Outlined.Flag,
                        accent = BgsGold,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateTab(PrimaryTab.OPS)
                            onOpenOpsSection(OpsSection.MISSIONS)
                        }
                    )
                    MetricTile(
                        label = "Vault Slots",
                        value = "${uiState.vaultSnapshot.configuredCount}/${uiState.vaultSnapshot.totalSlots}",
                        sublabel = if (uiState.vaultSnapshot.hardwareBackedOrKeystore) "AES-256-GCM active" else "Keystore unavailable",
                        icon = Icons.Outlined.Shield,
                        accent = BgsIceBlue,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateTab(PrimaryTab.OPS)
                            onOpenOpsSection(OpsSection.SYSTEM)
                        }
                    )
                }
            }
        }

        // Quick Action Rail
        item {
            SectionHeader(title = "Quick Actions", subtitle = "Jump directly into studio workflows")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Outlined.AddBox,
                    label = "New App",
                    accent = BgsIceBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_new_project"),
                    onClick = onOpenCreateProject
                )
                QuickActionButton(
                    icon = Icons.Outlined.FactCheck,
                    label = "Preflight",
                    accent = BgsGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_preflight"),
                    onClick = {
                        onNavigateTab(PrimaryTab.BUILD)
                        onOpenBuildSection(BuildSection.RUNNER)
                    }
                )
                QuickActionButton(
                    icon = Icons.Outlined.GridView,
                    label = "102 Mods",
                    accent = BgsIceBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_modules"),
                    onClick = { onNavigateTab(PrimaryTab.MODULES) }
                )
                QuickActionButton(
                    icon = Icons.Outlined.Key,
                    label = "Vault",
                    accent = BgsGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_vault"),
                    onClick = {
                        onNavigateTab(PrimaryTab.OPS)
                        onOpenOpsSection(OpsSection.SYSTEM)
                    }
                )
            }
        }

        // External Integrations Real Status Matrix
        item {
            SectionHeader(
                title = "Integration Matrix",
                subtitle = "Real connection states (never simulated)",
                actionLabel = "Manage",
                onAction = {
                    onNavigateTab(PrimaryTab.OPS)
                    onOpenOpsSection(OpsSection.INTEGRATIONS)
                }
            )
            Spacer(Modifier.height(10.dp))
            BgsCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IntegrationStatusRow(uiState.githubStatus) {
                        onNavigateTab(PrimaryTab.OPS)
                        onOpenOpsSection(OpsSection.INTEGRATIONS)
                    }
                    HorizontalDivider(color = BgsBorderSubtle)
                    IntegrationStatusRow(uiState.oneDriveStatus) {
                        onNavigateTab(PrimaryTab.OPS)
                        onOpenOpsSection(OpsSection.INTEGRATIONS)
                    }
                    HorizontalDivider(color = BgsBorderSubtle)
                    IntegrationStatusRow(uiState.notionStatus) {
                        onNavigateTab(PrimaryTab.OPS)
                        onOpenOpsSection(OpsSection.INTEGRATIONS)
                    }
                }
            }
        }

        // Pinned Modules Carousel
        item {
            SectionHeader(
                title = "Pinned Modules",
                subtitle = "${pinnedModules.size} pinned from 102 total",
                actionLabel = "Directory",
                onAction = { onNavigateTab(PrimaryTab.MODULES) }
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pinnedModules, key = { it.id }) { mod ->
                    Surface(
                        modifier = Modifier
                            .width(205.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenModule(mod.id) }
                            .testTag("pinned_module_${mod.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = BgsSurface,
                        border = BorderStroke(1.dp, BgsBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    mod.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BgsGold
                                )
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = BgsIceBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                mod.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = BgsTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                mod.domain.shortLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = BgsTextMuted
                            )
                        }
                    }
                }
            }
        }

        // Device & Storage Strip
        item {
            BgsCard(accentColor = BgsIceBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Local Storage & DB", style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                        Text(
                            "Free: ${formatBytes(uiState.storageDiagnostics.freeBytes)} • DB: ${formatBytes(uiState.storageDiagnostics.appDatabaseBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BgsTextSecondary
                        )
                    }
                    StatusPill(text = "REAL OS", tone = BadgeTone.ICE)
                }
            }
        }

        // Recent Audit Events
        item {
            SectionHeader(
                title = "Recent Activity",
                subtitle = "Local chronological audit trail",
                actionLabel = "Logs",
                onAction = {
                    onNavigateTab(PrimaryTab.BUILD)
                    onOpenBuildSection(BuildSection.LOGS)
                }
            )
            Spacer(Modifier.height(10.dp))
            if (auditEvents.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.History,
                    title = "No activity recorded",
                    message = "Actions across projects, vault, builds, and modules will appear here."
                )
            } else {
                BgsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        auditEvents.take(5).forEachIndexed { idx, event ->
                            if (idx > 0) HorizontalDivider(color = BgsBorderSubtle)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${event.category} • ${event.action}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BgsGold
                                    )
                                    Text(
                                        event.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BgsTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    formatTimestamp(event.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BgsTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = BgsSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = BgsTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IntegrationStatusRow(
    status: IntegrationStatus,
    onClick: () -> Unit
) {
    val (badgeText, tone) = when (status.state) {
        ConnectionState.CONNECTED -> "CONNECTED" to BadgeTone.SUCCESS
        ConnectionState.CHECKING -> "CHECKING" to BadgeTone.ICE
        ConnectionState.NOT_CONFIGURED -> "UNCONFIGURED" to BadgeTone.NEUTRAL
        ConnectionState.AUTH_ERROR -> "AUTH ERROR" to BadgeTone.ERROR
        ConnectionState.OFFLINE -> "OFFLINE" to BadgeTone.WARNING
        ConnectionState.ERROR -> "ERROR" to BadgeTone.ERROR
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(status.service, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
            Text(
                status.summary,
                style = MaterialTheme.typography.bodySmall,
                color = BgsTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(text = badgeText, tone = tone)
    }
}
