package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ProjectBackupEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.data.local.StarterTemplates
import com.example.data.local.StudioDatabase
import com.example.data.network.GeminiApiService
import com.example.data.network.GitHubApiService
import com.example.data.network.GitHubRepo
import com.example.data.repository.StudioRepository
import com.example.data.security.SecretVault
import com.example.data.security.StudioPreferences
import com.example.data.util.AndroidProjectValidator
import com.example.data.util.CodeUtils
import com.example.ui.theme.StudioThemeVariant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: StudioRepository

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var filesObserverJob: Job? = null
    private var deviceFlowJob: Job? = null
    private var apkPollingJob: Job? = null

    init {
        val db = StudioDatabase.getInstance(application)
        repository = StudioRepository(
            context = application,
            dao = db.studioDao(),
            vault = SecretVault(application),
            prefs = StudioPreferences(application),
            geminiService = GeminiApiService(),
            gitHubService = GitHubApiService()
        )
        initializeStudio()
    }

    private fun initializeStudio() {
        refreshSecretMetadata()
        viewModelScope.launch {
            repository.ensureSeeded()
            if (repository.getGitHubToken().isNotBlank()) {
                refreshGitHubSession()
            }
        }

        viewModelScope.launch {
            combine(
                repository.projectsFlow,
                repository.backupsFlow,
                repository.activityLogsFlow,
                repository.totalFileCountFlow,
                repository.settingsFlow
            ) { projects, backups, logs, totalFiles, settings ->
                val activeProject = projects.firstOrNull { it.id == settings.activeProjectId }
                    ?: projects.firstOrNull()
                val apkProject = projects.firstOrNull { it.id == _uiState.value.apkBuilder.selectedProjectId }
                    ?: projects.firstOrNull { it.projectType == ProjectType.ANDROID.name }
                    ?: activeProject
                _uiState.update { current ->
                    current.copy(
                        projects = projects,
                        activeProject = activeProject,
                        backups = backups,
                        activityLogs = logs,
                        totalFileCount = totalFiles,
                        settings = settings,
                        aiCreator = current.aiCreator.copy(
                            selectedModel = current.aiCreator.selectedModel.ifBlank { settings.defaultAiModel }
                        ),
                        apkBuilder = current.apkBuilder.copy(
                            selectedProjectId = apkProject?.id,
                            selectedRepoFullName = current.apkBuilder.selectedRepoFullName.ifBlank {
                                apkProject?.githubRepoFullName.orEmpty()
                            }
                        )
                    )
                }
                activeProject?.id
            }.collectLatest { activeId ->
                if (activeId != null) {
                    observeFilesForProject(activeId)
                } else {
                    _uiState.update { it.copy(activeProjectFiles = emptyList(), openTabs = emptyList(), activeTabFileId = null) }
                }
            }
        }
    }

    private fun observeFilesForProject(projectId: Long) {
        filesObserverJob?.cancel()
        filesObserverJob = viewModelScope.launch {
            repository.observeFiles(projectId).collectLatest { files ->
                _uiState.update { current ->
                    val syncedTabs = current.openTabs.mapNotNull { tab ->
                        val updatedFile = files.firstOrNull { it.id == tab.fileId } ?: return@mapNotNull null
                        if (!tab.isDirty) {
                            tab.copy(path = updatedFile.path, savedContent = updatedFile.content, currentContent = updatedFile.content)
                        } else {
                            tab.copy(path = updatedFile.path, savedContent = updatedFile.content)
                        }
                    }.toMutableList()

                    if (syncedTabs.isEmpty()) {
                        val firstEditable = files.firstOrNull { !it.isFolder }
                        if (firstEditable != null) {
                            syncedTabs.add(
                                EditorTabState(
                                    fileId = firstEditable.id,
                                    path = firstEditable.path,
                                    savedContent = firstEditable.content,
                                    currentContent = firstEditable.content
                                )
                            )
                        }
                    }

                    val nextActiveTabId = syncedTabs.firstOrNull { it.fileId == current.activeTabFileId }?.fileId
                        ?: syncedTabs.firstOrNull()?.fileId

                    val nextFixFileId = files.firstOrNull { it.id == current.aiFixer.selectedFileId }?.id
                        ?: nextActiveTabId

                    val apkProjectId = current.apkBuilder.selectedProjectId
                    val updatedValidation = if (apkProjectId == projectId) {
                        AndroidProjectValidator.validate(files)
                    } else current.apkBuilder.validation

                    current.copy(
                        activeProjectFiles = files,
                        openTabs = syncedTabs,
                        activeTabFileId = nextActiveTabId,
                        aiFixer = current.aiFixer.copy(selectedFileId = nextFixFileId),
                        apkBuilder = current.apkBuilder.copy(validation = updatedValidation)
                    )
                }
            }
        }
    }

    fun navigateTo(destination: StudioDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
        if (destination == StudioDestination.APK_BUILDER) {
            refreshApkValidation()
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null, bannerIsError = false) }
    }

    private fun showBanner(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessage = message, bannerIsError = isError) }
    }

    // Project Management
    fun selectProject(projectId: Long, navigateToEditor: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(openTabs = emptyList(), activeTabFileId = null) }
            repository.setActiveProject(projectId)
            if (navigateToEditor) {
                _uiState.update { it.copy(currentDestination = StudioDestination.EDITOR) }
            }
        }
    }

    fun createNewProject(name: String, description: String, type: ProjectType, openEditor: Boolean = true) {
        if (name.isBlank()) {
            showBanner("Project name cannot be empty.", true)
            return
        }
        viewModelScope.launch {
            val id = repository.createProject(name, description, type)
            _uiState.update {
                it.copy(
                    openTabs = emptyList(),
                    activeTabFileId = null,
                    currentDestination = if (openEditor) StudioDestination.EDITOR else it.currentDestination
                )
            }
            showBanner("Created project \"$name\" (ID $id)")
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.deleteProject(project)
            showBanner("Deleted project \"${project.name}\"")
        }
    }

    // File Operations & Editor
    fun openFileInEditor(file: ProjectFileEntity, switchToEditorTab: Boolean = true) {
        if (file.isFolder) return
        _uiState.update { current ->
            val exists = current.openTabs.any { it.fileId == file.id }
            val updatedTabs = if (exists) {
                current.openTabs
            } else {
                current.openTabs + EditorTabState(
                    fileId = file.id,
                    path = file.path,
                    savedContent = file.content,
                    currentContent = file.content
                )
            }
            current.copy(
                openTabs = updatedTabs,
                activeTabFileId = file.id,
                currentDestination = if (switchToEditorTab) StudioDestination.EDITOR else current.currentDestination
            )
        }
    }

    fun selectEditorTab(fileId: Long) {
        _uiState.update { it.copy(activeTabFileId = fileId) }
    }

    fun closeEditorTab(fileId: Long) {
        _uiState.update { current ->
            val remaining = current.openTabs.filterNot { it.fileId == fileId }
            val nextActive = if (current.activeTabFileId == fileId) remaining.lastOrNull()?.fileId else current.activeTabFileId
            current.copy(openTabs = remaining, activeTabFileId = nextActive)
        }
    }

    fun updateActiveFileText(newContent: String) {
        val activeTab = _uiState.value.activeTab ?: return
        if (newContent == activeTab.currentContent) return
        _uiState.update { current ->
            val updatedTabs = current.openTabs.map { tab ->
                if (tab.fileId == activeTab.fileId) {
                    val newUndo = (tab.undoStack + tab.currentContent).takeLast(30)
                    tab.copy(currentContent = newContent, undoStack = newUndo, redoStack = emptyList())
                } else tab
            }
            current.copy(openTabs = updatedTabs)
        }
    }

    fun undoActiveEditor() {
        val activeTab = _uiState.value.activeTab ?: return
        val previous = activeTab.undoStack.lastOrNull() ?: return
        _uiState.update { current ->
            val updatedTabs = current.openTabs.map { tab ->
                if (tab.fileId == activeTab.fileId) {
                    tab.copy(
                        currentContent = previous,
                        undoStack = tab.undoStack.dropLast(1),
                        redoStack = (tab.redoStack + tab.currentContent).takeLast(30)
                    )
                } else tab
            }
            current.copy(openTabs = updatedTabs)
        }
    }

    fun redoActiveEditor() {
        val activeTab = _uiState.value.activeTab ?: return
        val next = activeTab.redoStack.lastOrNull() ?: return
        _uiState.update { current ->
            val updatedTabs = current.openTabs.map { tab ->
                if (tab.fileId == activeTab.fileId) {
                    tab.copy(
                        currentContent = next,
                        undoStack = (tab.undoStack + tab.currentContent).takeLast(30),
                        redoStack = tab.redoStack.dropLast(1)
                    )
                } else tab
            }
            current.copy(openTabs = updatedTabs)
        }
    }

    fun formatActiveFile() {
        val tab = _uiState.value.activeTab ?: return
        val formatted = CodeUtils.formatCode(tab.currentContent, tab.path, _uiState.value.settings.tabSize)
        updateActiveFileText(formatted)
        showBanner("Formatted ${tab.path}")
    }

    fun saveActiveFile() {
        val project = _uiState.value.activeProject ?: return
        val tab = _uiState.value.activeTab ?: return
        viewModelScope.launch {
            repository.saveFileContent(project.id, project.name, tab.fileId, tab.path, tab.currentContent)
            _uiState.update { current ->
                current.copy(
                    openTabs = current.openTabs.map {
                        if (it.fileId == tab.fileId) it.copy(savedContent = tab.currentContent) else it
                    },
                    previewRefreshToken = current.previewRefreshToken + 1
                )
            }
            showBanner("Saved ${tab.path}")
        }
    }

    fun saveAllOpenFiles() {
        val project = _uiState.value.activeProject ?: return
        val dirtyTabs = _uiState.value.openTabs.filter { it.isDirty }
        if (dirtyTabs.isEmpty()) return
        viewModelScope.launch {
            dirtyTabs.forEach { tab ->
                repository.saveFileContent(project.id, project.name, tab.fileId, tab.path, tab.currentContent)
            }
            _uiState.update { current ->
                current.copy(
                    openTabs = current.openTabs.map { it.copy(savedContent = it.currentContent) },
                    previewRefreshToken = current.previewRefreshToken + 1
                )
            }
            showBanner("Saved ${dirtyTabs.size} file(s)")
        }
    }

    fun createFileOrFolder(path: String, isFolder: Boolean, openAfterCreate: Boolean = true) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val res = repository.createFileOrFolder(project.id, project.name, path, isFolder)
            res.onSuccess { created ->
                if (!isFolder && openAfterCreate) openFileInEditor(created, switchToEditorTab = false)
                showBanner("Created ${created.path}")
            }.onFailure { err ->
                showBanner(err.localizedMessage ?: "Failed to create entry", true)
            }
        }
    }

    fun renameOrMoveEntry(entry: ProjectFileEntity, newPath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val res = repository.renameOrMoveEntry(project.id, project.name, entry, newPath)
            res.onSuccess { showBanner("Renamed/moved to $newPath") }
                .onFailure { showBanner(it.localizedMessage ?: "Rename failed", true) }
        }
    }

    fun deleteEntry(entry: ProjectFileEntity) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            repository.deleteEntry(project.id, project.name, entry)
            closeEditorTab(entry.id)
            showBanner("Deleted ${entry.path}")
        }
    }

    // Backups & ZIP Import/Export
    fun createManualBackup(label: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            repository.createBackup(project, label.ifBlank { "Manual snapshot" })
            showBanner("Created backup for ${project.name}")
        }
    }

    fun restoreBackup(backup: ProjectBackupEntity) {
        viewModelScope.launch {
            repository.restoreBackup(backup)
                .onSuccess { showBanner("Restored \"${backup.label}\"") }
                .onFailure { showBanner(it.localizedMessage ?: "Restore failed", true) }
        }
    }

    fun deleteBackup(backupId: Long) {
        viewModelScope.launch {
            repository.deleteBackup(backupId)
            showBanner("Removed backup snapshot")
        }
    }

    fun exportActiveProjectZip(uri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            repository.exportProjectZip(project, uri)
                .onSuccess { count -> showBanner("Exported $count files to ZIP (secrets excluded)") }
                .onFailure { showBanner(it.localizedMessage ?: "ZIP export failed", true) }
        }
    }

    fun importZipProject(uri: Uri, projectName: String) {
        viewModelScope.launch {
            repository.importProjectZip(uri, projectName)
                .onSuccess {
                    showBanner("Imported ZIP project \"$projectName\"")
                    navigateTo(StudioDestination.FILES)
                }
                .onFailure { showBanner(it.localizedMessage ?: "ZIP import failed", true) }
        }
    }

    // Live Preview Controls
    fun refreshPreview() {
        _uiState.update {
            it.copy(previewRefreshToken = it.previewRefreshToken + 1, previewConsoleLogs = emptyList())
        }
    }

    fun togglePreviewViewport(mobile: Boolean) {
        _uiState.update { it.copy(previewMobileViewport = mobile) }
    }

    fun setPreviewFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(previewFullscreen = fullscreen) }
    }

    fun appendPreviewConsoleLog(level: String, message: String, source: String) {
        _uiState.update { current ->
            val updated = (current.previewConsoleLogs + ConsoleLogEntry(level, message, source)).takeLast(40)
            current.copy(previewConsoleLogs = updated)
        }
    }

    fun clearPreviewConsole() {
        _uiState.update { it.copy(previewConsoleLogs = emptyList()) }
    }

    // AI App Creator
    fun updateAiPrompt(prompt: String) {
        _uiState.update { it.copy(aiCreator = it.aiCreator.copy(prompt = prompt, errorMessage = null)) }
    }

    fun updateAiModel(model: String) {
        _uiState.update { it.copy(aiCreator = it.aiCreator.copy(selectedModel = model)) }
    }

    fun updateAiTargetType(type: ProjectType) {
        _uiState.update { it.copy(aiCreator = it.aiCreator.copy(targetType = type)) }
    }

    fun setModifyExistingMode(modify: Boolean) {
        _uiState.update { it.copy(aiCreator = it.aiCreator.copy(modifyActiveProject = modify)) }
    }

    fun runAiGeneration() {
        val state = _uiState.value.aiCreator
        if (state.prompt.isBlank()) {
            _uiState.update { it.copy(aiCreator = state.copy(errorMessage = "Describe the app or change you want to build.")) }
            return
        }
        if (!_uiState.value.hasGeminiKey) {
            _uiState.update {
                it.copy(aiCreator = state.copy(errorMessage = "Gemini API key not configured. Add your key in Settings first."))
            }
            return
        }

        val activeProject = _uiState.value.activeProject
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiCreator = state.copy(
                        isGenerating = true,
                        errorMessage = null,
                        statusMessage = if (state.modifyActiveProject && activeProject != null) {
                            "Analyzing ${activeProject.name} and generating targeted updates..."
                        } else {
                            "Architecting project files with ${state.selectedModel}..."
                        }
                    )
                )
            }

            if (state.modifyActiveProject && activeProject != null) {
                repository.modifyProjectWithAi(activeProject, state.selectedModel, state.prompt)
                    .onSuccess { result ->
                        _uiState.update {
                            it.copy(
                                aiCreator = it.aiCreator.copy(
                                    isGenerating = false,
                                    statusMessage = "Updated ${result.files.size} file(s) while preserving unrelated files.",
                                    lastResult = result
                                )
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                aiCreator = it.aiCreator.copy(
                                    isGenerating = false,
                                    statusMessage = null,
                                    errorMessage = err.localizedMessage ?: "AI modification failed."
                                )
                            )
                        }
                    }
            } else {
                repository.generateAiProject(state.selectedModel, state.prompt, state.targetType)
                    .onSuccess { (_, result) ->
                        _uiState.update {
                            it.copy(
                                openTabs = emptyList(),
                                activeTabFileId = null,
                                aiCreator = it.aiCreator.copy(
                                    isGenerating = false,
                                    statusMessage = "Generated \"${result.projectName}\" (${result.files.size} files).",
                                    lastResult = result
                                )
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                aiCreator = it.aiCreator.copy(
                                    isGenerating = false,
                                    statusMessage = null,
                                    errorMessage = err.localizedMessage ?: "AI generation failed."
                                )
                            )
                        }
                    }
            }
        }
    }

    fun regenerateSingleFile(filePath: String, instruction: String) {
        val project = _uiState.value.activeProject ?: return
        val model = _uiState.value.aiCreator.selectedModel
        if (!_uiState.value.hasGeminiKey) {
            showBanner("Configure your Gemini API key in Settings first.", true)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiCreator = it.aiCreator.copy(
                        isGenerating = true,
                        errorMessage = null,
                        statusMessage = "Regenerating $filePath..."
                    )
                )
            }
            repository.regenerateFileWithAi(project, model, filePath, instruction.ifBlank { "Improve and clean up this file." })
                .onSuccess { spec ->
                    _uiState.update {
                        it.copy(
                            aiCreator = it.aiCreator.copy(
                                isGenerating = false,
                                statusMessage = "Regenerated ${spec.path} without touching other files."
                            )
                        )
                    }
                    showBanner("Regenerated ${spec.path}")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            aiCreator = it.aiCreator.copy(
                                isGenerating = false,
                                errorMessage = err.localizedMessage ?: "Regeneration failed."
                            )
                        )
                    }
                }
        }
    }

    // AI Code Fixer
    fun selectFixerFile(fileId: Long) {
        _uiState.update {
            it.copy(
                aiFixer = it.aiFixer.copy(
                    selectedFileId = fileId,
                    fixResult = null,
                    diffLines = emptyList(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateFixerGoal(goal: String) {
        _uiState.update { it.copy(aiFixer = it.aiFixer.copy(errorOrGoal = goal, errorMessage = null)) }
    }

    fun openFileInAiFixer(file: ProjectFileEntity) {
        _uiState.update {
            it.copy(
                currentDestination = StudioDestination.AI_FIXER,
                aiFixer = it.aiFixer.copy(
                    selectedFileId = file.id,
                    fixResult = null,
                    diffLines = emptyList(),
                    errorMessage = null
                )
            )
        }
    }

    fun analyzeWithAiFixer() {
        val files = _uiState.value.activeProjectFiles
        val targetFile = files.firstOrNull { it.id == _uiState.value.aiFixer.selectedFileId }
            ?: files.firstOrNull { !it.isFolder }
            ?: return
        if (!_uiState.value.hasGeminiKey) {
            _uiState.update {
                it.copy(aiFixer = it.aiFixer.copy(errorMessage = "Add your Gemini API key in Settings to use AI Code Fixer."))
            }
            return
        }
        val goal = _uiState.value.aiFixer.errorOrGoal.ifBlank {
            "Inspect for bugs, edge cases, syntax errors, and suggest a clean fix."
        }
        val currentCode = _uiState.value.openTabs.firstOrNull { it.fileId == targetFile.id }?.currentContent
            ?: targetFile.content

        viewModelScope.launch {
            _uiState.update {
                it.copy(aiFixer = it.aiFixer.copy(isAnalyzing = true, errorMessage = null, fixResult = null))
            }
            repository.analyzeAndFixCode(
                model = _uiState.value.settings.defaultAiModel,
                filePath = targetFile.path,
                code = currentCode,
                errorOrGoal = goal
            ).onSuccess { result ->
                val diff = CodeUtils.computeLineDiff(currentCode, result.fixedCode)
                _uiState.update {
                    it.copy(
                        aiFixer = it.aiFixer.copy(
                            isAnalyzing = false,
                            fixResult = result,
                            diffLines = diff,
                            originalSnapshot = currentCode
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiFixer = it.aiFixer.copy(
                            isAnalyzing = false,
                            errorMessage = err.localizedMessage ?: "Code analysis failed."
                        )
                    )
                }
            }
        }
    }

    fun acceptAiFix() {
        val project = _uiState.value.activeProject ?: return
        val fix = _uiState.value.aiFixer.fixResult ?: return
        val file = _uiState.value.activeProjectFiles.firstOrNull { it.id == _uiState.value.aiFixer.selectedFileId } ?: return
        viewModelScope.launch {
            if (_uiState.value.settings.autoBackupBeforeAiFix) {
                repository.createBackup(project, "Auto-backup before AI fix (${file.path})")
            }
            repository.saveFileContent(project.id, project.name, file.id, file.path, fix.fixedCode)
            _uiState.update { current ->
                val updatedTabs = current.openTabs.map { tab ->
                    if (tab.fileId == file.id) {
                        tab.copy(savedContent = fix.fixedCode, currentContent = fix.fixedCode)
                    } else tab
                }
                current.copy(
                    openTabs = updatedTabs,
                    previewRefreshToken = current.previewRefreshToken + 1,
                    aiFixer = current.aiFixer.copy(fixResult = null, diffLines = emptyList())
                )
            }
            showBanner("Applied AI fix to ${file.path} (backup saved)")
        }
    }

    fun rejectAiFix() {
        _uiState.update {
            it.copy(aiFixer = it.aiFixer.copy(fixResult = null, diffLines = emptyList()))
        }
        showBanner("Discarded suggested changes")
    }

    // Settings & Secrets
    private fun refreshSecretMetadata() {
        val geminiKey = repository.getGeminiApiKey()
        val masked = if (geminiKey.length >= 8) {
            "${geminiKey.take(4)}••••••••${geminiKey.takeLast(4)}"
        } else if (geminiKey.isNotBlank()) {
            "••••••••"
        } else ""
        val ghToken = repository.getGitHubToken()
        _uiState.update {
            it.copy(
                hasGeminiKey = geminiKey.isNotBlank(),
                maskedGeminiKey = masked,
                hasGitHubToken = ghToken.isNotBlank(),
                gitHubOAuthClientId = repository.getGitHubOAuthClientId(),
                gitHubOAuthProxyUrl = repository.getGitHubOAuthProxyUrl()
            )
        }
    }

    fun saveGeminiApiKey(key: String) {
        repository.saveGeminiApiKey(key)
        refreshSecretMetadata()
        showBanner("Gemini API key saved securely in Android Keystore")
    }

    fun clearGeminiApiKey() {
        repository.clearGeminiApiKey()
        refreshSecretMetadata()
        showBanner("Removed Gemini API key")
    }

    fun testGeminiConnection(onResult: (Boolean, String) -> Unit) {
        val key = repository.getGeminiApiKey()
        val model = _uiState.value.settings.defaultAiModel
        viewModelScope.launch {
            repository.testGeminiKey(key, model)
                .onSuccess { onResult(true, it) }
                .onFailure { onResult(false, it.localizedMessage ?: "Connection failed") }
        }
    }

    fun saveGitHubOAuthConfig(clientId: String, proxyUrl: String) {
        repository.saveGitHubOAuthClientId(clientId)
        repository.saveGitHubOAuthProxyUrl(proxyUrl)
        refreshSecretMetadata()
        showBanner("Saved GitHub OAuth configuration")
    }

    fun setDefaultAiModel(model: String) {
        viewModelScope.launch {
            repository.setDefaultAiModel(model)
            _uiState.update { it.copy(aiCreator = it.aiCreator.copy(selectedModel = model)) }
        }
    }

    fun setThemeVariant(variant: StudioThemeVariant) {
        viewModelScope.launch { repository.setThemeVariant(variant) }
    }

    fun setEditorFontSize(sizeSp: Int) {
        viewModelScope.launch { repository.setEditorFontSize(sizeSp) }
    }

    fun setTabSize(spaces: Int) {
        viewModelScope.launch { repository.setTabSize(spaces) }
    }

    fun setWordWrap(enabled: Boolean) {
        viewModelScope.launch { repository.setWordWrap(enabled) }
    }

    fun setShowLineNumbers(enabled: Boolean) {
        viewModelScope.launch { repository.setShowLineNumbers(enabled) }
    }

    fun setAutoIndent(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoIndent(enabled) }
    }

    fun setAutoBackupBeforeAiFix(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoBackupBeforeAiFix(enabled) }
    }

    // GitHub Integration
    fun connectGitHubWithToken(token: String) {
        if (token.isBlank()) {
            _uiState.update { it.copy(gitHub = it.gitHub.copy(errorMessage = "Enter a valid GitHub access token.")) }
            return
        }
        repository.saveGitHubToken(token)
        refreshSecretMetadata()
        refreshGitHubSession()
    }

    fun startGitHubDeviceFlow(clientId: String) {
        repository.saveGitHubOAuthClientId(clientId)
        refreshSecretMetadata()
        viewModelScope.launch {
            _uiState.update {
                it.copy(gitHub = it.gitHub.copy(isLoading = true, errorMessage = null, deviceCode = null))
            }
            repository.startGitHubDeviceFlow(clientId)
                .onSuccess { code ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                deviceCode = code,
                                isPollingDeviceFlow = true,
                                statusMessage = "Enter code ${code.userCode} at github.com/login/device"
                            )
                        )
                    }
                    pollDeviceFlow(clientId, code.deviceCode, code.intervalSeconds)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Failed to start Device Flow"
                            )
                        )
                    }
                }
        }
    }

    private fun pollDeviceFlow(clientId: String, deviceCode: String, intervalSec: Int) {
        deviceFlowJob?.cancel()
        deviceFlowJob = viewModelScope.launch {
            repeat(60) {
                delay((intervalSec.coerceAtLeast(5)) * 1000L)
                val res = repository.pollGitHubDeviceFlow(clientId, deviceCode)
                res.onSuccess { token ->
                    if (!token.isNullOrBlank()) {
                        repository.saveGitHubToken(token)
                        refreshSecretMetadata()
                        _uiState.update {
                            it.copy(gitHub = it.gitHub.copy(deviceCode = null, isPollingDeviceFlow = false))
                        }
                        refreshGitHubSession()
                        return@launch
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isPollingDeviceFlow = false,
                                errorMessage = err.localizedMessage ?: "OAuth polling failed"
                            )
                        )
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(gitHub = it.gitHub.copy(isPollingDeviceFlow = false, errorMessage = "Device code expired."))
            }
        }
    }

    fun disconnectGitHub() {
        deviceFlowJob?.cancel()
        repository.clearGitHubToken()
        refreshSecretMetadata()
        _uiState.update {
            it.copy(gitHub = GitHubState())
        }
        showBanner("Disconnected GitHub account")
    }

    fun refreshGitHubSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(gitHub = it.gitHub.copy(isLoading = true, errorMessage = null)) }
            val userRes = repository.fetchGitHubUser()
            if (userRes.isFailure) {
                _uiState.update {
                    it.copy(
                        gitHub = it.gitHub.copy(
                            isLoading = false,
                            isConnected = false,
                            errorMessage = userRes.exceptionOrNull()?.localizedMessage ?: "GitHub auth failed"
                        )
                    )
                }
                return@launch
            }
            val user = userRes.getOrThrow()
            val repos = repository.listGitHubRepos().getOrDefault(emptyList())
            val selected = repos.firstOrNull { it.fullName == _uiState.value.gitHub.selectedRepo?.fullName }
                ?: repos.firstOrNull()
            _uiState.update {
                it.copy(
                    gitHub = it.gitHub.copy(
                        isConnected = true,
                        isLoading = false,
                        user = user,
                        repos = repos,
                        selectedRepo = selected,
                        statusMessage = "Connected as @${user.login}"
                    ),
                    apkBuilder = it.apkBuilder.copy(
                        selectedRepoFullName = it.apkBuilder.selectedRepoFullName.ifBlank {
                            selected?.fullName.orEmpty()
                        }
                    )
                )
            }
            if (selected != null) loadCommitsForRepo(selected)
        }
    }

    fun selectGitHubRepo(repo: GitHubRepo) {
        _uiState.update {
            it.copy(
                gitHub = it.gitHub.copy(selectedRepo = repo),
                apkBuilder = it.apkBuilder.copy(selectedRepoFullName = repo.fullName, branch = repo.defaultBranch)
            )
        }
        loadCommitsForRepo(repo)
    }

    private fun loadCommitsForRepo(repo: GitHubRepo) {
        viewModelScope.launch {
            repository.fetchRepoCommits(repo.fullName, repo.defaultBranch)
                .onSuccess { commits ->
                    _uiState.update { it.copy(gitHub = it.gitHub.copy(commits = commits)) }
                }
        }
    }

    fun createGitHubRepository(name: String, description: String, isPrivate: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(gitHub = it.gitHub.copy(isLoading = true, errorMessage = null)) }
            repository.createGitHubRepo(name, description, isPrivate)
                .onSuccess { newRepo ->
                    val updatedRepos = listOf(newRepo) + _uiState.value.gitHub.repos
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                repos = updatedRepos,
                                selectedRepo = newRepo,
                                statusMessage = "Created repository ${newRepo.fullName}"
                            ),
                            apkBuilder = it.apkBuilder.copy(
                                selectedRepoFullName = newRepo.fullName,
                                branch = newRepo.defaultBranch
                            )
                        )
                    }
                    showBanner("Created GitHub repo ${newRepo.fullName}")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Failed to create repo"
                            )
                        )
                    }
                }
        }
    }

    fun importGitHubRepo(repo: GitHubRepo) {
        viewModelScope.launch {
            _uiState.update { it.copy(gitHub = it.gitHub.copy(isLoading = true, errorMessage = null)) }
            repository.importGitHubRepo(repo)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(isLoading = false, statusMessage = "Imported ${repo.fullName}"),
                            currentDestination = StudioDestination.FILES
                        )
                    }
                    showBanner("Imported ${repo.fullName} into local studio")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Import failed"
                            )
                        )
                    }
                }
        }
    }

    fun pushActiveProjectToGitHub(repoFullName: String, branch: String, commitMessage: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(gitHub = it.gitHub.copy(isLoading = true, errorMessage = null)) }
            repository.pushProjectToGitHub(project, repoFullName, branch, commitMessage)
                .onSuccess { sha ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                statusMessage = "Pushed commit ${sha.take(7)} to $repoFullName ($branch)"
                            )
                        )
                    }
                    _uiState.value.gitHub.selectedRepo?.let { loadCommitsForRepo(it) }
                    showBanner("Pushed ${project.name} to $repoFullName")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            gitHub = it.gitHub.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Push failed"
                            )
                        )
                    }
                }
        }
    }

    fun downloadSelectedRepoZip(uri: Uri) {
        val repo = _uiState.value.gitHub.selectedRepo ?: return
        viewModelScope.launch {
            repository.downloadRepoZip(repo.fullName, repo.defaultBranch, uri)
                .onSuccess { showBanner("Downloaded ${repo.name}.zip") }
                .onFailure { showBanner(it.localizedMessage ?: "Download failed", true) }
        }
    }

    // Android APK Builder
    fun selectApkProject(projectId: Long) {
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        _uiState.update {
            it.copy(
                apkBuilder = it.apkBuilder.copy(
                    selectedProjectId = projectId,
                    selectedRepoFullName = project.githubRepoFullName ?: it.apkBuilder.selectedRepoFullName,
                    branch = project.githubBranch
                )
            )
        }
        refreshApkValidation()
    }

    fun refreshApkValidation() {
        val projectId = _uiState.value.apkBuilder.selectedProjectId ?: return
        viewModelScope.launch {
            val files = repository.getProjectFiles(projectId)
            val validation = AndroidProjectValidator.validate(files)
            _uiState.update {
                it.copy(apkBuilder = it.apkBuilder.copy(validation = validation))
            }
        }
    }

    fun updateApkRepoConfig(repoFullName: String, branch: String, workflowFile: String) {
        _uiState.update {
            it.copy(
                apkBuilder = it.apkBuilder.copy(
                    selectedRepoFullName = repoFullName,
                    branch = branch,
                    workflowFileName = workflowFile
                )
            )
        }
    }

    fun injectApkWorkflowIntoProject() {
        val projectId = _uiState.value.apkBuilder.selectedProjectId ?: return
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        viewModelScope.launch {
            repository.injectApkWorkflowYaml(project)
            refreshApkValidation()
            showBanner("Added ${StarterTemplates.ANDROID_APK_WORKFLOW_PATH} to ${project.name}")
        }
    }

    fun syncAndTriggerApkBuild() {
        val state = _uiState.value.apkBuilder
        val project = _uiState.value.projects.firstOrNull { it.id == state.selectedProjectId } ?: return
        if (!_uiState.value.hasGitHubToken) {
            _uiState.update {
                it.copy(apkBuilder = state.copy(errorMessage = "Connect your GitHub account first to run GitHub Actions APK builds."))
            }
            return
        }
        if (state.selectedRepoFullName.isBlank()) {
            _uiState.update {
                it.copy(apkBuilder = state.copy(errorMessage = "Select or enter a GitHub repository (owner/repo)."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkBuilder = it.apkBuilder.copy(
                        isBusy = true,
                        errorMessage = null,
                        statusMessage = "Syncing ${project.name} files to ${state.selectedRepoFullName}..."
                    )
                )
            }
            val pushRes = repository.pushProjectToGitHub(
                project = project,
                repoFullName = state.selectedRepoFullName,
                branch = state.branch.ifBlank { "main" },
                commitMessage = "Sync Android project for APK build via Nethsara AI Studio"
            )
            if (pushRes.isFailure) {
                _uiState.update {
                    it.copy(
                        apkBuilder = it.apkBuilder.copy(
                            isBusy = false,
                            errorMessage = pushRes.exceptionOrNull()?.localizedMessage ?: "Failed to sync files to GitHub"
                        )
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(apkBuilder = it.apkBuilder.copy(statusMessage = "Triggering GitHub Actions workflow (${state.workflowFileName})..."))
            }
            delay(1500L)
            val dispatchRes = repository.triggerApkWorkflow(
                repoFullName = state.selectedRepoFullName,
                workflowFile = state.workflowFileName.ifBlank { "android-apk.yml" },
                branch = state.branch.ifBlank { "main" }
            )
            if (dispatchRes.isFailure) {
                // Note: push event itself may have triggered workflow if workflow_dispatch isn't registered on default branch yet
                _uiState.update {
                    it.copy(
                        apkBuilder = it.apkBuilder.copy(
                            isBusy = false,
                            statusMessage = "Files pushed. Checking GitHub Actions runs (note: workflow_dispatch requires the workflow file to exist on the default branch)..."
                        )
                    )
                }
                refreshApkWorkflowRuns(startPolling = true)
                return@launch
            }

            _uiState.update {
                it.copy(
                    apkBuilder = it.apkBuilder.copy(
                        isBusy = false,
                        statusMessage = "GitHub Actions build triggered. Polling real workflow status..."
                    )
                )
            }
            refreshApkWorkflowRuns(startPolling = true)
        }
    }

    fun refreshApkWorkflowRuns(startPolling: Boolean = false) {
        val repoFullName = _uiState.value.apkBuilder.selectedRepoFullName
        if (repoFullName.isBlank() || !_uiState.value.hasGitHubToken) return

        apkPollingJob?.cancel()
        apkPollingJob = viewModelScope.launch {
            val attempts = if (startPolling) 18 else 1
            repeat(attempts) { attempt ->
                if (attempt > 0) delay(5000L)
                _uiState.update { it.copy(apkBuilder = it.apkBuilder.copy(isPolling = startPolling)) }
                val runsRes = repository.listWorkflowRuns(repoFullName)
                if (runsRes.isFailure) {
                    _uiState.update {
                        it.copy(
                            apkBuilder = it.apkBuilder.copy(
                                isPolling = false,
                                errorMessage = runsRes.exceptionOrNull()?.localizedMessage ?: "Could not fetch workflow runs"
                            )
                        )
                    }
                    return@launch
                }
                val runs = runsRes.getOrThrow()
                val latest = runs.firstOrNull()
                val jobs = if (latest != null) repository.getWorkflowJobs(repoFullName, latest.id).getOrDefault(emptyList()) else emptyList()
                val artifacts = if (latest?.status == "completed" && latest.conclusion == "success") {
                    repository.listArtifacts(repoFullName, latest.id).getOrDefault(emptyList())
                } else emptyList()

                _uiState.update {
                    it.copy(
                        apkBuilder = it.apkBuilder.copy(
                            workflowRuns = runs,
                            selectedRunId = latest?.id,
                            activeRunJobs = jobs,
                            activeRunArtifacts = artifacts,
                            statusMessage = when {
                                latest == null -> "No workflow runs found yet for $repoFullName."
                                latest.status == "completed" && latest.conclusion == "success" ->
                                    "Build succeeded! ${artifacts.size} artifact(s) ready for download."
                                latest.status == "completed" ->
                                    "Build finished with conclusion: ${latest.conclusion}."
                                else -> "Workflow run #${latest.id} is ${latest.status}..."
                            }
                        )
                    )
                }

                if (!startPolling || (latest != null && latest.status == "completed")) {
                    _uiState.update { it.copy(apkBuilder = it.apkBuilder.copy(isPolling = false)) }
                    return@launch
                }
            }
            _uiState.update { it.copy(apkBuilder = it.apkBuilder.copy(isPolling = false)) }
        }
    }

    fun inspectWorkflowRun(runId: Long) {
        val repoFullName = _uiState.value.apkBuilder.selectedRepoFullName
        if (repoFullName.isBlank()) return
        viewModelScope.launch {
            val jobs = repository.getWorkflowJobs(repoFullName, runId).getOrDefault(emptyList())
            val artifacts = repository.listArtifacts(repoFullName, runId).getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    apkBuilder = it.apkBuilder.copy(
                        selectedRunId = runId,
                        activeRunJobs = jobs,
                        activeRunArtifacts = artifacts
                    )
                )
            }
        }
    }

    fun downloadApkArtifact(downloadUrl: String, destUri: Uri, artifactName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(apkBuilder = it.apkBuilder.copy(isBusy = true)) }
            repository.downloadArtifactZip(downloadUrl, destUri)
                .onSuccess {
                    _uiState.update { it.copy(apkBuilder = it.apkBuilder.copy(isBusy = false)) }
                    showBanner("Downloaded $artifactName.zip (extract the .apk inside)")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            apkBuilder = it.apkBuilder.copy(
                                isBusy = false,
                                errorMessage = err.localizedMessage ?: "Artifact download failed"
                            )
                        )
                    }
                }
        }
    }
}
