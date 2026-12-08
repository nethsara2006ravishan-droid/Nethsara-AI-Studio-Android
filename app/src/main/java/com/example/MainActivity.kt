package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.CreateProjectDialog
import com.example.ui.screens.AiCreatorScreen
import com.example.ui.screens.AiFixerScreen
import com.example.ui.screens.ApkBuilderScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.GitHubScreen
import com.example.ui.screens.LivePreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.NethsaraStudioTheme
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: StudioViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            NethsaraStudioTheme(variant = uiState.settings.themeVariant) {
                NethsaraStudioApp(uiState = uiState, viewModel = viewModel)
            }
        }
    }
}

private fun StudioDestination.icon(): ImageVector = when (this) {
    StudioDestination.DASHBOARD -> Icons.Filled.Home
    StudioDestination.AI_CREATOR -> Icons.Filled.AutoAwesome
    StudioDestination.EDITOR -> Icons.Filled.Code
    StudioDestination.FILES -> Icons.Filled.FolderOpen
    StudioDestination.PREVIEW -> Icons.Filled.PlayArrow
    StudioDestination.AI_FIXER -> Icons.Filled.Build
    StudioDestination.GITHUB -> Icons.Filled.Terminal
    StudioDestination.APK_BUILDER -> Icons.Filled.Android
    StudioDestination.SETTINGS -> Icons.Filled.Settings
}

