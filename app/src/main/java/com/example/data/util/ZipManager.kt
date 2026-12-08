package com.example.data.util

import com.example.data.local.ProjectFileEntity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipManager {

    private val excludedSecretFiles = setOf(".env", "local.properties", "secrets.properties")

    fun exportProjectToZip(
        files: List<ProjectFileEntity>,
        outputStream: OutputStream
    ) {
        ZipOutputStream(outputStream.buffered()).use { zos ->
            for (file in files) {
                val normalized = file.path.trimStart('/')
                if (normalized.isBlank() || isExcludedSecret(normalized)) continue
                if (file.isFolder) {
                    val folderPath = if (normalized.endsWith("/")) normalized else "$normalized/"
                    zos.putNextEntry(ZipEntry(folderPath))
                    zos.closeEntry()
                } else {
                    zos.putNextEntry(ZipEntry(normalized))
                    zos.write(file.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        }
    }

    fun importProjectFromZip(inputStream: InputStream): List<Pair<String, String>> {
        val imported = mutableListOf<Pair<String, String>>()
        ZipInputStream(inputStream.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val rawName = entry.name.replace("\\", "/").trimStart('/')
                if (!entry.isDirectory &&
                    rawName.isNotBlank() &&
                    !rawName.contains("..") &&
                    !isExcludedSecret(rawName) &&
                    isLikelyTextFile(rawName)
                ) {
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(4096)
                    var total = 0
                    var read = zis.read(chunk)
                    while (read != -1 && total < 512_000) {
                        buffer.write(chunk, 0, read)
                        total += read
                        read = zis.read(chunk)
                    }
                    val content = buffer.toString(Charsets.UTF_8.name())
                    imported.add(rawName to content)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return stripCommonRootFolderIfPresent(imported)
    }

    private fun stripCommonRootFolderIfPresent(items: List<Pair<String, String>>): List<Pair<String, String>> {
        if (items.isEmpty()) return items
        val firstSegments = items.map { it.first.substringBefore('/', "") }
        val first = firstSegments.first()
        val allShareRoot = first.isNotBlank() &&
            items.all { it.first.contains('/') && it.first.substringBefore('/') == first }
        return if (allShareRoot) {
            items.map { (path, content) -> path.substringAfter('/') to content }
        } else {
            items
        }
    }

    private fun isExcludedSecret(path: String): Boolean {
        val fileName = path.substringAfterLast('/').lowercase()
        return fileName in excludedSecretFiles ||
            (fileName.startsWith(".env.") && fileName != ".env.example") ||
            fileName.endsWith(".jks") ||
            fileName.endsWith(".keystore")
    }

    private fun isLikelyTextFile(path: String): Boolean {
        val lower = path.lowercase()
        val binaryExt = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".apk", ".aab", ".jar", ".class", ".dex", ".so", ".ttf", ".otf", ".zip")
        return binaryExt.none { lower.endsWith(it) }
    }
}
