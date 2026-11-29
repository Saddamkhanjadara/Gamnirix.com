package com.example.flutterstudio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val organization: String,
    val path: String,
    val projectType: String, // FLUTTER or DART
    val template: String,
    val flutterVersion: String,
    val dartVersion: String,
    val createdAt: Long,
    val lastOpenedAt: Long
)

@Entity(tableName = "build_records")
data class BuildRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val projectName: String,
    val buildType: String, // DEBUG_APK, RELEASE_APK, APP_BUNDLE
    val status: String, // SUCCESS, FAILED, CANCELLED, ENVIRONMENT_BLOCKED
    val outputPath: String?,
    val logSummary: String,
    val durationMs: Long,
    val timestamp: Long
)

@Entity(tableName = "terminal_history")
data class TerminalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val workingDir: String,
    val exitCode: Int,
    val timestamp: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Update
    suspend fun update(project: ProjectEntity)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BuildRecordDao {
    @Query("SELECT * FROM build_records ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentBuilds(): Flow<List<BuildRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BuildRecordEntity): Long

    @Query("DELETE FROM build_records")
    suspend fun clearAll()
}

@Dao
interface TerminalHistoryDao {
    @Query("SELECT * FROM terminal_history ORDER BY timestamp DESC LIMIT 100")
    fun observeHistory(): Flow<List<TerminalHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TerminalHistoryEntity): Long

    @Query("DELETE FROM terminal_history")
    suspend fun clear()
}

@Database(
    entities = [ProjectEntity::class, BuildRecordEntity::class, TerminalHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun buildRecordDao(): BuildRecordDao
    abstract fun terminalHistoryDao(): TerminalHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "flutter_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
