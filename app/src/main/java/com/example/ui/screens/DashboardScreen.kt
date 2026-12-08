package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectType
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

@Composable
fun DashboardScreen(
    uiState: StudioUiState,
    onNavigate: (StudioDestination) -> Unit,
    onSelectProject: (Long) -> Unit,
    onOpenNewProjectDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Welcome Hero Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero),
                        contentDescription = "Nethsara AI Studio banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(MaterialTheme.shapes.large)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (uiState.hasGeminiKey) "Gemini Ready" else "API Key Needed",
                                isActive = uiState.hasGeminiKey
                            )
                            StatusPill(
                                text = if (uiState.gitHub.isConnected) "@${uiState.gitHub.user?.login}" else "GitHub Offline",
                                isActive = uiState.gitHub.isConnected
                            )
                        }

                        Text(
                            text = "Nethsara AI Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Generate multi-file apps with Gemini, edit code on mobile, preview live, sync to GitHub, and build Android APKs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = onOpenNewProjectDialog,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier.testTag("dashboard_create_project_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Project")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(StudioDestination.AI_CREATOR) },
                                border = BorderStroke(1.dp, studioColors.neonAccent.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("dashboard_ai_creator_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = studioColors.neonAccent)
                                Spacer(Modifier.width(6.dp))
                                Text("AI Creator", color = studioColors.neonAccent)
                            }
                        }
                    }
                }
            }
        }

        // Metrics Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Total Projects",
                    value = uiState.projects.size.toString(),
                    sublabel = "Local Room DB",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Tracked Files",
                    value = uiState.totalFileCount.toString(),
                    sublabel = "${uiState.backups.size} snapshots",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Active Stack",
                    value = uiState.activeProject?.let {
                        when (it.projectType) {
                            ProjectType.ANDROID.name -> "APK"
                            ProjectType.WEB.name -> "WEB"
                            else -> "MULTI"
                        }
                    } ?: "—",
                    sublabel = uiState.activeProject?.name?.take(12) ?: "None",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Shortcuts Grid
        item {
            SectionHeader(
                title = "Studio Modules",
                subtitle = "Jump directly into any development tool"
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutTile(
                        title = "AI Assistant",
                        subtitle = "Generate & modify",
                        icon = Icons.Filled.AutoAwesome,
                        onClick = { onNavigate(StudioDestination.AI_CREATOR) },
                        modifier = Modifier.weight(1f).testTag("shortcut_ai_assistant")
                    )
                    ShortcutTile(
                        title = "Code Editor",
                        subtitle = "Syntax & tabs",
                        icon = Icons.Filled.Code,
                        onClick = { onNavigate(StudioDestination.EDITOR) },
                        modifier = Modifier.weight(1f).testTag("shortcut_code_editor")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutTile(
                        title = "APK Builder",
                        subtitle = "GitHub Actions",
                        icon = Icons.Filled.Android,
                        onClick = { onNavigate(StudioDestination.APK_BUILDER) },
                        modifier = Modifier.weight(1f).testTag("shortcut_apk_builder")
                    )
                    ShortcutTile(
                        title = "GitHub Sync",
                        subtitle = "Repos & commits",
                        icon = Icons.Filled.Terminal,
                        onClick = { onNavigate(StudioDestination.GITHUB) },
                        modifier = Modifier.weight(1f).testTag("shortcut_github")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutTile(
                        title = "Live Preview",
                        subtitle = "Sandboxed WebView",
                        icon = Icons.Filled.PlayArrow,
                        onClick = { onNavigate(StudioDestination.PREVIEW) },
                        modifier = Modifier.weight(1f).testTag("shortcut_preview")
                    )
                    ShortcutTile(
                        title = "AI Code Fixer",
                        subtitle = "Diff & auto-backup",
                        icon = Icons.Filled.Build,
                        onClick = { onNavigate(StudioDestination.AI_FIXER) },
                        modifier = Modifier.weight(1f).testTag("shortcut_ai_fixer")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutTile(
                        title = "File Manager",
                        subtitle = "ZIP & folders",
                        icon = Icons.Filled.FolderOpen,
                        onClick = { onNavigate(StudioDestination.FILES) },
                        modifier = Modifier.weight(1f).testTag("shortcut_file_manager")
                    )
                    ShortcutTile(
                        title = "API & Settings",
                        subtitle = "Keys, backups, theme",
                        icon = Icons.Filled.Settings,
                        onClick = { onNavigate(StudioDestination.SETTINGS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_settings")
                    )
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = "Recent Projects",
                subtitle = "Tap any project to open in the Code Editor",
                trailing = {
                    OutlinedButton(onClick = { onNavigate(StudioDestination.FILES) }) {
                        Text("Manage All")
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            if (uiState.projects.isEmpty()) {
                StudioCard {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No local projects yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Create a new project or generate one with Gemini AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(uiState.projects, key = { it.id }) { project ->
                        val isActive = project.id == uiState.activeProject?.id
                        Card(
                            modifier = Modifier
                                .width(236.dp)
                                .clickable { onSelectProject(project.id) }
                                .testTag("recent_project_${project.id}"),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) studioColors.neonAccent else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = project.projectType,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = studioColors.neonAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Open project",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = project.description.ifBlank { "Local workspace project" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Updated ${formatTimestamp(project.updatedAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = studioColors.mutedText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Activity History
        item {
            SectionHeader(
                title = "Project Activity History",
                subtitle = "Recent workspace actions persisted locally",
                icon = Icons.Filled.History
            )
            Spacer(Modifier.height(8.dp))
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (uiState.activityLogs.isEmpty()) {
                        Text(
                            "No activity recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.activityLogs.take(8).forEach { log ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = log.actionType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = studioColors.neonAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${log.projectName} · ${formatTimestamp(log.createdAt)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = studioColors.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = LocalStudioColors.current.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
