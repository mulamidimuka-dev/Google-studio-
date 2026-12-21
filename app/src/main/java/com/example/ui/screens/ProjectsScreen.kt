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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.ProjectsSection

@Composable
fun ProjectsScreen(
    section: ProjectsSection,
    projects: List<ProjectEntity>,
    documents: List<DocumentEntity>,
    assets: List<AssetEntity>,
    showCreateProjectDialog: Boolean,
    onSelectSection: (ProjectsSection) -> Unit,
    onSetCreateProjectDialog: (Boolean) -> Unit,
    onSaveProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onSaveDocument: (DocumentEntity) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    onTriggerImportAsset: () -> Unit,
    onTriggerImportProjectsJson: () -> Unit,
    onTriggerExportWorkspace: () -> Unit,
    onDeleteAsset: (AssetEntity) -> Unit,
    onRunPreflightForProject: (ProjectEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var editingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var showDocDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("projects_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Studio Workspace", style = MaterialTheme.typography.headlineMedium, color = BgsTextPrimary)
                    Text("Apps, GDD/TDD specs, and SHA-256 assets", style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                }
                IconButton(onClick = onTriggerExportWorkspace, modifier = Modifier.testTag("projects_export_button")) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.cd_export_json), tint = BgsGold)
                }
            }
            SegmentedStrip(
                options = ProjectsSection.entries.map { it.label },
                selectedIndex = section.ordinal,
                onSelect = { onSelectSection(ProjectsSection.entries[it]) }
            )
        }

        when (section) {
            ProjectsSection.APPS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    editingProject = null
                                    onSetCreateProjectDialog(true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_project_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Project", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onTriggerImportProjectsJson,
                                modifier = Modifier.testTag("import_projects_json_button")
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = BgsGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON", color = BgsGold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    if (projects.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.Apps,
                                title = "No projects yet",
                                message = "Create an Android app or game title, or import a BGS JSON snapshot.",
                                actionLabel = "Create Project",
                                onAction = { onSetCreateProjectDialog(true) }
                            )
                        }
                    } else {
                        items(projects, key = { it.id }) { project ->
                            BgsCard(accentColor = if (project.status == "READY_FOR_CI") BgsSuccess else BgsIceBlue) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(project.codeName, style = MaterialTheme.typography.labelSmall, color = BgsGold)
                                        Text(project.name, style = MaterialTheme.typography.titleLarge, color = BgsTextPrimary)
                                        Text(
                                            project.packageName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BgsIceBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusPill(
                                        text = project.status.replace('_', ' '),
                                        tone = when (project.status) {
                                            "READY_FOR_CI" -> BadgeTone.SUCCESS
                                            "TESTING" -> BadgeTone.GOLD
                                            else -> BadgeTone.ICE
                                        }
                                    )
                                }
                                if (project.description.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(project.description, style = MaterialTheme.typography.bodySmall, color = BgsTextSecondary)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(text = "v${project.versionName} (${project.versionCode})", tone = BadgeTone.NEUTRAL)
                                    StatusPill(text = "SDK ${project.minSdk}–${project.targetSdk}", tone = BadgeTone.NEUTRAL)
                                }
                                if (project.gradleSnippet.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Surface(
                                        color = BgsBlack.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = project.gradleSnippet.take(260),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = BgsTextSecondary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { onRunPreflightForProject(project) }) {
                                        Icon(Icons.Outlined.FactCheck, contentDescription = null, tint = BgsGold, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preflight", color = BgsGold, style = MaterialTheme.typography.labelLarge)
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingProject = project
                                            onSetCreateProjectDialog(true)
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit project", tint = BgsIceBlue, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteProject(project) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ProjectsSection.DOCS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingDoc = null
                                showDocDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_doc_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg)
                        ) {
                            Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New GDD / TDD / Spec", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (documents.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.Description,
                                title = "No specifications yet",
                                message = "Create Game Design Documents, TDD specs, or technical runbooks."
                            )
                        }
                    } else {
                        items(documents, key = { it.id }) { doc ->
                            BgsCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(text = doc.docType, tone = BadgeTone.ICE)
                                        StatusPill(text = "v${doc.version}", tone = BadgeTone.NEUTRAL)
                                        StatusPill(
                                            text = doc.status,
                                            tone = when (doc.status) {
                                                "APPROVED" -> BadgeTone.SUCCESS
                                                "REVIEW" -> BadgeTone.GOLD
                                                else -> BadgeTone.NEUTRAL
                                            }
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingDoc = doc
                                            showDocDialog = true
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit document", tint = BgsIceBlue, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteDocument(doc) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(doc.title, style = MaterialTheme.typography.titleMedium, color = BgsTextPrimary)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    doc.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BgsTextSecondary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            ProjectsSection.ASSETS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        BgsCard(accentColor = BgsIceBlue) {
                            Text("Real File Asset Validation", style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Uses Android's zero-permission document picker (SAF) to inspect file size, MIME type, and compute a real SHA-256 hash on device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BgsTextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onTriggerImportAsset,
                                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg),
                                modifier = Modifier.testTag("import_asset_button")
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import & Validate File", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (assets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.PermMedia,
                                title = "No assets registered",
                                message = "Import a real texture, audio cue, Kotlin file, or spec document to hash and validate it."
                            )
                        }
                    } else {
                        items(assets, key = { it.id }) { asset ->
                            BgsCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(asset.name, style = MaterialTheme.typography.titleSmall, color = BgsTextPrimary)
                                        Text(
                                            "${asset.mimeType} • ${formatBytes(asset.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BgsTextSecondary
                                        )
                                        Text(
                                            "SHA-256: ${asset.sha256.take(24)}…",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = BgsIceBlue
                                        )
                                    }
                                    IconButton(onClick = { onDeleteAsset(asset) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = BgsTextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = asset.validationStatus,
                                        tone = when (asset.validationStatus) {
                                            "VERIFIED" -> BadgeTone.SUCCESS
                                            "WARNING" -> BadgeTone.WARNING
                                            "INVALID" -> BadgeTone.ERROR
                                            else -> BadgeTone.NEUTRAL
                                        }
                                    )
                                    Text(asset.validationNote, style = MaterialTheme.typography.labelSmall, color = BgsTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateProjectDialog) {
        ProjectEditorDialog(
            existing = editingProject,
            onDismiss = {
                onSetCreateProjectDialog(false)
                editingProject = null
            },
            onSave = {
                onSaveProject(it)
                onSetCreateProjectDialog(false)
                editingProject = null
            }
        )
    }

    if (showDocDialog) {
        DocumentEditorDialog(
            existing = editingDoc,
            onDismiss = {
                showDocDialog = false
                editingDoc = null
            },
            onSave = {
                onSaveDocument(it)
                showDocDialog = false
                editingDoc = null
            }
        )
    }
}

@Composable
private fun ProjectEditorDialog(
    existing: ProjectEntity?,
    onDismiss: () -> Unit,
    onSave: (ProjectEntity) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var codeName by remember(existing) { mutableStateOf(existing?.codeName ?: "BGS-APP") }
    var packageName by remember(existing) { mutableStateOf(existing?.packageName ?: "com.bgs.app") }
    var versionName by remember(existing) { mutableStateOf(existing?.versionName ?: "1.0.0") }
    var repoUrl by remember(existing) { mutableStateOf(existing?.repoUrl.orEmpty()) }
    var workflowFile by remember(existing) { mutableStateOf(existing?.workflowFile ?: "android-build.yml") }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "IN_DEVELOPMENT") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgsSurfaceElevated,
        title = {
            Text(
                if (existing == null) "Create Android Project" else "Edit Project",
                color = BgsTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("project_name_input"))
                OutlinedTextField(value = codeName, onValueChange = { codeName = it }, label = { Text("Code Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = packageName, onValueChange = { packageName = it }, label = { Text("Application ID") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("project_package_input"))
                OutlinedTextField(value = versionName, onValueChange = { versionName = it }, label = { Text("Version Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = repoUrl, onValueChange = { repoUrl = it }, label = { Text("GitHub Repo (owner/repo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = workflowFile, onValueChange = { workflowFile = it }, label = { Text("Actions Workflow File") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PLANNING", "IN_DEVELOPMENT", "TESTING", "READY_FOR_CI").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.take(5), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanPkg = packageName.trim()
                    val snippet = """
                        android {
                          defaultConfig {
                            applicationId = "$cleanPkg"
                            minSdk = ${existing?.minSdk ?: 24}
                            targetSdk = ${existing?.targetSdk ?: 37}
                            versionName = "${versionName.trim().ifBlank { "1.0.0" }}"
                          }
                        }
                    """.trimIndent()
                    onSave(
                        (existing ?: ProjectEntity(
                            name = "",
                            codeName = "",
                            packageName = "",
                            type = "ANDROID_APP",
                            versionName = "1.0.0",
                            versionCode = 1,
                            minSdk = 24,
                            targetSdk = 37,
                            status = status
                        )).copy(
                            name = name.trim(),
                            codeName = codeName.trim().ifBlank { "BGS-APP" },
                            packageName = cleanPkg,
                            versionName = versionName.trim().ifBlank { "1.0.0" },
                            repoUrl = repoUrl.trim(),
                            workflowFile = workflowFile.trim().ifBlank { "android-build.yml" },
                            description = description.trim(),
                            status = status,
                            gradleSnippet = snippet
                        )
                    )
                },
                enabled = name.isNotBlank() && packageName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BgsIceBlue, contentColor = BgsGraphiteBg),
                modifier = Modifier.testTag("save_project_confirm")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = BgsTextSecondary) }
        }
    )
}

@Composable
private fun DocumentEditorDialog(
    existing: DocumentEntity?,
    onDismiss: () -> Unit,
    onSave: (DocumentEntity) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var docType by remember(existing) { mutableStateOf(existing?.docType ?: "GDD") }
    var version by remember(existing) { mutableStateOf(existing?.version ?: "1.0") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "DRAFT") }
    var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgsSurfaceElevated,
        title = { Text(if (existing == null) "New Specification" else "Edit Specification", color = BgsTextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GDD", "TDD", "SPEC", "RUNBOOK").forEach { t ->
                        FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DRAFT", "REVIEW", "APPROVED").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Version") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (existing ?: DocumentEntity(title = "", docType = docType, version = version, status = status, content = "")).copy(
                            title = title.trim(),
                            docType = docType,
                            version = version.trim().ifBlank { "1.0" },
                            status = status,
                            content = content.trim()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BgsGold, contentColor = BgsGraphiteBg)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = BgsTextSecondary) }
        }
    )
}
