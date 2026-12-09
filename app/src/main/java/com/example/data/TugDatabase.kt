package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val packageId: String,
    val platform: String,
    val source: String,
    val repoUrl: String?,
    val language: String?,
    val description: String,
    val workspacePath: String,
    val version: String,
    val androidVersionCode: Int?,
    val hubBaseUrl: String?,
    val hubAppId: String?,
    val status: String,
    val lastBuildId: String?,
    val createdAt: String,
    val updatedAt: String,
) {
    fun toModel(): ProjectRecord = ProjectRecord(
        id = id,
        name = name,
        slug = slug,
        packageId = packageId,
        platform = platform,
        source = source,
        repoUrl = repoUrl,
        language = language,
        description = description,
        workspacePath = workspacePath,
        version = version,
        androidVersionCode = androidVersionCode,
        hubBaseUrl = hubBaseUrl,
        hubAppId = hubAppId,
        status = status,
        lastBuildId = lastBuildId,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromModel(p: ProjectRecord): ProjectEntity = ProjectEntity(
            id = p.id,
            name = p.name,
            slug = p.slug,
            packageId = p.packageId,
            platform = p.platform,
            source = p.source,
            repoUrl = p.repoUrl,
            language = p.language,
            description = p.description,
            workspacePath = p.workspacePath,
            version = p.version,
            androidVersionCode = p.androidVersionCode,
            hubBaseUrl = p.hubBaseUrl,
            hubAppId = p.hubAppId,
            status = p.status,
            lastBuildId = p.lastBuildId,
            createdAt = p.createdAt,
            updatedAt = p.updatedAt,
        )
    }
}

@Entity(tableName = "builds")
data class BuildEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val slug: String,
    val packageId: String,
    val version: String,
    val versionCode: Int?,
    val target: String,
    val status: String,
    val signed: Boolean,
    val signatureLabel: String,
    val artifactName: String?,
    val artifactPath: String?,
    val downloadUrl: String?,
    val shareUrl: String?,
    val sha256: String?,
    val fileSizeBytes: Long?,
    val logsJson: String,
    val createdAt: String,
    val finishedAt: String?,
) {
    fun toModel(json: Json): BuildRecord {
        val parsedLogs = runCatching {
            json.decodeFromString<List<String>>(logsJson)
        }.getOrDefault(emptyList())
        return BuildRecord(
            id = id,
            projectId = projectId,
            projectName = projectName,
            slug = slug,
            packageId = packageId,
            version = version,
            versionCode = versionCode,
            target = target,
            status = status,
            signed = signed,
            signatureLabel = signatureLabel,
            artifactName = artifactName,
            artifactPath = artifactPath,
            downloadUrl = downloadUrl,
            shareUrl = shareUrl,
            sha256 = sha256,
            fileSizeBytes = fileSizeBytes,
            logs = parsedLogs,
            createdAt = createdAt,
            finishedAt = finishedAt,
        )
    }

    companion object {
        fun fromModel(b: BuildRecord, json: Json): BuildEntity = BuildEntity(
            id = b.id,
            projectId = b.projectId,
            projectName = b.projectName,
            slug = b.slug,
            packageId = b.packageId,
            version = b.version,
            versionCode = b.versionCode,
            target = b.target,
            status = b.status,
            signed = b.signed,
            signatureLabel = b.signatureLabel,
            artifactName = b.artifactName,
            artifactPath = b.artifactPath,
            downloadUrl = b.downloadUrl,
            shareUrl = b.shareUrl,
            sha256 = b.sha256,
            fileSizeBytes = b.fileSizeBytes,
            logsJson = json.encodeToString(b.logs),
            createdAt = b.createdAt,
            finishedAt = b.finishedAt,
        )
    }
}

@Dao
interface TugDao {
    @androidx.room.Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @androidx.room.Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getProjectsOnce(): List<ProjectEntity>

    @androidx.room.Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(projects: List<ProjectEntity>)

    @androidx.room.Query("SELECT * FROM builds ORDER BY createdAt DESC")
    fun observeBuilds(): Flow<List<BuildEntity>>

    @androidx.room.Query("SELECT * FROM builds ORDER BY createdAt DESC")
    suspend fun getBuildsOnce(): List<BuildEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuild(build: BuildEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuilds(builds: List<BuildEntity>)
}

@Database(
    entities = [ProjectEntity::class, BuildEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TugDatabase : RoomDatabase() {
    abstract fun tugDao(): TugDao

    companion object {
        @Volatile
        private var INSTANCE: TugDatabase? = null

        fun getInstance(context: Context): TugDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TugDatabase::class.java,
                    "tug777_workspace.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
