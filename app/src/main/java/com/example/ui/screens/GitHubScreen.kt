package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.network.GitHubRepo
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioUiState

@Composable
fun GitHubScreen(
    uiState: StudioUiState,
    onConnectWithToken: (String) -> Unit,
    onStartDeviceFlow: (String) -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRepo: (GitHubRepo) -> Unit,
    onCreateRepo: (name: String, desc: String, isPrivate: Boolean) -> Unit,
    onImportRepo: (GitHubRepo) -> Unit,
    onPushActiveProject: (repoFullName: String, branch: String, message: String) -> Unit,
    onDownloadRepoZip: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val gh = uiState.gitHub
    val uriHandler = LocalUriHandler.current

    var patInput by remember { mutableStateOf("") }
    var oauthClientIdInput by remember(uiState.gitHubOAuthClientId) { mutableStateOf(uiState.gitHubOAuthClientId) }
    var repoFilter by remember { mutableStateOf("") }

    var showCreateRepoDialog by remember { mutableStateOf(false) }
    var newRepoName by remember { mutableStateOf("") }
    var newRepoDesc by remember { mutableStateOf("") }
    var newRepoPrivate by remember { mutableStateOf(false) }

    var showPushDialog by remember { mutableStateOf(false) }
    var commitMessage by remember { mutableStateOf("Update from Nethsara AI Studio") }

    val downloadRepoZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onDownloadRepoZip(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "GitHub Integration",
                subtitle = "Real GitHub REST API, OAuth Device Flow, commits & repository sync",
                icon = Icons.Filled.Terminal
            )
        }

        if (!gh.isConnected) {
            item {
                StudioCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Connect Your GitHub Account", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Authenticate via GitHub OAuth Device Flow (using your GitHub OAuth App Client ID) or a Fine-Grained/Classic Personal Access Token. Tokens are encrypted in Android Keystore and never committed or exported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Option 1: GitHub OAuth Device Flow
                        Text("Option 1: GitHub OAuth Device Flow", style = MaterialTheme.typography.labelLarge, color = studioColors.neonAccent)
                        OutlinedTextField(
                            value = oauthClientIdInput,
                            onValueChange = { oauthClientIdInput = it },
                            label = { Text("GitHub OAuth App Client ID") },
                            placeholder = { Text("Iv1.xxxxxxxxxxxx") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onStartDeviceFlow(oauthClientIdInput) },
                            enabled = oauthClientIdInput.isNotBlank() && !gh.isLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start OAuth Device Flow")
                        }

                        gh.deviceCode?.let { code ->
                            StudioCard(
                                containerColor = studioColors.successContainer,
                                borderColor = studioColors.neonAccent
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Enter Code on GitHub:", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = code.userCode,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = studioColors.neonAccent
                                    )
                                    OutlinedButton(onClick = { uriHandler.openUri(code.verificationUri) }) {
                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open ${code.verificationUri}")
                                    }
                                    if (gh.isPollingDeviceFlow) {
                                        Text("Waiting for authorization...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        // Option 2: Direct PAT
                        Text("Option 2: Personal Access Token (PAT)", style = MaterialTheme.typography.labelLarge, color = studioColors.neonAccent)
                        OutlinedTextField(
                            value = patInput,
                            onValueChange = { patInput = it },
                            label = { Text("GitHub Access Token (repo + workflow scopes)") },
                            placeholder = { Text("ghp_... or github_pat_...") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_pat_input")
                        )
                        Button(
                            onClick = { onConnectWithToken(patInput) },
                            enabled = patInput.isNotBlank() && !gh.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("github_connect_button")
                        ) {
                            if (gh.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connect GitHub")
                            }
                        }

                        gh.errorMessage?.let { err ->
                            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            }
        } else {
            // Connected Profile Card
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = gh.user?.avatarUrl,
                            contentDescription = "GitHub avatar",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gh.user?.name ?: "Connected", style = MaterialTheme.typography.titleMedium)
                            Text("@${gh.user?.login} · ${gh.repos.size} repositories", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh repositories", tint = studioColors.neonAccent)
                        }
                        IconButton(onClick = onDisconnect) {
                            Icon(Icons.Filled.LinkOff, contentDescription = "Disconnect GitHub", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Repo Toolbar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = repoFilter,
                        onValueChange = { repoFilter = it },
                        label = { Text("Search repositories") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { showCreateRepoDialog = true },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("github_create_repo_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            // Selected Repo Operations
            gh.selectedRepo?.let { selected ->
                item {
                    StudioCard(borderColor = studioColors.neonAccent.copy(alpha = 0.6f)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selected.fullName, style = MaterialTheme.typography.titleMedium, color = studioColors.neonAccent)
                                    Text(
                                        "Branch: ${selected.defaultBranch} · ${if (selected.isPrivate) "Private" else "Public"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(text = selected.language.ifBlank { "Repo" }, isActive = true)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onImportRepo(selected) },
                                    enabled = !gh.isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import")
                                }
                                Button(
                                    onClick = { showPushDialog = true },
                                    enabled = !gh.isLoading && uiState.activeProject != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Push")
                                }
                                OutlinedButton(
                                    onClick = { downloadRepoZipLauncher.launch("${selected.name}.zip") }
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = "Download repo ZIP", modifier = Modifier.size(16.dp))
                                }
                            }

                            if (gh.isLoading) {
                                Text("Syncing with GitHub...", style = MaterialTheme.typography.bodySmall, color = studioColors.neonAccent)
                            }
                            gh.statusMessage?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = studioColors.neonAccent)
                            }
                            gh.errorMessage?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Repositories List
            val filteredRepos = gh.repos.filter {
                repoFilter.isBlank() || it.fullName.contains(repoFilter, ignoreCase = true)
            }
            items(filteredRepos, key = { it.id }) { repo ->
                val isSelected = repo.id == gh.selectedRepo?.id
                StudioCard(
                    borderColor = if (isSelected) studioColors.neonAccent else MaterialTheme.colorScheme.outline
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRepo(repo) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(repo.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (repo.isPrivate) "Private" else "Public",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (repo.isPrivate) studioColors.warning else studioColors.neonAccent
                            )
                        }
                        if (repo.description.isNotBlank()) {
                            Text(
                                text = repo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${repo.language.ifBlank { "Multi" }} · ★ ${repo.stars} · ${repo.defaultBranch}",
                            style = MaterialTheme.typography.labelMedium,
                            color = studioColors.mutedText
                        )
                    }
                }
            }

            // Commit History
            if (gh.commits.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Recent Commits (${gh.selectedRepo?.name.orEmpty()})",
                        icon = Icons.Filled.History
                    )
                    Spacer(Modifier.height(6.dp))
                    StudioCard {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            gh.commits.take(8).forEach { c ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = c.sha,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = studioColors.neonAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.message.lineSequence().firstOrNull().orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                        Text("${c.author} · ${c.date.take(10)}", style = MaterialTheme.typography.labelMedium, color = studioColors.mutedText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateRepoDialog) {
        AlertDialog(
            onDismissRequest = { showCreateRepoDialog = false },
            title = { Text("Create GitHub Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newRepoName,
                        onValueChange = { newRepoName = it },
                        label = { Text("Repository Name") },
                        placeholder = { Text("nethsara-android-app") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newRepoDesc,
                        onValueChange = { newRepoDesc = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Private Repository")
                        Switch(checked = newRepoPrivate, onCheckedChange = { newRepoPrivate = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = newRepoName.isNotBlank(),
                    onClick = {
                        onCreateRepo(newRepoName, newRepoDesc, newRepoPrivate)
                        newRepoName = ""
                        newRepoDesc = ""
                        showCreateRepoDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRepoDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPushDialog && gh.selectedRepo != null && uiState.activeProject != null) {
        AlertDialog(
            onDismissRequest = { showPushDialog = false },
            title = { Text("Commit & Push \"${uiState.activeProject.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Target: ${gh.selectedRepo.fullName} (${gh.selectedRepo.defaultBranch})\nSecret files (.env, keystores) are automatically excluded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        label = { Text("Commit Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPushActiveProject(gh.selectedRepo.fullName, gh.selectedRepo.defaultBranch, commitMessage)
                    showPushDialog = false
                }) { Text("Commit & Push") }
            },
            dismissButton = {
                TextButton(onClick = { showPushDialog = false }) { Text("Cancel") }
            }
        )
    }
}
