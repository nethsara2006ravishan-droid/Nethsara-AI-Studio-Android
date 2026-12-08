package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.ConsoleLogEntry
import com.example.ui.viewmodel.StudioUiState

@Composable
fun LivePreviewScreen(
    uiState: StudioUiState,
    onRefresh: () -> Unit,
    onToggleViewport: (Boolean) -> Unit,
    onSetFullscreen: (Boolean) -> Unit,
    onConsoleLog: (level: String, message: String, source: String) -> Unit,
    onClearConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val activeProject = uiState.activeProject
    var showConsole by remember { mutableStateOf(false) }

    val mergedFiles = remember(uiState.activeProjectFiles, uiState.openTabs) {
        uiState.activeProjectFiles.map { file ->
            val openTab = uiState.openTabs.firstOrNull { it.fileId == file.id }
            if (openTab != null) file.copy(content = openTab.currentContent) else file
        }
    }

    val htmlBundle = remember(mergedFiles, uiState.previewRefreshToken) {
        buildSandboxedHtmlBundle(mergedFiles)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = "Sandboxed Live Preview",
            subtitle = activeProject?.name ?: "No project selected",
            icon = Icons.Filled.PlayArrow
        )

        // Controls Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.previewMobileViewport,
                onClick = { onToggleViewport(true) },
                label = { Text("Mobile") },
                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = studioColors.neonAccent
                )
            )
            FilterChip(
                selected = !uiState.previewMobileViewport,
                onClick = { onToggleViewport(false) },
                label = { Text("Desktop") },
                leadingIcon = { Icon(Icons.Filled.Computer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = studioColors.neonAccent
                )
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { showConsole = !showConsole },
                modifier = Modifier.testTag("preview_console_toggle")
            ) {
                Icon(
                    Icons.Filled.BugReport,
                    contentDescription = "Runtime console (${uiState.previewConsoleLogs.size})",
                    tint = if (uiState.previewConsoleLogs.any { it.level == "ERROR" }) MaterialTheme.colorScheme.error
                    else if (showConsole) studioColors.neonAccent else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("preview_refresh_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh preview", tint = studioColors.neonAccent)
            }
            IconButton(
                onClick = { onSetFullscreen(true) },
                modifier = Modifier.testTag("preview_fullscreen_button")
            ) {
                Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen preview")
            }
        }

        if (activeProject?.projectType == ProjectType.ANDROID.name && htmlBundle == null) {
            StudioCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Android Kotlin/Gradle Project Selected", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sandboxed WebView previews HTML/CSS/JavaScript projects. For Android Kotlin/Compose projects, use the APK Builder tab to compile an installable Android APK via GitHub Actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (htmlBundle == null) {
            StudioCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No HTML entry point found", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Add an index.html file to this project to preview it safely in the sandboxed WebView.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                val frameModifier = if (uiState.previewMobileViewport) {
                    Modifier
                        .width(380.dp)
                        .fillMaxSize()
                } else {
                    Modifier.fillMaxSize()
                }

                Surface(
                    modifier = frameModifier,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, studioColors.neonAccent.copy(alpha = 0.4f)),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SandboxedWebView(
                        htmlBundle = htmlBundle,
                        refreshToken = uiState.previewRefreshToken,
                        desktopMode = !uiState.previewMobileViewport,
                        onConsoleLog = onConsoleLog
                    )
                }
            }
        }

        if (showConsole) {
            ConsolePanel(
                logs = uiState.previewConsoleLogs,
                onClear = onClearConsole,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
        }
    }

    if (uiState.previewFullscreen && htmlBundle != null) {
        Dialog(
            onDismissRequest = { onSetFullscreen(false) },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${activeProject?.name ?: "Preview"} (Sandboxed)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                            }
                            IconButton(onClick = { onSetFullscreen(false) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Exit fullscreen")
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SandboxedWebView(
                            htmlBundle = htmlBundle,
                            refreshToken = uiState.previewRefreshToken,
                            desktopMode = !uiState.previewMobileViewport,
                            onConsoleLog = onConsoleLog
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedWebView(
    htmlBundle: String,
    refreshToken: Int,
    desktopMode: Boolean,
    onConsoleLog: (level: String, message: String, source: String) -> Unit
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    useWideViewPort = desktopMode
                    loadWithOverviewMode = desktopMode
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        // Keep sandboxed preview isolated from arbitrary external navigation
                        val url = request?.url?.toString().orEmpty()
                        return !url.startsWith("https://preview.local/")
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage != null) {
                            onConsoleLog(
                                consoleMessage.messageLevel().name,
                                consoleMessage.message(),
                                "Line ${consoleMessage.lineNumber()}"
                            )
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            webView.settings.useWideViewPort = desktopMode
            webView.settings.loadWithOverviewMode = desktopMode
            val key = "$refreshToken:${htmlBundle.hashCode()}:$desktopMode"
            if (webView.tag != key) {
                webView.tag = key
                webView.loadDataWithBaseURL(
                    "https://preview.local/",
                    htmlBundle,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}

@Composable
private fun ConsolePanel(
    logs: List<ConsoleLogEntry>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Runtime Console & Errors", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = onClear) { Text("Clear") }
            }
            if (logs.isEmpty()) {
                Text(
                    "No console messages or runtime errors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(logs) { log ->
                        val color = if (log.level == "ERROR") MaterialTheme.colorScheme.error
                        else LocalStudioColors.current.neonAccent
                        Text(
                            text = "[${log.level}] ${log.source}: ${log.message}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = color
                        )
                    }
                }
            }
        }
    }
}

private fun buildSandboxedHtmlBundle(files: List<ProjectFileEntity>): String? {
    val htmlFile = files.firstOrNull { !it.isFolder && it.path.equals("index.html", ignoreCase = true) }
        ?: files.firstOrNull { !it.isFolder && it.path.endsWith(".html", ignoreCase = true) }
        ?: return null

    var html = htmlFile.content

    // Inline local CSS references
    val cssFiles = files.filter { !it.isFolder && it.path.endsWith(".css", ignoreCase = true) }
    cssFiles.forEach { css ->
        val fileName = css.path.substringAfterLast('/')
        val linkRegex = Regex("<link[^>]+href=[\"']\\.?/?${Regex.escape(fileName)}[\"'][^>]*>", RegexOption.IGNORE_CASE)
        if (linkRegex.containsMatchIn(html)) {
            html = linkRegex.replace(html) { "<style>\n${css.content}\n</style>" }
        }
    }

    // Inline local JS references
    val jsFiles = files.filter { !it.isFolder && it.path.endsWith(".js", ignoreCase = true) }
    jsFiles.forEach { js ->
        val fileName = js.path.substringAfterLast('/')
        val scriptRegex = Regex("<script[^>]+src=[\"']\\.?/?${Regex.escape(fileName)}[\"'][^>]*>\\s*</script>", RegexOption.IGNORE_CASE)
        if (scriptRegex.containsMatchIn(html)) {
            html = scriptRegex.replace(html) { "<script>\n${js.content}\n</script>" }
        }
    }

    val errorTrapScript = """
        <script>
        window.addEventListener('error', function(e) {
          console.error(e.message + ' (' + (e.filename || 'preview') + ':' + e.lineno + ')');
        });
        window.addEventListener('unhandledrejection', function(e) {
          console.error('Unhandled Promise: ' + (e.reason && e.reason.message ? e.reason.message : e.reason));
        });
        </script>
    """.trimIndent()

    return if (html.contains("<head>", ignoreCase = true)) {
        html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n$errorTrapScript")
    } else {
        "$errorTrapScript\n$html"
    }
}
