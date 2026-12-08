package com.example.data.network

import android.util.Base64
import com.example.data.local.ProjectFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit

data class GitHubUser(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val publicRepos: Int
)

data class GitHubRepo(
    val id: Long,
    val name: String,
    val fullName: String,
    val description: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val language: String,
    val stars: Int,
    val updatedAt: String,
    val htmlUrl: String
)

data class GitHubCommit(
    val sha: String,
    val message: String,
    val author: String,
    val date: String
)

data class GitHubDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val intervalSeconds: Int
)

data class GitHubWorkflowRun(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val createdAt: String,
    val headBranch: String,
    val event: String
)

data class GitHubWorkflowStep(
    val name: String,
    val status: String,
    val conclusion: String?,
    val number: Int
)

data class GitHubWorkflowJob(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val steps: List<GitHubWorkflowStep>
)

data class GitHubArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val downloadUrl: String,
    val expired: Boolean
)

class GitHubApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    // Separate client for artifact downloads that handles cross-domain S3 redirects without leaking Authorization header
    private val noRedirectClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun startDeviceFlow(clientId: String): Result<GitHubDeviceCode> = withContext(Dispatchers.IO) {
        if (clientId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("GitHub OAuth Client ID is required for Device Flow."))
        }
        val body = FormBody.Builder()
            .add("client_id", clientId.trim())
            .add("scope", "repo workflow read:user")
            .build()
        val request = Request.Builder()
            .url("https://github.com/login/device/code")
            .addHeader("Accept", "application/json")
            .post(body)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Device flow start failed (${response.code}): $raw"))
                }
                val json = JSONObject(raw)
                Result.success(
                    GitHubDeviceCode(
                        deviceCode = json.getString("device_code"),
                        userCode = json.getString("user_code"),
                        verificationUri = json.getString("verification_uri"),
                        expiresIn = json.optInt("expires_in", 900),
                        intervalSeconds = json.optInt("interval", 5)
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IOException("GitHub OAuth Device Flow error: ${e.localizedMessage}", e))
        }
    }

    suspend fun pollDeviceFlowToken(clientId: String, deviceCode: String): Result<String?> = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_id", clientId.trim())
            .add("device_code", deviceCode)
            .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            .build()
        val request = Request.Builder()
            .url("https://github.com/login/oauth/access_token")
            .addHeader("Accept", "application/json")
            .post(body)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = JSONObject(raw)
                val token = json.optString("access_token")
                if (token.isNotBlank()) {
                    return@withContext Result.success(token)
                }
                val error = json.optString("error")
                if (error == "authorization_pending" || error == "slow_down") {
                    return@withContext Result.success(null)
                }
                Result.failure(IOException(json.optString("error_description", error.ifBlank { "OAuth failed" })))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCurrentUser(token: String): Result<GitHubUser> = withContext(Dispatchers.IO) {
        executeGet(token, "https://api.github.com/user").mapCatching { raw ->
            val obj = JSONObject(raw)
            GitHubUser(
                login = obj.getString("login"),
                name = obj.optString("name").ifBlank { obj.getString("login") },
                avatarUrl = obj.optString("avatar_url"),
                publicRepos = obj.optInt("public_repos", 0)
            )
        }
    }

    suspend fun listRepositories(token: String): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        executeGet(
            token,
            "https://api.github.com/user/repos?sort=updated&per_page=50&affiliation=owner,collaborator"
        ).mapCatching { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                GitHubRepo(
                    id = r.getLong("id"),
                    name = r.getString("name"),
                    fullName = r.getString("full_name"),
                    description = r.optString("description").takeIf { it != "null" }.orEmpty(),
                    isPrivate = r.optBoolean("private", false),
                    defaultBranch = r.optString("default_branch", "main"),
                    language = r.optString("language").takeIf { it != "null" }.orEmpty(),
                    stars = r.optInt("stargazers_count", 0),
                    updatedAt = r.optString("updated_at"),
                    htmlUrl = r.optString("html_url")
                )
            }
        }
    }

    suspend fun createRepository(
        token: String,
        name: String,
        description: String,
        isPrivate: Boolean
    ): Result<GitHubRepo> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("name", name.trim())
            put("description", description.trim())
            put("private", isPrivate)
            put("auto_init", true)
        }
        executePost(token, "https://api.github.com/user/repos", payload).mapCatching { raw ->
            val r = JSONObject(raw)
            GitHubRepo(
                id = r.getLong("id"),
                name = r.getString("name"),
                fullName = r.getString("full_name"),
                description = r.optString("description").takeIf { it != "null" }.orEmpty(),
                isPrivate = r.optBoolean("private", false),
                defaultBranch = r.optString("default_branch", "main"),
                language = r.optString("language").takeIf { it != "null" }.orEmpty(),
                stars = 0,
                updatedAt = r.optString("updated_at"),
                htmlUrl = r.optString("html_url")
            )
        }
    }

    suspend fun importRepositoryFiles(
        token: String,
        owner: String,
        repo: String,
        branch: String
    ): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        val treeResult = executeGet(
            token,
            "https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1"
        )
        treeResult.mapCatching { raw ->
            val treeObj = JSONObject(raw)
            val treeArr = treeObj.optJSONArray("tree") ?: JSONArray()
            val files = mutableListOf<Pair<String, String>>()
            val maxFilesToImport = 80

            for (i in 0 until treeArr.length()) {
                if (files.size >= maxFilesToImport) break
                val item = treeArr.getJSONObject(i)
                if (item.optString("type") != "blob") continue
                val path = item.optString("path")
                val size = item.optLong("size", 0L)
                if (size > 250_000L || !isEditableTextPath(path)) continue
                val sha = item.optString("sha")
                val blobRes = executeGet(token, "https://api.github.com/repos/$owner/$repo/git/blobs/$sha")
                val blobJson = blobRes.getOrNull()?.let { JSONObject(it) } ?: continue
                val encoding = blobJson.optString("encoding")
                val contentStr = if (encoding == "base64") {
                    val clean = blobJson.optString("content").replace("\n", "")
                    String(Base64.decode(clean, Base64.DEFAULT), Charsets.UTF_8)
                } else {
                    blobJson.optString("content")
                }
                files.add(path to contentStr)
            }
            files
        }
    }

    suspend fun pushProjectFiles(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        commitMessage: String,
        files: List<ProjectFileEntity>
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeFiles = files.filter { file ->
            !file.isFolder && !isSecretFilename(file.path)
        }
        if (safeFiles.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No pushable files in project."))
        }

        // Check if branch exists; if repo is empty, initialize with README first
        var refResult = executeGet(token, "https://api.github.com/repos/$owner/$repo/git/ref/heads/$branch")
        if (refResult.isFailure) {
            val bootstrapPayload = JSONObject().apply {
                put("message", "Initialize repository via Nethsara AI Studio")
                put("content", Base64.encodeToString("# $repo\n".toByteArray(), Base64.NO_WRAP))
                put("branch", branch)
            }
            val initRes = executePut(
                token,
                "https://api.github.com/repos/$owner/$repo/contents/README.md",
                bootstrapPayload
            )
            if (initRes.isFailure) {
                return@withContext Result.failure(
                    initRes.exceptionOrNull() ?: IOException("Could not initialize branch $branch.")
                )
            }
            refResult = executeGet(token, "https://api.github.com/repos/$owner/$repo/git/ref/heads/$branch")
        }

        return@withContext refResult.mapCatching { refRaw ->
            val refJson = JSONObject(refRaw)
            val latestCommitSha = refJson.getJSONObject("object").getString("sha")

            val commitRaw = executeGet(
                token,
                "https://api.github.com/repos/$owner/$repo/git/commits/$latestCommitSha"
            ).getOrThrow()
            val baseTreeSha = JSONObject(commitRaw).getJSONObject("tree").getString("sha")

            val treeEntries = JSONArray()
            for (file in safeFiles) {
                val blobPayload = JSONObject().apply {
                    put("content", file.content)
                    put("encoding", "utf-8")
                }
                val blobRaw = executePost(
                    token,
                    "https://api.github.com/repos/$owner/$repo/git/blobs",
                    blobPayload
                ).getOrThrow()
                val blobSha = JSONObject(blobRaw).getString("sha")

                treeEntries.put(JSONObject().apply {
                    put("path", file.path.trimStart('/'))
                    put("mode", "100644")
                    put("type", "blob")
                    put("sha", blobSha)
                })
            }

            val newTreePayload = JSONObject().apply {
                put("base_tree", baseTreeSha)
                put("tree", treeEntries)
            }
            val newTreeRaw = executePost(
                token,
                "https://api.github.com/repos/$owner/$repo/git/trees",
                newTreePayload
            ).getOrThrow()
            val newTreeSha = JSONObject(newTreeRaw).getString("sha")

            val newCommitPayload = JSONObject().apply {
                put("message", commitMessage.ifBlank { "Update from Nethsara AI Studio" })
                put("tree", newTreeSha)
                put("parents", JSONArray().apply { put(latestCommitSha) })
            }
            val newCommitRaw = executePost(
                token,
                "https://api.github.com/repos/$owner/$repo/git/commits",
                newCommitPayload
            ).getOrThrow()
            val newCommitSha = JSONObject(newCommitRaw).getString("sha")

            val updateRefPayload = JSONObject().apply {
                put("sha", newCommitSha)
                put("force", false)
            }
            executePatch(
                token,
                "https://api.github.com/repos/$owner/$repo/git/refs/heads/$branch",
                updateRefPayload
            ).getOrThrow()

            newCommitSha
        }
    }

    suspend fun listCommits(
        token: String,
        owner: String,
        repo: String,
        branch: String
    ): Result<List<GitHubCommit>> = withContext(Dispatchers.IO) {
        executeGet(
            token,
            "https://api.github.com/repos/$owner/$repo/commits?sha=$branch&per_page=20"
        ).mapCatching { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val commit = obj.getJSONObject("commit")
                val authorObj = commit.optJSONObject("author")
                GitHubCommit(
                    sha = obj.getString("sha").take(7),
                    message = commit.optString("message"),
                    author = authorObj?.optString("name").orEmpty(),
                    date = authorObj?.optString("date").orEmpty()
                )
            }
        }
    }

    suspend fun downloadRepoZip(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        outputStream: OutputStream
    ): Result<Unit> = withContext(Dispatchers.IO) {
        downloadRedirectSafe(token, "https://api.github.com/repos/$owner/$repo/zipball/$branch", outputStream)
    }

    suspend fun triggerWorkflowDispatch(
        token: String,
        owner: String,
        repo: String,
        workflowFileName: String = "android-apk.yml",
        ref: String = "main"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("ref", ref)
        val request = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/actions/workflows/$workflowFileName/dispatches")
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    val err = response.body?.string().orEmpty()
                    Result.failure(IOException("Workflow dispatch failed (${response.code}): $err"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listWorkflowRuns(
        token: String,
        owner: String,
        repo: String
    ): Result<List<GitHubWorkflowRun>> = withContext(Dispatchers.IO) {
        executeGet(
            token,
            "https://api.github.com/repos/$owner/$repo/actions/runs?per_page=10"
        ).mapCatching { raw ->
            val runs = JSONObject(raw).optJSONArray("workflow_runs") ?: JSONArray()
            (0 until runs.length()).map { i ->
                val r = runs.getJSONObject(i)
                GitHubWorkflowRun(
                    id = r.getLong("id"),
                    name = r.optString("name", "Android Build"),
                    status = r.optString("status", "unknown"),
                    conclusion = r.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                    htmlUrl = r.optString("html_url"),
                    createdAt = r.optString("created_at"),
                    headBranch = r.optString("head_branch", "main"),
                    event = r.optString("event", "")
                )
            }
        }
    }

    suspend fun getWorkflowRunJobs(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): Result<List<GitHubWorkflowJob>> = withContext(Dispatchers.IO) {
        executeGet(
            token,
            "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/jobs"
        ).mapCatching { raw ->
            val jobs = JSONObject(raw).optJSONArray("jobs") ?: JSONArray()
            (0 until jobs.length()).map { i ->
                val j = jobs.getJSONObject(i)
                val stepsArr = j.optJSONArray("steps") ?: JSONArray()
                val steps = (0 until stepsArr.length()).map { sIdx ->
                    val s = stepsArr.getJSONObject(sIdx)
                    GitHubWorkflowStep(
                        name = s.optString("name"),
                        status = s.optString("status"),
                        conclusion = s.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                        number = s.optInt("number", sIdx + 1)
                    )
                }
                GitHubWorkflowJob(
                    id = j.getLong("id"),
                    name = j.optString("name"),
                    status = j.optString("status"),
                    conclusion = j.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                    steps = steps
                )
            }
        }
    }

    suspend fun listRunArtifacts(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): Result<List<GitHubArtifact>> = withContext(Dispatchers.IO) {
        executeGet(
            token,
            "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/artifacts"
        ).mapCatching { raw ->
            val arr = JSONObject(raw).optJSONArray("artifacts") ?: JSONArray()
            (0 until arr.length()).map { i ->
                val a = arr.getJSONObject(i)
                GitHubArtifact(
                    id = a.getLong("id"),
                    name = a.optString("name"),
                    sizeInBytes = a.optLong("size_in_bytes", 0L),
                    downloadUrl = a.optString("archive_download_url"),
                    expired = a.optBoolean("expired", false)
                )
            }
        }
    }

    suspend fun downloadArtifactZip(
        token: String,
        downloadUrl: String,
        outputStream: OutputStream
    ): Result<Unit> = withContext(Dispatchers.IO) {
        downloadRedirectSafe(token, downloadUrl, outputStream)
    }

    private fun downloadRedirectSafe(
        token: String,
        url: String,
        outputStream: OutputStream
    ): Result<Unit> {
        val initialReq = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .get()
            .build()
        return try {
            noRedirectClient.newCall(initialReq).execute().use { resp ->
                if (resp.code in 300..399) {
                    val location = resp.header("Location")
                        ?: return Result.failure(IOException("Missing redirect location."))
                    val redirectReq = Request.Builder().url(location).get().build()
                    client.newCall(redirectReq).execute().use { finalResp ->
                        if (!finalResp.isSuccessful) {
                            return Result.failure(IOException("Download failed: HTTP ${finalResp.code}"))
                        }
                        finalResp.body?.byteStream()?.use { input ->
                            input.copyTo(outputStream)
                        } ?: return Result.failure(IOException("Empty download body."))
                        Result.success(Unit)
                    }
                } else if (resp.isSuccessful) {
                    resp.body?.byteStream()?.use { input ->
                        input.copyTo(outputStream)
                    } ?: return Result.failure(IOException("Empty download body."))
                    Result.success(Unit)
                } else {
                    Result.failure(IOException("GitHub download failed: HTTP ${resp.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(IOException("Download failed: ${e.localizedMessage}", e))
        }
    }

    private fun executeGet(token: String, url: String): Result<String> {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        return executeGitHubCall(request)
    }

    private fun executePost(token: String, url: String, payload: JSONObject): Result<String> {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        return executeGitHubCall(request)
    }

    private fun executePut(token: String, url: String, payload: JSONObject): Result<String> {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .put(payload.toString().toRequestBody(jsonMediaType))
            .build()
        return executeGitHubCall(request)
    }

    private fun executePatch(token: String, url: String, payload: JSONObject): Result<String> {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${token.trim()}")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .patch(payload.toString().toRequestBody(jsonMediaType))
            .build()
        return executeGitHubCall(request)
    }

    private fun executeGitHubCall(request: Request): Result<String> {
        return try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = try {
                        JSONObject(raw).optString("message", "HTTP ${response.code}")
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    return Result.failure(IOException("GitHub API error (${response.code}): $msg"))
                }
                Result.success(raw)
            }
        } catch (e: Exception) {
            Result.failure(IOException("GitHub network error: ${e.localizedMessage ?: "Unknown"}", e))
        }
    }

    private fun isSecretFilename(path: String): Boolean {
        val name = path.substringAfterLast('/').lowercase()
        return name == ".env" ||
            name.startsWith(".env.") && name != ".env.example" ||
            name == "local.properties" ||
            name.endsWith(".jks") ||
            name.endsWith(".keystore")
    }

    private fun isEditableTextPath(path: String): Boolean {
        val lower = path.lowercase()
        val blockedExt = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".ico", ".jar", ".apk", ".aab", ".so", ".ttf", ".otf", ".zip")
        if (blockedExt.any { lower.endsWith(it) }) return false
        return !isSecretFilename(path)
    }
}
