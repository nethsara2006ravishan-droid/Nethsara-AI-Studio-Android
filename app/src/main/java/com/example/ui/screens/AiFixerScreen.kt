package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.util.DiffType
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

private val FIX_PRESETS = listOf(
    "Find and fix syntax, runtime, or logic bugs while keeping existing behavior",
    "Improve mobile responsiveness and error handling",
    "Refactor for clarity without changing public APIs"
)

@Composable
fun AiFixerScreen(
    uiState: StudioUiState,
    onSelectFile: (Long) -> Unit,
    onGoalChange: (String) -> Unit,
    onAnalyzeClick: () -> Unit,
    onAcceptFix: () -> Unit,
    onRejectFix: () -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val state = uiState.aiFixer
    val editableFiles = uiState.activeProjectFiles.filter { !it.isFolder }
    val selectedFile = editableFiles.firstOrNull { it.id == state.selectedFileId } ?: editableFiles.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Code Fixer",
                subtitle = "Analyze a single file, inspect before-and-after diff, auto-backup before applying",
                icon = Icons.Filled.Build
            )
        }

        if (!uiState.hasGeminiKey) {
            item {
                StudioCard(
                    containerColor = studioColors.warningContainer,
                    borderColor = studioColors.warning
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Gemini API Key Needed", style = MaterialTheme.typography.titleMedium, color = studioColors.warning)
                        Text("Configure your Gemini API key in Settings to analyze and fix code.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { onNavigate(StudioDestination.SETTINGS) }) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("API Settings")
                        }
                    }
                }
            }
        }

        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select File to Analyze", style = MaterialTheme.typography.labelLarge)
                    if (editableFiles.isEmpty()) {
                        Text("No editable files in active project.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(editableFiles, key = { it.id }) { file ->
                                FilterChip(
                                    selected = file.id == selectedFile?.id,
                                    onClick = { onSelectFile(file.id) },
                                    label = { Text(file.path) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = studioColors.neonAccent
                                    )
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.errorOrGoal,
                        onValueChange = onGoalChange,
                        label = { Text("Paste error message or describe issue") },
                        placeholder = { Text("e.g. TypeError on line 42 when playlist is empty") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_fixer_goal_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FIX_PRESETS.forEach { preset ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGoalChange(preset) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onAnalyzeClick,
                        enabled = !state.isAnalyzing && selectedFile != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_fixer_analyze_button")
                    ) {
                        if (state.isAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing ${selectedFile?.path}...")
                        } else {
                            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Analyze & Suggest Fix")
                        }
                    }

                    state.errorMessage?.let { err ->
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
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

        state.fixResult?.let { fix ->
            item {
                StudioCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Diagnosis & Explanation", style = MaterialTheme.typography.titleMedium, color = studioColors.neonAccent)
                        Text("Root Cause: ${fix.rootCause}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(fix.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Summary: ${fix.summary}", style = MaterialTheme.typography.labelMedium, color = studioColors.neonAccent)
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Before & After Diff",
                    subtitle = "Review changes before applying (auto-backup enabled: ${uiState.settings.autoBackupBeforeAiFix})"
                )
                Spacer(Modifier.height(8.dp))
                StudioCard(containerColor = studioColors.codeBackground) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        state.diffLines.forEach { line ->
                            val (prefix, bg, fg) = when (line.type) {
                                DiffType.ADDED -> Triple("+ ", studioColors.successContainer.copy(alpha = 0.7f), studioColors.neonAccent)
                                DiffType.REMOVED -> Triple("- ", MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f), MaterialTheme.colorScheme.error)
                                DiffType.EQUAL -> Triple("  ", Color.Transparent, MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "$prefix${line.text}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                ),
                                color = fg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRejectFix,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_fixer_reject_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reject")
                    }
                    Button(
                        onClick = onAcceptFix,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_fixer_accept_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accept Fix")
                    }
                }
            }
        }
    }
}
