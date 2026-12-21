package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BgsDao {
    // Complete backup snapshots
    @Query("SELECT * FROM documents") suspend fun getAllDocumentsSnapshot(): List<DocumentEntity>
    @Query("SELECT * FROM assets") suspend fun getAllAssetsSnapshot(): List<AssetEntity>
    @Query("SELECT * FROM build_records") suspend fun getAllBuildRecordsSnapshot(): List<BuildRecordEntity>
    @Query("SELECT * FROM artifacts") suspend fun getAllArtifactsSnapshot(): List<ArtifactEntity>
    @Query("SELECT * FROM build_logs") suspend fun getAllBuildLogsSnapshot(): List<BuildLogEntity>
    @Query("SELECT * FROM agents") suspend fun getAllAgentsSnapshot(): List<AgentEntity>
    @Query("SELECT * FROM missions") suspend fun getAllMissionsSnapshot(): List<MissionEntity>
    @Query("SELECT * FROM workflows") suspend fun getAllWorkflowsSnapshot(): List<WorkflowEntity>
    @Query("SELECT * FROM module_states") suspend fun getAllModuleStatesSnapshot(): List<ModuleStateEntity>
    @Query("SELECT * FROM module_items") suspend fun getAllModuleItemsSnapshot(): List<ModuleItemEntity>
    @Query("SELECT * FROM audit_events") suspend fun getAllAuditEventsSnapshot(): List<AuditEventEntity>

    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity): Long

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    // Documents
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: DocumentEntity): Long

    @Delete
    suspend fun deleteDocument(doc: DocumentEntity)

    // Assets
    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    fun observeAssets(): Flow<List<AssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: AssetEntity): Long

    @Delete
    suspend fun deleteAsset(asset: AssetEntity)

    // Build Records
    @Query("SELECT * FROM build_records ORDER BY createdAt DESC")
    fun observeBuildRecords(): Flow<List<BuildRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildRecord(record: BuildRecordEntity): Long

    @Query("DELETE FROM build_records")
    suspend fun clearBuildRecords()

    // Artifacts
    @Query("SELECT * FROM artifacts ORDER BY createdAt DESC")
    fun observeArtifacts(): Flow<List<ArtifactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtifact(artifact: ArtifactEntity): Long

    @Delete
    suspend fun deleteArtifact(artifact: ArtifactEntity)

    // Build Logs
    @Query("SELECT * FROM build_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeBuildLogs(): Flow<List<BuildLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildLog(log: BuildLogEntity): Long

    @Query("DELETE FROM build_logs")
    suspend fun clearBuildLogs()

    // Agents
    @Query("SELECT * FROM agents ORDER BY updatedAt DESC")
    fun observeAgents(): Flow<List<AgentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgent(agent: AgentEntity): Long

    @Delete
    suspend fun deleteAgent(agent: AgentEntity)

    // Missions
    @Query("SELECT * FROM missions ORDER BY updatedAt DESC")
    fun observeMissions(): Flow<List<MissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMission(mission: MissionEntity): Long

    @Delete
    suspend fun deleteMission(mission: MissionEntity)

    // Workflows
    @Query("SELECT * FROM workflows ORDER BY updatedAt DESC")
    fun observeWorkflows(): Flow<List<WorkflowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkflow(workflow: WorkflowEntity): Long

    @Delete
    suspend fun deleteWorkflow(workflow: WorkflowEntity)

    // Module states (102 modules)
    @Query("SELECT * FROM module_states ORDER BY moduleId ASC")
    fun observeModuleStates(): Flow<List<ModuleStateEntity>>

    @Query("SELECT * FROM module_states WHERE moduleId = :moduleId LIMIT 1")
    suspend fun getModuleState(moduleId: Int): ModuleStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModuleState(state: ModuleStateEntity)

    // Module structured items
    @Query("SELECT * FROM module_items ORDER BY isCompleted ASC, createdAt DESC")
    fun observeAllModuleItems(): Flow<List<ModuleItemEntity>>

    @Query("SELECT * FROM module_items WHERE moduleId = :moduleId ORDER BY isCompleted ASC, createdAt DESC")
    fun observeModuleItems(moduleId: Int): Flow<List<ModuleItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModuleItem(item: ModuleItemEntity): Long

    @Update
    suspend fun updateModuleItem(item: ModuleItemEntity)

    @Delete
    suspend fun deleteModuleItem(item: ModuleItemEntity)

    // Audit Events
    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC LIMIT 150")
    fun observeAuditEvents(): Flow<List<AuditEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditEvent(event: AuditEventEntity): Long

    @Query("DELETE FROM audit_events")
    suspend fun clearAuditEvents()

    // Counts for honest seeding and diagnostics
    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int

    @Query("SELECT COUNT(*) FROM module_states")
    suspend fun countModuleStates(): Int

    @Query("SELECT COUNT(*) FROM module_items")
    suspend fun countModuleItems(): Int

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun countDocuments(): Int

    @Query("SELECT COUNT(*) FROM assets")
    suspend fun countAssets(): Int

    @Query("SELECT COUNT(*) FROM agents")
    suspend fun countAgents(): Int

    @Query("SELECT COUNT(*) FROM missions")
    suspend fun countMissions(): Int

    @Query("SELECT COUNT(*) FROM workflows")
    suspend fun countWorkflows(): Int

    @Query("SELECT COUNT(*) FROM artifacts")
    suspend fun countArtifacts(): Int

    @Query("SELECT COUNT(*) FROM build_records")
    suspend fun countBuildRecords(): Int
}
