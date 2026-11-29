package com.example.flutterstudio.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.flutterstudio.data.BuildRecordEntity
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.sdk.DeviceEnvironmentSnapshot
import com.example.flutterstudio.sdk.InstalledSdkInfo
import com.example.flutterstudio.sdk.SdkKind
import com.example.flutterstudio.sdk.SdkManager
import com.example.flutterstudio.ui.components.MetricBadge
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.flutterstudio.ui.components.statusColorForBuild
import com.example.ui.theme.StudioInfo
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    activeProject: ProjectEntity?,
    projects: List<ProjectEntity>,
    installedSdks: List<InstalledSdkInfo>,
    envSnapshot: DeviceEnvironmentSnapshot,
    recentBuilds: List<BuildRecordEntity>,
    onCreateProjectClick: () -> Unit,
    onOpenProjectsClick: () -> Unit,
    onOpenProjectInEditor: (ProjectEntity) -> Unit,
    onOpenTerminalClick: () -> Unit,
    onOpenSdkManagerClick: () -> Unit,
    onOpenBuildClick: () -> Unit
) {
    val activeFlutter = installedSdks.firstOrNull { it.kind == SdkKind.FLUTTER }
    val activeDart = installedSdks.firstOrNull { it.kind == SdkKind.DART_ARM64 }
        ?: activeFlutter

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1795946338715),
                    contentDescription = "Flutter Studio Workspace Hero",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x660B0D12),
                                    Color(0xEE0B0D12)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = activeProject?.name ?: "No Active Workspace",
                            color = if (activeProject != null) StudioSecondary else StudioWarning
                        )
                        StatusPill(
                            label = "API ${envSnapshot.androidApiLevel} • ${envSnapshot.deviceAbis.firstOrNull() ?: "arm64"}",
                            color = StudioPrimary
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Flutter Studio",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = "Native mobile Dart & Flutter IDE with live SDK installer, code editor, pub.dev, and build pipeline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onCreateProjectClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_create_project_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioPrimary)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Project", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenProjectsClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_open_project_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Project", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Terminal",
                    subtitle = "Shell & CLI",
                    icon = Icons.Filled.Terminal,
                    accent = StudioSecondary,
                    onClick = onOpenTerminalClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_terminal")
                )
                QuickActionTile(
                    title = "SDKs",
                    subtitle = "Flutter & Dart",
                    icon = Icons.Outlined.Download,
                    accent = StudioPrimary,
                    onClick = onOpenSdkManagerClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_sdk")
                )
                QuickActionTile(
                    title = "Build APK",
                    subtitle = "APK / AAB",
                    icon = Icons.Filled.Build,
                    accent = StudioSuccess,
                    onClick = onOpenBuildClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_build")
                )
            }
        }

        // SDK & Device Telemetry Status
        item {
            StudioCard {
                SectionHeader(
                    title = "Environment & Device Telemetry",
                    icon = Icons.Filled.Memory,
                    trailing = {
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenSdkManagerClick)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBadge(
                        label = "Flutter SDK",
                        value = activeFlutter?.version ?: "Not Installed",
                        statusColor = if (activeFlutter != null) StudioSuccess else StudioWarning,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "Dart SDK",
                        value = activeDart?.dartVersion ?: "Not Installed",
                        statusColor = if (activeDart != null) StudioSecondary else StudioWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBadge(
                        label = "RAM Available",
                        value = "${SdkManager.formatBytes(envSnapshot.availableRamBytes)} / ${SdkManager.formatBytes(envSnapshot.totalRamBytes)}",
                        statusColor = StudioInfo,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "Free Storage",
                        value = SdkManager.formatBytes(envSnapshot.freeStorageBytes),
                        statusColor = StudioSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = "Recent Projects",
                icon = Icons.Outlined.Folder,
                trailing = {
                    Text(
                        text = "${projects.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
            if (projects.isEmpty()) {
                StudioCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Architecture,
                            contentDescription = null,
                            tint = StudioSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No projects yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Create a Flutter or Dart project or import an existing ZIP workspace.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects.take(8), key = { it.id }) { project ->
                        StudioCard(
                            modifier = Modifier
                                .width(230.dp)
                                .clickable { onOpenProjectInEditor(project) },
                            accentColor = if (project.id == activeProject?.id) StudioPrimary else null
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = null,
                                    tint = StudioSecondary
                                )
                                StatusPill(
                                    label = project.projectType,
                                    color = if (project.projectType == "FLUTTER") StudioSecondary else StudioPrimary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = project.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Flutter ${project.flutterVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioPrimary
                            )
                        }
                    }
                }
            }
        }

        // Recent Builds
        item {
            SectionHeader(
                title = "Recent Builds",
                icon = Icons.Filled.Build
            )
            if (recentBuilds.isEmpty()) {
                StudioCard {
                    Text(
                        text = "No builds triggered yet. Open Build Manager to compile Debug APK, Release APK, or App Bundle.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentBuilds.take(5).forEach { record ->
                        val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.projectName} • ${record.buildType}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = record.logSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${fmt.format(Date(record.timestamp))} • ${record.durationMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(
                                    label = record.status,
                                    color = statusColorForBuild(record.status)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier.clickable(onClick = onClick),
        accentColor = accent
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
