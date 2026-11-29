package com.example.flutterstudio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flutterstudio.data.StudioSettings
import com.example.flutterstudio.data.TerminalHistoryEntity
import com.example.flutterstudio.terminal.ProcessSessionState
import com.example.flutterstudio.terminal.TerminalLine
import com.example.flutterstudio.terminal.TerminalStreamType
import com.example.flutterstudio.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning
import java.io.File

@Composable
fun TerminalScreen(
    lines: List<TerminalLine>,
    sessionState: ProcessSessionState,
    history: List<TerminalHistoryEntity>,
    settings: StudioSettings,
    onExecuteCommand: (String) -> Unit,
    onStopProcess: () -> Unit,
    onClearOutput: () -> Unit
) {
    var commandInput by remember { mutableStateOf("") }
    var showHistoryMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val quickCommands = remember {
        listOf(
            "flutter doctor",
            "flutter --version",
            "dart --version",
            "flutter pub get",
            "flutter analyze",
            "flutter clean",
            "flutter build apk",
            "flutter build appbundle",
            "studio doctor",
            "studio env",
            "ls -la"
        )
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Terminal, contentDescription = null, tint = StudioSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Integrated Terminal", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = File(sessionState.workingDirectory.ifBlank { "/" }).name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                sessionState.lastExitCode?.let { code ->
                    StatusPill(
                        label = "exit $code (${sessionState.lastDurationMs}ms)",
                        color = if (code == 0) StudioSuccess else StudioError
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (sessionState.isRunning) {
                    Button(
                        onClick = onStopProcess,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioError),
                        modifier = Modifier.testTag("terminal_stop_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop process", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else {
                    IconButton(onClick = { showHistoryMenu = true }) {
                        Icon(Icons.Filled.History, contentDescription = "Command History")
                    }
                    IconButton(onClick = onClearOutput) {
                        Icon(Icons.Filled.ClearAll, contentDescription = "Clear Terminal")
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showHistoryMenu,
            onDismissRequest = { showHistoryMenu = false }
        ) {
            if (history.isEmpty()) {
                DropdownMenuItem(text = { Text("No history yet") }, onClick = { showHistoryMenu = false })
            } else {
                history.distinctBy { it.command }.take(12).forEach { entry ->
                    DropdownMenuItem(
                        text = { Text(entry.command, fontFamily = JetBrainsMonoFamily) },
                        onClick = {
                            commandInput = entry.command
                            showHistoryMenu = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick command chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickCommands) { cmd ->
                AssistChip(
                    onClick = { onExecuteCommand(cmd) },
                    label = { Text(cmd, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Console Output Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF06080C))
                .padding(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(lines, key = { it.id }) { line ->
                val color = when (line.streamType) {
                    TerminalStreamType.COMMAND -> StudioSecondary
                    TerminalStreamType.STDERR -> StudioError
                    TerminalStreamType.WARNING -> StudioWarning
                    TerminalStreamType.SYSTEM -> Color(0xFF94A3B8)
                    TerminalStreamType.STDOUT -> Color(0xFFE2E8F0)
                }
                Text(
                    text = line.text,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = settings.terminalFontSizeSp.sp,
                        lineHeight = (settings.terminalFontSizeSp + 5).sp,
                        color = color
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Command Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Enter command (e.g. flutter doctor, ls, studio env)") },
                singleLine = true,
                textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 13.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (commandInput.isNotBlank()) {
                            onExecuteCommand(commandInput)
                            commandInput = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_command_input")
            )
            Button(
                onClick = {
                    if (commandInput.isNotBlank()) {
                        onExecuteCommand(commandInput)
                        commandInput = ""
                    }
                },
                enabled = !sessionState.isRunning && commandInput.isNotBlank(),
                modifier = Modifier.testTag("terminal_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run command")
            }
        }
    }
}
