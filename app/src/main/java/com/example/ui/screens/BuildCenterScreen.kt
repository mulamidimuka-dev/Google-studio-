package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.data.security.VaultKey
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.BgsUiState
import com.example.viewmodel.BuildSection

@Composable
fun BuildCenterScreen(
    uiState: BgsUiState,
    projects: List<ProjectEntity>,
    buildRecords: List<BuildRecordEntity>,
    artifacts: List<ArtifactEntity>,
    buildLogs: List<BuildLogEntity>,
    onSelectSection: (BuildSection) -> Unit,
    onRunPreflight: (ProjectEntity, String) -> Unit,
    onDispatchRemoteBuild: (ProjectEntity, String) -> Unit,
    onTriggerImportArtifact: () -> Unit,
    onDeleteArtifact: (ArtifactEntity) -> Unit,
    onClearLogs: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedProjectId by remember(projects) {
        mutableStateOf(projects.firstOrNull()?.id)
    }
    var selectedTarget by remember { mutableStateOf("RELEASE_AAB") }
    val selectedProject = projects.find { it.id == selectedProjectId } ?: projects.firstOrNull()
    val hasGitHubToken = uiState.vaultSnapshot.statuses[VaultKey.GITHUB_TOKEN] == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("build_center_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Android Build Center", style = MaterialTheme.typography.headlineMedium, color = BgsTextPrimary)
            SegmentedStrip(
                options = BuildSection.entries.map { it.label },
                selectedIndex = uiState.buildSection.ordinal,
                onSelect = { onSelectSection(BuildSection.entries[it]) }
            )
        }

        when (uiState.buildSection) {
            BuildSection.RUNNER -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Build header banner with honest compiler notice
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, BgsIceBlue.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_build_header),
                                contentDescription = stringResource(R.string.cd_build_banner),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(BgsBlack.copy(alpha = 0.9f), BgsGraphiteBg.copy(alpha = 0.5f), Color.Transparent)
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatusPill(
                                    text = if (hasGitHubToken) "CI TOKEN READY" else "LOCAL AUDIT ONLY",
                                    tone = if (hasGitHubToken) BadgeTone.SUCCESS else BadgeTone.WARNING
                                )
                                Column {
                                    Text("Honest Build Pipeline", style = MaterialTheme.typography.titleLarge, color = BgsTextPrimary)
                                    Text(
                                        "No simulated APK compilation. Runs real preflight checks or dispatches GitHub Actions.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BgsTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Project & Target Selector
                    item {
                        BgsCard {
                            if (selectedProject == null) {
                                Text("Create an Android project first to run preflight checks.", color = BgsTextSecondary)
                            } else {
                                Text("Target Project", style = MaterialTheme.typography.labelMedium, color = BgsGold)
                                Spacer(Modifier.height(6.dp))
                                projects.forEach { proj ->
                                    val chosen = proj.id == selectedProject.id
                                    Surface(
                                        onClick = { selectedProjectId = proj.id },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (chosen) BgsIceContainer else BgsSurfaceElevated,
                                        border = BorderStroke(1.dp, if (chosen) BgsIceBlue else BgsBorderSubtle),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(proj.name, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                                Text(proj.packageName, style = MaterialTheme.typography.labelSmall, color = BgsTextMuted)
                                            }
                                            StatusPill(text = "v${proj.versionName}", tone = if (chosen) BadgeTone.ICE else BadgeTone.NEUTRAL)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                Text("Build Artifact Target", style = MaterialTheme.typography.labelMedium, color = BgsGold)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("DEBUG_APK", "RELEASE_APK", "RELEASE_AAB").forEach { tgt ->
                                        FilterChip(
                                            selected = selectedTarget == tgt,
                                            onClick = { selectedTarget = tgt },
                                            label = { Text(tgt.replace('_', ' '), style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = BgsGoldContainer,
                                                selectedLabelColor = BgsGold
                                            )
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onRunPreflight(selectedProject, selectedTarget) },
                                        enabled = !uiState.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("run_preflight_button")
                                    ) {
                                        Icon(Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run Preflight", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Button(
                                        onClick = { onDispatchRemoteBuild(selectedProject, selectedTarget) },
                                        enabled = !uiState.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("dispatch_ci_button")
                                    ) {
                                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Dispatch CI", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                if (!hasGitHubToken) {
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(onClick = onOpenVault) {
                                        Icon(Icons.Outlined.Key, contentDescription = null, tint = BgsIceBlue, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Configure GitHub PAT in Encrypted Vault", color = BgsIceBlue, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    // Build Records History
                    item {
                        SectionHeader(title = "Build & Audit History", subtitle = "${buildRecords.size} recorded operations")
                    }
                    if (buildRecords.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.BuildCircle,
                                title = "No build audits run yet",
                                message = "Tap Run Preflight to inspect project config, SDK bounds, network, and CI runner readiness."
                            )
                        }
                    } else {
                        items(buildRecords, key = { it.id }) { rec ->
                            BgsCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.projectName, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                        Text("${rec.target} • ${rec.runner}", style = MaterialTheme.typography.labelSmall, color = BgsTextMuted)
                                    }
                                    StatusPill(
                                        text = rec.status.replace('_', ' '),
                                        tone = when (rec.status) {
                                            "DISPATCHED", "PREFLIGHT_PASS" -> BadgeTone.SUCCESS
                                            "FAILED" -> BadgeTone.ERROR
                                            "REMOTE_REQUIRED", "PREFLIGHT_WARN" -> BadgeTone.WARNING
                                            else -> BadgeTone.NEUTRAL
                                        }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(rec.summary, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Text(formatTimestamp(rec.createdAt), style = MaterialTheme.typography.labelSmall, color = BgsTextMuted)
                            }
                        }
                    }
                }
            }

            BuildSection.ARTIFACTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        BgsCard(accentColor = BgsGold) {
                            Text("APK / AAB Artifact Vault", style = MaterialTheme.typography.titleMedium, color = BgsTextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Attach real compiled .apk, .aab, or .zip artifacts from device storage. Exact size and SHA-256 hash are computed locally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BgsTextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onTriggerImportArtifact,
                                colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg),
                                modifier = Modifier.testTag("import_artifact_button")
                            ) {
                                Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Register Real Artifact", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    if (artifacts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.Inventory,
                                title = "Artifact vault is empty",
                                message = "No APKs or AABs have been compiled or imported yet. Attach a real binary to verify its SHA-256 checksum."
                            )
                        }
                    } else {
                        items(artifacts, key = { it.id }) { art ->
                            BgsCard(accentColor = if (art.verified) BgsSuccess else BgsWarning) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(text = art.artifactType, tone = BadgeTone.GOLD)
                                        StatusPill(
                                            text = if (art.verified) "SHA-256 OK" else "UNVERIFIED",
                                            tone = if (art.verified) BadgeTone.SUCCESS else BadgeTone.WARNING
                                        )
                                    }
                                    IconButton(onClick = { onDeleteArtifact(art) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(art.fileName, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                Text(
                                    "${art.versionLabel} • ${formatBytes(art.fileSizeBytes)} • ${formatTimestamp(art.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BgsTextSecondary
                                )
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    color = BgsBlack.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "SHA-256\n${art.sha256}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = BgsIceBlue,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            BuildSection.LOGS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${buildLogs.size} console entries", style = MaterialTheme.typography.bodySmall, color = BgsTextMuted)
                            TextButton(onClick = onClearLogs, modifier = Modifier.testTag("clear_logs_button")) {
                                Icon(Icons.Outlined.ClearAll, contentDescription = null, tint = BgsError, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear", color = BgsError, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    items(buildLogs, key = { it.id }) { log ->
                        val tone = when (log.level) {
                            "SUCCESS" -> BgsSuccess
                            "ERROR" -> BgsError
                            "WARN" -> BgsWarning
                            else -> BgsIceBlue
                        }
                        Surface(
                            color = BgsBlack.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BgsBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "[${log.level}] ${log.source}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = tone
                                    )
                                    Text(
                                        formatTimestamp(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BgsTextMuted
                                    )
                                }
                                Text(
                                    log.message,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = BgsTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
