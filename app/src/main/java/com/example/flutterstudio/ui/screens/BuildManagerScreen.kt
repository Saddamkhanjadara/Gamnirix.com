package com.example.flutterstudio.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flutterstudio.build.BuildArtifact
import com.example.flutterstudio.build.BuildSessionState
import com.example.flutterstudio.build.BuildTarget
import com.example.flutterstudio.data.BuildRecordEntity
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.sdk.SdkManager
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.flutterstudio.ui.components.statusColorForBuild
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning

@Composable
fun BuildManagerScreen(
    activeProject: ProjectEntity?,
    buildState: BuildSessionState,
    recentBuilds: List<BuildRecordEntity>,
    onStartBuild: (BuildTarget) -> Unit,
    onCancelBuild: () -> Unit,
    onScanArtifacts: () -> Unit,
    onExportArtifact: (BuildArtifact, android.net.Uri) -> Unit,
    onCreateShareIntent: (BuildArtifact) -> Result<Intent>,
    onCreateInstallIntent: (BuildArtifact) -> Result<Intent>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTarget by remember { mutableStateOf(BuildTarget.DEBUG_APK) }
    var pendingExportArtifact by remember { mutableStateOf<BuildArtifact?>(null) }

    val exportArtifactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val art = pendingExportArtifact
        if (uri != null && art != null) {
            onExportArtifact(art, uri)
        }
        pendingExportArtifact = null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Flutter Build Pipeline",
                icon = Icons.Filled.Build,
                trailing = {
                    StatusPill(
                        label = activeProject?.name ?: "No Project",
                        color = if (activeProject != null) StudioSecondary else StudioWarning
                    )
                }
            )
        }

        // Target Selector & Trigger
        item {
            StudioCard {
                Text("Build Target", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BuildTarget.entries.forEach { target ->
                        FilterChip(
                            selected = selectedTarget == target,
                            onClick = { selectedTarget = target },
                            label = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Command: ${selectedTarget.command}\nExpected output: ${selectedTarget.outputHint}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onStartBuild(selectedTarget) },
                        enabled = !buildState.isBuilding && activeProject != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_build_button")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Build ${selectedTarget.title}")
                    }
                    if (buildState.isBuilding) {
                        Button(
                            onClick = onCancelBuild,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioError)
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Cancel build", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel")
                        }
                    }
                }

                if (buildState.isBuilding || buildState.exitCode != null) {
                    Spacer(Modifier.height(12.dp))
                    if (buildState.isBuilding) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = buildState.stageLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (buildState.exitCode) {
                            null -> StudioSecondary
                            0 -> StudioSuccess
                            else -> StudioError
                        }
                    )
                }
            }
        }

        // Compiler / Build Errors
        if (buildState.errors.isNotEmpty()) {
            item {
                StudioCard(accentColor = StudioError) {
                    Text("Build Errors & Diagnostics (${buildState.errors.size})", style = MaterialTheme.typography.titleSmall, color = StudioError)
                    Spacer(Modifier.height(6.dp))
                    buildState.errors.take(10).forEach { err ->
                        Text(
                            text = "• $err",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = StudioError
                        )
                    }
                }
            }
        }

        // Live Build Logs
        if (buildState.logs.isNotEmpty()) {
            item {
                SectionHeader(title = "Build Logs")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF06080C))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    buildState.logs.takeLast(60).forEach { line ->
                        Text(
                            text = line,
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (line.contains("error", ignoreCase = true) || line.contains("failed", ignoreCase = true)) {
                                    StudioError
                                } else {
                                    Color(0xFFCBD5E1)
                                }
                            )
                        )
                    }
                }
            }
        }

        // Output Artifacts (Project/build/app/outputs/flutter-apk/)
        item {
            SectionHeader(
                title = "Output Artifacts (${buildState.artifacts.size})",
                icon = Icons.Filled.Android,
                trailing = {
                    IconButton(onClick = onScanArtifacts) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Scan output directory")
                    }
                }
            )
        }

        if (buildState.artifacts.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = "No APK or AAB artifacts found in build/app/outputs/flutter-apk/ yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(buildState.artifacts, key = { it.absolutePath }) { artifact ->
                StudioCard(accentColor = StudioSuccess) {
                    Text(artifact.fileName, style = MaterialTheme.typography.titleSmall, color = StudioSuccess)
                    Text(
                        text = "Size: ${SdkManager.formatBytes(artifact.sizeBytes)} • ${artifact.packageId ?: "APK/AAB"} ${artifact.versionName ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = artifact.absolutePath,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pendingExportArtifact = artifact
                                exportArtifactLauncher.launch(artifact.fileName)
                            }
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = {
                                onCreateShareIntent(artifact).onSuccess { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Share ${artifact.fileName}"))
                                }.onFailure { onShowMessage("Share failed: ${it.message}") }
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                        if (!artifact.isBundle) {
                            OutlinedButton(
                                onClick = {
                                    onCreateInstallIntent(artifact).onSuccess { intent ->
                                        runCatching { context.startActivity(intent) }
                                            .onFailure {
                                                onShowMessage("Export APK and open it from Files/Downloads to install (Play-safe mode avoids REQUEST_INSTALL_PACKAGES).")
                                            }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Install")
                            }
                        }
                    }
                }
            }
        }

        // Build History
        if (recentBuilds.isNotEmpty()) {
            item {
                SectionHeader(title = "Build History")
            }
            items(recentBuilds.take(10), key = { it.id }) { rec ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.projectName} • ${rec.buildType}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = rec.logSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(label = rec.status, color = statusColorForBuild(rec.status))
                    }
                }
            }
        }
    }
}
