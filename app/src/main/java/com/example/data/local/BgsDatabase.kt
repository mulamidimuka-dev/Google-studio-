package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        DocumentEntity::class,
        AssetEntity::class,
        BuildRecordEntity::class,
        ArtifactEntity::class,
        BuildLogEntity::class,
        AgentEntity::class,
        MissionEntity::class,
        WorkflowEntity::class,
        ModuleStateEntity::class,
        ModuleItemEntity::class,
        AuditEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BgsDatabase : RoomDatabase() {
    abstract fun bgsDao(): BgsDao

    companion object {
        const val DB_NAME = "bgs_command_core.db"

        @Volatile
        private var INSTANCE: BgsDatabase? = null

        fun getInstance(context: Context): BgsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BgsDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
