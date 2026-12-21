package com.example.data.repository

import android.net.Uri
import com.example.data.local.*
import com.example.data.remote.ConnectionState
import com.example.data.remote.IntegrationClient
import com.example.data.remote.IntegrationStatus
import com.example.data.security.CredentialVault
import com.example.data.security.VaultKey
import com.example.data.security.VaultStatusSnapshot
import com.example.data.system.NetworkDiagnostics
import com.example.data.system.SecurityPosture
import com.example.data.system.StorageDiagnostics
import com.example.data.system.SystemInspector
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class BgsRepository(
    private val dao: BgsDao,
    private val vault: CredentialVault,
    private val integrationClient: IntegrationClient,
    private val systemInspector: SystemInspector
) {
    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()
    val documents: Flow<List<DocumentEntity>> = dao.observeDocuments()
    val assets: Flow<List<AssetEntity>> = dao.observeAssets()
    val buildRecords: Flow<List<BuildRecordEntity>> = dao.observeBuildRecords()
    val artifacts: Flow<List<ArtifactEntity>> = dao.observeArtifacts()
    val buildLogs: Flow<List<BuildLogEntity>> = dao.observeBuildLogs()
    val agents: Flow<List<AgentEntity>> = dao.observeAgents()
    val missions: Flow<List<MissionEntity>> = dao.observeMissions()
    val workflows: Flow<List<WorkflowEntity>> = dao.observeWorkflows()
    val moduleStates: Flow<List<ModuleStateEntity>> = dao.observeModuleStates()
    val allModuleItems: Flow<List<ModuleItemEntity>> = dao.observeAllModuleItems()
    val auditEvents: Flow<List<AuditEventEntity>> = dao.observeAuditEvents()

    suspend fun ensureSeeded() {
        if (dao.countModuleStates() == 0) {
            ModuleCatalog.all.forEach { def ->
                dao.upsertModuleState(
                    ModuleStateEntity(
                        moduleId = def.id,
                        isPinned = def.defaultPinned
                    )
                )
            }
        }
        if (dao.countModuleItems() == 0) {
            ModuleCatalog.all.forEach { def ->
                def.defaultChecklist.forEach { check ->
                    dao.upsertModuleItem(
                        ModuleItemEntity(
                            moduleId = def.id,
                            title = check,
                            valueTag = "CHECK"
                        )
                    )
                }
            }
        }
        if (dao.countProjects() == 0) {
            SeedData.initialProjects().forEach { dao.upsertProject(it) }
            logEvent("SYSTEM", "Initialized", "Seeded starter BGS Command Core project record.")
            logBuild("INFO", "SYSTEM", "BGS Command Core initialized. Local Room persistence active. No fake APK builds registered.")
        }
        if (dao.countDocuments() == 0) {
            SeedData.initialDocuments().forEach { dao.upsertDocument(it) }
        }
        if (dao.countAgents() == 0) {
            SeedData.initialAgents().forEach { dao.upsertAgent(it) }
        }
        if (dao.countMissions() == 0) {
            SeedData.initialMissions().forEach { dao.upsertMission(it) }
        }
        if (dao.countWorkflows() == 0) {
            SeedData.initialWorkflows().forEach { dao.upsertWorkflow(it) }
        }
    }

    // Projects
    suspend fun saveProject(project: ProjectEntity) {
        dao.upsertProject(project.copy(updatedAt = System.currentTimeMillis()))
        logEvent("PROJECT", if (project.id == 0L) "Created" else "Updated", "${project.name} (${project.packageName})")
    }

    suspend fun deleteProject(project: ProjectEntity) {
        dao.deleteProject(project)
        logEvent("PROJECT", "Deleted", project.name)
    }

    // Documents
    suspend fun saveDocument(doc: DocumentEntity) {
        dao.upsertDocument(doc.copy(updatedAt = System.currentTimeMillis()))
        logEvent("MODULE", "Doc Saved", "[${doc.docType}] ${doc.title}")
    }

    suspend fun deleteDocument(doc: DocumentEntity) {
        dao.deleteDocument(doc)
        logEvent("MODULE", "Doc Deleted", doc.title)
    }

    // Assets & Real File Import
    suspend fun importAssetFromUri(uri: Uri, category: String, projectId: Long?): Result<AssetEntity> {
        val result = systemInspector.inspectAndHashUri(uri, captureTextPreview = true)
        return result.map { meta ->
            val validation = when {
                meta.sizeBytes <= 0L -> "INVALID" to "Zero-byte file detected."
                meta.sizeBytes > 50L * 1024 * 1024 -> "WARNING" to "Exceeds 50 MB mobile budget warning."
                else -> "VERIFIED" to "Real SHA-256 computed (${meta.sha256.take(12)}…)."
            }
            val asset = AssetEntity(
                projectId = projectId,
                name = meta.displayName,
                category = category,
                fileSizeBytes = meta.sizeBytes,
                mimeType = meta.mimeType,
                sha256 = meta.sha256,
                validationStatus = validation.first,
                validationNote = validation.second
            )
            val id = dao.upsertAsset(asset)
            logBuild("SUCCESS", "IMPORT", "Asset imported: ${meta.displayName} (${meta.sizeBytes} B) SHA-256=${meta.sha256.take(16)}…")
            logEvent("DATA", "Asset Imported", "${meta.displayName} (${meta.mimeType})")
            asset.copy(id = id)
        }
    }

    suspend fun deleteAsset(asset: AssetEntity) {
        dao.deleteAsset(asset)
        logEvent("DATA", "Asset Removed", asset.name)
    }

    // Artifacts & Real APK/AAB Import
    suspend fun importArtifactFromUri(uri: Uri, versionLabel: String, notes: String): Result<ArtifactEntity> {
        val result = systemInspector.inspectAndHashUri(uri, captureTextPreview = false)
        return result.map { meta ->
            val upper = meta.displayName.uppercase()
            val kind = when {
                upper.endsWith(".AAB") -> "AAB"
                upper.endsWith(".APK") -> "APK"
                upper.endsWith(".ZIP") -> "ZIP"
                upper.endsWith(".JSON") -> "JSON"
                else -> "MAPPING"
            }
            val artifact = ArtifactEntity(
                fileName = meta.displayName,
                artifactType = kind,
                versionLabel = versionLabel.ifBlank { "Imported" },
                fileSizeBytes = meta.sizeBytes,
                sha256 = meta.sha256,
                source = "IMPORTED_FILE",
                verified = meta.sizeBytes > 0L,
                notes = notes.ifBlank { "Imported via Android SAF; SHA-256 verified on device." }
            )
            val id = dao.upsertArtifact(artifact)
            logBuild("SUCCESS", "IMPORT", "Artifact registered: ${meta.displayName} [$kind] SHA-256=${meta.sha256}")
            logEvent("BUILD", "Artifact Verified", "${meta.displayName} (${meta.sizeBytes} B)")
            artifact.copy(id = id)
        }
    }

    suspend fun deleteArtifact(artifact: ArtifactEntity) {
        dao.deleteArtifact(artifact)
        logEvent("BUILD", "Artifact Removed", artifact.fileName)
    }

    // Build Center: Real Local Preflight Audit (honestly never claims APK compilation)
    suspend fun runRealPreflightAudit(project: ProjectEntity, target: String): BuildRecordEntity {
        val network = systemInspector.inspectNetwork()
        val vaultSnap = vault.snapshot()
        val checks = mutableListOf<String>()
        var warnings = 0

        if (project.packageName.matches(Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$"))) {
            checks.add("PASS: Valid Android applicationId (${project.packageName})")
        } else {
            warnings++
            checks.add("WARN: Invalid applicationId format (${project.packageName})")
        }

        if (project.minSdk in 21..project.targetSdk) {
            checks.add("PASS: SDK range minSdk=${project.minSdk} <= targetSdk=${project.targetSdk}")
        } else {
            warnings++
            checks.add("WARN: Check SDK bounds min=${project.minSdk}, target=${project.targetSdk}")
        }

        if (vaultSnap.statuses[VaultKey.GITHUB_TOKEN] == true) {
            checks.add("PASS: GitHub token encrypted in Vault")
        } else {
            warnings++
            checks.add("WARN: No GitHub token stored; remote CI dispatch unavailable")
        }

        if (network.hasValidatedInternet) {
            checks.add("PASS: Validated internet via ${network.transportLabel}")
        } else {
            warnings++
            checks.add("WARN: Device offline or internet unvalidated (${network.transportLabel})")
        }

        val status = if (warnings == 0) "REMOTE_REQUIRED" else "PREFLIGHT_WARN"
        val summary = "Local audit completed (${checks.size - warnings}/${checks.size} checks OK). No on-device APK compiler exists; dispatch to remote CI runner to compile $target."
        val record = BuildRecordEntity(
            projectId = project.id,
            projectName = project.name,
            target = target,
            status = status,
            runner = "LOCAL_PREFLIGHT",
            summary = summary
        )
        val id = dao.insertBuildRecord(record)
        checks.forEach { line ->
            val level = if (line.startsWith("PASS")) "INFO" else "WARN"
            logBuild(level, "PREFLIGHT", "[${project.codeName}] $line")
        }
        logBuild("WARN", "PREFLIGHT", "[${project.codeName}] Compilation NOT performed locally — real APK/AAB requires GitHub Actions or external Gradle runner.")
        logEvent("BUILD", "Preflight Audit", "${project.name} → $status")
        return record.copy(id = id)
    }

    suspend fun dispatchRemoteCiBuild(project: ProjectEntity, target: String): BuildRecordEntity {
        val token = vault.readSecret(VaultKey.GITHUB_TOKEN).orEmpty()
        val repo = project.repoUrl.ifBlank { vault.readSecret(VaultKey.GITHUB_REPO).orEmpty() }
            .removePrefix("https://github.com/")
            .removeSuffix(".git")
            .trim('/')
        val network = systemInspector.inspectNetwork()

        if (!network.isConnected) {
            val msg = "Offline (${network.transportLabel}): cannot contact api.github.com."
            val record = BuildRecordEntity(
                projectId = project.id,
                projectName = project.name,
                target = target,
                status = "FAILED",
                runner = "GITHUB_ACTIONS",
                summary = msg
            )
            dao.insertBuildRecord(record)
            logBuild("ERROR", "GITHUB", msg)
            return record
        }

        if (token.isBlank() || repo.isBlank() || !repo.contains("/")) {
            val msg = "Missing GitHub PAT or owner/repo in Vault/Project. No request sent."
            val record = BuildRecordEntity(
                projectId = project.id,
                projectName = project.name,
                target = target,
                status = "REMOTE_REQUIRED",
                runner = "GITHUB_ACTIONS",
                summary = msg
            )
            dao.insertBuildRecord(record)
            logBuild("WARN", "GITHUB", msg)
            return record
        }

        val (ok, detail) = integrationClient.dispatchGitHubWorkflow(
            token = token,
            ownerRepo = repo,
            workflowFile = project.workflowFile
        )
        val record = BuildRecordEntity(
            projectId = project.id,
            projectName = project.name,
            target = target,
            status = if (ok) "DISPATCHED" else "FAILED",
            runner = "GITHUB_ACTIONS",
            summary = detail,
            remoteRunUrl = if (ok) "https://github.com/$repo/actions" else ""
        )
        dao.insertBuildRecord(record)
        logBuild(if (ok) "SUCCESS" else "ERROR", "GITHUB", detail)
        logEvent("BUILD", if (ok) "CI Dispatched" else "CI Failed", "${project.name}: $repo")
        return record
    }

    // Agents
    suspend fun saveAgent(agent: AgentEntity) {
        dao.upsertAgent(agent.copy(updatedAt = System.currentTimeMillis()))
        logEvent("MODULE", "Agent Saved", "${agent.callSign} • ${agent.name}")
    }

    suspend fun deleteAgent(agent: AgentEntity) {
        dao.deleteAgent(agent)
        logEvent("MODULE", "Agent Removed", agent.name)
    }

    // Missions
    suspend fun saveMission(mission: MissionEntity) {
        dao.upsertMission(mission.copy(updatedAt = System.currentTimeMillis()))
        logEvent("MODULE", "Mission Saved", "[${mission.priority}] ${mission.title}")
    }

    suspend fun deleteMission(mission: MissionEntity) {
        dao.deleteMission(mission)
        logEvent("MODULE", "Mission Deleted", mission.title)
    }

    // Workflows
    suspend fun saveWorkflow(workflow: WorkflowEntity) {
        dao.upsertWorkflow(workflow.copy(updatedAt = System.currentTimeMillis()))
        logEvent("MODULE", "Workflow Updated", "${workflow.name} (enabled=${workflow.enabled})")
    }

    suspend fun deleteWorkflow(workflow: WorkflowEntity) {
        dao.deleteWorkflow(workflow)
    }

    // Module State & Checklist Workbench (102 modules)
    suspend fun togglePinModule(moduleId: Int) {
        val current = dao.getModuleState(moduleId) ?: ModuleStateEntity(moduleId = moduleId)
        dao.upsertModuleState(current.copy(isPinned = !current.isPinned))
        val def = ModuleCatalog.byId[moduleId]
        if (def != null) {
            logEvent("MODULE", if (!current.isPinned) "Pinned" else "Unpinned", "${def.code} ${def.title}")
        }
    }

    suspend fun markModuleOpened(moduleId: Int) {
        val current = dao.getModuleState(moduleId) ?: ModuleStateEntity(moduleId = moduleId)
        dao.upsertModuleState(current.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun saveModuleNotes(moduleId: Int, notes: String, statusOverride: String = "") {
        val current = dao.getModuleState(moduleId) ?: ModuleStateEntity(moduleId = moduleId)
        dao.upsertModuleState(
            current.copy(
                notes = notes,
                statusOverride = statusOverride,
                lastOpenedAt = System.currentTimeMillis()
            )
        )
        val def = ModuleCatalog.byId[moduleId]
        if (def != null) {
            logEvent("MODULE", "Notes Saved", def.code)
        }
    }

    suspend fun addModuleItem(moduleId: Int, title: String, detail: String, valueTag: String) {
        dao.upsertModuleItem(
            ModuleItemEntity(
                moduleId = moduleId,
                title = title.trim(),
                detail = detail.trim(),
                valueTag = valueTag.trim().ifBlank { "NOTE" }
            )
        )
    }

    suspend fun toggleModuleItem(item: ModuleItemEntity) {
        dao.updateModuleItem(item.copy(isCompleted = !item.isCompleted))
    }

    suspend fun deleteModuleItem(item: ModuleItemEntity) {
        dao.deleteModuleItem(item)
    }

    // Credential Vault
    suspend fun saveVaultSecret(key: VaultKey, rawValue: String): Result<Unit> {
        val res = vault.saveSecret(key, rawValue)
        if (res.isSuccess) {
            logBuild("INFO", "VAULT", "Encrypted credential updated for ${key.service} (${key.label}).")
            logEvent("SECURITY", "Vault Updated", key.label)
        } else {
            logBuild("ERROR", "VAULT", "Failed to encrypt ${key.label}: ${res.exceptionOrNull()?.message}")
        }
        return res
    }

    suspend fun removeVaultSecret(key: VaultKey) {
        vault.removeSecret(key)
        logBuild("WARN", "VAULT", "Removed credential slot: ${key.label}")
        logEvent("SECURITY", "Vault Removed", key.label)
    }

    fun getVaultSnapshot(): VaultStatusSnapshot = vault.snapshot()

    // Real External Integrations
    suspend fun checkGitHub(): IntegrationStatus {
        val token = vault.readSecret(VaultKey.GITHUB_TOKEN).orEmpty()
        val repo = vault.readSecret(VaultKey.GITHUB_REPO)
        val status = integrationClient.testGitHub(token, repo)
        logBuild(statusLogLevel(status.state), "GITHUB", "${status.summary} ${status.detail}".trim())
        return status
    }

    suspend fun checkOneDrive(): IntegrationStatus {
        val token = vault.readSecret(VaultKey.ONEDRIVE_TOKEN).orEmpty()
        val status = integrationClient.testOneDrive(token)
        logBuild(statusLogLevel(status.state), "ONEDRIVE", "${status.summary} ${status.detail}".trim())
        return status
    }

    suspend fun checkNotion(): IntegrationStatus {
        val token = vault.readSecret(VaultKey.NOTION_TOKEN).orEmpty()
        val status = integrationClient.testNotion(token)
        logBuild(statusLogLevel(status.state), "NOTION", "${status.summary} ${status.detail}".trim())
        return status
    }

    suspend fun checkGemini(): IntegrationStatus {
        val apiKey = vault.readSecret(VaultKey.GEMINI_API_KEY).orEmpty()
        val status = integrationClient.testGemini(apiKey)
        logBuild(statusLogLevel(status.state), "GEMINI", "${status.summary} ${status.detail}".trim())
        return status
    }

    suspend fun checkOpenAI(): IntegrationStatus {
        val apiKey = vault.readSecret(VaultKey.OPENAI_API_KEY).orEmpty()
        val status = integrationClient.testOpenAI(apiKey)
        logBuild(statusLogLevel(status.state), "OPENAI", "${status.summary} ${status.detail}".trim())
        return status
    }

    // Diagnostics
    fun getStorageDiagnostics(): StorageDiagnostics = systemInspector.inspectStorage()
    fun getNetworkDiagnostics(): NetworkDiagnostics = systemInspector.inspectNetwork()
    fun getSecurityPosture(): SecurityPosture = systemInspector.inspectSecurity()

    // Logs & Reset
    suspend fun clearLogs() {
        dao.clearBuildLogs()
        logBuild("INFO", "SYSTEM", "Build log console cleared by operator.")
    }

    suspend fun logEvent(category: String, action: String, detail: String) {
        dao.insertAuditEvent(AuditEventEntity(category = category, action = action, detail = detail))
    }

    suspend fun logBuild(level: String, source: String, message: String) {
        dao.insertBuildLog(BuildLogEntity(level = level, source = source, message = message))
    }

    // Full workspace backup. Vault secrets are deliberately excluded because they are
    // encrypted with an Android Keystore key that cannot be moved safely between installs.
    suspend fun buildWorkspaceExportJson(): String {
        val root = JSONObject()
            .put("schema", "bgs_command_core_full_backup_v2")
            .put("exportedAt", System.currentTimeMillis())
            .put("moduleCount", ModuleCatalog.all.size)
            .put("secretsIncluded", false)
            .put("restoreNote", "Re-enter integration credentials after reinstall.")
        fun array(items: List<JSONObject>) = JSONArray().also { out -> items.forEach(out::put) }
        root.put("projects", array(dao.getAllProjectsSnapshot().map { p -> JSONObject()
            .put("id", p.id).put("name", p.name).put("codeName", p.codeName).put("packageName", p.packageName)
            .put("type", p.type).put("versionName", p.versionName).put("versionCode", p.versionCode)
            .put("minSdk", p.minSdk).put("targetSdk", p.targetSdk).put("status", p.status).put("repoUrl", p.repoUrl)
            .put("workflowFile", p.workflowFile).put("description", p.description).put("gradleSnippet", p.gradleSnippet)
            .put("updatedAt", p.updatedAt) }))
        root.put("documents", array(dao.getAllDocumentsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("projectId", x.projectId).put("title", x.title).put("docType", x.docType)
            .put("version", x.version).put("status", x.status).put("content", x.content).put("updatedAt", x.updatedAt) }))
        root.put("assets", array(dao.getAllAssetsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("projectId", x.projectId).put("name", x.name).put("category", x.category)
            .put("fileSizeBytes", x.fileSizeBytes).put("mimeType", x.mimeType).put("sha256", x.sha256)
            .put("validationStatus", x.validationStatus).put("validationNote", x.validationNote)
            .put("license", x.license).put("createdAt", x.createdAt) }))
        root.put("buildRecords", array(dao.getAllBuildRecordsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("projectId", x.projectId).put("projectName", x.projectName).put("target", x.target)
            .put("status", x.status).put("runner", x.runner).put("summary", x.summary)
            .put("remoteRunUrl", x.remoteRunUrl).put("createdAt", x.createdAt) }))
        root.put("artifacts", array(dao.getAllArtifactsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("projectId", x.projectId).put("fileName", x.fileName).put("artifactType", x.artifactType)
            .put("versionLabel", x.versionLabel).put("fileSizeBytes", x.fileSizeBytes).put("sha256", x.sha256)
            .put("source", x.source).put("verified", x.verified).put("notes", x.notes).put("createdAt", x.createdAt) }))
        root.put("buildLogs", array(dao.getAllBuildLogsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("level", x.level).put("source", x.source).put("message", x.message).put("timestamp", x.timestamp) }))
        root.put("agents", array(dao.getAllAgentsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("name", x.name).put("callSign", x.callSign).put("role", x.role).put("status", x.status)
            .put("directive", x.directive).put("endpointConfigured", x.endpointConfigured)
            .put("tasksAssigned", x.tasksAssigned).put("updatedAt", x.updatedAt) }))
        root.put("missions", array(dao.getAllMissionsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("projectId", x.projectId).put("title", x.title).put("category", x.category)
            .put("priority", x.priority).put("status", x.status).put("assignee", x.assignee)
            .put("details", x.details).put("dueLabel", x.dueLabel).put("updatedAt", x.updatedAt) }))
        root.put("workflows", array(dao.getAllWorkflowsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("name", x.name).put("triggerType", x.triggerType).put("targetService", x.targetService)
            .put("enabled", x.enabled).put("conditionNote", x.conditionNote).put("lastRunStatus", x.lastRunStatus)
            .put("updatedAt", x.updatedAt) }))
        root.put("moduleStates", array(dao.getAllModuleStatesSnapshot().map { x -> JSONObject()
            .put("moduleId", x.moduleId).put("isPinned", x.isPinned).put("statusOverride", x.statusOverride)
            .put("notes", x.notes).put("lastOpenedAt", x.lastOpenedAt) }))
        root.put("moduleItems", array(dao.getAllModuleItemsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("moduleId", x.moduleId).put("title", x.title).put("detail", x.detail)
            .put("valueTag", x.valueTag).put("isCompleted", x.isCompleted).put("createdAt", x.createdAt) }))
        root.put("auditEvents", array(dao.getAllAuditEventsSnapshot().map { x -> JSONObject()
            .put("id", x.id).put("category", x.category).put("action", x.action).put("detail", x.detail).put("timestamp", x.timestamp) }))
        return root.toString(2)
    }

    suspend fun exportWorkspaceToUri(uri: Uri): Result<Int> {
        val json = buildWorkspaceExportJson()
        val res = systemInspector.writeTextToUri(uri, json)
        res.onSuccess { bytes ->
            logBuild("SUCCESS", "EXPORT", "Full workspace backup exported ($bytes bytes; Vault secrets excluded).")
            logEvent("DATA", "Workspace Backup Exported", "$bytes bytes JSON")
        }
        return res
    }

    suspend fun importProjectsFromJsonUri(uri: Uri): Result<Int> {
        val textResult = systemInspector.readFullText(uri)
        return textResult.mapCatching { text ->
            val root = JSONObject(text)
            val projectRows = root.optJSONArray("projects") ?: throw IllegalArgumentException("Backup JSON missing 'projects' array.")
            var restored = 0
            fun rows(key: String) = root.optJSONArray(key) ?: JSONArray()
            fun projectId(o: JSONObject): Long? = if (o.isNull("projectId")) null else o.optLong("projectId")
            for (i in 0 until projectRows.length()) {
                val o = projectRows.getJSONObject(i)
                val name = o.optString("name").trim()
                val pkg = o.optString("packageName").trim()
                if (name.isNotEmpty() && pkg.isNotEmpty()) {
                    dao.upsertProject(ProjectEntity(o.optLong("id"), name, o.optString("codeName", "IMP-\${i + 1}"),
                        pkg, o.optString("type", "ANDROID_APP"), o.optString("versionName", "1.0.0"),
                        o.optInt("versionCode", 1), o.optInt("minSdk", 24), o.optInt("targetSdk", 37),
                        o.optString("status", "PLANNING"), o.optString("repoUrl", ""),
                        o.optString("workflowFile", "android-build.yml"), o.optString("description", ""),
                        o.optString("gradleSnippet", ""), o.optLong("updatedAt", System.currentTimeMillis())))
                    restored++
                }
            }
            val docs = rows("documents")
            for (i in 0 until docs.length()) { val o = docs.getJSONObject(i)
                dao.upsertDocument(DocumentEntity(o.optLong("id"), projectId(o), o.optString("title"), o.optString("docType", "NOTES"),
                    o.optString("version", "1.0"), o.optString("status", "DRAFT"), o.optString("content"),
                    o.optLong("updatedAt", System.currentTimeMillis()))); restored++ }
            val assets = rows("assets")
            for (i in 0 until assets.length()) { val o = assets.getJSONObject(i)
                dao.upsertAsset(AssetEntity(o.optLong("id"), projectId(o), o.optString("name"), o.optString("category", "OTHER"),
                    o.optLong("fileSizeBytes"), o.optString("mimeType"), o.optString("sha256"), o.optString("validationStatus", "PENDING"),
                    o.optString("validationNote"), o.optString("license", "Internal Studio"), o.optLong("createdAt", System.currentTimeMillis()))); restored++ }
            val builds = rows("buildRecords")
            for (i in 0 until builds.length()) { val o = builds.getJSONObject(i)
                dao.insertBuildRecord(BuildRecordEntity(o.optLong("id"), o.optLong("projectId"), o.optString("projectName"),
                    o.optString("target"), o.optString("status"), o.optString("runner"), o.optString("summary"),
                    o.optString("remoteRunUrl"), o.optLong("createdAt", System.currentTimeMillis()))); restored++ }
            val artifacts = rows("artifacts")
            for (i in 0 until artifacts.length()) { val o = artifacts.getJSONObject(i)
                dao.upsertArtifact(ArtifactEntity(o.optLong("id"), projectId(o), o.optString("fileName"), o.optString("artifactType", "ZIP"),
                    o.optString("versionLabel", "Imported"), o.optLong("fileSizeBytes"), o.optString("sha256"),
                    o.optString("source", "IMPORTED_FILE"), o.optBoolean("verified"), o.optString("notes"),
                    o.optLong("createdAt", System.currentTimeMillis()))); restored++ }
            val logs = rows("buildLogs")
            for (i in 0 until logs.length()) { val o = logs.getJSONObject(i)
                dao.insertBuildLog(BuildLogEntity(o.optLong("id"), o.optString("level", "INFO"), o.optString("source", "IMPORT"),
                    o.optString("message"), o.optLong("timestamp", System.currentTimeMillis()))); restored++ }
            val agents = rows("agents")
            for (i in 0 until agents.length()) { val o = agents.getJSONObject(i)
                dao.upsertAgent(AgentEntity(o.optLong("id"), o.optString("name"), o.optString("callSign"), o.optString("role", "QA_TESTER"),
                    o.optString("status", "STANDBY"), o.optString("directive"), o.optBoolean("endpointConfigured"),
                    o.optInt("tasksAssigned"), o.optLong("updatedAt", System.currentTimeMillis()))); restored++ }
            val missions = rows("missions")
            for (i in 0 until missions.length()) { val o = missions.getJSONObject(i)
                dao.upsertMission(MissionEntity(o.optLong("id"), projectId(o), o.optString("title"), o.optString("category", "MISSION"),
                    o.optString("priority", "NORMAL"), o.optString("status", "BACKLOG"), o.optString("assignee", "Unassigned"),
                    o.optString("details"), o.optString("dueLabel"), o.optLong("updatedAt", System.currentTimeMillis()))); restored++ }
            val workflows = rows("workflows")
            for (i in 0 until workflows.length()) { val o = workflows.getJSONObject(i)
                dao.upsertWorkflow(WorkflowEntity(o.optLong("id"), o.optString("name"), o.optString("triggerType", "MANUAL"),
                    o.optString("targetService", "LOCAL_AUDIT"), o.optBoolean("enabled"), o.optString("conditionNote"),
                    o.optString("lastRunStatus", "NEVER_RUN"), o.optLong("updatedAt", System.currentTimeMillis()))); restored++ }
            val states = rows("moduleStates")
            for (i in 0 until states.length()) { val o = states.getJSONObject(i)
                dao.upsertModuleState(ModuleStateEntity(o.optInt("moduleId"), o.optBoolean("isPinned"),
                    o.optString("statusOverride"), o.optString("notes"), o.optLong("lastOpenedAt"))); restored++ }
            val items = rows("moduleItems")
            for (i in 0 until items.length()) { val o = items.getJSONObject(i)
                dao.upsertModuleItem(ModuleItemEntity(o.optLong("id"), o.optInt("moduleId"), o.optString("title"),
                    o.optString("detail"), o.optString("valueTag"), o.optBoolean("isCompleted"),
                    o.optLong("createdAt", System.currentTimeMillis()))); restored++ }
            val events = rows("auditEvents")
            for (i in 0 until events.length()) { val o = events.getJSONObject(i)
                dao.insertAuditEvent(AuditEventEntity(o.optLong("id"), o.optString("category", "DATA"),
                    o.optString("action"), o.optString("detail"), o.optLong("timestamp", System.currentTimeMillis()))); restored++ }
            logBuild("SUCCESS", "IMPORT", "Restored $restored workspace records. Secrets were not imported.")
            logEvent("DATA", "Workspace Restored", "$restored record(s); integration credentials require re-entry.")
            restored
        }
    }

    suspend fun resetAuditAndBuildLogs() {
        dao.clearBuildLogs()
        dao.clearAuditEvents()
        dao.clearBuildRecords()
        logBuild("INFO", "SYSTEM", "Operational logs and audit history cleared.")
    }

    private fun statusLogLevel(state: ConnectionState): String = when (state) {
        ConnectionState.CONNECTED -> "SUCCESS"
        ConnectionState.NOT_CONFIGURED -> "INFO"
        ConnectionState.CHECKING -> "INFO"
        ConnectionState.AUTH_ERROR, ConnectionState.ERROR -> "ERROR"
        ConnectionState.OFFLINE -> "WARN"
    }
}
