package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.remote.ConnectionState
import com.example.data.remote.IntegrationStatus
import com.example.data.repository.BgsRepository
import com.example.data.security.VaultKey
import com.example.data.security.VaultStatusSnapshot
import com.example.data.system.NetworkDiagnostics
import com.example.data.system.SecurityPosture
import com.example.data.system.StorageDiagnostics
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class PrimaryTab(val label: String) {
    CORE("Core"),
    PROJECTS("Projects"),
    BUILD("Build"),
    MODULES("Modules"),
    OPS("Ops")
}

enum class OpsSection(val label: String) {
    BACKUP("Backup"),
    INTEGRATIONS("APIs"),
    AGENTS("Agents"),
    MISSIONS("Missions"),
    SYSTEM("Vault")
}

enum class BuildSection(val label: String) {
    RUNNER("Runner"),
    ARTIFACTS("Artifacts"),
    LOGS("Logs")
}

enum class ProjectsSection(val label: String) {
    APPS("Projects"),
    DOCS("Docs"),
    ASSETS("Assets")
}

data class FeedbackBanner(
    val message: String,
    val isError: Boolean = false,
    val id: Long = System.currentTimeMillis()
)

data class BgsUiState(
    val isBooting: Boolean = true,
    val showSplash: Boolean = true,
    val currentTab: PrimaryTab = PrimaryTab.CORE,
    val projectsSection: ProjectsSection = ProjectsSection.APPS,
    val buildSection: BuildSection = BuildSection.RUNNER,
    val opsSection: OpsSection = OpsSection.BACKUP,
    val activeModuleId: Int? = null,
    val moduleSearch: String = "",
    val selectedDomain: ModuleDomain? = null,
    val showCreateProjectDialog: Boolean = false,
    val isBusy: Boolean = false,
    val feedback: FeedbackBanner? = null,
    val githubStatus: IntegrationStatus = IntegrationStatus(
        service = "GitHub",
        state = ConnectionState.NOT_CONFIGURED,
        summary = "Not checked yet."
    ),
    val oneDriveStatus: IntegrationStatus = IntegrationStatus(
        service = "OneDrive",
        state = ConnectionState.NOT_CONFIGURED,
        summary = "Not checked yet."
    ),
    val notionStatus: IntegrationStatus = IntegrationStatus(
        service = "Notion",
        state = ConnectionState.NOT_CONFIGURED,
        summary = "Not checked yet."
    ),
    val geminiStatus: IntegrationStatus = IntegrationStatus(
        service = "Gemini",
        state = ConnectionState.NOT_CONFIGURED,
        summary = "Not checked yet."
    ),
    val openAIStatus: IntegrationStatus = IntegrationStatus(
        service = "OpenAI / ChatGPT API",
        state = ConnectionState.NOT_CONFIGURED,
        summary = "Not checked yet."
    ),
    val vaultSnapshot: VaultStatusSnapshot,
    val storageDiagnostics: StorageDiagnostics,
    val networkDiagnostics: NetworkDiagnostics,
    val securityPosture: SecurityPosture
)

