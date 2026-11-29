package com.example.flutterstudio.build

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.flutterstudio.data.BuildRecordDao
import com.example.flutterstudio.data.BuildRecordEntity
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.terminal.ProcessExecutor
import com.example.flutterstudio.terminal.TerminalStreamType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

class BuildManager(
    private val context: Context,
    private val processExecutor: ProcessExecutor,
    private val buildRecordDao: BuildRecordDao
) {
    private val _state = MutableStateFlow(BuildSessionState())
    val state: StateFlow<BuildSessionState> = _state.asStateFlow()

    val recentBuildsFlow: Flow<List<BuildRecordEntity>> = buildRecordDao.observeRecentBuilds()

    suspend fun scanArtifacts(project: ProjectEntity?): List<BuildArtifact> = withContext(Dispatchers.IO) {
        if (project == null) {
            _state.value = _state.value.copy(artifacts = emptyList())
            return@withContext emptyList()
        }
        val projectDir = File(project.path)
        val searchDirs = listOf(
            File(projectDir, "build/app/outputs/flutter-apk"),
            File(projectDir, "build/app/outputs/apk"),
            File(projectDir, "build/app/outputs/bundle/release")
        )
        val found = mutableListOf<BuildArtifact>()
        searchDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown()
                    .filter { it.isFile && (it.extension == "apk" || it.extension == "aab") }
                    .forEach { file ->
                        val pkgInfo = if (file.extension == "apk") {
                            runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    context.packageManager.getPackageArchiveInfo(
                                        file.absolutePath,
                                        android.content.pm.PackageManager.PackageInfoFlags.of(0)
                                    )
                                } else {
                                    @Suppress("DEPRECATION")
                                    context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                                }
                            }.getOrNull()
                        } else null

                        found.add(
                            BuildArtifact(
                                fileName = file.name,
                                absolutePath = file.absolutePath,
                                sizeBytes = file.length(),
                                lastModified = file.lastModified(),
                                isBundle = file.extension == "aab",
                                packageId = pkgInfo?.packageName,
                                versionName = pkgInfo?.versionName
                            )
                        )
                    }
            }
        }
        val sorted = found.sortedByDescending { it.lastModified }
        _state.value = _state.value.copy(artifacts = sorted)
        sorted
    }

    suspend fun runBuild(
        project: ProjectEntity,
        target: BuildTarget,
        shellPath: String,
        customToolchainPrefix: String
    ): BuildRecordEntity = withContext(Dispatchers.IO) {
        val projectDir = File(project.path)
        processExecutor.setWorkingDirectory(projectDir)

        val logLines = mutableListOf<String>()
        val errorLines = mutableListOf<String>()

        _state.value = _state.value.copy(
            isBuilding = true,
            activeTarget = target,
            stageLabel = "Running ${target.command}...",
            logs = listOf("Workspace: ${projectDir.absolutePath}", "Executing: ${target.command}"),
            errors = emptyList(),
            exitCode = null
        )

        val startMs = System.currentTimeMillis()
        var exitCode = -1
        try {
            exitCode = processExecutor.executeBlocking(
                rawCommand = target.command,
                shellPath = shellPath,
                customToolchainPrefix = customToolchainPrefix
            ) { line, streamType ->
                logLines.add(line)
                if (streamType == TerminalStreamType.STDERR ||
                    line.contains("error:", ignoreCase = true) ||
                    line.contains("FAILURE:", ignoreCase = true) ||
                    line.contains("Permission denied", ignoreCase = true)
                ) {
                    errorLines.add(line)
                }
                _state.value = _state.value.copy(
                    logs = logLines.takeLast(400),
                    errors = errorLines.takeLast(80)
                )
            }
        } catch (ce: CancellationException) {
            val elapsed = System.currentTimeMillis() - startMs
            val cancelledRecord = BuildRecordEntity(
                projectId = project.id,
                projectName = project.name,
                buildType = target.name,
                status = "CANCELLED",
                outputPath = null,
                logSummary = "Cancelled by user",
                durationMs = elapsed,
                timestamp = System.currentTimeMillis()
            )
            buildRecordDao.insert(cancelledRecord)
            _state.value = _state.value.copy(isBuilding = false, stageLabel = "Build cancelled", exitCode = 130, durationMs = elapsed)
            throw ce
        }

        val elapsed = System.currentTimeMillis() - startMs
        val artifacts = scanArtifacts(project)
        val matchedArtifact = artifacts.firstOrNull {
            when (target) {
                BuildTarget.DEBUG_APK -> it.fileName.contains("debug") && !it.isBundle
                BuildTarget.RELEASE_APK -> it.fileName.contains("release") && !it.isBundle
                BuildTarget.APP_BUNDLE -> it.isBundle
            }
        }

        val status = when {
            exitCode == 0 && matchedArtifact != null -> "SUCCESS"
            exitCode == 126 || exitCode == 127 -> "ENVIRONMENT_BLOCKED"
            exitCode == 0 -> "COMPLETED_NO_ARTIFACT"
            else -> "FAILED"
        }

        val summary = when (status) {
            "SUCCESS" -> "Built ${matchedArtifact?.fileName} (${matchedArtifact?.sizeBytes ?: 0} bytes)"
            "ENVIRONMENT_BLOCKED" -> errorLines.firstOrNull() ?: "Blocked by Android host execution environment (exit $exitCode)"
            else -> errorLines.lastOrNull() ?: "Exited with code $exitCode"
        }

        val record = BuildRecordEntity(
            projectId = project.id,
            projectName = project.name,
            buildType = target.name,
            status = status,
            outputPath = matchedArtifact?.absolutePath,
            logSummary = summary.take(240),
            durationMs = elapsed,
            timestamp = System.currentTimeMillis()
        )
        buildRecordDao.insert(record)

        _state.value = _state.value.copy(
            isBuilding = false,
            stageLabel = when (status) {
                "SUCCESS" -> "Build succeeded (${elapsed}ms)"
                "ENVIRONMENT_BLOCKED" -> "Toolchain execution blocked on host (exit $exitCode)"
                else -> "Build failed (exit $exitCode)"
            },
            exitCode = exitCode,
            durationMs = elapsed,
            artifacts = artifacts
        )
        record
    }

    fun cancelBuild() {
        processExecutor.stopActiveProcess()
    }

    suspend fun exportArtifactToUri(artifact: BuildArtifact, destUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(artifact.absolutePath)
                if (!src.exists()) throw IOException("Artifact file missing: ${artifact.absolutePath}")
                var total = 0L
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    FileInputStream(src).use { input ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val len = input.read(buf)
                            if (len <= 0) break
                            out.write(buf, 0, len)
                            total += len
                        }
                    }
                } ?: throw IOException("Unable to open destination URI")
                total
            }
        }

    fun createShareIntent(artifact: BuildArtifact): Result<Intent> = runCatching {
        val file = File(artifact.absolutePath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = if (artifact.isBundle) "application/octet-stream" else "application/vnd.android.package-archive"
        Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createInstallIntent(artifact: BuildArtifact): Result<Intent> = runCatching {
        val file = File(artifact.absolutePath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
