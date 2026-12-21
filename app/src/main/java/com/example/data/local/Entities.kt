package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val codeName: String,
    val packageName: String,
    val type: String, // ANDROID_APP, GAME_ANDROID, SDK_MODULE
    val versionName: String,
    val versionCode: Int,
    val minSdk: Int,
    val targetSdk: Int,
    val status: String, // PLANNING, IN_DEVELOPMENT, TESTING, READY_FOR_CI, ARCHIVED
    val repoUrl: String = "",
    val workflowFile: String = "android-build.yml",
    val description: String = "",
    val gradleSnippet: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val title: String,
    val docType: String, // GDD, TDD, SPEC, LORE, API, RUNBOOK, NOTES
    val version: String,
    val status: String, // DRAFT, REVIEW, APPROVED
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val name: String,
    val category: String, // TEXTURE, AUDIO, MESH_3D, ICON, LOCALIZATION, SOURCE, OTHER
    val fileSizeBytes: Long,
    val mimeType: String,
    val sha256: String,
    val validationStatus: String, // PENDING, VERIFIED, WARNING, INVALID
    val validationNote: String,
    val license: String = "Internal Studio",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "build_records")
data class BuildRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val projectName: String,
    val target: String, // DEBUG_APK, RELEASE_APK, RELEASE_AAB, PREFLIGHT_AUDIT
    val status: String, // PREFLIGHT_PASS, PREFLIGHT_WARN, REMOTE_REQUIRED, DISPATCHED, FAILED, CANCELLED
    val runner: String, // LOCAL_PREFLIGHT, GITHUB_ACTIONS
    val summary: String,
    val remoteRunUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "artifacts")
data class ArtifactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val fileName: String,
    val artifactType: String, // APK, AAB, ZIP, MAPPING, JSON
    val versionLabel: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val source: String, // IMPORTED_FILE, REMOTE_CI_REF
    val verified: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "build_logs")
data class BuildLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String, // INFO, WARN, ERROR, SUCCESS
    val source: String, // PREFLIGHT, GITHUB, ONEDRIVE, NOTION, VAULT, IMPORT, EXPORT, SYSTEM
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "agents")
data class AgentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val callSign: String,
    val role: String, // ARCHITECT, ANDROID_BUILD, QA_TESTER, ASSET_AUDITOR, DOCS_SCRIBE, RELEASE_OPS
    val status: String, // STANDBY, ACTIVE, PAUSED, OFFLINE
    val directive: String,
    val endpointConfigured: Boolean = false,
    val tasksAssigned: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val title: String,
    val category: String, // MISSION, SPRINT, BUG, RELEASE, SECURITY
    val priority: String, // CRITICAL, HIGH, NORMAL, LOW
    val status: String, // BACKLOG, IN_PROGRESS, REVIEW, BLOCKED, DONE
    val assignee: String = "Unassigned",
    val details: String = "",
    val dueLabel: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerType: String, // MANUAL, ON_PUSH, NIGHTLY, RELEASE_TAG
    val targetService: String, // GITHUB_ACTIONS, LOCAL_AUDIT, NOTION_SYNC, ONEDRIVE_ARCHIVE
    val enabled: Boolean,
    val conditionNote: String,
    val lastRunStatus: String = "NEVER_RUN",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "module_states")
data class ModuleStateEntity(
    @PrimaryKey val moduleId: Int,
    val isPinned: Boolean = false,
    val statusOverride: String = "", // empty means derive honestly from system state
    val notes: String = "",
    val lastOpenedAt: Long = 0L
)

@Entity(tableName = "module_items")
data class ModuleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val moduleId: Int,
    val title: String,
    val detail: String = "",
    val valueTag: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // MODULE, PROJECT, BUILD, SECURITY, INTEGRATION, DATA
    val action: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)
