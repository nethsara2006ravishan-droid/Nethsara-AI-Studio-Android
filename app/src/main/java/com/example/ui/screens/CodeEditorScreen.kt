package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.data.util.CodeUtils
import com.example.ui.components.ProjectSelectorBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

private val MOBILE_SYMBOLS = listOf("{", "}", "(", ")", "<", ">", "=", ";", "\"", "/", "TAB")

@Composable
fun CodeEditorScreen(
    uiState: StudioUiState,
    onSelectProject: (Long) -> Unit,
    onOpenNewProjectDialog: () -> Unit,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onCodeChange: (String) -> Unit,
    onSave: () -> Unit,
    onSaveAll: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (ProjectFileEntity, String) -> Unit,
    onDeleteFile: (ProjectFileEntity) -> Unit,
    onOpenAiFixer: (ProjectFileEntity) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val activeTab = uiState.activeTab
    val activeFileEntity = uiState.activeProjectFiles.firstOrNull { it.id == activeTab?.fileId }

    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }

    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("") }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renamePath by remember { mutableStateOf("") }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    val defaultCodeColor = MaterialTheme.colorScheme.onBackground
    val syntaxTransformation = remember(activeTab?.path, studioColors, defaultCodeColor) {
        val path = activeTab?.path.orEmpty()
        VisualTransformation { text ->
            TransformedText(
                CodeUtils.highlightCode(text.text, path, studioColors, defaultCodeColor),
                OffsetMapping.Identity
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Project switcher
        ProjectSelectorBar(
            projects = uiState.projects,
            activeProject = uiState.activeProject,
            onSelectProject = onSelectProject,
            onCreateNewClick = onOpenNewProjectDialog,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )

        // Open File Tabs
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(uiState.openTabs, key = { it.fileId }) { tab ->
                val isSelected = tab.fileId == activeTab?.fileId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) studioColors.neonAccent else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.clickable { onSelectTab(tab.fileId) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (tab.isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(studioColors.neonAccent)
                            )
                        }
                        Text(
                            text = tab.path.substringAfterLast('/'),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) studioColors.neonAccent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close ${tab.path}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { onCloseTab(tab.fileId) }
                                .padding(3.dp)
                        )
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clickable { showNewFileDialog = true }
                        .testTag("editor_new_file_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "New file", modifier = Modifier.size(16.dp), tint = studioColors.neonAccent)
                        Text("New", style = MaterialTheme.typography.labelLarge, color = studioColors.neonAccent)
                    }
                }
            }
        }

        // Editor Action Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onSave,
                enabled = activeTab?.isDirty == true,
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Icon(
                    Icons.Filled.Save,
                    contentDescription = "Save file",
                    tint = if (activeTab?.isDirty == true) studioColors.neonAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (uiState.openTabs.count { it.isDirty } > 1) {
                TextButton(onClick = onSaveAll) {
                    Text("Save All", style = MaterialTheme.typography.labelLarge)
                }
            }
            IconButton(onClick = onUndo, enabled = activeTab?.undoStack?.isNotEmpty() == true) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = activeTab?.redoStack?.isNotEmpty() == true) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = onFormat, enabled = activeTab != null) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = "Format code")
            }
            IconButton(onClick = { showFindReplace = !showFindReplace }) {
                Icon(
                    Icons.Filled.FindReplace,
                    contentDescription = "Find and replace",
                    tint = if (showFindReplace) studioColors.neonAccent else MaterialTheme.colorScheme.onSurface
                )
            }
            if (activeFileEntity != null) {
                IconButton(onClick = {
                    renamePath = activeFileEntity.path
                    showRenameDialog = true
                }) {
                    Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename file")
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                }
                IconButton(onClick = { onOpenAiFixer(activeFileEntity) }) {
                    Icon(Icons.Filled.Build, contentDescription = "Fix with AI", tint = studioColors.neonAccent)
                }
            }
            if (uiState.activeProject?.projectType != ProjectType.ANDROID.name) {
                IconButton(onClick = {
                    onSave()
                    onNavigate(StudioDestination.PREVIEW)
                }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Run Live Preview", tint = studioColors.neonAccent)
                }
            }
        }

        // Find & Replace Drawer
        AnimatedVisibility(visible = showFindReplace) {
            val currentText = activeTab?.currentContent.orEmpty()
            val matchCount = remember(currentText, findQuery, caseSensitive) {
                if (findQuery.isEmpty()) 0
                else {
                    val comparison = !caseSensitive
                    var idx = currentText.indexOf(findQuery, 0, comparison)
                    var count = 0
                    while (idx >= 0) {
                        count++
                        idx = currentText.indexOf(findQuery, idx + findQuery.length, comparison)
                    }
                    count
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            label = { Text("Find ($matchCount matches)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            label = { Text("Replace") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { caseSensitive = !caseSensitive }) {
                            Text(if (caseSensitive) "Case: Match" else "Case: Any")
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            enabled = matchCount > 0,
                            onClick = {
                                val idx = currentText.indexOf(findQuery, 0, !caseSensitive)
                                if (idx >= 0) {
                                    val updated = currentText.substring(0, idx) +
                                        replaceQuery +
                                        currentText.substring(idx + findQuery.length)
                                    onCodeChange(updated)
                                }
                            }
                        ) {
                            Text("Replace 1")
                        }
                        Button(
                            enabled = matchCount > 0,
                            onClick = {
                                val updated = currentText.replace(findQuery, replaceQuery, ignoreCase = !caseSensitive)
                                onCodeChange(updated)
                            }
                        ) {
                            Text("Replace All")
                        }
                    }
                }
            }
        }

        // Code Editor Canvas
        if (activeTab == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(studioColors.codeBackground),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text("No file open", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Open a file from the File Manager or create a new file above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { onNavigate(StudioDestination.FILES) }) {
                        Text("Open File Manager")
                    }
                }
            }
        } else {
            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val lineCount = remember(activeTab.currentContent) {
                activeTab.currentContent.count { it == '\n' } + 1
            }
            val fontSize = uiState.settings.editorFontSizeSp.sp
            val lineHeight = (uiState.settings.editorFontSizeSp + 6).sp

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(studioColors.codeBackground)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                ) {
                    if (uiState.settings.showLineNumbers) {
                        Column(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (lineNum in 1..lineCount) {
                                Text(
                                    text = lineNum.toString(),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = fontSize,
                                        lineHeight = lineHeight,
                                        color = studioColors.mutedText
                                    )
                                )
                            }
                        }
                    }

                    val editorModifier = if (uiState.settings.wordWrap) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScroll)
                    }

                    BasicTextField(
                        value = activeTab.currentContent,
                        onValueChange = onCodeChange,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(studioColors.neonAccent),
                        visualTransformation = syntaxTransformation,
                        modifier = editorModifier
                            .padding(12.dp)
                            .testTag("code_editor_textfield")
                    )
                }
            }

            // Mobile Quick Symbol Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MOBILE_SYMBOLS.forEach { sym ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable {
                            val insert = if (sym == "TAB") " ".repeat(uiState.settings.tabSize) else sym
                            onCodeChange(activeTab.currentContent + insert)
                        }
                    ) {
                        Text(
                            text = sym,
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = studioColors.neonAccent
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    label = { Text("File path") },
                    placeholder = { Text("e.g. src/utils.js or utils.kt") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFilePath.isNotBlank(),
                    onClick = {
                        onCreateFile(newFilePath)
                        newFilePath = ""
                        showNewFileDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog && activeFileEntity != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renamePath,
                    onValueChange = { renamePath = it },
                    label = { Text("New path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = renamePath.isNotBlank(),
                    onClick = {
                        onRenameFile(activeFileEntity, renamePath)
                        showRenameDialog = false
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm && activeFileEntity != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete File?") },
            text = { Text("Delete ${activeFileEntity.path}? This cannot be undone unless you saved a backup.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteFile(activeFileEntity)
                    showDeleteConfirm = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
