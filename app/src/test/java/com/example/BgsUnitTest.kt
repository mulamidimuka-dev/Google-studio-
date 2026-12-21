package com.example

import com.example.data.local.ModuleCatalog
import com.example.data.local.ModuleDomain
import com.example.data.local.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BgsUnitTest {

    @Test
    fun `module catalog contains exactly 102 unique modules`() {
        val all = ModuleCatalog.all
        assertEquals("Expected exactly 102 modules", 102, all.size)
        assertEquals("Module IDs must be unique", 102, all.map { it.id }.toSet().size)
        assertEquals("Module codes must be unique", 102, all.map { it.code }.toSet().size)
        assertEquals("IDs must span 1..102", (1..102).toSet(), all.map { it.id }.toSet())
    }

    @Test
    fun `every module has defined purpose subtitle and valid domain`() {
        ModuleCatalog.all.forEach { mod ->
            assertTrue("Title blank for ${mod.code}", mod.title.isNotBlank())
            assertTrue("Subtitle blank for ${mod.code}", mod.subtitle.isNotBlank())
            assertTrue("Purpose blank for ${mod.code}", mod.purpose.isNotBlank())
        }
        val domainTotal = ModuleDomain.entries.sumOf { ModuleCatalog.countByDomain(it) }
        assertEquals(102, domainTotal)
    }

    @Test
    fun `seed data is honest and contains no fake repo tokens or compiled apk claims`() {
        val projects = SeedData.initialProjects()
        assertTrue(projects.isNotEmpty())
        projects.forEach { project ->
            assertTrue("Starter project should not fake repo URL", project.repoUrl.isBlank())
        }
        val workflows = SeedData.initialWorkflows()
        assertTrue(
            "External workflows must start disabled until credentials are configured",
            workflows.filter { it.targetService != "LOCAL_AUDIT" }.all { !it.enabled }
        )
    }
}
