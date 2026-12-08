package com.example.data.network

import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GeneratedFileSpec(
    val path: String,
    val content: String
)

data class GeneratedProjectResult(
    val projectName: String,
    val description: String,
    val summary: String,
    val files: List<GeneratedFileSpec>
)

data class CodeFixResult(
    val explanation: String,
    val rootCause: String,
    val fixedCode: String,
    val summary: String
)

class GeminiApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Gemini API key is empty."))
        }
        val body = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", "Reply with OK if you can receive requests.")
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("maxOutputTokens", 32)
            })
        }
        executeRequest(apiKey, model, body).map { text ->
            "Connected to $model: ${text.trim().take(60)}"
        }
    }

    suspend fun generateProject(
        apiKey: String,
        model: String,
        prompt: String,
        targetType: ProjectType
    ): Result<GeneratedProjectResult> = withContext(Dispatchers.IO) {
        val stackGuidance = when (targetType) {
            ProjectType.WEB -> "Generate a complete, responsive, working HTML/CSS/JavaScript web application with index.html as the entry point. Ensure styles.css and app.js are properly linked using relative paths and work offline in a sandboxed WebView without external CDN dependencies unless optional."
            ProjectType.ANDROID -> "Generate a complete Android Kotlin + Jetpack Compose Gradle project with settings.gradle.kts, build.gradle.kts, gradle.properties, app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/res/values/strings.xml, MainActivity.kt, and .github/workflows/android-apk.yml."
            ProjectType.FULLSTACK -> "Generate a complete multi-file project including frontend HTML/CSS/JS files, configuration JSON/README, and clean modular structure."
        }

        val systemInstruction = """
            You are Nethsara AI Studio's senior software architect.
            Generate a complete, working multi-file software project based on the user's request.
            $stackGuidance
            Never hardcode API keys or secrets. Output complete file contents — never use placeholders like '// TODO implement rest'.
            Return valid JSON strictly matching the schema.
        """.trimIndent()

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("projectName", JSONObject().put("type", "STRING"))
                put("description", JSONObject().put("type", "STRING"))
                put("summary", JSONObject().put("type", "STRING"))
                put("files", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("path", JSONObject().put("type", "STRING"))
                            put("content", JSONObject().put("type", "STRING"))
                        })
                        put("required", JSONArray().apply { put("path"); put("content") })
                    })
                })
            })
            put("required", JSONArray().apply {
                put("projectName"); put("description"); put("summary"); put("files")
            })
        }

        val requestJson = buildStructuredPayload(
            systemPrompt = systemInstruction,
            userPrompt = "Build this application: $prompt",
            responseSchema = schema,
            maxOutputTokens = 8192
        )

        executeRequest(apiKey, model, requestJson).mapCatching { rawText ->
            val obj = parseJsonObjectSafe(rawText)
            val filesArr = obj.getJSONArray("files")
            val files = (0 until filesArr.length()).mapNotNull { idx ->
                val f = filesArr.getJSONObject(idx)
                val path = normalizeGeneratedPath(f.optString("path"))
                val content = f.optString("content")
                if (path.isNotBlank()) GeneratedFileSpec(path, content) else null
            }
            if (files.isEmpty()) error("Gemini returned zero project files.")
            GeneratedProjectResult(
                projectName = obj.optString("projectName", "AI Generated App").ifBlank { "AI Generated App" },
                description = obj.optString("description", prompt.take(120)),
                summary = obj.optString("summary", "Project generated successfully."),
                files = files
            )
        }
    }

    suspend fun modifyProject(
        apiKey: String,
        model: String,
        prompt: String,
        existingFiles: List<ProjectFileEntity>
    ): Result<GeneratedProjectResult> = withContext(Dispatchers.IO) {
        val fileContextBuilder = StringBuilder()
        var charBudget = 24_000
        for (file in existingFiles.filter { !it.isFolder }) {
            val entry = "=== FILE: ${file.path} ===\n${file.content}\n\n"
            if (charBudget - entry.length > 0) {
                fileContextBuilder.append(entry)
                charBudget -= entry.length
            } else {
                fileContextBuilder.append("=== FILE: ${file.path} (path listed only due to context size) ===\n")
            }
        }

        val systemInstruction = """
            You are Nethsara AI Studio's senior software architect.
            Modify the existing project according to the user's request.
            CRITICAL RULE: Only include files in `files` that need to be CREATED or UPDATED.
            Unrelated existing files will be preserved automatically — do NOT delete or break unrelated functionality.
            Return complete contents for every file you include.
        """.trimIndent()

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("projectName", JSONObject().put("type", "STRING"))
                put("description", JSONObject().put("type", "STRING"))
                put("summary", JSONObject().put("type", "STRING"))
                put("files", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("path", JSONObject().put("type", "STRING"))
                            put("content", JSONObject().put("type", "STRING"))
                        })
                        put("required", JSONArray().apply { put("path"); put("content") })
                    })
                })
            })
            put("required", JSONArray().apply {
                put("projectName"); put("description"); put("summary"); put("files")
            })
        }

        val userPrompt = """
            Existing Project Files:
            $fileContextBuilder

            Modification Request:
            $prompt
        """.trimIndent()

        val requestJson = buildStructuredPayload(systemInstruction, userPrompt, schema, 8192)
        executeRequest(apiKey, model, requestJson).mapCatching { rawText ->
            val obj = parseJsonObjectSafe(rawText)
            val filesArr = obj.getJSONArray("files")
            val files = (0 until filesArr.length()).mapNotNull { idx ->
                val f = filesArr.getJSONObject(idx)
                val path = normalizeGeneratedPath(f.optString("path"))
                val content = f.optString("content")
                if (path.isNotBlank()) GeneratedFileSpec(path, content) else null
            }
            GeneratedProjectResult(
                projectName = obj.optString("projectName", "Updated Project"),
                description = obj.optString("description", ""),
                summary = obj.optString("summary", "Updated ${files.size} file(s)."),
                files = files
            )
        }
    }

    suspend fun regenerateSingleFile(
        apiKey: String,
        model: String,
        targetPath: String,
        instruction: String,
        existingFiles: List<ProjectFileEntity>
    ): Result<GeneratedFileSpec> = withContext(Dispatchers.IO) {
        val fileList = existingFiles.filter { !it.isFolder }.joinToString("\n") { "- ${it.path}" }
        val currentContent = existingFiles.firstOrNull { it.path == targetPath }?.content.orEmpty()

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("path", JSONObject().put("type", "STRING"))
                put("content", JSONObject().put("type", "STRING"))
            })
            put("required", JSONArray().apply { put("path"); put("content") })
        }

        val systemInstruction = "Regenerate the complete source code for the requested file only, preserving compatibility with the rest of the project."
        val userPrompt = """
            Project file tree:
            $fileList

            Target file to regenerate: $targetPath
            Current file content:
            $currentContent

            Instruction: $instruction
        """.trimIndent()

        val requestJson = buildStructuredPayload(systemInstruction, userPrompt, schema, 8192)
        executeRequest(apiKey, model, requestJson).mapCatching { rawText ->
            val obj = parseJsonObjectSafe(rawText)
            GeneratedFileSpec(
                path = targetPath,
                content = obj.getString("content")
            )
        }
    }

    suspend fun analyzeAndFixCode(
        apiKey: String,
        model: String,
        filePath: String,
        code: String,
        errorOrGoal: String
    ): Result<CodeFixResult> = withContext(Dispatchers.IO) {
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("explanation", JSONObject().put("type", "STRING"))
                put("rootCause", JSONObject().put("type", "STRING"))
                put("fixedCode", JSONObject().put("type", "STRING"))
                put("summary", JSONObject().put("type", "STRING"))
            })
            put("required", JSONArray().apply {
                put("explanation"); put("rootCause"); put("fixedCode"); put("summary")
            })
        }

        val systemInstruction = """
            You are Nethsara AI Studio's expert debugging assistant.
            Analyze the provided file and issue/goal, explain the root cause clearly, and return the complete fixed file content while preserving unrelated working code.
        """.trimIndent()

        val userPrompt = """
            File Path: $filePath
            Error / Debugging Goal: $errorOrGoal

            Source Code:
            $code
        """.trimIndent()

        val requestJson = buildStructuredPayload(systemInstruction, userPrompt, schema, 8192)
        executeRequest(apiKey, model, requestJson).mapCatching { rawText ->
            val obj = parseJsonObjectSafe(rawText)
            CodeFixResult(
                explanation = obj.optString("explanation", "Analysis complete."),
                rootCause = obj.optString("rootCause", "See suggested fix below."),
                fixedCode = obj.getString("fixedCode"),
                summary = obj.optString("summary", "Applied targeted fix.")
            )
        }
    }

    private fun buildStructuredPayload(
        systemPrompt: String,
        userPrompt: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int
    ): JSONObject {
        return JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", systemPrompt))
                })
            })
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", userPrompt))
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.3)
                put("maxOutputTokens", maxOutputTokens)
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchema)
            })
        }
    }

    private fun executeRequest(apiKey: String, model: String, payload: JSONObject): Result<String> {
        if (apiKey.isBlank()) {
            return Result.failure(
                IllegalStateException("No Gemini API key configured. Open Settings to add your API key.")
            )
        }
        val sanitizedModel = model.trim().removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$sanitizedModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMsg = try {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                            ?: "HTTP ${response.code}"
                    } catch (_: Exception) {
                        "HTTP ${response.code}: ${rawBody.take(200)}"
                    }
                    return Result.failure(IOException("Gemini API error: $errorMsg"))
                }
                val root = JSONObject(rawBody)
                val candidates = root.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return Result.failure(IOException("Gemini returned no candidates."))
                }
                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                val text = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.getJSONObject(i).optString("text"))
                        }
                    }
                }
                if (text.isBlank()) {
                    Result.failure(IOException("Gemini returned an empty response."))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Result.failure(IOException("Network request failed: ${e.localizedMessage ?: "Unknown error"}", e))
        }
    }

    private fun parseJsonObjectSafe(raw: String): JSONObject {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return JSONObject(trimmed)
    }

    private fun normalizeGeneratedPath(path: String): String {
        val cleaned = path.trim()
            .replace("\\", "/")
            .trimStart('/')
        if (cleaned.contains("..") || cleaned == ".env" || cleaned.endsWith("/.env")) {
            return ""
        }
        return cleaned
    }
}
