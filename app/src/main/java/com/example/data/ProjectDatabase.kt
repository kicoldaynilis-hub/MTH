package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "video_projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val updatedAtMs: Long,
    val totalDurationMs: Long,
    val clipCount: Int,
    val aspectRatioName: String,
    val projectJson: String
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM video_projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM video_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM video_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class CineCutDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: CineCutDatabase? = null

        fun getInstance(context: Context): CineCutDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CineCutDatabase::class.java,
                    "cinecut_projects.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class ProjectRepository(private val dao: ProjectDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(VideoProject::class.java)

    val projects: Flow<List<VideoProject>> = dao.observeAllProjects().map { list ->
        list.mapNotNull { entity ->
            runCatching { adapter.fromJson(entity.projectJson) }.getOrNull()
        }
    }

    suspend fun getProject(id: String): VideoProject? {
        val entity = dao.getProjectById(id) ?: return null
        return runCatching { adapter.fromJson(entity.projectJson) }.getOrNull()
    }

    suspend fun saveProject(project: VideoProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val json = adapter.toJson(updated)
        dao.upsertProject(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                updatedAtMs = updated.updatedAtMs,
                totalDurationMs = updated.totalDurationMs,
                clipCount = updated.clips.size,
                aspectRatioName = updated.aspectRatio.label,
                projectJson = json
            )
        )
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }
}
