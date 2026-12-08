package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectBackupEntity
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioThemeVariant
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

private val MODELS = listOf(
    "gemini-3.8-flash",
    "gemini-3.5-flash",
    "gemini-3.5-flash-lite",
    "gemini-3.1-flash-lite"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: StudioUiState,
    onSaveGeminiKey: (String) -> Unit,
    onClearGeminiKey: () -> Unit,
    onTestGeminiKey: ((Boolean, String) -> Unit) -> Unit,
    onSaveGitHubOAuthConfig: (clientId: String, proxyUrl: String) -> Unit,
    onSetDefaultModel: (String) -> Unit,
    onSetThemeVariant: (StudioThemeVariant) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onSetTabSize: (Int) -> Unit,
    onSetWordWrap: (Boolean) -> Unit,
    onSetLineNumbers: (Boolean) -> Unit,
    onSetAutoIndent: (Boolean) -> Unit,
    onSetAutoBackupAiFix: (Boolean) -> Unit,
    onCreateBackup: (String) -> Unit,
    onRestoreBackup: (ProjectBackupEntity) -> Unit,
    onDeleteBackup: (Long) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var testResultMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var oauthClientId by remember(uiState.gitHubOAuthClientId) { mutableStateOf(uiState.gitHubOAuthClientId) }
    var oauthProxyUrl by remember(uiState.gitHubOAuthProxyUrl) { mutableStateOf(uiState.gitHubOAuthProxyUrl) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings & API Management",
                subtitle = "Encrypted key vault, AI defaults, editor settings & local backups",
                icon = Icons.Filled.Settings
            )
        }

        // Gemini API Key Management
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = studioColors.neonAccent, modifier = Modifier.size(18.dp))
                            Text("Gemini API Key", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            text = if (uiState.hasGeminiKey) uiState.maskedGeminiKey else "Not Set",
                            isActive = uiState.hasGeminiKey
                        )
                    }

                    Text(
                        "Stored encrypted on-device with Android Keystore AES-256-GCM. Never included in generated projects, ZIP exports, logs, or GitHub commits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Enter New Gemini API Key") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_gemini_key_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveGeminiKey(apiKeyInput)
                                apiKeyInput = ""
                                testResultMessage = null
                            },
                            enabled = apiKeyInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier.testTag("settings_save_gemini_key_button")
                        ) {
                            Text("Save Key")
                        }
                        OutlinedButton(
                            onClick = {
                                onTestGeminiKey { ok, msg -> testResultMessage = ok to msg }
                            },
                            enabled = uiState.hasGeminiKey
                        ) {
                            Text("Test Key")
                        }
                        if (uiState.hasGeminiKey) {
                            TextButton(onClick = {
                                onClearGeminiKey()
                                testResultMessage = null
                            }) {
                                Text("Clear", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    testResultMessage?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) studioColors.neonAccent else MaterialTheme.colorScheme.error
                        )
                    }

                    Text("Default AI Model", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MODELS.forEach { model ->
                            FilterChip(
                                selected = uiState.settings.defaultAiModel == model,
                                onClick = { onSetDefaultModel(model) },
                                label = { Text(model) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = studioColors.neonAccent
                                )
                            )
                        }
                    }
                }
            }
        }

        // GitHub Connection & OAuth Config
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GitHub & OAuth Configuration", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = if (uiState.gitHub.isConnected) "@${uiState.gitHub.user?.login}" else "Disconnected",
                            isActive = uiState.gitHub.isConnected
                        )
                    }

                    OutlinedTextField(
                        value = oauthClientId,
                        onValueChange = { oauthClientId = it },
                        label = { Text("GitHub OAuth App Client ID (Device Flow)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = oauthProxyUrl,
                        onValueChange = { oauthProxyUrl = it },
                        label = { Text("Optional OAuth Token-Exchange Backend URL") },
                        placeholder = { Text("https://your-backend.example.com/api/github/token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveGitHubOAuthConfig(oauthClientId, oauthProxyUrl) }) {
                            Text("Save OAuth Config")
                        }
                        OutlinedButton(onClick = { onNavigate(StudioDestination.GITHUB) }) {
                            Text("Manage Account")
                        }
                    }
                }
            }
        }

        // Theme & Editor Preferences
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = studioColors.neonAccent, modifier = Modifier.size(18.dp))
                        Text("Theme & Editor Preferences", style = MaterialTheme.typography.titleMedium)
                    }

                    Text("Studio Theme", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioThemeVariant.entries.forEach { variant ->
                            FilterChip(
                                selected = uiState.settings.themeVariant == variant,
                                onClick = { onSetThemeVariant(variant) },
                                label = { Text(variant.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Editor Font Size (${uiState.settings.editorFontSizeSp}sp)")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onSetFontSize(uiState.settings.editorFontSizeSp - 1) }) { Text("-") }
                            OutlinedButton(onClick = { onSetFontSize(uiState.settings.editorFontSizeSp + 1) }) { Text("+") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tab Indentation")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = uiState.settings.tabSize == 2, onClick = { onSetTabSize(2) }, label = { Text("2 spaces") })
                            FilterChip(selected = uiState.settings.tabSize == 4, onClick = { onSetTabSize(4) }, label = { Text("4 spaces") })
                        }
                    }

                    SettingSwitchRow("Show Line Numbers", uiState.settings.showLineNumbers, onSetLineNumbers)
                    SettingSwitchRow("Word Wrap", uiState.settings.wordWrap, onSetWordWrap)
                    SettingSwitchRow("Auto Indent", uiState.settings.autoIndent, onSetAutoIndent)
                    SettingSwitchRow("Auto-Backup Before AI Code Fix", uiState.settings.autoBackupBeforeAiFix, onSetAutoBackupAiFix)
                }
            }
        }

        // Storage & Local Project Backups
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = studioColors.neonAccent, modifier = Modifier.size(18.dp))
                        Text("Local Storage & Backups", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "${uiState.projects.size} projects · ${uiState.totalFileCount} files · ${uiState.backups.size} snapshots stored in Room SQLite",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onCreateBackup("Manual studio snapshot") },
                        enabled = uiState.activeProject != null
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Active Project")
                    }
                }
            }
        }

        if (uiState.backups.isNotEmpty()) {
            items(uiState.backups, key = { it.id }) { backup ->
                StudioCard {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(backup.projectName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${backup.label} · ${backup.fileCount} files", style = MaterialTheme.typography.bodySmall)
                            Text(formatTimestamp(backup.createdAt), style = MaterialTheme.typography.labelMedium, color = studioColors.mutedText)
                        }
                        IconButton(onClick = { onRestoreBackup(backup) }) {
                            Icon(Icons.Filled.Restore, contentDescription = "Restore backup", tint = studioColors.neonAccent)
                        }
                        IconButton(onClick = { onDeleteBackup(backup.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete backup", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Backend Requirements Documentation
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Architecture & Backend Notes", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Local IDE, Code Editor, Room DB, ZIP Export/Import, and Sandboxed WebView Preview run 100% locally on your Android device.\n" +
                            "• Gemini AI calls use your personal API key directly over HTTPS.\n" +
                            "• GitHub OAuth Web Authorization Code flow requires a server-side token exchange endpoint (to keep client_secret off the APK). Use GitHub OAuth Device Flow or a scoped Personal Access Token for serverless mobile auth.\n" +
                            "• Android APK compilation runs on GitHub Actions cloud runners via .github/workflows/android-apk.yml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
