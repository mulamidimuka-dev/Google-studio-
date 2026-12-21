package com.example

import android.app.Application
import com.example.data.local.BgsDatabase
import com.example.data.remote.IntegrationClient
import com.example.data.repository.BgsRepository
import com.example.data.security.CredentialVault
import com.example.data.system.SystemInspector

class BgsApplication : Application() {
    lateinit var repository: BgsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = BgsDatabase.getInstance(this)
        val vault = CredentialVault(this)
        val integrationClient = IntegrationClient()
        val systemInspector = SystemInspector(this)
        repository = BgsRepository(
            dao = database.bgsDao(),
            vault = vault,
            integrationClient = integrationClient,
            systemInspector = systemInspector
        )
    }
}
