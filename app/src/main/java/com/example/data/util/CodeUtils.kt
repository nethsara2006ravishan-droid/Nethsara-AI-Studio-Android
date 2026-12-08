package com.example.data.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.StudioExtendedColors
import org.json.JSONArray
import org.json.JSONObject

enum class DiffType { EQUAL, ADDED, REMOVED }

data class DiffLine(
    val type: DiffType,
    val text: String,
    val lineNumber: Int?
)

object CodeUtils {

    private val codeKeywords = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var", "return",
        "if", "else", "when", "for", "while", "do", "try", "catch", "finally", "throw",
        "override", "private", "public", "internal", "protected", "suspend", "data", "sealed",
        "const", "function", "let", "async", "await", "export", "default", "true", "false", "null"
    )

    private val keywordRegex = Regex("\\b(" + codeKeywords.joinToString("|") + ")\\b")
    private val stringRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
    private val numberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")
    private val lineCommentRegex = Regex("//.*$", RegexOption.MULTILINE)
    private val xmlTagRegex = Regex("</?[a-zA-Z0-9_-]+|/?\\s*>")

    fun highlightCode(
        code: String,
        filePath: String,
        colors: StudioExtendedColors,
        defaultTextColor: Color
    ): AnnotatedString {
        if (code.length > 25_000) {
            return AnnotatedString(code)
        }
        val lower = filePath.lowercase()
        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = defaultTextColor), 0, code.length)

            if (lower.endsWith(".html") || lower.endsWith(".xml")) {
                xmlTagRegex.findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = colors.tag, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
                }
            } else {
                keywordRegex.findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
                }
                numberRegex.findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = colors.numberLiteral), m.range.first, m.range.last + 1)
                }
            }

            stringRegex.findAll(code).forEach { m ->
                addStyle(SpanStyle(color = colors.stringLiteral), m.range.first, m.range.last + 1)
            }

            if (!lower.endsWith(".html") && !lower.endsWith(".xml")) {
                lineCommentRegex.findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = colors.comment), m.range.first, m.range.last + 1)
                }
            }
        }
    }

    fun formatCode(code: String, filePath: String, tabSize: Int): String {
        val lower = filePath.lowercase()
        if (lower.endsWith(".json")) {
            return try {
                val trimmed = code.trim()
                if (trimmed.startsWith("{")) JSONObject(trimmed).toString(tabSize)
                else if (trimmed.startsWith("[")) JSONArray(trimmed).toString(tabSize)
                else code
            } catch (_: Exception) {
                code
            }
        }

        // Clean brace-based indentation formatter for Kotlin, JS, CSS, Gradle
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        var depth = 0
        val out = StringBuilder()
        val lines = code.replace("\r\n", "\n").split("\n")
        for ((index, rawLine) in lines.withIndex()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            if (trimmed.isNotEmpty()) {
                out.append(indentUnit.repeat(depth)).append(trimmed)
            }
            if (index < lines.lastIndex) out.append('\n')
            val opens = trimmed.count { it == '{' }
            val closes = trimmed.count { it == '}' }
            val startsWithClose = trimmed.startsWith("}")
            val netDelta = opens - closes + if (startsWithClose) 1 else 0
            depth = (depth + netDelta).coerceAtLeast(0)
        }
        return out.toString()
    }

    fun computeLineDiff(before: String, after: String): List<DiffLine> {
        val a = before.replace("\r\n", "\n").split("\n")
        val b = after.replace("\r\n", "\n").split("\n")
        val n = a.size
        val m = b.size

        // Guard against huge files in LCS table
        if (n * m > 120_000) {
            return a.mapIndexed { idx, line -> DiffLine(DiffType.REMOVED, line, idx + 1) } +
                b.mapIndexed { idx, line -> DiffLine(DiffType.ADDED, line, idx + 1) }
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val result = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    result.add(DiffLine(DiffType.EQUAL, a[i], j + 1))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    result.add(DiffLine(DiffType.REMOVED, a[i], i + 1))
                    i++
                }
                else -> {
                    result.add(DiffLine(DiffType.ADDED, b[j], j + 1))
                    j++
                }
            }
        }
        while (i < n) {
            result.add(DiffLine(DiffType.REMOVED, a[i], i + 1))
            i++
        }
        while (j < m) {
            result.add(DiffLine(DiffType.ADDED, b[j], j + 1))
            j++
        }
        return result
    }
}