class BgsViewModel(private val repository: BgsRepository) : ViewModel() {

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val documents: StateFlow<List<DocumentEntity>> = repository.documents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val assets: StateFlow<List<AssetEntity>> = repository.assets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildRecords: StateFlow<List<BuildRecordEntity>> = repository.buildRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artifacts: StateFlow<List<ArtifactEntity>> = repository.artifacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildLogs: StateFlow<List<BuildLogEntity>> = repository.buildLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agents: StateFlow<List<AgentEntity>> = repository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val missions: StateFlow<List<MissionEntity>> = repository.missions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workflows: StateFlow<List<WorkflowEntity>> = repository.workflows
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val moduleStates: StateFlow<Map<Int, ModuleStateEntity>> = repository.moduleStates
        .map { list -> list.associateBy { it.moduleId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allModuleItems: StateFlow<Map<Int, List<ModuleItemEntity>>> = repository.allModuleItems
        .map { list -> list.groupBy { it.moduleId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val auditEvents: StateFlow<List<AuditEventEntity>> = repository.auditEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(
        BgsUiState(
            vaultSnapshot = repository.getVaultSnapshot(),
            storageDiagnostics = repository.getStorageDiagnostics(),
            networkDiagnostics = repository.getNetworkDiagnostics(),
            securityPosture = repository.getSecurityPosture()
        )
    )
    val uiState: StateFlow<BgsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshDiagnostics()
            syncInitialIntegrationStates()
            _uiState.update { it.copy(isBooting = false) }
        }
    }

    private fun syncInitialIntegrationStates() {
        val vault = repository.getVaultSnapshot()
        _uiState.update { s ->
            s.copy(
                githubStatus = if (vault.statuses[VaultKey.GITHUB_TOKEN] == true) {
                    s.githubStatus.copy(summary = "Token stored — tap Test Connection to verify live status.")
                } else {
                    IntegrationStatus("GitHub", ConnectionState.NOT_CONFIGURED, summary = "No GitHub token in Vault.")
                },
                oneDriveStatus = if (vault.statuses[VaultKey.ONEDRIVE_TOKEN] == true) {
                    s.oneDriveStatus.copy(summary = "Token stored — tap Test Connection to verify live status.")
                } else {
                    IntegrationStatus("OneDrive", ConnectionState.NOT_CONFIGURED, summary = "No OneDrive token in Vault.")
                },
                notionStatus = if (vault.statuses[VaultKey.NOTION_TOKEN] == true) {
                    s.notionStatus.copy(summary = "Token stored — tap Test Connection to verify live status.")
                } else {
                    IntegrationStatus("Notion", ConnectionState.NOT_CONFIGURED, summary = "No Notion token in Vault.")
                },
                geminiStatus = if (vault.statuses[VaultKey.GEMINI_API_KEY] == true) {
                    s.geminiStatus.copy(summary = "API key encrypted — tap Test Connection to verify live generation.")
                } else {
                    IntegrationStatus("Gemini", ConnectionState.NOT_CONFIGURED, summary = "No Gemini API key in Vault.")
                },
                openAIStatus = if (vault.statuses[VaultKey.OPENAI_API_KEY] == true) {
                    s.openAIStatus.copy(summary = "API key encrypted — tap Test Live to verify Responses API.")
                } else {
                    IntegrationStatus("OpenAI / ChatGPT API", ConnectionState.NOT_CONFIGURED, summary = "No OpenAI API key in Vault.")
                }
            )
        }
    }

    fun finishSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun replaySplash() {
        _uiState.update { it.copy(activeModuleId = null, showSplash = true) }
    }

    fun selectTab(tab: PrimaryTab) {
        _uiState.update { it.copy(currentTab = tab, activeModuleId = null) }
    }

    fun selectProjectsSection(section: ProjectsSection) {
        _uiState.update { it.copy(projectsSection = section) }
    }

    fun selectBuildSection(section: BuildSection) {
        _uiState.update { it.copy(buildSection = section) }
    }

    fun selectOpsSection(section: OpsSection) {
        _uiState.update { it.copy(opsSection = section) }
    }

    fun updateModuleSearch(query: String) {
        _uiState.update { it.copy(moduleSearch = query) }
    }

    fun selectDomainFilter(domain: ModuleDomain?) {
        _uiState.update { it.copy(selectedDomain = domain) }
    }

    fun openCreateProjectDialog(open: Boolean) {
        _uiState.update { it.copy(showCreateProjectDialog = open) }
    }

    fun closeModuleWorkbench() {
        _uiState.update { it.copy(activeModuleId = null) }
    }

    fun openModule(moduleId: Int) {
        val def = ModuleCatalog.byId[moduleId] ?: return
        viewModelScope.launch { repository.markModuleOpened(moduleId) }
        when (def.route) {
            ModuleRoute.DASHBOARD -> selectTab(PrimaryTab.CORE)
            ModuleRoute.PROJECTS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.PROJECTS, projectsSection = ProjectsSection.APPS, activeModuleId = null) }
            }
            ModuleRoute.PROJECT_CREATOR -> {
                _uiState.update {
                    it.copy(
                        currentTab = PrimaryTab.PROJECTS,
                        projectsSection = ProjectsSection.APPS,
                        activeModuleId = null,
                        showCreateProjectDialog = true
                    )
                }
            }
            ModuleRoute.DOCUMENTS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.PROJECTS, projectsSection = ProjectsSection.DOCS, activeModuleId = null) }
            }
            ModuleRoute.ASSETS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.PROJECTS, projectsSection = ProjectsSection.ASSETS, activeModuleId = null) }
            }
            ModuleRoute.BUILD_CENTER -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.BUILD, buildSection = BuildSection.RUNNER, activeModuleId = null) }
            }
            ModuleRoute.ARTIFACTS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.BUILD, buildSection = BuildSection.ARTIFACTS, activeModuleId = null) }
            }
            ModuleRoute.LOGS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.BUILD, buildSection = BuildSection.LOGS, activeModuleId = null) }
            }
            ModuleRoute.AGENTS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.OPS, opsSection = OpsSection.AGENTS, activeModuleId = null) }
            }
            ModuleRoute.MISSIONS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.OPS, opsSection = OpsSection.MISSIONS, activeModuleId = null) }
            }
            ModuleRoute.WORKFLOWS -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.OPS, opsSection = OpsSection.INTEGRATIONS, activeModuleId = moduleId) }
            }
            ModuleRoute.INTEGRATIONS_GITHUB,
            ModuleRoute.INTEGRATIONS_ONEDRIVE,
            ModuleRoute.INTEGRATIONS_NOTION -> {
                _uiState.update { it.copy(currentTab = PrimaryTab.OPS, opsSection = OpsSection.INTEGRATIONS, activeModuleId = null) }
            }
            ModuleRoute.VAULT,
            ModuleRoute.STORAGE,
            ModuleRoute.NETWORK,
            ModuleRoute.SETTINGS -> {
                refreshDiagnostics()
                _uiState.update { it.copy(currentTab = PrimaryTab.OPS, opsSection = OpsSection.SYSTEM, activeModuleId = null) }
            }
            ModuleRoute.SPLASH_REPLAY -> replaySplash()
            ModuleRoute.WORKBENCH -> {
                _uiState.update { it.copy(activeModuleId = moduleId) }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    private fun postFeedback(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(feedback = FeedbackBanner(message, isError)) }
    }

    fun refreshDiagnostics() {
        _uiState.update {
            it.copy(
                vaultSnapshot = repository.getVaultSnapshot(),
                storageDiagnostics = repository.getStorageDiagnostics(),
                networkDiagnostics = repository.getNetworkDiagnostics(),
                securityPosture = repository.getSecurityPosture()
            )
        }
    }

    // Projects CRUD
    fun saveProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.saveProject(project)
            refreshDiagnostics()
            postFeedback("Project saved: ${project.name}")
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.deleteProject(project)
            refreshDiagnostics()
            postFeedback("Project deleted: ${project.name}")
        }
    }

    // Documents CRUD
    fun saveDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            repository.saveDocument(doc)
            postFeedback("Document saved: ${doc.title}")
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(doc)
            postFeedback("Document removed.")
        }
    }

    // Real Assets Import
    fun importAsset(uri: Uri, category: String, projectId: Long?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = repository.importAssetFromUri(uri, category, projectId)
            _uiState.update { it.copy(isBusy = false) }
            res.onSuccess { asset ->
                refreshDiagnostics()
                postFeedback("Imported ${asset.name} • SHA-256 verified.")
            }.onFailure { err ->
                postFeedback("Asset import failed: ${err.message}", isError = true)
            }
        }
    }

    fun deleteAsset(asset: AssetEntity) {
        viewModelScope.launch {
            repository.deleteAsset(asset)
            postFeedback("Asset removed.")
        }
    }

    // Real Artifacts Import
    fun importArtifact(uri: Uri, versionLabel: String, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = repository.importArtifactFromUri(uri, versionLabel, notes)
            _uiState.update { it.copy(isBusy = false) }
            res.onSuccess { artifact ->
                refreshDiagnostics()
                postFeedback("Registered ${artifact.fileName} (${artifact.artifactType}).")
            }.onFailure { err ->
                postFeedback("Artifact import failed: ${err.message}", isError = true)
            }
        }
    }

    fun deleteArtifact(artifact: ArtifactEntity) {
        viewModelScope.launch {
            repository.deleteArtifact(artifact)
            postFeedback("Artifact removed from vault.")
        }
    }

    // Build Center Operations (honest local preflight or real GitHub Actions dispatch)
    fun runPreflight(project: ProjectEntity, target: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val record = repository.runRealPreflightAudit(project, target)
            refreshDiagnostics()
            _uiState.update { it.copy(isBusy = false) }
            postFeedback("${record.status}: ${record.summary}")
        }
    }

    fun dispatchRemoteBuild(project: ProjectEntity, target: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val record = repository.dispatchRemoteCiBuild(project, target)
            refreshDiagnostics()
            _uiState.update { it.copy(isBusy = false) }
            val isErr = record.status == "FAILED" || record.status == "REMOTE_REQUIRED"
            postFeedback(record.summary, isError = isErr)
        }
    }

    // Agents CRUD
    fun saveAgent(agent: AgentEntity) {
        viewModelScope.launch {
            repository.saveAgent(agent)
            postFeedback("Agent saved: ${agent.name}")
        }
    }

    fun deleteAgent(agent: AgentEntity) {
        viewModelScope.launch {
            repository.deleteAgent(agent)
            postFeedback("Agent removed.")
        }
    }

    // Missions CRUD
    fun saveMission(mission: MissionEntity) {
        viewModelScope.launch {
            repository.saveMission(mission)
            postFeedback("Mission updated: ${mission.title}")
        }
    }

    fun deleteMission(mission: MissionEntity) {
        viewModelScope.launch {
            repository.deleteMission(mission)
            postFeedback("Mission deleted.")
        }
    }

    // Workflows
    fun toggleWorkflow(workflow: WorkflowEntity) {
        viewModelScope.launch {
            repository.saveWorkflow(workflow.copy(enabled = !workflow.enabled))
        }
    }

    // Modules (102)
    fun togglePin(moduleId: Int) {
        viewModelScope.launch { repository.togglePinModule(moduleId) }
    }

    fun saveModuleNotes(moduleId: Int, notes: String, statusOverride: String) {
        viewModelScope.launch {
            repository.saveModuleNotes(moduleId, notes, statusOverride)
            postFeedback("Module notes saved locally.")
        }
    }

    fun addModuleItem(moduleId: Int, title: String, detail: String, valueTag: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addModuleItem(moduleId, title, detail, valueTag)
        }
    }

    fun toggleModuleItem(item: ModuleItemEntity) {
        viewModelScope.launch { repository.toggleModuleItem(item) }
    }

    fun deleteModuleItem(item: ModuleItemEntity) {
        viewModelScope.launch { repository.deleteModuleItem(item) }
    }

    // Credential Vault
    fun saveSecret(key: VaultKey, raw: String) {
        viewModelScope.launch {
            val res = repository.saveVaultSecret(key, raw)
            refreshDiagnostics()
            syncInitialIntegrationStates()
            res.onSuccess {
                postFeedback("Encrypted ${key.label} saved to Keystore Vault.")
            }.onFailure { err ->
                postFeedback("Vault error: ${err.message}", isError = true)
            }
        }
    }

    fun removeSecret(key: VaultKey) {
        viewModelScope.launch {
            repository.removeVaultSecret(key)
            refreshDiagnostics()
            syncInitialIntegrationStates()
            postFeedback("Removed ${key.label}.")
        }
    }

    // Real External API Connectivity Checks
    fun testGitHubConnection() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    githubStatus = it.githubStatus.copy(state = ConnectionState.CHECKING, summary = "Contacting api.github.com…")
                )
            }
            val result = repository.checkGitHub()
            refreshDiagnostics()
            _uiState.update { it.copy(githubStatus = result) }
            postFeedback("GitHub: ${result.summary}", isError = result.state == ConnectionState.AUTH_ERROR || result.state == ConnectionState.ERROR || result.state == ConnectionState.OFFLINE)
        }
    }

    fun testOneDriveConnection() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    oneDriveStatus = it.oneDriveStatus.copy(state = ConnectionState.CHECKING, summary = "Contacting graph.microsoft.com…")
                )
            }
            val result = repository.checkOneDrive()
            refreshDiagnostics()
            _uiState.update { it.copy(oneDriveStatus = result) }
            postFeedback("OneDrive: ${result.summary}", isError = result.state == ConnectionState.AUTH_ERROR || result.state == ConnectionState.ERROR || result.state == ConnectionState.OFFLINE)
        }
    }

    fun testNotionConnection() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    notionStatus = it.notionStatus.copy(state = ConnectionState.CHECKING, summary = "Contacting api.notion.com…")
                )
            }
            val result = repository.checkNotion()
            refreshDiagnostics()
            _uiState.update { it.copy(notionStatus = result) }
            postFeedback("Notion: ${result.summary}", isError = result.state == ConnectionState.AUTH_ERROR || result.state == ConnectionState.ERROR || result.state == ConnectionState.OFFLINE)
        }
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(geminiStatus = it.geminiStatus.copy(state = ConnectionState.CHECKING, summary = "Testing Gemini generation…"))
            }
            val result = repository.checkGemini()
            refreshDiagnostics()
            _uiState.update { it.copy(geminiStatus = result) }
            postFeedback("Gemini: ${result.summary}", isError = result.state != ConnectionState.CONNECTED)
        }
    }

    fun testOpenAIConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(openAIStatus = it.openAIStatus.copy(state = ConnectionState.CHECKING, summary = "Testing api.openai.com/v1/responses…")) }
            val result = repository.checkOpenAI()
            refreshDiagnostics()
            _uiState.update { it.copy(openAIStatus = result) }
            postFeedback("OpenAI: ${result.summary}", isError = result.state != ConnectionState.CONNECTED)
        }
    }

    // Export / Import JSON via SAF
    fun exportWorkspace(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = repository.exportWorkspaceToUri(uri)
            _uiState.update { it.copy(isBusy = false) }
            res.onSuccess { bytes ->
                postFeedback("Exported workspace snapshot ($bytes bytes, no secrets).")
            }.onFailure { err ->
                postFeedback("Export failed: ${err.message}", isError = true)
            }
        }
    }

    fun importProjectsJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = repository.importProjectsFromJsonUri(uri)
            _uiState.update { it.copy(isBusy = false) }
            res.onSuccess { count ->
                refreshDiagnostics()
                postFeedback("Restored $count workspace record(s) from backup.")
            }.onFailure { err ->
                postFeedback("JSON import failed: ${err.message}", isError = true)
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            refreshDiagnostics()
            postFeedback("Build log console cleared.")
        }
    }

    fun resetLogsAndAudit() {
        viewModelScope.launch {
            repository.resetAuditAndBuildLogs()
            refreshDiagnostics()
            postFeedback("Audit trail and build records cleared.")
        }
    }

    class Factory(private val repository: BgsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BgsViewModel(repository) as T
        }
    }
}
