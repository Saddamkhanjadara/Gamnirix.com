package com.example.flutterstudio.terminal

enum class TerminalStreamType {
    COMMAND,
    STDOUT,
    STDERR,
    SYSTEM,
    WARNING
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val streamType: TerminalStreamType,
    val timestamp: Long = System.currentTimeMillis()
)

data class ProcessSessionState(
    val isRunning: Boolean = false,
    val activeCommand: String = "",
    val workingDirectory: String = "",
    val lastExitCode: Int? = null,
    val lastDurationMs: Long = 0L
)
