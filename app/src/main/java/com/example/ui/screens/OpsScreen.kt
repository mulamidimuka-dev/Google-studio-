package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.*
import com.example.data.remote.ConnectionState
import com.example.data.remote.IntegrationStatus
import com.example.data.security.VaultKey
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.BgsUiState
import com.example.viewmodel.OpsSection

@Composable
fun OpsScreen(
    uiState: BgsUiState,
    agents: List<AgentEntity>,
    missions: List<MissionEntity>,
    onSelectSection: (OpsSection) -> Unit,
    onTestGitHub: () -> Unit,
    onTestOneDrive: () -> Unit,
    onTestNotion: () -> Unit,
    onTestGemini: () -> Unit,
    onTestOpenAI: () -> Unit,
    onSaveSecret: (VaultKey, String) -> Unit,
    onRemoveSecret: (VaultKey) -> Unit,
    onSaveAgent: (AgentEntity) -> Unit,
    onDeleteAgent: (AgentEntity) -> Unit,
    onSaveMission: (MissionEntity) -> Unit,
    onDeleteMission: (MissionEntity) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onExportWorkspace: () -> Unit,
    onImportWorkspace: () -> Unit,
    onResetLogs: () -> Unit,
    onReplaySplash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var vaultEditKey by remember { mutableStateOf<VaultKey?>(null) }
    var editingAgent by remember { mutableStateOf<AgentEntity?>(null) }
    var showAgentDialog by remember { mutableStateOf(false) }
    var editingMission by remember { mutableStateOf<MissionEntity?>(null) }
    var showMissionDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("ops_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Studio Operations", style = MaterialTheme.typography.headlineMedium, color = BgsTextPrimary)
            SegmentedStrip(
                options = OpsSection.entries.map { it.label },
                selectedIndex = uiState.opsSection.ordinal,
                onSelect = { onSelectSection(OpsSection.entries[it]) }
            )
        }

        when (uiState.opsSection) {
            OpsSection.INTEGRATIONS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        IntegrationCard(
                            status = uiState.githubStatus,
                            endpointLabel = "api.github.com/user & /user/repos",
                            onTest = onTestGitHub,
                            onConfigure = { vaultEditKey = VaultKey.GITHUB_TOKEN },
                            testTag = "test_github_button"
                        )
                    }
                    item {
                        IntegrationCard(
                            status = uiState.oneDriveStatus,
                            endpointLabel = "graph.microsoft.com/v1.0/me/drive/root/children",
                            onTest = onTestOneDrive,
                            onConfigure = { vaultEditKey = VaultKey.ONEDRIVE_TOKEN },
                            testTag = "test_onedrive_button"
                        )
                    }
                    item {
                        IntegrationCard(
                            status = uiState.notionStatus,
                            endpointLabel = "api.notion.com/v1/users/me & /v1/search",
                            onTest = onTestNotion,
                            onConfigure = { vaultEditKey = VaultKey.NOTION_TOKEN },
                            testTag = "test_notion_button"
                        )
                    }
                    item {
                        IntegrationCard(
                            status = uiState.geminiStatus,
                            endpointLabel = "generativelanguage.googleapis.com/v1beta/models/*:generateContent",
                            onTest = onTestGemini,
                            onConfigure = { vaultEditKey = VaultKey.GEMINI_API_KEY },
                            testTag = "test_gemini_button"
                        )
                    }
                    item {
                        IntegrationCard(
                            status = uiState.openAIStatus,
                            endpointLabel = "api.openai.com/v1/responses",
                            onTest = onTestOpenAI,
                            onConfigure = { vaultEditKey = VaultKey.OPENAI_API_KEY },
                            testTag = "test_openai_button"
                        )
                    }
                }
            }

            OpsSection.AGENTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingAgent = null
                                showAgentDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_agent_button")
                        ) {
                            Icon(Icons.Outlined.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Register AI Agent", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    items(agents, key = { it.id }) { agent ->
                        BgsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${agent.callSign} • ${agent.role}", style = MaterialTheme.typography.labelSmall, color = BgsGold)
                                    Text(agent.name, style = MaterialTheme.typography.titleMedium, color = BgsTextPrimary)
                                }
                                StatusPill(
                                    text = agent.status,
                                    tone = when (agent.status) {
                                        "ACTIVE" -> BadgeTone.SUCCESS
                                        "PAUSED" -> BadgeTone.WARNING
                                        "OFFLINE" -> BadgeTone.ERROR
                                        else -> BadgeTone.ICE
                                    }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(agent.directive, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (agent.endpointConfigured) "ENDPOINT SET" else "LOCAL CONFIG ONLY",
                                    tone = if (agent.endpointConfigured) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                                Row {
                                    IconButton(onClick = {
                                        editingAgent = agent
                                        showAgentDialog = true
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit agent", tint = BgsIceBlue, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteAgent(agent) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OpsSection.MISSIONS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingMission = null
                                showMissionDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_mission_button")
                        ) {
                            Icon(Icons.Outlined.AddTask, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Mission / Task", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    items(missions, key = { it.id }) { mission ->
                        BgsCard(accentColor = if (mission.priority == "CRITICAL") BgsError else null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = mission.priority,
                                        tone = when (mission.priority) {
                                            "CRITICAL" -> BadgeTone.ERROR
                                            "HIGH" -> BadgeTone.GOLD
                                            else -> BadgeTone.NEUTRAL
                                        }
                                    )
                                    StatusPill(
                                        text = mission.status.replace('_', ' '),
                                        tone = when (mission.status) {
                                            "DONE" -> BadgeTone.SUCCESS
                                            "BLOCKED" -> BadgeTone.ERROR
                                            "IN_PROGRESS" -> BadgeTone.ICE
                                            else -> BadgeTone.NEUTRAL
                                        }
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        val nextStatus = if (mission.status == "DONE") "IN_PROGRESS" else "DONE"
                                        onSaveMission(mission.copy(status = nextStatus))
                                    }) {
                                        Icon(
                                            if (mission.status == "DONE") Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Toggle mission done",
                                            tint = if (mission.status == "DONE") BgsSuccess else BgsTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingMission = mission
                                        showMissionDialog = true
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit mission", tint = BgsIceBlue, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteMission(mission) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(mission.title, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                            if (mission.details.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(mission.details, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("${mission.category} • Owner: ${mission.assignee}", style = MaterialTheme.typography.labelSmall, color = BgsTextMuted)
                        }
                    }
                }
            }

            OpsSection.BACKUP -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Workspace Backup & Restore",
                            subtitle = "Import your previous JSON without deleting current data"
                        )
                        BgsCard(accentColor = BgsGold) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Restore the JSON exported by your previous BGS Command Core installation. Existing records are merged; this action does not clear your current workspace.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BgsTextSecondary
                                )
                                Button(
                                    onClick = onImportWorkspace,
                                    modifier = Modifier.fillMaxWidth().testTag("restore_workspace_backup_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg)
                                ) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("SELECT JSON & RESTORE", style = MaterialTheme.typography.labelLarge)
                                }
                                HorizontalDivider(color = BgsBorderSubtle)
                                Text(
                                    "Create a portable full backup of this installation. Integration credentials are excluded and must be entered again after reinstall.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BgsTextMuted
                                )
                                OutlinedButton(
                                    onClick = onExportWorkspace,
                                    modifier = Modifier.fillMaxWidth().testTag("export_workspace_backup_button")
                                ) {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = BgsIceBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("EXPORT FULL WORKSPACE BACKUP", color = BgsIceBlue)
                                }
                            }
                        }
                    }
                }
            }

            OpsSection.SYSTEM -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Encrypted Credential Vault
                    item {
                        SectionHeader(title = "Encrypted Credential Vault", subtitle = uiState.vaultSnapshot.cipherMode)
                        Spacer(Modifier.height(8.dp))
                        BgsCard(accentColor = BgsGold) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                VaultKey.entries.forEachIndexed { idx, key ->
                                    if (idx > 0) HorizontalDivider(color = BgsBorderSubtle)
                                    val configured = uiState.vaultSnapshot.statuses[key] == true
                                    val preview = uiState.vaultSnapshot.maskedPreviews[key] ?: "Not configured"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(key.label, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                            Text(
                                                preview,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = if (configured) BgsIceBlue else BgsTextMuted
                                            )
                                        }
                                        Row {
                                            TextButton(onClick = { vaultEditKey = key }) {
                                                Text(if (configured) "Update" else "Set", color = BgsGold, style = MaterialTheme.typography.labelLarge)
                                            }
                                            if (configured) {
                                                IconButton(onClick = { onRemoveSecret(key) }) {
                                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove token", tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Real OS Storage, Network & Security Diagnostics
                    item {
                        SectionHeader(
                            title = "Real Device Diagnostics",
                            subtitle = "Live Android OS telemetry",
                            actionLabel = "Refresh",
                            onAction = onRefreshDiagnostics
                        )
                        Spacer(Modifier.height(8.dp))
                        BgsCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DiagRow("Device Free Storage", formatBytes(uiState.storageDiagnostics.freeBytes))
                                DiagRow("Device Total Storage", formatBytes(uiState.storageDiagnostics.totalBytes))
                                DiagRow("Room Database Size", formatBytes(uiState.storageDiagnostics.appDatabaseBytes))
                                HorizontalDivider(color = BgsBorderSubtle)
                                DiagRow("Network Transport", uiState.networkDiagnostics.transportLabel)
                                DiagRow("Internet Validated", if (uiState.networkDiagnostics.hasValidatedInternet) "YES" else "NO")
                                DiagRow("Metered Connection", if (uiState.networkDiagnostics.isMetered) "YES" else "NO")
                                HorizontalDivider(color = BgsBorderSubtle)
                                DiagRow("Android OS", "API ${uiState.securityPosture.apiLevel} (${uiState.securityPosture.androidRelease})")
                                DiagRow("Security Patch", uiState.securityPosture.securityPatch)
                                DiagRow("Device ABI", uiState.securityPosture.abi)
                                DiagRow("Backup Hardening", "allowBackup=false")
                                DiagRow("App ID", BuildConfig.APPLICATION_ID)
                                DiagRow("Modules Registered", "${ModuleCatalog.all.size} (12 domains)")
                            }
                        }
                    }

                    // System Controls
                    item {
                        SectionHeader(title = "Studio Controls", subtitle = "Export, replay intro, and log hygiene")
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onExportWorkspace,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg)
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Export Full Workspace Backup", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onImportWorkspace,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, tint = BgsGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Restore Workspace Backup", color = BgsGold, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onReplaySplash,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("replay_splash_button")
                            ) {
                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = BgsGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Replay Opening Sequence (BGS-100)", color = BgsGold, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = { confirmReset = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = BgsError, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Clear Audit & Build Logs", color = BgsError, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }

    vaultEditKey?.let { key ->
        var rawInput by remember(key) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { vaultEditKey = null },
            containerColor = BgsSurfaceElevated,
            title = { Text("Encrypt ${key.label}", color = BgsTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Stored locally using AES-256-GCM backed by Android Keystore. Never exported in JSON backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BgsTextSecondary
                    )
                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { rawInput = it },
                        label = { Text(key.service) },
                        singleLine = true,
                        visualTransformation = if (key == VaultKey.GITHUB_REPO) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSecret(key, rawInput)
                        vaultEditKey = null
                    },
                    enabled = rawInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg)
                ) { Text("Encrypt & Save") }
            },
            dismissButton = { TextButton(onClick = { vaultEditKey = null }) { Text("Cancel") } }
        )
    }

    if (showAgentDialog) {
        AgentEditorDialog(
            existing = editingAgent,
            onDismiss = { showAgentDialog = false },
            onSave = {
                onSaveAgent(it)
                showAgentDialog = false
            }
        )
    }

    if (showMissionDialog) {
        MissionEditorDialog(
            existing = editingMission,
            onDismiss = { showMissionDialog = false },
            onSave = {
                onSaveMission(it)
                showMissionDialog = false
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = BgsSurfaceElevated,
            title = { Text("Clear logs & build history?", color = BgsTextPrimary) },
            text = { Text("This clears build logs, audit events, and build records. Projects, docs, assets, and Vault secrets stay intact.", color = BgsTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onResetLogs()
                        confirmReset = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BgsError, contentColor = BgsGraphiteBg)
                ) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun IntegrationCard(
    status: IntegrationStatus,
    endpointLabel: String,
    onTest: () -> Unit,
    onConfigure: () -> Unit,
    testTag: String
) {
    val (label, tone) = when (status.state) {
        ConnectionState.CONNECTED -> "CONNECTED" to BadgeTone.SUCCESS
        ConnectionState.CHECKING -> "CHECKING" to BadgeTone.ICE
        ConnectionState.NOT_CONFIGURED -> "UNCONFIGURED" to BadgeTone.NEUTRAL
        ConnectionState.AUTH_ERROR -> "HTTP ${status.httpCode ?: 401}" to BadgeTone.ERROR
        ConnectionState.OFFLINE -> "OFFLINE" to BadgeTone.WARNING
        ConnectionState.ERROR -> "ERROR" to BadgeTone.ERROR
    }
    BgsCard(accentColor = if (status.state == ConnectionState.CONNECTED) BgsSuccess else BgsIceBlue) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(status.service, style = MaterialTheme.typography.titleLarge, color = BgsTextPrimary)
                Text(endpointLabel, style = MaterialTheme.typography.labelSmall, color = BgsTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StatusPill(text = label, tone = tone)
        }
        Spacer(Modifier.height(8.dp))
        Text(status.summary, style = MaterialTheme.typography.bodyMedium, color = BgsTextPrimary)
        if (status.detail.isNotBlank()) {
            Text(status.detail, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onTest,
                enabled = status.state != ConnectionState.CHECKING,
                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg),
                modifier = Modifier.testTag(testTag)
            ) {
                if (status.state == ConnectionState.CHECKING) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = BgsGraphiteBg)
                } else {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Test Live", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = onConfigure) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = BgsGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Token", color = BgsGold, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (status.items.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BgsBorderSubtle)
            Spacer(Modifier.height(8.dp))
            status.items.take(5).forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = BgsTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (item.meta.isNotBlank()) {
                        Text(item.meta, style = MaterialTheme.typography.labelSmall, color = BgsGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = BgsTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AgentEditorDialog(
    existing: AgentEntity?,
    onDismiss: () -> Unit,
    onSave: (AgentEntity) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var callSign by remember(existing) { mutableStateOf(existing?.callSign ?: "BGS-AGT-NEW") }
    var role by remember(existing) { mutableStateOf(existing?.role ?: "QA_TESTER") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "STANDBY") }
    var directive by remember(existing) { mutableStateOf(existing?.directive.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgsSurfaceElevated,
        title = { Text(if (existing == null) "Register Agent" else "Edit Agent", color = BgsTextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Agent Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = callSign, onValueChange = { callSign = it }, label = { Text("Call Sign") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("STANDBY", "ACTIVE", "PAUSED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Role") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = directive, onValueChange = { directive = it }, label = { Text("Directive / Scope") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (existing ?: AgentEntity(name = "", callSign = "", role = role, status = status, directive = "")).copy(
                            name = name.trim(),
                            callSign = callSign.trim(),
                            role = role.trim(),
                            status = status,
                            directive = directive.trim()
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MissionEditorDialog(
    existing: MissionEntity?,
    onDismiss: () -> Unit,
    onSave: (MissionEntity) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "MISSION") }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: "NORMAL") }
    var assignee by remember(existing) { mutableStateOf(existing?.assignee ?: "Studio Lead") }
    var details by remember(existing) { mutableStateOf(existing?.details.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgsSurfaceElevated,
        title = { Text(if (existing == null) "New Mission" else "Edit Mission", color = BgsTextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CRITICAL", "HIGH", "NORMAL", "LOW").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.take(4), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MISSION", "BUG", "RELEASE", "SECURITY").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.take(4), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Owner / Assignee") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (existing ?: MissionEntity(title = "", category = category, priority = priority, status = "BACKLOG")).copy(
                            title = title.trim(),
                            category = category,
                            priority = priority,
                            assignee = assignee.trim().ifBlank { "Unassigned" },
                            details = details.trim()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
