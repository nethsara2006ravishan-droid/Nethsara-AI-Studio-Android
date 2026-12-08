package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.ui.components.ProjectSelectorBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileManagerScreen(
    uiState: StudioUiState,
    onSelectProject: (Long) -> Unit,
    onOpenNewProjectDialog: () -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onOpenFile: (ProjectFileEntity) -> Unit,
    onCreateEntry: (path: String, isFolder: Boolean) -> Unit,
    onRenameOrMoveEntry: (ProjectFileEntity, String) -> Unit,
    onDeleteEntry: (ProjectFileEntity) -> Unit,
    onImportZip: (Uri, String) -> Unit,
    onExportZip: (Uri) -> Unit,
    onCreateBackup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val activeProject = uiState.activeProject

    var showCreateEntryDialog by remember { mutableStateOf<Boolean?>(null) } // true=folder, false=file
    var entryPathInput by remember { mutableStateOf("") }

    var entryToRename by remember { mutableStateOf<ProjectFileEntity?>(null) }
    var renameTargetInput by remember { mutableStateOf("") }

    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var importProjectName by remember { mutableStateOf("") }

    var showDeleteProjectConfirm by remember { mutableStateOf(false) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importProjectName = "Imported ZIP App"
            pendingImportUri = uri
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportZip(uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Project File Manager",
                subtitle = "Persistent local Room storage, folders, ZIP import/export & snapshots",
                icon = Icons.Filled.FolderOpen
            )
        }

        item {
            ProjectSelectorBar(
                projects = uiState.projects,
                activeProject = activeProject,
                onSelectProject = onSelectProject,
                onCreateNewClick = onOpenNewProjectDialog
            )
        }

        // Action Bar
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        entryPathInput = ""
                        showCreateEntryDialog = false
                    },
                    enabled = activeProject != null,
                    modifier = Modifier.testTag("fm_new_file_button")
                ) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New File")
                }
                OutlinedButton(
                    onClick = {
                        entryPathInput = ""
                        showCreateEntryDialog = true
                    },
                    enabled = activeProject != null,
                    modifier = Modifier.testTag("fm_new_folder_button")
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Folder")
                }
                OutlinedButton(
                    onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                    modifier = Modifier.testTag("fm_import_zip_button")
                ) {
                    Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import ZIP")
                }
                OutlinedButton(
                    onClick = {
                        val safeName = (activeProject?.name ?: "project").replace(" ", "_").lowercase()
                        exportZipLauncher.launch("$safeName.zip")
                    },
                    enabled = activeProject != null,
                    modifier = Modifier.testTag("fm_export_zip_button")
                ) {
                    Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export ZIP")
                }
                OutlinedButton(
                    onClick = { onCreateBackup("Manual backup (${uiState.activeProjectFiles.count { !it.isFolder }} files)") },
                    enabled = activeProject != null
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Snapshot")
                }
                if (activeProject != null && uiState.projects.size > 1) {
                    TextButton(onClick = { showDeleteProjectConfirm = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Project", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // File List
        if (activeProject == null) {
            item {
                StudioCard {
                    Text(
                        "Create or select a project to manage its files.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (uiState.activeProjectFiles.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "This project has no files yet. Tap New File or New Folder above.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.activeProjectFiles, key = { it.id }) { entry ->
                var menuOpen by remember { mutableStateOf(false) }
                StudioCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !entry.isFolder) { onOpenFile(entry) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.isFolder) Icons.Filled.Folder else Icons.Filled.Description,
                            contentDescription = if (entry.isFolder) "Folder" else "File",
                            tint = if (entry.isFolder) studioColors.warning else studioColors.neonAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.path,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (entry.isFolder) "Folder" else "${entry.content.lines().size} lines · ${entry.content.length} chars",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "File options")
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (!entry.isFolder) {
                                    DropdownMenuItem(
                                        text = { Text("Open in Editor") },
                                        onClick = {
                                            menuOpen = false
                                            onOpenFile(entry)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Rename / Move") },
                                    leadingIcon = { Icon(Icons.Filled.DriveFileMove, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        renameTargetInput = entry.path
                                        entryToRename = entry
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuOpen = false
                                        onDeleteEntry(entry)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showCreateEntryDialog?.let { isFolder ->
        AlertDialog(
            onDismissRequest = { showCreateEntryDialog = null },
            title = { Text(if (isFolder) "Create Folder" else "Create File") },
            text = {
                OutlinedTextField(
                    value = entryPathInput,
                    onValueChange = { entryPathInput = it },
                    label = { Text(if (isFolder) "Folder path" else "File path") },
                    placeholder = { Text(if (isFolder) "e.g. src/components" else "e.g. src/components/Header.js") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = entryPathInput.isNotBlank(),
                    onClick = {
                        onCreateEntry(entryPathInput, isFolder)
                        showCreateEntryDialog = null
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateEntryDialog = null }) { Text("Cancel") }
            }
        )
    }

    entryToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToRename = null },
            title = { Text("Rename or Move") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Change the path below to rename or move into another folder:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = renameTargetInput,
                        onValueChange = { renameTargetInput = it },
                        label = { Text("Target path") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = renameTargetInput.isNotBlank(),
                    onClick = {
                        onRenameOrMoveEntry(target, renameTargetInput)
                        entryToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { entryToRename = null }) { Text("Cancel") }
            }
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("Import ZIP Project") },
            text = {
                OutlinedTextField(
                    value = importProjectName,
                    onValueChange = { importProjectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportZip(uri, importProjectName)
                    pendingImportUri = null
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteProjectConfirm && activeProject != null) {
        AlertDialog(
            onDismissRequest = { showDeleteProjectConfirm = false },
            title = { Text("Delete \"${activeProject.name}\"?") },
            text = { Text("This deletes the project and all local files and backups permanently.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(activeProject)
                    showDeleteProjectConfirm = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteProjectConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
