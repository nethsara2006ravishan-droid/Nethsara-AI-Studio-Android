package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ProjectBackupEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.data.local.StarterTemplates
import com.example.data.local.StudioDao
import com.example.data.network.CodeFixResult
import com.example.data.network.GeminiApiService
import com.example.data.network.GeneratedFileSpec
import com.example.data.network.GeneratedProjectResult
import com.example.data.network.GitHubApiService
import com.example.data.network.GitHubArtifact
import com.example.data.network.GitHubCommit
import com.example.data.network.GitHubDeviceCode
import com.example.data.network.GitHubRepo
import com.example.data.network.GitHubUser
import com.example.data.network.GitHubWorkflowJob
import com.example.data.network.GitHubWorkflowRun
import com.example.data.security.SecretVault
import com.example.data.security.StudioPreferences
import com.example.data.security.StudioSettings
import com.example.data.util.ZipManager
import com.example.ui.theme.StudioThemeVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class StudioRepository(
    private val context: Context,
    private val dao: StudioDao,
    private val vault: SecretVault,
    private val prefs: StudioPreferences,
    private val geminiService: GeminiApiService,
    private val gitHubService: GitHubApiService
) {

    val projectsFlow: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val backupsFlow: Flow<List<ProjectBackupEntity>> = dao.observeAllBackups()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = dao.observeActivityLogs()
    val totalFileCountFlow: Flow<Int> = dao.observeTotalFileCount()
    val settingsFlow: Flow<StudioSettings> = prefs.settingsFlow

    fun observeFiles(projectId: Long): Flow<List<ProjectFileEntity>> = dao.observeProjectFiles(projectId)

    suspend fun ensureSeeded(): Long = withContext(Dispatchers.IO) {
        val existing = dao.getAllProjectsSnapshot()
        if (existing.isNotEmpty()) {
            return@withContext existing.first().id
        }

        val webProjectId = dao.insertProject(
            ProjectEntity(
                name = "NeonPulse Music",
                description = "Interactive green-themed music player web app with playlists for live preview.",
                projectType = ProjectType.WEB.name
            )
        )
        dao.upsertFiles(StarterTemplates.createStarterMusicPlayerFiles(webProjectId))

        val androidProjectId = dao.insertProject(
            ProjectEntity(
                name = "GreenTask Android",
                description = "Starter Jetpack Compose Android template ready for GitHub Actions APK builds.",
                projectType = ProjectType.ANDROID.name
            )
        )
        dao.upsertFiles(StarterTemplates.createStarterAndroidFiles(androidProjectId))

        logActivity(webProjectId, "NeonPulse Music", "SEED", "Initialized starter web app workspace")
        logActivity(androidProjectId, "GreenTask Android", "SEED", "Initialized Android Compose APK template")

        prefs.setActiveProjectId(webProjectId)
        webProjectId
    }

    suspend fun createProject(
        name: String,
        description: String,
        type: ProjectType
    ): Long = withContext(Dispatchers.IO) {
        val projectId = dao.insertProject(
            ProjectEntity(
                name = name.trim(),
                description = description.trim(),
                projectType = type.name
            )
        )
        val starterFiles = when (type) {
            ProjectType.WEB -> StarterTemplates.createStarterMusicPlayerFiles(projectId)
            ProjectType.ANDROID -> StarterTemplates.createStarterAndroidFiles(projectId)
            ProjectType.FULLSTACK -> StarterTemplates.createStarterMusicPlayerFiles(projectId) +
                ProjectFileEntity(
                    projectId = projectId,
                    path = "config.json",
                    content = "{\n  \"appName\": \"${name.trim()}\",\n  \"version\": \"1.0.0\"\n}"
                )
        }
        dao.upsertFiles(starterFiles)
        prefs.setActiveProjectId(projectId)
        logActivity(projectId, name.trim(), "CREATE", "Created ${type.label} project")
        projectId
    }

    suspend fun deleteProject(project: ProjectEntity) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(project.id)
        logActivity(null, project.name, "DELETE", "Deleted project ${project.name}")
    }

    suspend fun setActiveProject(projectId: Long) {
        prefs.setActiveProjectId(projectId)
    }

    suspend fun getProjectFiles(projectId: Long): List<ProjectFileEntity> =
        dao.getProjectFilesSnapshot(projectId)

    suspend fun createFileOrFolder(
        projectId: Long,
        projectName: String,
        path: String,
        isFolder: Boolean,
        initialContent: String = ""
    ): Result<ProjectFileEntity> = withContext(Dispatchers.IO) {
        val cleanPath = path.trim().replace("\\", "/").trim('/')
        if (cleanPath.isBlank() || cleanPath.contains("..")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid path: $path"))
        }
        val existing = dao.getFileByPath(projectId, cleanPath)
        if (existing != null) {
            return@withContext Result.failure(IllegalStateException("A file or folder already exists at $cleanPath"))
        }
        val entity = ProjectFileEntity(
            projectId = projectId,
            path = cleanPath,
            content = if (isFolder) "" else initialContent,
            isFolder = isFolder
        )
        val id = dao.upsertFile(entity)
        dao.touchProject(projectId)
        logActivity(
            projectId,
            projectName,
            if (isFolder) "NEW_FOLDER" else "NEW_FILE",
            "Created ${if (isFolder) "folder" else "file"} $cleanPath"
        )
        Result.success(entity.copy(id = id))
    }

    suspend fun saveFileContent(
        projectId: Long,
        projectName: String,
        fileId: Long,
        path: String,
        content: String
    ) = withContext(Dispatchers.IO) {
        dao.updateFileContent(fileId, content)
        dao.touchProject(projectId)
        logActivity(projectId, projectName, "SAVE", "Saved $path")
    }

    suspend fun renameOrMoveEntry(
        projectId: Long,
        projectName: String,
        entry: ProjectFileEntity,
        newPathRaw: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val newPath = newPathRaw.trim().replace("\\", "/").trim('/')
        if (newPath.isBlank() || newPath.contains("..")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid target path."))
        }
        if (newPath == entry.path) return@withContext Result.success(Unit)
        if (dao.getFileByPath(projectId, newPath) != null) {
            return@withContext Result.failure(IllegalStateException("Target path already exists: $newPath"))
        }

        if (entry.isFolder) {
            val allFiles = dao.getProjectFilesSnapshot(projectId)
            val oldPrefix = "${entry.path}/"
            dao.updateFilePath(entry.id, newPath)
            allFiles.filter { it.path.startsWith(oldPrefix) }.forEach { child ->
                val updated = "$newPath/${child.path.removePrefix(oldPrefix)}"
                dao.updateFilePath(child.id, updated)
            }
        } else {
            dao.updateFilePath(entry.id, newPath)
        }
        dao.touchProject(projectId)
        logActivity(projectId, projectName, "MOVE", "Moved ${entry.path} -> $newPath")
        Result.success(Unit)
    }

    suspend fun deleteEntry(
        projectId: Long,
        projectName: String,
        entry: ProjectFileEntity
    ) = withContext(Dispatchers.IO) {
        if (entry.isFolder) {
            dao.deleteFolderTree(projectId, entry.path)
        } else {
            dao.deleteFileById(entry.id)
        }
        dao.touchProject(projectId)
        logActivity(projectId, projectName, "DELETE_FILE", "Deleted ${entry.path}")
    }

    suspend fun createBackup(project: ProjectEntity, label: String): ProjectBackupEntity = withContext(Dispatchers.IO) {
        val files = dao.getProjectFilesSnapshot(project.id)
        val array = JSONArray()
        for (f in files) {
            array.put(JSONObject().apply {
                put("path", f.path)
                put("content", f.content)
                put("isFolder", f.isFolder)
            })
        }
        val backup = ProjectBackupEntity(
            projectId = project.id,
            projectName = project.name,
            label = label,
            snapshotJson = array.toString(),
            fileCount = files.count { !it.isFolder }
        )
        val id = dao.insertBackup(backup)
        logActivity(project.id, project.name, "BACKUP", "Saved backup: $label")
        backup.copy(id = id)
    }

    suspend fun restoreBackup(backup: ProjectBackupEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val project = dao.getProjectById(backup.projectId)
            ?: return@withContext Result.failure(IllegalStateException("Original project no longer exists."))
        val arr = JSONArray(backup.snapshotJson)
        val restored = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            ProjectFileEntity(
                projectId = project.id,
                path = obj.getString("path"),
                content = obj.optString("content"),
                isFolder = obj.optBoolean("isFolder", false)
            )
        }
        dao.deleteAllFilesForProject(project.id)
        dao.upsertFiles(restored)
        dao.touchProject(project.id)
        prefs.setActiveProjectId(project.id)
        logActivity(project.id, project.name, "RESTORE", "Restored backup: ${backup.label}")
        Result.success(Unit)
    }

    suspend fun deleteBackup(backupId: Long) {
        dao.deleteBackupById(backupId)
    }

    suspend fun exportProjectZip(project: ProjectEntity, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val files = dao.getProjectFilesSnapshot(project.id)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                ZipManager.exportProjectToZip(files, out)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file."))
            val count = files.count { !it.isFolder }
            logActivity(project.id, project.name, "EXPORT_ZIP", "Exported $count files as ZIP")
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importProjectZip(uri: Uri, projectName: String): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val items = context.contentResolver.openInputStream(uri)?.use { input ->
                ZipManager.importProjectFromZip(input)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open ZIP file."))

            if (items.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("ZIP archive contained no supported text source files."))
            }

            val isAndroid = items.any {
                it.first.endsWith("build.gradle.kts") ||
                    it.first.endsWith("build.gradle") ||
                    it.first.endsWith("AndroidManifest.xml")
            }
            val type = if (isAndroid) ProjectType.ANDROID else ProjectType.WEB
            val cleanName = projectName.ifBlank { "Imported ZIP Project" }
            val projectId = dao.insertProject(
                ProjectEntity(
                    name = cleanName,
                    description = "Imported from ZIP (${items.size} files)",
                    projectType = type.name
                )
            )
            dao.upsertFiles(items.map { (path, content) ->
                ProjectFileEntity(projectId = projectId, path = path, content = content)
            })
            prefs.setActiveProjectId(projectId)
            logActivity(projectId, cleanName, "IMPORT_ZIP", "Imported ${items.size} files from ZIP")
            Result.success(projectId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Secrets & Settings
    fun getGeminiApiKey(): String = vault.getGeminiApiKey()
    fun saveGeminiApiKey(key: String) = vault.saveGeminiApiKey(key)
    fun clearGeminiApiKey() = vault.clearGeminiApiKey()

    fun getGitHubToken(): String = vault.getGitHubToken()
    fun saveGitHubToken(token: String) = vault.saveGitHubToken(token)
    fun clearGitHubToken() = vault.clearGitHubToken()

    fun getGitHubOAuthClientId(): String = vault.getGitHubOAuthClientId()
    fun saveGitHubOAuthClientId(clientId: String) = vault.saveGitHubOAuthClientId(clientId)

    fun getGitHubOAuthProxyUrl(): String = vault.getGitHubOAuthProxyUrl()
    fun saveGitHubOAuthProxyUrl(url: String) = vault.saveGitHubOAuthProxyUrl(url)

    suspend fun setDefaultAiModel(model: String) = prefs.setDefaultAiModel(model)
    suspend fun setThemeVariant(variant: StudioThemeVariant) = prefs.setThemeVariant(variant)
    suspend fun setEditorFontSize(size: Int) = prefs.setEditorFontSize(size)
    suspend fun setTabSize(size: Int) = prefs.setTabSize(size)
    suspend fun setWordWrap(enabled: Boolean) = prefs.setWordWrap(enabled)
    suspend fun setShowLineNumbers(enabled: Boolean) = prefs.setShowLineNumbers(enabled)
    suspend fun setAutoIndent(enabled: Boolean) = prefs.setAutoIndent(enabled)
    suspend fun setAutoBackupBeforeAiFix(enabled: Boolean) = prefs.setAutoBackupBeforeAiFix(enabled)

    // Gemini Operations
    suspend fun testGeminiKey(apiKey: String, model: String): Result<String> =
        geminiService.testConnection(apiKey, model)

    suspend fun generateAiProject(
        model: String,
        prompt: String,
        targetType: ProjectType
    ): Result<Pair<Long, GeneratedProjectResult>> = withContext(Dispatchers.IO) {
        val apiKey = vault.getGeminiApiKey()
        val result = geminiService.generateProject(apiKey, model, prompt, targetType)
        result.mapCatching { generated ->
            val projectId = dao.insertProject(
                ProjectEntity(
                    name = generated.projectName,
                    description = generated.description,
                    projectType = targetType.name
                )
            )
            dao.upsertFiles(generated.files.map { f ->
                ProjectFileEntity(projectId = projectId, path = f.path, content = f.content)
            })
            prefs.setActiveProjectId(projectId)
            logActivity(
                projectId,
                generated.projectName,
                "AI_GENERATE",
                "Generated ${generated.files.size} files with $model"
            )
            projectId to generated
        }
    }

    suspend fun modifyProjectWithAi(
        project: ProjectEntity,
        model: String,
        prompt: String
    ): Result<GeneratedProjectResult> = withContext(Dispatchers.IO) {
        val apiKey = vault.getGeminiApiKey()
        val existingFiles = dao.getProjectFilesSnapshot(project.id)
        val result = geminiService.modifyProject(apiKey, model, prompt, existingFiles)
        result.onSuccess { generated ->
            createBackup(project, "Before AI modification")
            for (spec in generated.files) {
                val existing = dao.getFileByPath(project.id, spec.path)
                dao.upsertFile(
                    ProjectFileEntity(
                        id = existing?.id ?: 0L,
                        projectId = project.id,
                        path = spec.path,
                        content = spec.content
                    )
                )
            }
            dao.touchProject(project.id)
            logActivity(
                project.id,
                project.name,
                "AI_MODIFY",
                "Updated ${generated.files.size} file(s), preserved unrelated files"
            )
        }
        result
    }

    suspend fun regenerateFileWithAi(
        project: ProjectEntity,
        model: String,
        targetPath: String,
        instruction: String
    ): Result<GeneratedFileSpec> = withContext(Dispatchers.IO) {
        val apiKey = vault.getGeminiApiKey()
        val existingFiles = dao.getProjectFilesSnapshot(project.id)
        val result = geminiService.regenerateSingleFile(apiKey, model, targetPath, instruction, existingFiles)
        result.onSuccess { spec ->
            val existing = dao.getFileByPath(project.id, spec.path)
            dao.upsertFile(
                ProjectFileEntity(
                    id = existing?.id ?: 0L,
                    projectId = project.id,
                    path = spec.path,
                    content = spec.content
                )
            )
            dao.touchProject(project.id)
            logActivity(project.id, project.name, "AI_REGEN", "Regenerated ${spec.path}")
        }
        result
    }

    suspend fun analyzeAndFixCode(
        model: String,
        filePath: String,
        code: String,
        errorOrGoal: String
    ): Result<CodeFixResult> {
        val apiKey = vault.getGeminiApiKey()
        return geminiService.analyzeAndFixCode(apiKey, model, filePath, code, errorOrGoal)
    }

    // GitHub Operations
    suspend fun startGitHubDeviceFlow(clientId: String): Result<GitHubDeviceCode> =
        gitHubService.startDeviceFlow(clientId)

    suspend fun pollGitHubDeviceFlow(clientId: String, deviceCode: String): Result<String?> =
        gitHubService.pollDeviceFlowToken(clientId, deviceCode)

    suspend fun fetchGitHubUser(token: String = vault.getGitHubToken()): Result<GitHubUser> =
        gitHubService.getCurrentUser(token)

    suspend fun listGitHubRepos(token: String = vault.getGitHubToken()): Result<List<GitHubRepo>> =
        gitHubService.listRepositories(token)

    suspend fun createGitHubRepo(name: String, description: String, isPrivate: Boolean): Result<GitHubRepo> =
        gitHubService.createRepository(vault.getGitHubToken(), name, description, isPrivate)

    suspend fun importGitHubRepo(repo: GitHubRepo): Result<Long> = withContext(Dispatchers.IO) {
        val token = vault.getGitHubToken()
        val parts = repo.fullName.split("/")
        if (parts.size != 2) return@withContext Result.failure(IllegalArgumentException("Invalid repo name"))
        val filesRes = gitHubService.importRepositoryFiles(token, parts[0], parts[1], repo.defaultBranch)
        filesRes.mapCatching { files ->
            val isAndroid = files.any {
                it.first.endsWith("build.gradle.kts") || it.first.endsWith("build.gradle")
            }
            val projectId = dao.insertProject(
                ProjectEntity(
                    name = repo.name,
                    description = repo.description.ifBlank { "Imported from GitHub (${repo.fullName})" },
                    projectType = if (isAndroid) ProjectType.ANDROID.name else ProjectType.WEB.name,
                    githubRepoFullName = repo.fullName,
                    githubBranch = repo.defaultBranch
                )
            )
            dao.upsertFiles(files.map { (path, content) ->
                ProjectFileEntity(projectId = projectId, path = path, content = content)
            })
            prefs.setActiveProjectId(projectId)
            logActivity(projectId, repo.name, "GITHUB_IMPORT", "Imported ${files.size} files from ${repo.fullName}")
            projectId
        }
    }

    suspend fun pushProjectToGitHub(
        project: ProjectEntity,
        repoFullName: String,
        branch: String,
        commitMessage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = vault.getGitHubToken()
        val parts = repoFullName.split("/")
        if (parts.size != 2) return@withContext Result.failure(IllegalArgumentException("Select a valid owner/repo."))
        val files = dao.getProjectFilesSnapshot(project.id)
        val res = gitHubService.pushProjectFiles(token, parts[0], parts[1], branch, commitMessage, files)
        res.onSuccess { sha ->
            dao.linkGitHubRepo(project.id, repoFullName, branch)
            logActivity(project.id, project.name, "GITHUB_PUSH", "Pushed ${files.count { !it.isFolder }} files to $repoFullName (${sha.take(7)})")
        }
        res
    }

    suspend fun fetchRepoCommits(repoFullName: String, branch: String): Result<List<GitHubCommit>> {
        val parts = repoFullName.split("/")
        if (parts.size != 2) return Result.failure(IllegalArgumentException("Invalid repo"))
        return gitHubService.listCommits(vault.getGitHubToken(), parts[0], parts[1], branch)
    }

    suspend fun downloadRepoZip(repoFullName: String, branch: String, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            val parts = repoFullName.split("/")
            if (parts.size != 2) return@withContext Result.failure(IllegalArgumentException("Invalid repo"))
            try {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    gitHubService.downloadRepoZip(vault.getGitHubToken(), parts[0], parts[1], branch, out).getOrThrow()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open destination URI"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // APK Builder / GitHub Actions
    suspend fun injectApkWorkflowYaml(project: ProjectEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getFileByPath(project.id, StarterTemplates.ANDROID_APK_WORKFLOW_PATH)
        dao.upsertFile(
            ProjectFileEntity(
                id = existing?.id ?: 0L,
                projectId = project.id,
                path = StarterTemplates.ANDROID_APK_WORKFLOW_PATH,
                content = StarterTemplates.ANDROID_APK_WORKFLOW_YAML
            )
        )
        dao.touchProject(project.id)
        logActivity(project.id, project.name, "APK_WORKFLOW", "Added ${StarterTemplates.ANDROID_APK_WORKFLOW_PATH}")
        Result.success(Unit)
    }

    suspend fun triggerApkWorkflow(
        repoFullName: String,
        workflowFile: String,
        branch: String
    ): Result<Unit> {
        val parts = repoFullName.split("/")
        if (parts.size != 2) return Result.failure(IllegalArgumentException("Invalid repository"))
        return gitHubService.triggerWorkflowDispatch(vault.getGitHubToken(), parts[0], parts[1], workflowFile, branch)
    }

    suspend fun listWorkflowRuns(repoFullName: String): Result<List<GitHubWorkflowRun>> {
        val parts = repoFullName.split("/")
        if (parts.size != 2) return Result.failure(IllegalArgumentException("Invalid repository"))
        return gitHubService.listWorkflowRuns(vault.getGitHubToken(), parts[0], parts[1])
    }

    suspend fun getWorkflowJobs(repoFullName: String, runId: Long): Result<List<GitHubWorkflowJob>> {
        val parts = repoFullName.split("/")
        if (parts.size != 2) return Result.failure(IllegalArgumentException("Invalid repository"))
        return gitHubService.getWorkflowRunJobs(vault.getGitHubToken(), parts[0], parts[1], runId)
    }

    suspend fun listArtifacts(repoFullName: String, runId: Long): Result<List<GitHubArtifact>> {
        val parts = repoFullName.split("/")
        if (parts.size != 2) return Result.failure(IllegalArgumentException("Invalid repository"))
        return gitHubService.listRunArtifacts(vault.getGitHubToken(), parts[0], parts[1], runId)
    }

    suspend fun downloadArtifactZip(downloadUrl: String, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                gitHubService.downloadArtifactZip(vault.getGitHubToken(), downloadUrl, out).getOrThrow()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open output file."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logActivity(projectId: Long?, projectName: String, actionType: String, message: String) {
        dao.insertActivityLog(
            ActivityLogEntity(
                projectId = projectId,
                projectName = projectName,
                actionType = actionType,
                message = message
            )
        )
    }
}
