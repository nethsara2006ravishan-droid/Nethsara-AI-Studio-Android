package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

private val SUPPORTED_GEMINI_MODELS = listOf(
    "gemini-3.8-flash",
    "gemini-3.5-flash",
    "gemini-3.5-flash-lite",
    "gemini-3.1-flash-lite"
)

private val PROMPT_IDEAS = listOf(
    "Create a modern music player application with playlists and a green theme.",
    "Build an expense tracker web app with category charts and local summary cards.",
    "Create an Android Jetpack Compose Pomodoro timer app with dark green theme and Gradle workflow."
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCreatorScreen(
    uiState: StudioUiState,
    onPromptChange: (String) -> Unit,
    onModelSelect: (String) -> Unit,
    onTargetTypeSelect: (ProjectType) -> Unit,
    onToggleModifyMode: (Boolean) -> Unit,
    onGenerateClick: () -> Unit,
    onRegenerateFile: (String, String) -> Unit,
    onOpenFileInEditor: (ProjectFileEntity) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = uiState.aiCreator
    val studioColors = LocalStudioColors.current
    var regenerateTargetPath by remember { mutableStateOf<String?>(null) }
    var regenerateInstruction by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "AI App Creator",
                subtitle = "Describe your app in natural language — Gemini builds complete project files",
                icon = Icons.Filled.AutoAwesome
            )
        }

        if (!uiState.hasGeminiKey) {
            item {
                StudioCard(
                    containerColor = studioColors.warningContainer,
                    borderColor = studioColors.warning
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Gemini API Key Required",
                            style = MaterialTheme.typography.titleMedium,
                            color = studioColors.warning
                        )
                        Text(
                            "Enter your personal Gemini API key in Settings to generate or modify projects. Your key is stored encrypted on-device.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { onNavigate(StudioDestination.SETTINGS) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = studioColors.warning,
                                contentColor = MaterialTheme.colorScheme.background
                            )
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open API Settings")
                        }
                    }
                }
            }
        }

        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mode toggle: New Project vs Modify Existing Project
                    if (uiState.activeProject != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.modifyActiveProject) {
                                        "Modify \"${uiState.activeProject.name}\""
                                    } else {
                                        "Generate Brand New Project"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (state.modifyActiveProject) {
                                        "Preserves unrelated existing files & auto-creates a backup"
                                    } else {
                                        "Creates a new project workspace with all generated files"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.modifyActiveProject,
                                onCheckedChange = onToggleModifyMode
                            )
                        }
                    }

                    Text("AI Model", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SUPPORTED_GEMINI_MODELS.forEach { model ->
                            FilterChip(
                                selected = state.selectedModel == model,
                                onClick = { onModelSelect(model) },
                                label = { Text(model) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = studioColors.neonAccent
                                )
                            )
                        }
                    }

                    if (!state.modifyActiveProject) {
                        Text("Target Stack", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProjectType.entries.forEach { type ->
                                FilterChip(
                                    selected = state.targetType == type,
                                    onClick = { onTargetTypeSelect(type) },
                                    label = { Text(type.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = studioColors.neonAccent
                                    )
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.prompt,
                        onValueChange = onPromptChange,
                        label = {
                            Text(
                                if (state.modifyActiveProject) "Describe the modification"
                                else "Describe the application you want to build"
                            )
                        },
                        placeholder = { Text("Create a modern music player application with playlists and a green theme.") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_prompt_input")
                    )

                    Text("Prompt Ideas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PROMPT_IDEAS.forEach { idea ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPromptChange(idea) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = idea,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onGenerateClick,
                        enabled = !state.isGenerating && state.prompt.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_project_button")
                    ) {
                        if (state.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Generating Files...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.modifyActiveProject) "Apply AI Update" else "Generate Project")
                        }
                    }

                    if (state.isGenerating) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    state.statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = studioColors.neonAccent
                        )
                    }

                    state.errorMessage?.let { err ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // AI Response & Generated / Active Project File Structure
        if (state.lastResult != null || uiState.activeProjectFiles.isNotEmpty()) {
            item {
                val activeName = uiState.activeProject?.name ?: "Project"
                SectionHeader(
                    title = "$activeName Structure",
                    subtitle = state.lastResult?.summary ?: "Tap any file to open in Editor or regenerate individually",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onNavigate(StudioDestination.EDITOR) }) {
                                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Editor")
                            }
                            if (uiState.activeProject?.projectType != ProjectType.ANDROID.name) {
                                OutlinedButton(onClick = { onNavigate(StudioDestination.PREVIEW) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview")
                                }
                            }
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                StudioCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val editableFiles = uiState.activeProjectFiles.filter { !it.isFolder }
                        editableFiles.forEach { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFileInEditor(file) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = studioColors.neonAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.path,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${file.content.lines().size} lines · ${file.content.length} chars",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        regenerateTargetPath = file.path
                                        regenerateInstruction = ""
                                    }
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Regenerate ${file.path}", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Regen")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (regenerateTargetPath != null) {
        AlertDialog(
            onDismissRequest = { regenerateTargetPath = null },
            title = { Text("Regenerate File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Target: $regenerateTargetPath",
                        style = MaterialTheme.typography.labelLarge,
                        color = studioColors.neonAccent
                    )
                    OutlinedTextField(
                        value = regenerateInstruction,
                        onValueChange = { regenerateInstruction = it },
                        label = { Text("Optional instruction") },
                        placeholder = { Text("e.g. Add smooth hover states and dark green accents") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val path = regenerateTargetPath ?: return@Button
                    regenerateTargetPath = null
                    onRegenerateFile(path, regenerateInstruction)
                }) {
                    Text("Regenerate")
                }
            },
            dismissButton = {
                TextButton(onClick = { regenerateTargetPath = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
