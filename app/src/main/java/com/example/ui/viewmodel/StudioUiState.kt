package com.example.ui.viewmodel

import com.example.data.local.ActivityLogEntity
import com.example.data.local.ProjectBackupEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.data.network.CodeFixResult
import com.example.data.network.GeneratedProjectResult
import com.example.data.network.GitHubArtifact
import com.example.data.network.GitHubCommit
import com.example.data.network.GitHubDeviceCode
import com.example.data.network.GitHubRepo
import com.example.data.network.GitHubUser
import com.example.data.network.GitHubWorkflowJob
import com.example.data.network.GitHubWorkflowRun
import com.example.data.security.StudioSettings
import com.example.data.util.AndroidValidationResult
import com.example.data.util.DiffLine

enum class StudioDestination(val label: String) {
    DASHBOARD("Home"),
    AI_CREATOR("AI Studio"),
    EDITOR("Editor"),
    FILES("Files"),
    PREVIEW("Preview"),
    AI_FIXER("AI Fixer"),
    GITHUB("GitHub"),
    APK_BUILDER("APK Build"),
    SETTINGS("Settings")
}

data class EditorTabState(
    val fileId: Long,
    val path: String,
    val savedContent: String,
    val currentContent: String,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val isDirty: Boolean get() = currentContent != savedContent
}

data class ConsoleLogEntry(
    val level: String,
    val message: String,
    val source: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AiCreatorState(
    val prompt: String = "",
    val selectedModel: String = StudioSettings.DEFAULT_GEMINI_MODEL,
    val targetType: ProjectType = ProjectType.WEB,
    val modifyActiveProject: Boolean = false,
    val isGenerating: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastResult: GeneratedProjectResult? = null
)

data class AiFixerState(
    val selectedFileId: Long? = null,
    val errorOrGoal: String = "",
    val isAnalyzing: Boolean = false,
    val fixResult: CodeFixResult? = null,
    val diffLines: List<DiffLine> = emptyList(),
    val originalSnapshot: String = "",
    val errorMessage: String? = null
)

data class GitHubState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val user: GitHubUser? = null,
    val repos: List<GitHubRepo> = emptyList(),
    val selectedRepo: GitHubRepo? = null,
    val commits: List<GitHubCommit> = emptyList(),
    val deviceCode: GitHubDeviceCode? = null,
    val isPollingDeviceFlow: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

data class ApkBuilderState(
    val selectedProjectId: Long? = null,
    val validation: AndroidValidationResult? = null,
    val selectedRepoFullName: String = "",
    val branch: String = "main",
    val workflowFileName: String = "android-apk.yml",
    val isBusy: Boolean = false,
    val isPolling: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val workflowRuns: List<GitHubWorkflowRun> = emptyList(),
    val activeRunJobs: List<GitHubWorkflowJob> = emptyList(),
    val activeRunArtifacts: List<GitHubArtifact> = emptyList(),
    val selectedRunId: Long? = null
)

data class StudioUiState(
    val currentDestination: StudioDestination = StudioDestination.DASHBOARD,
    val projects: List<ProjectEntity> = emptyList(),
    val activeProject: ProjectEntity? = null,
    val activeProjectFiles: List<ProjectFileEntity> = emptyList(),
    val backups: List<ProjectBackupEntity> = emptyList(),
    val activityLogs: List<ActivityLogEntity> = emptyList(),
    val totalFileCount: Int = 0,
    val settings: StudioSettings = StudioSettings(),
    val hasGeminiKey: Boolean = false,
    val maskedGeminiKey: String = "",
    val hasGitHubToken: Boolean = false,
    val gitHubOAuthClientId: String = "",
    val gitHubOAuthProxyUrl: String = "",
    val openTabs: List<EditorTabState> = emptyList(),
    val activeTabFileId: Long? = null,
    val previewRefreshToken: Int = 0,
    val previewMobileViewport: Boolean = true,
    val previewFullscreen: Boolean = false,
    val previewConsoleLogs: List<ConsoleLogEntry> = emptyList(),
    val aiCreator: AiCreatorState = AiCreatorState(),
    val aiFixer: AiFixerState = AiFixerState(),
    val gitHub: GitHubState = GitHubState(),
    val apkBuilder: ApkBuilderState = ApkBuilderState(),
    val bannerMessage: String? = null,
    val bannerIsError: Boolean = false
) {
    val activeTab: EditorTabState?
        get() = openTabs.firstOrNull { it.fileId == activeTabFileId } ?: openTabs.firstOrNull()
}
