package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.remote.ConnectionState
import com.example.data.remote.IntegrationClient
import com.example.data.repository.BgsRepository
import com.example.data.security.CredentialVault
import com.example.data.system.SystemInspector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: BgsDatabase
    private lateinit var repository: BgsRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BgsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BgsRepository(
            dao = db.bgsDao(),
            vault = CredentialVault(context),
            integrationClient = IntegrationClient(),
            systemInspector = SystemInspector(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app identity strings match BGS Command Core branding`() {
        assertEquals("BGS Command Core 2.0", context.getString(R.string.app_name))
        assertEquals("BLIZZARD GAME STUDIO", context.getString(R.string.studio_name))
        assertEquals("LESS TALK, MORE PLAY.", context.getString(R.string.slogan))
    }

    @Test
    fun `ensureSeeded creates 102 module states and zero fake artifacts`() = runTest {
        repository.ensureSeeded()
        val states = repository.moduleStates.first()
        assertEquals(102, states.size)
        val artifacts = repository.artifacts.first()
        assertTrue("No fake compiled artifacts should be seeded", artifacts.isEmpty())
    }

    @Test
    fun `project CRUD and local preflight audit report honest remote requirement`() = runTest {
        repository.ensureSeeded()
        val newProj = ProjectEntity(
            name = "Apex Arena Companion",
            codeName = "APEX-01",
            packageName = "com.bgs.apexarena",
            type = "GAME_ANDROID",
            versionName = "0.4.0",
            versionCode = 4,
            minSdk = 24,
            targetSdk = 37,
            status = "IN_DEVELOPMENT"
        )
        repository.saveProject(newProj)
        val saved = repository.projects.first().first { it.codeName == "APEX-01" }
        val audit = repository.runRealPreflightAudit(saved, "RELEASE_AAB")
        assertTrue(
            "Preflight must never claim local APK compilation succeeded",
            audit.status == "REMOTE_REQUIRED" || audit.status == "PREFLIGHT_WARN"
        )
        assertTrue(audit.summary.contains("No on-device APK compiler"))
    }

    @Test
    fun `unconfigured external integrations report NOT_CONFIGURED honestly`() = runTest {
        val gh = repository.checkGitHub()
        val od = repository.checkOneDrive()
        val nt = repository.checkNotion()
        assertEquals(ConnectionState.NOT_CONFIGURED, gh.state)
        assertEquals(ConnectionState.NOT_CONFIGURED, od.state)
        assertEquals(ConnectionState.NOT_CONFIGURED, nt.state)
    }

    @Test
    fun `workspace JSON export never leaks secrets`() = runTest {
        repository.ensureSeeded()
        val json = repository.buildWorkspaceExportJson()
        assertTrue(json.contains("\"moduleCount\": 102"))
        assertTrue(json.contains("\"secretsIncluded\": false"))
        assertFalse(json.contains("github_token"))
    }

    @Test
    fun `module checklist items toggle and persist cleanly`() = runTest {
        repository.ensureSeeded()
        repository.addModuleItem(moduleId = 15, title = "Verify manifest permissions", detail = "No broad storage", valueTag = "CHECK")
        val added = repository.allModuleItems.first().first { it.title == "Verify manifest permissions" }
        assertFalse(added.isCompleted)
        repository.toggleModuleItem(added)
        val updated = repository.allModuleItems.first().first { it.id == added.id }
        assertTrue(updated.isCompleted)
    }
}
