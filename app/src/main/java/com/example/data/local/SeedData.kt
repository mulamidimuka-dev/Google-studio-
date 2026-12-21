package com.example.data.local

/**
 * Seeds structural starter workspace records on first launch only.
 * Honest policy: NEVER seeds fake compiled APKs, fake build successes, or fake connected accounts.
 */
object SeedData {
    fun initialProjects(): List<ProjectEntity> = listOf(
        ProjectEntity(
            name = "BGS Command Core",
            codeName = "CORE-102",
            packageName = "com.aistudio.bgscommand.qxrptk",
            type = "ANDROID_APP",
            versionName = "1.0.0",
            versionCode = 1,
            minSdk = 24,
            targetSdk = 37,
            status = "IN_DEVELOPMENT",
            repoUrl = "",
            workflowFile = "android-build.yml",
            description = "Unified native Android command center for Blizzard Game Studio operations and project management.",
            gradleSnippet = """
                android {
                  defaultConfig {
                    applicationId = "com.aistudio.bgscommand.qxrptk"
                    minSdk = 24
                    targetSdk = 37
                    versionCode = 1
                    versionName = "1.0.0"
                  }
                }
            """.trimIndent()
        )
    )

    fun initialDocuments(): List<DocumentEntity> = listOf(
        DocumentEntity(
            title = "BGS Command Core — Technical Architecture (TDD)",
            docType = "TDD",
            version = "1.0",
            status = "APPROVED",
            content = "Architecture: MVVM + Clean Repository Layer.\nPersistence: Local Room SQLite database (bgs_command_core.db).\nSecurity: Android Keystore AES-256-GCM CredentialVault.\nNetworking: OkHttp REST probes for GitHub, OneDrive (Microsoft Graph), and Notion.\nBuild Policy: Local preflight audits + optional real GitHub Actions workflow dispatch. No simulated APK compilations."
        ),
        DocumentEntity(
            title = "BGS Mobile Companion — Design Blueprint (GDD)",
            docType = "GDD",
            version = "0.9",
            status = "DRAFT",
            content = "Vision: Equip Blizzard Game Studio engineers, designers, and producers with a fast, offline-first mobile command surface.\nIdentity: Graphite dark base (#0B0E14), Gold (#F0B94D), Ice-Blue (#5CE1E6).\nSlogan: LESS TALK, MORE PLAY."
        ),
        DocumentEntity(
            title = "GitHub Actions Android CI Workflow Template",
            docType = "RUNBOOK",
            version = "1.0",
            status = "REVIEW",
            content = "name: Android Build\non:\n  workflow_dispatch:\njobs:\n  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - uses: actions/setup-java@v4\n        with: { distribution: 'temurin', java-version: '17' }\n      - run: ./gradlew :app:testDebugUnitTest :app:assembleDebug"
        )
    )

    fun initialAgents(): List<AgentEntity> = listOf(
        AgentEntity(
            name = "Forge Architect",
            callSign = "BGS-AGT-01",
            role = "ARCHITECT",
            status = "STANDBY",
            directive = "Review module boundaries, Room schema migrations, and Kotlin DSL build configurations before release.",
            endpointConfigured = false,
            tasksAssigned = 1
        ),
        AgentEntity(
            name = "Frost Build Ops",
            callSign = "BGS-AGT-02",
            role = "ANDROID_BUILD",
            status = "STANDBY",
            directive = "Validate preflight checks, signing secret hygiene, and remote GitHub Actions workflow dispatch readiness.",
            endpointConfigured = false,
            tasksAssigned = 1
        ),
        AgentEntity(
            name = "Sentinel QA",
            callSign = "BGS-AGT-03",
            role = "QA_TESTER",
            status = "STANDBY",
            directive = "Track Robolectric suite coverage, offline resilience, touch target compliance, and regression checklists.",
            endpointConfigured = false,
            tasksAssigned = 0
        )
    )

    fun initialMissions(): List<MissionEntity> = listOf(
        MissionEntity(
            title = "Configure GitHub PAT in Encrypted Vault",
            category = "SECURITY",
            priority = "HIGH",
            status = "BACKLOG",
            assignee = "Studio Admin",
            details = "Add a fine-grained GitHub token with repo/actions scope in Credential Vault to enable real repository checks and CI workflow dispatches.",
            dueLabel = "Setup"
        ),
        MissionEntity(
            title = "Import real signed APK/AAB artifact for SHA-256 verification",
            category = "RELEASE",
            priority = "NORMAL",
            status = "BACKLOG",
            assignee = "Release Ops",
            details = "Use Android Storage Access Framework inside the Artifact Vault to attach and verify an actual compiled binary.",
            dueLabel = "Pre-Release"
        ),
        MissionEntity(
            title = "Review OneDrive & Notion API scopes",
            category = "MISSION",
            priority = "NORMAL",
            status = "IN_PROGRESS",
            assignee = "Platform Ops",
            details = "Confirm Microsoft Graph Files.Read token and Notion internal integration access for external workspace syncing.",
            dueLabel = "Sprint 1"
        )
    )

    fun initialWorkflows(): List<WorkflowEntity> = listOf(
        WorkflowEntity(
            name = "Local Android Preflight Audit",
            triggerType = "MANUAL",
            targetService = "LOCAL_AUDIT",
            enabled = true,
            conditionNote = "Validates package name, SDK versions, network state, and Vault token presence without claiming compilation.",
            lastRunStatus = "READY"
        ),
        WorkflowEntity(
            name = "GitHub Actions Debug Dispatch",
            triggerType = "MANUAL",
            targetService = "GITHUB_ACTIONS",
            enabled = false,
            conditionNote = "Requires encrypted GitHub PAT + owner/repo target configured in Credential Vault.",
            lastRunStatus = "NEEDS_CONFIG"
        ),
        WorkflowEntity(
            name = "OneDrive Release Archive Check",
            triggerType = "RELEASE_TAG",
            targetService = "ONEDRIVE_ARCHIVE",
            enabled = false,
            conditionNote = "Requires Microsoft Graph Bearer token configured in Credential Vault.",
            lastRunStatus = "NEEDS_CONFIG"
        ),
        WorkflowEntity(
            name = "Notion GDD/TDD Workspace Probe",
            triggerType = "MANUAL",
            targetService = "NOTION_SYNC",
            enabled = false,
            conditionNote = "Requires Notion integration token configured in Credential Vault.",
            lastRunStatus = "NEEDS_CONFIG"
        )
    )
}