private val PRIMARY_MOBILE_TABS = listOf(
    StudioDestination.DASHBOARD,
    StudioDestination.AI_CREATOR,
    StudioDestination.EDITOR,
    StudioDestination.PREVIEW,
    StudioDestination.APK_BUILDER
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NethsaraStudioApp(
    uiState: StudioUiState,
    viewModel: StudioViewModel
) {
    val studioColors = LocalStudioColors.current
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Auto-dismiss transient toast/banners
    LaunchedEffect(uiState.bannerMessage) {
        if (uiState.bannerMessage != null) {
            delay(3600L)
            viewModel.clearBanner()
        }
    }

    if (uiState.currentDestination != StudioDestination.DASHBOARD) {
        BackHandler {
            viewModel.navigateTo(StudioDestination.DASHBOARD)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = "NETHSARA AI STUDIO",
                        style = MaterialTheme.typography.titleLarge,
                        color = studioColors.neonAccent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Text(
                        text = "Version 1.0 · Mobile IDE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                    Spacer(Modifier.size(12.dp))
                    StudioDestination.entries.forEach { dest ->
                        NavigationDrawerItem(
                            label = { Text(dest.label) },
                            selected = uiState.currentDestination == dest,
                            onClick = {
                                viewModel.navigateTo(dest)
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(dest.icon(), contentDescription = dest.label) },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "Nethsara AI Studio",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                uiState.activeProject?.let { active ->
                                    Text(
                                        text = "${active.name} · ${uiState.currentDestination.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = studioColors.neonAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            if (!isWideScreen) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open studio navigation menu")
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.navigateTo(StudioDestination.FILES) },
                                modifier = Modifier.testTag("topbar_files_button")
                            ) {
                                Icon(
                                    Icons.Filled.FolderOpen,
                                    contentDescription = "File Manager",
                                    tint = if (uiState.currentDestination == StudioDestination.FILES) studioColors.neonAccent
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { viewModel.navigateTo(StudioDestination.GITHUB) },
                                modifier = Modifier.testTag("topbar_github_button")
                            ) {
                                Icon(
                                    Icons.Filled.Terminal,
                                    contentDescription = "GitHub",
                                    tint = if (uiState.currentDestination == StudioDestination.GITHUB) studioColors.neonAccent
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { viewModel.navigateTo(StudioDestination.SETTINGS) },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "Settings",
                                    tint = if (uiState.currentDestination == StudioDestination.SETTINGS) studioColors.neonAccent
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            PRIMARY_MOBILE_TABS.forEach { dest ->
                                val selected = uiState.currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(dest) },
                                    icon = { Icon(dest.icon(), contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = studioColors.neonAccent,
                                        selectedTextColor = studioColors.neonAccent,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                StudioDestination.entries.forEach { dest ->
                                    NavigationRailItem(
                                        selected = uiState.currentDestination == dest,
                                        onClick = { viewModel.navigateTo(dest) },
                                        icon = { Icon(dest.icon(), contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = studioColors.neonAccent,
                                            selectedTextColor = studioColors.neonAccent,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(visible = uiState.bannerMessage != null) {
                                uiState.bannerMessage?.let { msg ->
                                    Surface(
                                        color = if (uiState.bannerIsError) MaterialTheme.colorScheme.errorContainer
                                        else studioColors.successContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = msg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (uiState.bannerIsError) MaterialTheme.colorScheme.onErrorContainer
                                                else studioColors.neonAccent,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { viewModel.clearBanner() },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (uiState.currentDestination) {
                                    StudioDestination.DASHBOARD -> DashboardScreen(
                                        uiState = uiState,
                                        onNavigate = viewModel::navigateTo,
                                        onSelectProject = { id -> viewModel.selectProject(id, navigateToEditor = true) },
                                        onOpenNewProjectDialog = { showCreateProjectDialog = true }
                                    )
                                    StudioDestination.AI_CREATOR -> AiCreatorScreen(
                                        uiState = uiState,
                                        onPromptChange = viewModel::updateAiPrompt,
                                        onModelSelect = viewModel::updateAiModel,
                                        onTargetTypeSelect = viewModel::updateAiTargetType,
                                        onToggleModifyMode = viewModel::setModifyExistingMode,
                                        onGenerateClick = viewModel::runAiGeneration,
                                        onRegenerateFile = viewModel::regenerateSingleFile,
                                        onOpenFileInEditor = { file -> viewModel.openFileInEditor(file, switchToEditorTab = true) },
                                        onNavigate = viewModel::navigateTo
                                    )
                                    StudioDestination.EDITOR -> CodeEditorScreen(
                                        uiState = uiState,
                                        onSelectProject = { id -> viewModel.selectProject(id, navigateToEditor = false) },
                                        onOpenNewProjectDialog = { showCreateProjectDialog = true },
                                        onSelectTab = viewModel::selectEditorTab,
                                        onCloseTab = viewModel::closeEditorTab,
                                        onCodeChange = viewModel::updateActiveFileText,
                                        onSave = viewModel::saveActiveFile,
                                        onSaveAll = viewModel::saveAllOpenFiles,
                                        onUndo = viewModel::undoActiveEditor,
                                        onRedo = viewModel::redoActiveEditor,
                                        onFormat = viewModel::formatActiveFile,
                                        onCreateFile = { path -> viewModel.createFileOrFolder(path, isFolder = false) },
                                        onRenameFile = viewModel::renameOrMoveEntry,
                                        onDeleteFile = viewModel::deleteEntry,
                                        onOpenAiFixer = viewModel::openFileInAiFixer,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    StudioDestination.FILES -> FileManagerScreen(
                                        uiState = uiState,
                                        onSelectProject = { id -> viewModel.selectProject(id, navigateToEditor = false) },
                                        onOpenNewProjectDialog = { showCreateProjectDialog = true },
                                        onDeleteProject = viewModel::deleteProject,
                                        onOpenFile = { file -> viewModel.openFileInEditor(file, switchToEditorTab = true) },
                                        onCreateEntry = { path, isFolder -> viewModel.createFileOrFolder(path, isFolder) },
                                        onRenameOrMoveEntry = viewModel::renameOrMoveEntry,
                                        onDeleteEntry = viewModel::deleteEntry,
                                        onImportZip = viewModel::importZipProject,
                                        onExportZip = viewModel::exportActiveProjectZip,
                                        onCreateBackup = viewModel::createManualBackup
                                    )
                                    StudioDestination.PREVIEW -> LivePreviewScreen(
                                        uiState = uiState,
                                        onRefresh = viewModel::refreshPreview,
                                        onToggleViewport = viewModel::togglePreviewViewport,
                                        onSetFullscreen = viewModel::setPreviewFullscreen,
                                        onConsoleLog = viewModel::appendPreviewConsoleLog,
                                        onClearConsole = viewModel::clearPreviewConsole
                                    )
                                    StudioDestination.AI_FIXER -> AiFixerScreen(
                                        uiState = uiState,
                                        onSelectFile = viewModel::selectFixerFile,
                                        onGoalChange = viewModel::updateFixerGoal,
                                        onAnalyzeClick = viewModel::analyzeWithAiFixer,
                                        onAcceptFix = viewModel::acceptAiFix,
                                        onRejectFix = viewModel::rejectAiFix,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    StudioDestination.GITHUB -> GitHubScreen(
                                        uiState = uiState,
                                        onConnectWithToken = viewModel::connectGitHubWithToken,
                                        onStartDeviceFlow = viewModel::startGitHubDeviceFlow,
                                        onDisconnect = viewModel::disconnectGitHub,
                                        onRefresh = viewModel::refreshGitHubSession,
                                        onSelectRepo = viewModel::selectGitHubRepo,
                                        onCreateRepo = viewModel::createGitHubRepository,
                                        onImportRepo = viewModel::importGitHubRepo,
                                        onPushActiveProject = viewModel::pushActiveProjectToGitHub,
                                        onDownloadRepoZip = viewModel::downloadSelectedRepoZip
                                    )
                                    StudioDestination.APK_BUILDER -> ApkBuilderScreen(
                                        uiState = uiState,
                                        onSelectApkProject = viewModel::selectApkProject,
                                        onInjectWorkflow = viewModel::injectApkWorkflowIntoProject,
                                        onUpdateRepoConfig = viewModel::updateApkRepoConfig,
                                        onSyncAndTriggerBuild = viewModel::syncAndTriggerApkBuild,
                                        onRefreshRuns = { viewModel.refreshApkWorkflowRuns(startPolling = false) },
                                        onInspectRun = viewModel::inspectWorkflowRun,
                                        onDownloadArtifact = viewModel::downloadApkArtifact,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    StudioDestination.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        onSaveGeminiKey = viewModel::saveGeminiApiKey,
                                        onClearGeminiKey = viewModel::clearGeminiApiKey,
                                        onTestGeminiKey = viewModel::testGeminiConnection,
                                        onSaveGitHubOAuthConfig = viewModel::saveGitHubOAuthConfig,
                                        onSetDefaultModel = viewModel::setDefaultAiModel,
                                        onSetThemeVariant = viewModel::setThemeVariant,
                                        onSetFontSize = viewModel::setEditorFontSize,
                                        onSetTabSize = viewModel::setTabSize,
                                        onSetWordWrap = viewModel::setWordWrap,
                                        onSetLineNumbers = viewModel::setShowLineNumbers,
                                        onSetAutoIndent = viewModel::setAutoIndent,
                                        onSetAutoBackupAiFix = viewModel::setAutoBackupBeforeAiFix,
                                        onCreateBackup = viewModel::createManualBackup,
                                        onRestoreBackup = viewModel::restoreBackup,
                                        onDeleteBackup = viewModel::deleteBackup,
                                        onNavigate = viewModel::navigateTo
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateProjectDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateProjectDialog = false },
            onCreate = { name, desc, type ->
                viewModel.createNewProject(name, desc, type)
                showCreateProjectDialog = false
            }
        )
    }
}
