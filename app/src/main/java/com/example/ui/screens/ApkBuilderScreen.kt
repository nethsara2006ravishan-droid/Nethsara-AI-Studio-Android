package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.StarterTemplates
import com.example.data.network.GitHubArtifact
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.StudioDestination
import com.example.ui.viewmodel.StudioUiState

@Composable
fun ApkBuilderScreen(
    uiState: StudioUiState,
    onSelectApkProject: (Long) -> Unit,
    onInjectWorkflow: () -> Unit,
    onUpdateRepoConfig: (repoFullName: String, branch: String, workflowFile: String) -> Unit,
    onSyncAndTriggerBuild: () -> Unit,
    onRefreshRuns: () -> Unit,
    onInspectRun: (Long) -> Unit,
    onDownloadArtifact: (downloadUrl: String, destUri: Uri, name: String) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    val state = uiState.apkBuilder
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var pendingArtifact by remember { mutableStateOf<GitHubArtifact?>(null) }

    val downloadYamlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/yaml")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(StarterTemplates.ANDROID_APK_WORKFLOW_YAML.toByteArray(Charsets.UTF_8))
            }
        }
    }

    val downloadArtifactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val art = pendingArtifact
        if (uri != null && art != null) {
            onDownloadArtifact(art.downloadUrl, uri, art.name)
        }
        pendingArtifact = null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Android APK Builder",
                subtitle = "Real Gradle & Android SDK cloud builds via GitHub Actions (no Gemini key required)",
                icon = Icons.Filled.Android
            )
        }

        // Step 1: Select Android Project
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Select Local Project", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.projects, key = { it.id }) { project ->
                            FilterChip(
                                selected = project.id == state.selectedProjectId,
                                onClick = { onSelectApkProject(project.id) },
                                label = { Text(project.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = studioColors.neonAccent
                                )
                            )
                        }
                    }

                    state.validation?.let { validation ->
                        Text("2. Android Project Structure Validation", style = MaterialTheme.typography.titleMedium)
                        validation.checks.forEach { check ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (check.passed) studioColors.neonAccent else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(check.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!validation.hasWorkflowYaml) {
                                Button(onClick = onInjectWorkflow) {
                                    Text("Inject Workflow YAML")
                                }
                            }
                            OutlinedButton(onClick = { downloadYamlLauncher.launch("android-apk.yml") }) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Download YAML Template")
                            }
                        }
                    }
                }
            }
        }

        // Step 2: GitHub Repository Target & Trigger
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("3. GitHub Actions Runner Target", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = if (uiState.hasGitHubToken) "GitHub Linked" else "Not Connected",
                            isActive = uiState.hasGitHubToken
                        )
                    }

                    if (!uiState.hasGitHubToken) {
                        Text(
                            "Connect your GitHub account to push files, trigger workflows, and download compiled APK artifacts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { onNavigate(StudioDestination.GITHUB) }) {
                            Text("Connect GitHub Account")
                        }
                    }

                    if (uiState.gitHub.repos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.gitHub.repos.take(10), key = { it.id }) { repo ->
                                FilterChip(
                                    selected = state.selectedRepoFullName == repo.fullName,
                                    onClick = { onUpdateRepoConfig(repo.fullName, repo.defaultBranch, state.workflowFileName) },
                                    label = { Text(repo.name) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.selectedRepoFullName,
                        onValueChange = { onUpdateRepoConfig(it, state.branch, state.workflowFileName) },
                        label = { Text("GitHub Repository (owner/repo)") },
                        placeholder = { Text("username/greentask-android") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.branch,
                            onValueChange = { onUpdateRepoConfig(state.selectedRepoFullName, it, state.workflowFileName) },
                            label = { Text("Branch") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.workflowFileName,
                            onValueChange = { onUpdateRepoConfig(state.selectedRepoFullName, state.branch, it) },
                            label = { Text("Workflow File") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncAndTriggerBuild,
                            enabled = !state.isBusy && state.validation?.isReadyForBuild == true && uiState.hasGitHubToken,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("apk_trigger_build_button")
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Working...")
                            } else {
                                Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Push & Build APK")
                            }
                        }

                        OutlinedButton(
                            onClick = onRefreshRuns,
                            enabled = uiState.hasGitHubToken && state.selectedRepoFullName.isNotBlank(),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh build runs")
                        }
                    }

                    if (state.isBusy || state.isPolling) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    state.statusMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = studioColors.neonAccent)
                    }
                    state.errorMessage?.let { err ->
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }

        // Step 4: Live GitHub Actions Workflow Runs & Artifacts
        if (state.workflowRuns.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "GitHub Actions Build Runs",
                    subtitle = "Live status from api.github.com (never simulated)",
                    icon = Icons.Filled.PlayArrow
                )
            }

            items(state.workflowRuns.take(6), key = { it.id }) { run ->
                val isSelected = run.id == state.selectedRunId
                val isSuccess = run.status == "completed" && run.conclusion == "success"
                val isFailed = run.status == "completed" && run.conclusion != "success"

                StudioCard(
                    borderColor = when {
                        isSuccess -> studioColors.neonAccent
                        isFailed -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onInspectRun(run.id) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${run.name} #${run.id}", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { uriHandler.openUri(run.htmlUrl) }) {
                                Icon(Icons.Filled.OpenInBrowser, contentDescription = "Open build log on GitHub")
                            }
                        }
                        Text(
                            text = "Status: ${run.status} · Conclusion: ${run.conclusion ?: "pending"} · Trigger: ${run.event}",
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                isSuccess -> studioColors.neonAccent
                                isFailed -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        if (isSelected && state.activeRunJobs.isNotEmpty()) {
                            state.activeRunJobs.forEach { job ->
                                Text("Job: ${job.name} (${job.conclusion ?: job.status})", style = MaterialTheme.typography.labelLarge)
                                job.steps.forEach { step ->
                                    Text(
                                        text = "  ${step.number}. ${step.name} -> ${step.conclusion ?: step.status}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (step.conclusion == "failure") MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (isSelected && state.activeRunArtifacts.isNotEmpty()) {
                            state.activeRunArtifacts.forEach { artifact ->
                                Button(
                                    onClick = {
                                        pendingArtifact = artifact
                                        downloadArtifactLauncher.launch("${artifact.name}.zip")
                                    },
                                    enabled = !artifact.expired,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Download ${artifact.name}.zip (${artifact.sizeInBytes / 1024} KB)")
                                }
                            }
                        }
                    }
                }
            }
        }

        // GitHub Actions Usage Limits & Notes
        item {
            StudioCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = studioColors.neonAccent, modifier = Modifier.size(18.dp))
                        Text("GitHub Actions Usage Limits & Requirements", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "• Public repositories include unlimited free GitHub Actions minutes on standard Linux runners.\n" +
                            "• Private repositories on GitHub Free include 2,000 build minutes/month and 500 MB artifact storage.\n" +
                            "• Android Gradle builds typically take 2–5 minutes on ubuntu-latest with JDK 17 + Android SDK.\n" +
                            "• Compiled APKs are delivered inside the downloadable workflow artifact ZIP when the build passes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
