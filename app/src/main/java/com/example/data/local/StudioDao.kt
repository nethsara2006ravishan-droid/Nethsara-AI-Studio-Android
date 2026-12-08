package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET updatedAt = :timestamp WHERE id = :projectId")
    suspend fun touchProject(projectId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET githubRepoFullName = :repoFullName, githubBranch = :branch, updatedAt = :timestamp WHERE id = :projectId")
    suspend fun linkGitHubRepo(
        projectId: Long,
        repoFullName: String?,
        branch: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY isFolder DESC, path ASC")
    fun observeProjectFiles(projectId: Long): Flow<List<ProjectFileEntity>>

    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY isFolder DESC, path ASC")
    suspend fun getProjectFilesSnapshot(projectId: Long): List<ProjectFileEntity>

    @Query("SELECT * FROM project_files WHERE projectId = :projectId AND path = :path LIMIT 1")
    suspend fun getFileByPath(projectId: Long, path: String): ProjectFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: ProjectFileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<ProjectFileEntity>)

    @Query("UPDATE project_files SET content = :content, updatedAt = :timestamp WHERE id = :fileId")
    suspend fun updateFileContent(fileId: Long, content: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE project_files SET path = :newPath, updatedAt = :timestamp WHERE id = :fileId")
    suspend fun updateFilePath(fileId: Long, newPath: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM project_files WHERE id = :fileId")
    suspend fun deleteFileById(fileId: Long)

    @Query("DELETE FROM project_files WHERE projectId = :projectId AND (path = :prefix OR path LIKE :prefix || '/%')")
    suspend fun deleteFolderTree(projectId: Long, prefix: String)

    @Query("DELETE FROM project_files WHERE projectId = :projectId")
    suspend fun deleteAllFilesForProject(projectId: Long)

    @Query("SELECT COUNT(*) FROM project_files WHERE isFolder = 0")
    fun observeTotalFileCount(): Flow<Int>

    @Query("SELECT * FROM project_backups ORDER BY createdAt DESC LIMIT 50")
    fun observeAllBackups(): Flow<List<ProjectBackupEntity>>

    @Query("SELECT * FROM project_backups WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeProjectBackups(projectId: Long): Flow<List<ProjectBackupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: ProjectBackupEntity): Long

    @Query("DELETE FROM project_backups WHERE id = :backupId")
    suspend fun deleteBackupById(backupId: Long)

    @Query("SELECT * FROM activity_logs ORDER BY createdAt DESC LIMIT 40")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Insert
    suspend fun insertActivityLog(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()
}
