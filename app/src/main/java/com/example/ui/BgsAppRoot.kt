package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ModuleCatalog
import com.example.ui.components.BgsEmblemBadge
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.*

@Composable
fun BgsAppRoot(viewModel: BgsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val assets by viewModel.assets.collectAsStateWithLifecycle()
    val buildRecords by viewModel.buildRecords.collectAsStateWithLifecycle()
    val artifacts by viewModel.artifacts.collectAsStateWithLifecycle()
    val buildLogs by viewModel.buildLogs.collectAsStateWithLifecycle()
    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val missions by viewModel.missions.collectAsStateWithLifecycle()
    val workflows by viewModel.workflows.collectAsStateWithLifecycle()
    val moduleStates by viewModel.moduleStates.collectAsStateWithLifecycle()
    val allModuleItems by viewModel.allModuleItems.collectAsStateWithLifecycle()
    val auditEvents by viewModel.auditEvents.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Real Android SAF launchers (zero broad storage permissions!)
    val assetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAsset(uri, category = "IMPORTED", projectId = projects.firstOrNull()?.id)
        }
    }

    val artifactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importArtifact(
                uri = uri,
                versionLabel = projects.firstOrNull()?.versionName ?: "1.0.0",
                notes = "Imported via Android SAF; SHA-256 computed on device."
            )
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importProjectsJson(uri)
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportWorkspace(uri)
        }
    }

    LaunchedEffect(uiState.feedback?.id) {
        val banner = uiState.feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = banner.message,
            duration = SnackbarDuration.Short
        )
        viewModel.clearFeedback()
    }

    AnimatedContent(
        targetState = uiState.showSplash,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "splash_transition"
    ) { showSplash ->
        if (showSplash) {
            SplashScreen(onFinished = viewModel::finishSplash)
        } else {
            // Handle back from secondary tabs to Dashboard
            BackHandler(
                enabled = uiState.activeModuleId == null && uiState.currentTab != PrimaryTab.CORE
            ) {
                viewModel.selectTab(PrimaryTab.CORE)
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgsGraphiteBg)
            ) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = BgsGraphiteBg,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = BgsSurfaceHigh,
                                contentColor = BgsTextPrimary,
                                actionColor = BgsGold
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavRail && uiState.activeModuleId == null) {
                            BgsBottomBar(
                                currentTab = uiState.currentTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail && uiState.activeModuleId == null) {
                            BgsNavigationRail(
                                currentTab = uiState.currentTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val activeMod = uiState.activeModuleId?.let { ModuleCatalog.byId[it] }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 880.dp)
                            ) {
                                if (activeMod != null) {
                                    ModuleWorkbenchScreen(
                                        module = activeMod,
                                        state = moduleStates[activeMod.id],
                                        items = allModuleItems[activeMod.id].orEmpty(),
                                        workflows = workflows,
                                        onBack = viewModel::closeModuleWorkbench,
                                        onTogglePin = { viewModel.togglePin(activeMod.id) },
                                        onSaveNotes = { notes, status ->
                                            viewModel.saveModuleNotes(activeMod.id, notes, status)
                                        },
                                        onAddItem = { title, detail, tag ->
                                            viewModel.addModuleItem(activeMod.id, title, detail, tag)
                                        },
                                        onToggleItem = viewModel::toggleModuleItem,
                                        onDeleteItem = viewModel::deleteModuleItem,
                                        onToggleWorkflow = viewModel::toggleWorkflow
                                    )
                                } else {
                                    AnimatedContent(
                                        targetState = uiState.currentTab,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "primary_tab_content"
                                    ) { tab ->
                                        when (tab) {
                                            PrimaryTab.CORE -> DashboardScreen(
                                                uiState = uiState,
                                                projects = projects,
                                                artifacts = artifacts,
                                                missions = missions,
                                                agents = agents,
                                                moduleStates = moduleStates,
                                                auditEvents = auditEvents,
                                                onOpenModule = viewModel::openModule,
                                                onNavigateTab = viewModel::selectTab,
                                                onOpenCreateProject = {
                                                    viewModel.selectTab(PrimaryTab.PROJECTS)
                                                    viewModel.selectProjectsSection(ProjectsSection.APPS)
                                                    viewModel.openCreateProjectDialog(true)
                                                },
                                                onOpenBuildSection = viewModel::selectBuildSection,
                                                onOpenOpsSection = viewModel::selectOpsSection,
                                                onRefreshDiagnostics = viewModel::refreshDiagnostics
                                            )

                                            PrimaryTab.PROJECTS -> ProjectsScreen(
                                                section = uiState.projectsSection,
                                                projects = projects,
                                                documents = documents,
                                                assets = assets,
                                                showCreateProjectDialog = uiState.showCreateProjectDialog,
                                                onSelectSection = viewModel::selectProjectsSection,
                                                onSetCreateProjectDialog = viewModel::openCreateProjectDialog,
                                                onSaveProject = viewModel::saveProject,
                                                onDeleteProject = viewModel::deleteProject,
                                                onSaveDocument = viewModel::saveDocument,
                                                onDeleteDocument = viewModel::deleteDocument,
                                                onTriggerImportAsset = {
                                                    assetPickerLauncher.launch(arrayOf("*/*"))
                                                },
                                                onTriggerImportProjectsJson = {
                                                    jsonImportLauncher.launch(arrayOf("application/json", "text/plain"))
                                                },
                                                onTriggerExportWorkspace = {
                                                    jsonExportLauncher.launch("bgs_command_core_snapshot.json")
                                                },
                                                onDeleteAsset = viewModel::deleteAsset,
                                                onRunPreflightForProject = { proj ->
                                                    viewModel.runPreflight(proj, "RELEASE_AAB")
                                                    viewModel.selectTab(PrimaryTab.BUILD)
                                                    viewModel.selectBuildSection(BuildSection.RUNNER)
                                                }
                                            )

                                            PrimaryTab.BUILD -> BuildCenterScreen(
                                                uiState = uiState,
                                                projects = projects,
                                                buildRecords = buildRecords,
                                                artifacts = artifacts,
                                                buildLogs = buildLogs,
                                                onSelectSection = viewModel::selectBuildSection,
                                                onRunPreflight = viewModel::runPreflight,
                                                onDispatchRemoteBuild = viewModel::dispatchRemoteBuild,
                                                onTriggerImportArtifact = {
                                                    artifactPickerLauncher.launch(arrayOf("*/*"))
                                                },
                                                onDeleteArtifact = viewModel::deleteArtifact,
                                                onClearLogs = viewModel::clearLogs,
                                                onOpenVault = {
                                                    viewModel.selectTab(PrimaryTab.OPS)
                                                    viewModel.selectOpsSection(OpsSection.SYSTEM)
                                                }
                                            )

                                            PrimaryTab.MODULES -> ModulesScreen(
                                                searchQuery = uiState.moduleSearch,
                                                selectedDomain = uiState.selectedDomain,
                                                moduleStates = moduleStates,
                                                moduleItems = allModuleItems,
                                                onSearchChange = viewModel::updateModuleSearch,
                                                onDomainChange = viewModel::selectDomainFilter,
                                                onOpenModule = viewModel::openModule,
                                                onTogglePin = viewModel::togglePin
                                            )

                                            PrimaryTab.OPS -> OpsScreen(
                                                uiState = uiState,
                                                agents = agents,
                                                missions = missions,
                                                onSelectSection = viewModel::selectOpsSection,
                                                onTestGitHub = viewModel::testGitHubConnection,
                                                onTestOneDrive = viewModel::testOneDriveConnection,
                                                onTestNotion = viewModel::testNotionConnection,
                                                onTestGemini = viewModel::testGeminiConnection,
                                                onTestOpenAI = viewModel::testOpenAIConnection,
                                                onSaveSecret = viewModel::saveSecret,
                                                onRemoveSecret = viewModel::removeSecret,
                                                onSaveAgent = viewModel::saveAgent,
                                                onDeleteAgent = viewModel::deleteAgent,
                                                onSaveMission = viewModel::saveMission,
                                                onDeleteMission = viewModel::deleteMission,
                                                onRefreshDiagnostics = viewModel::refreshDiagnostics,
                                                onExportWorkspace = {
                                                    jsonExportLauncher.launch("bgs_command_core_full_backup.json")
                                                },
                                                onImportWorkspace = {
                                                    jsonImportLauncher.launch(arrayOf("application/json", "text/plain"))
                                                },
                                                onResetLogs = viewModel::resetLogsAndAudit,
                                                onReplaySplash = viewModel::replaySplash
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcons(tab: PrimaryTab): Pair<ImageVector, ImageVector> = when (tab) {
    PrimaryTab.CORE -> Icons.Filled.Dashboard to Icons.Outlined.Dashboard
    PrimaryTab.PROJECTS -> Icons.Filled.Folder to Icons.Outlined.Folder
    PrimaryTab.BUILD -> Icons.Filled.Build to Icons.Outlined.Build
    PrimaryTab.MODULES -> Icons.Filled.GridView to Icons.Outlined.GridView
    PrimaryTab.OPS -> Icons.Filled.Settings to Icons.Outlined.Settings
}

@Composable
private fun BgsBottomBar(
    currentTab: PrimaryTab,
    onSelectTab: (PrimaryTab) -> Unit
) {
    NavigationBar(
        containerColor = BgsSurface,
        contentColor = BgsTextPrimary,
        tonalElevation = 4.dp
    ) {
        PrimaryTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val (filled, outlined) = tabIcons(tab)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) filled else outlined,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = BgsGraphiteBg,
                    selectedTextColor = BgsGold,
                    indicatorColor = BgsGold,
                    unselectedIconColor = BgsTextSecondary,
                    unselectedTextColor = BgsTextMuted
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun BgsNavigationRail(
    currentTab: PrimaryTab,
    onSelectTab: (PrimaryTab) -> Unit
) {
    NavigationRail(
        containerColor = BgsSurface,
        contentColor = BgsTextPrimary,
        header = {
            Spacer(Modifier.height(12.dp))
            BgsEmblemBadge(size = 38.dp)
            Spacer(Modifier.height(12.dp))
        }
    ) {
        PrimaryTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val (filled, outlined) = tabIcons(tab)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) filled else outlined,
                        contentDescription = tab.label
                    )
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = BgsGraphiteBg,
                    selectedTextColor = BgsGold,
                    indicatorColor = BgsGold,
                    unselectedIconColor = BgsTextSecondary,
                    unselectedTextColor = BgsTextMuted
                ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
            )
        }
    }
}
