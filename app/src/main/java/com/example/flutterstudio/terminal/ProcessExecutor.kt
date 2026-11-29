package com.example.flutterstudio.terminal

import com.example.flutterstudio.data.TerminalHistoryDao
import com.example.flutterstudio.data.TerminalHistoryEntity
import com.example.flutterstudio.sdk.SdkManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicLong

class ProcessExecutor(
    private val sdkManager: SdkManager,
    private val historyDao: TerminalHistoryDao,
    initialWorkingDir: File
) {
    private val lineIdCounter = AtomicLong(1L)

    private val _lines = MutableStateFlow<List<TerminalLine>>(
        listOf(
            TerminalLine(
                id = lineIdCounter.getAndIncrement(),
                text = "Flutter Studio Process Shell • Real OS ProcessBuilder",
                streamType = TerminalStreamType.SYSTEM
            ),
            TerminalLine(
                id = lineIdCounter.getAndIncrement(),
                text = "Type any shell command, 'studio env', 'studio doctor', or 'flutter ...' / 'dart ...'.",
                streamType = TerminalStreamType.SYSTEM
            )
        )
    )
    val lines: StateFlow<List<TerminalLine>> = _lines.asStateFlow()

    private val _sessionState = MutableStateFlow(
        ProcessSessionState(workingDirectory = initialWorkingDir.absolutePath)
    )
    val sessionState: StateFlow<ProcessSessionState> = _sessionState.asStateFlow()

    @Volatile
    private var currentProcess: Process? = null

    @Volatile
    private var currentJob: Job? = null

    private val sessionEnvOverrides = linkedMapOf<String, String>()

    fun setWorkingDirectory(dir: File) {
        if (dir.exists() && dir.isDirectory) {
            _sessionState.value = _sessionState.value.copy(workingDirectory = dir.absolutePath)
        }
    }

    fun clearOutput() {
        _lines.value = emptyList()
    }

    fun stopActiveProcess() {
        val proc = currentProcess
        if (proc != null) {
            appendLine("[SIGKILL] Terminating active process...", TerminalStreamType.WARNING)
            proc.destroy()
            if (proc.isAlive) {
                proc.destroyForcibly()
            }
        }
        currentJob?.cancel()
    }

    fun executeAsync(
        scope: CoroutineScope,
        rawCommand: String,
        shellPath: String = "/system/bin/sh",
        customToolchainPrefix: String = "",
        onComplete: ((Int) -> Unit)? = null
    ) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return
        if (_sessionState.value.isRunning) {
            appendLine("Another process is currently running. Stop it before starting a new command.", TerminalStreamType.WARNING)
            return
        }

        currentJob = scope.launch {
            val code = executeBlocking(trimmed, shellPath, customToolchainPrefix)
            onComplete?.invoke(code)
        }
    }

    suspend fun executeBlocking(
        rawCommand: String,
        shellPath: String = "/system/bin/sh",
        customToolchainPrefix: String = "",
        onOutputLine: ((String, TerminalStreamType) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val trimmed = rawCommand.trim()
        val workDir = File(_sessionState.value.workingDirectory).apply {
            if (!exists()) mkdirs()
        }

        appendLine("${workDir.name} $ $trimmed", TerminalStreamType.COMMAND, onOutputLine)
        val startMs = System.currentTimeMillis()
        _sessionState.value = _sessionState.value.copy(
            isRunning = true,
            activeCommand = trimmed,
            lastExitCode = null
        )

        var exitCode = -1
        try {
            val tokens = tokenizeCommand(trimmed)
            val head = tokens.firstOrNull() ?: ""

            when {
                trimmed == "clear" -> {
                    clearOutput()
                    exitCode = 0
                }
                head == "cd" -> {
                    val targetArg = tokens.getOrNull(1)
                    val nextDir = when {
                        targetArg.isNullOrBlank() -> workDir
                        targetArg.startsWith("/") -> File(targetArg)
                        else -> File(workDir, targetArg).canonicalFile
                    }
                    if (nextDir.exists() && nextDir.isDirectory) {
                        _sessionState.value = _sessionState.value.copy(workingDirectory = nextDir.absolutePath)
                        appendLine("Changed directory to ${nextDir.absolutePath}", TerminalStreamType.SYSTEM, onOutputLine)
                        exitCode = 0
                    } else {
                        appendLine("cd: no such directory: ${targetArg ?: ""}", TerminalStreamType.STDERR, onOutputLine)
                        exitCode = 1
                    }
                }
                head == "export" && tokens.size >= 2 && tokens[1].contains("=") -> {
                    val parts = tokens[1].split("=", limit = 2)
                    sessionEnvOverrides[parts[0]] = parts[1]
                    appendLine("Exported ${parts[0]}=${parts[1]}", TerminalStreamType.SYSTEM, onOutputLine)
                    exitCode = 0
                }
                trimmed == "studio env" -> {
                    val env = buildProcessEnvironment(customToolchainPrefix)
                    env.forEach { (k, v) ->
                        appendLine("$k=$v", TerminalStreamType.STDOUT, onOutputLine)
                    }
                    exitCode = 0
                }
                trimmed == "studio doctor" -> {
                    val snapshot = sdkManager.environmentSnapshot.value
                    snapshot.doctorChecks.forEach { check ->
                        val icon = when (check.status.name) {
                            "PASS" -> "[OK]"
                            "WARNING" -> "[!]"
                            else -> "[X]"
                        }
                        appendLine("$icon ${check.title}: ${check.summary}", TerminalStreamType.STDOUT, onOutputLine)
                        check.details.forEach { d ->
                            appendLine("    - $d", TerminalStreamType.SYSTEM, onOutputLine)
                        }
                    }
                    exitCode = 0
                }
                else -> {
                    exitCode = runNativeOsProcess(
                        command = trimmed,
                        tokens = tokens,
                        workDir = workDir,
                        shellPath = shellPath,
                        customToolchainPrefix = customToolchainPrefix,
                        onOutputLine = onOutputLine
                    )
                }
            }
        } catch (ce: CancellationException) {
            appendLine("Process cancelled by user.", TerminalStreamType.WARNING, onOutputLine)
            exitCode = 130
            throw ce
        } catch (t: Throwable) {
            appendLine("Execution error: ${t.message ?: t.javaClass.simpleName}", TerminalStreamType.STDERR, onOutputLine)
            exitCode = 1
        } finally {
            val elapsed = System.currentTimeMillis() - startMs
            currentProcess = null
            _sessionState.value = _sessionState.value.copy(
                isRunning = false,
                activeCommand = "",
                lastExitCode = exitCode,
                lastDurationMs = elapsed
            )
            runCatching {
                historyDao.insert(
                    TerminalHistoryEntity(
                        command = trimmed,
                        workingDir = workDir.absolutePath,
                        exitCode = exitCode,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
        exitCode
    }

    private suspend fun runNativeOsProcess(
        command: String,
        tokens: List<String>,
        workDir: File,
        shellPath: String,
        customToolchainPrefix: String,
        onOutputLine: ((String, TerminalStreamType) -> Unit)?
    ): Int = coroutineScope {
        val env = buildProcessEnvironment(customToolchainPrefix)
        val cmdName = tokens.firstOrNull().orEmpty()

        // If the command is flutter/dart, try resolving direct installed binary or custom toolchain runner first
        val resolvedCommandArgs: List<String> = if (cmdName == "flutter" || cmdName == "dart") {
            val resolvedBinary = resolveFlutterOrDartBinary(cmdName, env, customToolchainPrefix)
            if (resolvedBinary != null) {
                val prootBin = findProotRunner(customToolchainPrefix)
                if (prootBin != null && customToolchainPrefix.isNotBlank()) {
                    listOf(prootBin, "-b", "/dev", "-b", "/proc", "-r", customToolchainPrefix, resolvedBinary) + tokens.drop(1)
                } else {
                    listOf(resolvedBinary) + tokens.drop(1)
                }
            } else {
                listOf(shellPath, "-c", command)
            }
        } else {
            listOf(shellPath, "-c", command)
        }

        val pb = ProcessBuilder(resolvedCommandArgs).apply {
            directory(workDir)
            environment().putAll(env)
        }

        try {
            val process = pb.start()
            currentProcess = process

            val stdoutJob = async(Dispatchers.IO) {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        appendLine(line, TerminalStreamType.STDOUT, onOutputLine)
                        line = reader.readLine()
                    }
                }
            }
            val stderrJob = async(Dispatchers.IO) {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        appendLine(line, TerminalStreamType.STDERR, onOutputLine)
                        line = reader.readLine()
                    }
                }
            }

            stdoutJob.await()
            stderrJob.await()
            val code = process.waitFor()
            if (code != 0 && (cmdName == "flutter" || cmdName == "dart")) {
                appendLine(
                    "Process exited with code $code. If running a desktop/glibc binary on Android 10+, verify a compatible ARM64 PRoot/Termux toolchain prefix in Settings.",
                    TerminalStreamType.WARNING,
                    onOutputLine
                )
            }
            code
        } catch (ioe: IOException) {
            appendLine("OS ProcessBuilder failed: ${ioe.message}", TerminalStreamType.STDERR, onOutputLine)
            if (cmdName == "flutter" || cmdName == "dart") {
                val sdkHint = env["FLUTTER_ROOT"] ?: "(no SDK)"
                appendLine(
                    "Technical Diagnostic: Android API ${android.os.Build.VERSION.SDK_INT} (${android.os.Build.SUPPORTED_ABIS.joinToString()}) cannot directly exec() binaries inside app_data_file ($sdkHint) without an Android-compatible Bionic binary or PRoot/Termux Linux rootfs configured in Settings -> Custom Toolchain Prefix.",
                    TerminalStreamType.WARNING,
                    onOutputLine
                )
            }
            126
        }
    }

    private fun resolveFlutterOrDartBinary(
        toolName: String,
        env: Map<String, String>,
        customToolchainPrefix: String
    ): String? {
        if (customToolchainPrefix.isNotBlank()) {
            val customTool = File(customToolchainPrefix, "bin/$toolName")
            if (customTool.exists()) return customTool.absolutePath
            val usrBinTool = File(customToolchainPrefix, "usr/bin/$toolName")
            if (usrBinTool.exists()) return usrBinTool.absolutePath
        }
        val flutterRoot = env["FLUTTER_ROOT"]
        if (toolName == "flutter" && !flutterRoot.isNullOrBlank() && flutterRoot != "(not installed)") {
            val f = File(flutterRoot, "bin/flutter")
            if (f.exists()) return f.absolutePath
        }
        val dartSdk = env["DART_SDK"]
        if (toolName == "dart" && !dartSdk.isNullOrBlank() && dartSdk != "(not installed)") {
            val d = File(dartSdk, "bin/dart")
            if (d.exists()) return d.absolutePath
        }
        val termuxBin = File("/data/data/com.termux/files/usr/bin/$toolName")
        if (termuxBin.exists()) return termuxBin.absolutePath
        return null
    }

    private fun findProotRunner(customToolchainPrefix: String): String? {
        val candidates = listOf(
            File(customToolchainPrefix, "bin/proot"),
            File("/data/data/com.termux/files/usr/bin/proot")
        )
        return candidates.firstOrNull { it.exists() && it.canExecute() }?.absolutePath
    }

    private fun buildProcessEnvironment(customToolchainPrefix: String): Map<String, String> {
        val base = sdkManager.environmentSnapshot.value.envVariables.toMutableMap()
        if (customToolchainPrefix.isNotBlank()) {
            val existingPath = base["PATH"] ?: "/system/bin"
            base["PATH"] = "${customToolchainPrefix.trimEnd('/')}/bin:${customToolchainPrefix.trimEnd('/')}/usr/bin:$existingPath"
        }
        base.putAll(sessionEnvOverrides)
        return base
    }

    private fun appendLine(
        text: String,
        streamType: TerminalStreamType,
        callback: ((String, TerminalStreamType) -> Unit)? = null
    ) {
        callback?.invoke(text, streamType)
        val newLine = TerminalLine(
            id = lineIdCounter.getAndIncrement(),
            text = text,
            streamType = streamType
        )
        val current = _lines.value
        val trimmedList = if (current.size > 1200) current.takeLast(900) else current
        _lines.value = trimmedList + newLine
    }

    private fun tokenizeCommand(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        for (ch in input) {
            when {
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch.isWhitespace() && !inSingle && !inDouble -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
