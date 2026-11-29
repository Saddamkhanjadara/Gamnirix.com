package com.example.flutterstudio.filemanager

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class FileNode(
    val name: String,
    val path: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

data class FileSearchMatch(
    val file: FileNode,
    val lineNumber: Int?,
    val linePreview: String?
)

class FileRepository {

    suspend fun listDirectory(projectRoot: File, directory: File): List<FileNode> =
        withContext(Dispatchers.IO) {
            if (!directory.exists() || !directory.isDirectory) return@withContext emptyList()
            val files = directory.listFiles() ?: return@withContext emptyList()
            files.map { file ->
                file.toNode(projectRoot)
            }.sortedWith(compareBy<FileNode> { !it.isDirectory }.thenBy { it.name.lowercase() })
        }

    suspend fun readFileText(file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || !file.isFile) throw IOException("File does not exist")
            if (file.length() > 2_000_000L) {
                throw IOException("File exceeds 2MB editor memory guard (${file.length()} bytes)")
            }
            file.readText(Charsets.UTF_8)
        }
    }

    suspend fun writeFileText(file: File, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
        }
    }

    suspend fun createFile(parentDir: File, fileName: String, initialContent: String = ""): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = fileName.trim()
                require(trimmed.isNotEmpty() && !trimmed.contains('/')) { "Invalid file name" }
                val target = File(parentDir, trimmed)
                if (target.exists()) throw IOException("A file or folder named '$trimmed' already exists")
                target.parentFile?.mkdirs()
                target.writeText(initialContent, Charsets.UTF_8)
                target
            }
        }

    suspend fun createFolder(parentDir: File, folderName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = folderName.trim()
                require(trimmed.isNotEmpty() && !trimmed.contains('/')) { "Invalid folder name" }
                val target = File(parentDir, trimmed)
                if (target.exists()) throw IOException("A file or folder named '$trimmed' already exists")
                if (!target.mkdirs()) throw IOException("Failed to create folder '$trimmed'")
                target
            }
        }

    suspend fun rename(target: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = newName.trim()
            require(trimmed.isNotEmpty() && !trimmed.contains('/')) { "Invalid name" }
            val dest = File(target.parentFile, trimmed)
            if (dest.exists()) throw IOException("Destination '$trimmed' already exists")
            if (!target.renameTo(dest)) throw IOException("Unable to rename '${target.name}'")
            dest
        }
    }

    suspend fun delete(target: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = if (target.isDirectory) target.deleteRecursively() else target.delete()
            if (!ok) throw IOException("Failed to delete '${target.name}'")
        }
    }

    suspend fun copyInto(source: File, destinationDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(destinationDir.isDirectory) { "Destination must be a folder" }
            var target = File(destinationDir, source.name)
            if (target.exists()) {
                val base = source.nameWithoutExtension
                val ext = source.extension
                var idx = 1
                while (target.exists()) {
                    val candidateName = if (source.isDirectory || ext.isEmpty()) {
                        "${source.name}_copy_$idx"
                    } else {
                        "${base}_copy_$idx.$ext"
                    }
                    target = File(destinationDir, candidateName)
                    idx++
                }
            }
            if (source.isDirectory) {
                if (!source.copyRecursively(target, overwrite = false)) {
                    throw IOException("Failed to copy folder")
                }
            } else {
                source.copyTo(target, overwrite = false)
            }
            target
        }
    }

    suspend fun searchFiles(projectRoot: File, query: String): List<FileSearchMatch> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty() || !projectRoot.exists()) return@withContext emptyList()
            val matches = mutableListOf<FileSearchMatch>()

            projectRoot.walkTopDown()
                .onEnter { dir ->
                    val name = dir.name
                    name != ".dart_tool" && name != "build" && name != ".git"
                }
                .filter { it.isFile }
                .forEach { file ->
                    val node = file.toNode(projectRoot)
                    if (file.name.contains(q, ignoreCase = true)) {
                        matches.add(FileSearchMatch(node, null, "Filename match"))
                    }
                    if (file.length() <= 250_000L && isTextEditableExtension(file.extension)) {
                        runCatching {
                            file.useLines { lines ->
                                lines.forEachIndexed { index, line ->
                                    if (line.contains(q, ignoreCase = true) && matches.size < 80) {
                                        matches.add(
                                            FileSearchMatch(
                                                file = node,
                                                lineNumber = index + 1,
                                                linePreview = line.trim().take(120)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (matches.size >= 80) return@withContext matches
                }
            matches
        }

    private fun File.toNode(root: File): FileNode {
        val rel = runCatching { relativeTo(root).path }.getOrDefault(name)
        return FileNode(
            name = name,
            path = absolutePath,
            relativePath = rel,
            isDirectory = isDirectory,
            sizeBytes = if (isFile) length() else 0L,
            lastModified = lastModified(),
            extension = extension.lowercase()
        )
    }

    companion object {
        private val SUPPORTED_TEXT_EXTENSIONS = setOf(
            "dart", "yaml", "yml", "json", "xml", "kt", "kts", "java", "gradle", "md", "txt", "properties", "plist", "sh"
        )

        fun isTextEditableExtension(ext: String): Boolean = ext.lowercase() in SUPPORTED_TEXT_EXTENSIONS
    }
}
