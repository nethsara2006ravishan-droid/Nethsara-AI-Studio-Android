package com.example.data.util

import com.example.data.local.ProjectFileEntity
import com.example.data.local.StarterTemplates

data class ValidationCheckItem(
    val title: String,
    val passed: Boolean,
    val detail: String,
    val isBlocking: Boolean = true
)

data class AndroidValidationResult(
    val checks: List<ValidationCheckItem>,
    val isReadyForBuild: Boolean,
    val hasWorkflowYaml: Boolean
)

object AndroidProjectValidator {

    fun validate(files: List<ProjectFileEntity>): AndroidValidationResult {
        val paths = files.filter { !it.isFolder }.map { it.path.trimStart('/') }

        val hasSettings = paths.any { it == "settings.gradle.kts" || it == "settings.gradle" }
        val hasAppGradle = paths.any { it == "app/build.gradle.kts" || it == "app/build.gradle" }
        val hasManifest = paths.any { it.endsWith("AndroidManifest.xml") }
        val hasSourceCode = paths.any {
            (it.endsWith(".kt") || it.endsWith(".java")) && it.contains("src/")
        }
        val hasWorkflow = paths.any {
            it == StarterTemplates.ANDROID_APK_WORKFLOW_PATH ||
                (it.startsWith(".github/workflows/") && (it.endsWith(".yml") || it.endsWith(".yaml")))
        }

        val checks = listOf(
            ValidationCheckItem(
                title = "Gradle Settings",
                passed = hasSettings,
                detail = if (hasSettings) "Found settings.gradle(.kts)" else "Missing settings.gradle.kts at project root"
            ),
            ValidationCheckItem(
                title = "App Module Build Script",
                passed = hasAppGradle,
                detail = if (hasAppGradle) "Found app/build.gradle(.kts)" else "Missing app/build.gradle.kts"
            ),
            ValidationCheckItem(
                title = "Android Manifest",
                passed = hasManifest,
                detail = if (hasManifest) "Found AndroidManifest.xml" else "Missing app/src/main/AndroidManifest.xml"
            ),
            ValidationCheckItem(
                title = "Kotlin / Java Sources",
                passed = hasSourceCode,
                detail = if (hasSourceCode) "Found Android source files" else "No .kt or .java files under src/"
            ),
            ValidationCheckItem(
                title = "GitHub Actions APK Workflow",
                passed = hasWorkflow,
                detail = if (hasWorkflow) "Workflow YAML ready for GitHub Actions" else "Missing .github/workflows/android-apk.yml — tap Inject Workflow",
                isBlocking = true
            )
        )

        return AndroidValidationResult(
            checks = checks,
            isReadyForBuild = checks.all { !it.isBlocking || it.passed },
            hasWorkflowYaml = hasWorkflow
        )
    }
}
