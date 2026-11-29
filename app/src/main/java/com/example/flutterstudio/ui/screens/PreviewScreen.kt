package com.example.flutterstudio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.preview.PreviewState
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning

@Composable
fun PreviewScreen(
    activeProject: ProjectEntity?,
    previewState: PreviewState,
    onVmUrlChange: (String) -> Unit,
    onAdbHostChange: (String) -> Unit,
    onConnectVm: (String) -> Unit,
    onDisconnectVm: () -> Unit,
    onHotReload: () -> Unit,
    onHotRestart: () -> Unit,
    onCheckAdbDevices: () -> Unit,
    onConnectAdbWireless: (String) -> Unit,
    onClearLogs: () -> Unit,
    onRefreshWidgetTree: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Live App Preview & VM Service",
                icon = Icons.Filled.Devices,
                trailing = {
                    StatusPill(
                        label = if (previewState.isConnected) "VM CONNECTED" else "OFFLINE",
                        color = if (previewState.isConnected) StudioSuccess else StudioWarning
                    )
                }
            )
        }

        // Honest technical note + Dart VM Service Connection
        item {
            StudioCard(accentColor = StudioSecondary) {
                Text("Dart VM Service & Hot Reload", style = MaterialTheme.typography.titleSmall, color = StudioSecondary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Connects over WebSocket to a live Flutter debug session running on this device, an Android emulator, or a wireless ADB target.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = previewState.vmServiceUrl,
                    onValueChange = onVmUrlChange,
                    label = { Text("Dart VM Service WebSocket URL") },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = previewState.connectionStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (previewState.isConnected) StudioSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (previewState.isConnected) {
                        OutlinedButton(onClick = onDisconnectVm) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect")
                        }
                    } else {
                        Button(
                            onClick = { onConnectVm(previewState.vmServiceUrl) },
                            modifier = Modifier.testTag("connect_vm_button")
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Connect VM")
                        }
                    }
                    Button(
                        onClick = onHotReload,
                        enabled = previewState.isConnected,
                        modifier = Modifier.testTag("hot_reload_button")
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hot Reload")
                    }
                    OutlinedButton(
                        onClick = onHotRestart,
                        enabled = previewState.isConnected
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restart")
                    }
                }
            }
        }

        // ADB / Wireless Device Bridge
        item {
            StudioCard {
                Text("ADB & Physical Device Deployment", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = previewState.adbTargetHost,
                        onValueChange = onAdbHostChange,
                        label = { Text("ADB Host:Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { onConnectAdbWireless(previewState.adbTargetHost) }) {
                        Text("Connect")
                    }
                    OutlinedButton(onClick = onCheckAdbDevices) {
                        Text("Devices")
                    }
                }
            }
        }

        // Debug Console
        item {
            SectionHeader(
                title = "Debug Console",
                trailing = {
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Filled.ClearAll, contentDescription = "Clear debug console")
                    }
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF06080C))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (previewState.debugLogs.isEmpty()) {
                    Text(
                        text = "No VM Service or ADB debug events yet.",
                        style = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = Color(0xFF64748B))
                    )
                } else {
                    previewState.debugLogs.takeLast(50).forEach { line ->
                        Text(
                            text = line,
                            style = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = Color(0xFFE2E8F0))
                        )
                    }
                }
            }
        }

        // Static Dart Widget Tree Inspector (real AST parse from lib/main.dart)
        item {
            SectionHeader(
                title = "Widget Tree Inspector (lib/main.dart)",
                icon = Icons.Filled.AccountTree,
                trailing = {
                    IconButton(onClick = onRefreshWidgetTree) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh widget tree")
                    }
                }
            )
            StudioCard(accentColor = StudioPrimary) {
                if (activeProject == null || previewState.widgetTree.isEmpty()) {
                    Text(
                        text = "Open a Flutter project with lib/main.dart to inspect its static Widget hierarchy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Parsed from ${activeProject.name}/lib/main.dart (${previewState.widgetTree.size} widget nodes)",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    previewState.widgetTree.forEach { node ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (node.depth * 14).dp, top = 3.dp, bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "└─ ${node.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "L${node.lineNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
