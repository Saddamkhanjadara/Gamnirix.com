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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flutterstudio.data.EditorFontOption
import com.example.flutterstudio.data.StudioSettings
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StudioCard

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    onUpdateSettings: ((StudioSettings) -> StudioSettings) -> Unit,
    onSelectFontOption: (EditorFontOption) -> Unit,
    onClearCaches: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(title = "IDE Settings", icon = Icons.Filled.Palette)
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark AMOLED Theme", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Optimized #0B0D12 OLED dark mode or bright light mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.isDarkTheme,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(isDarkTheme = checked) } },
                        modifier = Modifier.testTag("settings_dark_theme_switch")
                    )
                }
            }
        }

        // Code Editor Settings
        item {
            SectionHeader(title = "Code Editor", icon = Icons.Filled.Code)
            StudioCard {
                Text("Editor Font Size: ${settings.editorFontSizeSp}sp", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = settings.editorFontSizeSp.toFloat(),
                    onValueChange = { value ->
                        onUpdateSettings { it.copy(editorFontSizeSp = value.toInt()) }
                    },
                    valueRange = 10f..22f
                )

                Spacer(Modifier.height(8.dp))
                Text("Editor Font Family", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorFontOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.editorFontFamily == option,
                            onClick = { onSelectFontOption(option) },
                            label = { Text(option.displayName) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Tab Size", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 4).forEach { size ->
                        FilterChip(
                            selected = settings.tabSize == size,
                            onClick = { onUpdateSettings { it.copy(tabSize = size) } },
                            label = { Text("$size spaces") }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Save Files", style = MaterialTheme.typography.titleSmall)
                        Text("Automatically writes modified tabs after 1.4s idle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.autoSaveEnabled,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(autoSaveEnabled = checked) } }
                    )
                }
            }
        }

        // Terminal & Toolchain
        item {
            SectionHeader(title = "Terminal & Android Toolchain", icon = Icons.Filled.Terminal)
            StudioCard {
                Text("Terminal Font Size: ${settings.terminalFontSizeSp}sp", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = settings.terminalFontSizeSp.toFloat(),
                    onValueChange = { value -> onUpdateSettings { it.copy(terminalFontSizeSp = value.toInt()) } },
                    valueRange = 10f..20f
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.terminalShellPath,
                    onValueChange = { v -> onUpdateSettings { it.copy(terminalShellPath = v) } },
                    label = { Text("Shell Binary Path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.customToolchainPrefix,
                    onValueChange = { v -> onUpdateSettings { it.copy(customToolchainPrefix = v) } },
                    label = { Text("PRoot / Termux ARM64 Sysroot Prefix (optional)") },
                    placeholder = { Text("/data/data/com.termux/files/usr") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Directories
        item {
            SectionHeader(title = "SDK & Build Directories", icon = Icons.Filled.Folder)
            StudioCard {
                OutlinedTextField(
                    value = settings.sdkDirectory,
                    onValueChange = { v -> onUpdateSettings { it.copy(sdkDirectory = v) } },
                    label = { Text("SDK Directory") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.projectsDirectory,
                    onValueChange = { v -> onUpdateSettings { it.copy(projectsDirectory = v) } },
                    label = { Text("Projects Directory") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.buildOutputSubdir,
                    onValueChange = { v -> onUpdateSettings { it.copy(buildOutputSubdir = v) } },
                    label = { Text("Build Output Subdirectory") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Performance & RAM Optimization
        item {
            SectionHeader(title = "Memory & Performance (4GB–8GB RAM)", icon = Icons.Filled.Memory)
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("4GB RAM Low-Memory Profile", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Caps undo history & syntax buffer to preserve heap during builds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.lowMemoryMode,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(lowMemoryMode = checked) } }
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onClearCaches) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Temporary SDK & Download Caches")
                }
            }
        }
    }
}
