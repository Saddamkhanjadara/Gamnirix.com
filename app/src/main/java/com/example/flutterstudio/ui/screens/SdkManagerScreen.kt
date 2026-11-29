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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.flutterstudio.data.StudioSettings
import com.example.flutterstudio.sdk.DeviceEnvironmentSnapshot
import com.example.flutterstudio.sdk.DoctorStatus
import com.example.flutterstudio.sdk.FlutterReleaseEntry
import com.example.flutterstudio.sdk.InstallStage
import com.example.flutterstudio.sdk.InstalledSdkInfo
import com.example.flutterstudio.sdk.SdkInstallProgress
import com.example.flutterstudio.sdk.SdkKind
import com.example.flutterstudio.sdk.SdkManager
import com.example.flutterstudio.ui.SdkCatalogUiState
import com.example.flutterstudio.ui.components.MetricBadge
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioInfo
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning

@Composable
fun SdkManagerScreen(
    settings: StudioSettings,
    installedSdks: List<InstalledSdkInfo>,
    installProgress: SdkInstallProgress,
    envSnapshot: DeviceEnvironmentSnapshot,
    catalog: SdkCatalogUiState,
    onRefreshEnvironment: () -> Unit,
    onLoadCatalog: () -> Unit,
    onChannelSelected: (String) -> Unit,
    onInstallFlutterRelease: (FlutterReleaseEntry) -> Unit,
    onInstallDartArm64: () -> Unit,
    onCancelInstall: () -> Unit,
    onSelectActiveSdk: (InstalledSdkInfo) -> Unit,
    onDeleteSdk: (InstalledSdkInfo) -> Unit
) {
    LaunchedEffect(Unit) {
        if (catalog.releases.isEmpty() && !catalog.isLoadingCatalog) {
            onLoadCatalog()
        }
    }

    val isBusy = installProgress.stage in setOf(
        InstallStage.DOWNLOADING,
        InstallStage.VERIFYING,
        InstallStage.EXTRACTING,
        InstallStage.CONFIGURING
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "SDK Manager",
                icon = Icons.Filled.Storage,
                trailing = {
                    OutlinedButton(onClick = onRefreshEnvironment) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Doctor")
                    }
                }
            )
        }

        // Active Download / Extraction Progress
        if (installProgress.stage != InstallStage.IDLE) {
            item {
                StudioCard(accentColor = StudioSecondary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${installProgress.sdkKind.name} ${installProgress.targetVersion} • ${installProgress.stage.name}",
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioSecondary
                            )
                            Text(
                                text = installProgress.error ?: installProgress.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (installProgress.error != null) StudioError else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isBusy) {
                            IconButton(onClick = onCancelInstall) {
                                Icon(Icons.Filled.Cancel, contentDescription = "Cancel Install", tint = StudioError)
                            }
                        }
                    }
                    if (isBusy) {
                        Spacer(Modifier.height(8.dp))
                        if (installProgress.totalBytes > 0 && installProgress.stage == InstallStage.DOWNLOADING) {
                            LinearProgressIndicator(
                                progress = { installProgress.fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${SdkManager.formatBytes(installProgress.bytesDownloaded)} / ${SdkManager.formatBytes(installProgress.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            if (installProgress.currentEntry.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${installProgress.extractedFilesCount} files • ${installProgress.currentEntry}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // System Overview Metrics
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBadge(
                        label = "SDK Storage Used",
                        value = SdkManager.formatBytes(envSnapshot.sdkFootprintBytes),
                        statusColor = StudioPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "Free Internal Storage",
                        value = SdkManager.formatBytes(envSnapshot.freeStorageBytes),
                        statusColor = StudioSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBadge(
                        label = "Java / ART",
                        value = envSnapshot.javaVersion,
                        statusColor = StudioInfo,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "CPU ABI",
                        value = envSnapshot.deviceAbis.firstOrNull() ?: "unknown",
                        statusColor = StudioSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SDK Path: ${envSnapshot.sdkDirectory}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Doctor Checks
        item {
            SectionHeader(title = "Flutter Doctor & Host Probe", icon = Icons.Filled.Memory)
        }
        items(envSnapshot.doctorChecks) { check ->
            val color = when (check.status) {
                DoctorStatus.PASS -> StudioSuccess
                DoctorStatus.WARNING -> StudioWarning
                DoctorStatus.BLOCKED -> StudioError
            }
            StudioCard(accentColor = color) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(check.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    StatusPill(label = check.status.name, color = color)
                }
                Spacer(Modifier.height(4.dp))
                Text(check.summary, style = MaterialTheme.typography.bodySmall)
                if (check.details.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    check.details.forEach { detail ->
                        Text(
                            text = "• $detail",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Installed SDKs
        item {
            SectionHeader(title = "Installed SDKs (${installedSdks.size})", icon = Icons.Filled.Verified)
        }
        if (installedSdks.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No local Flutter or Dart SDK extracted yet. Choose a release below to download and verify.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(installedSdks, key = { it.id }) { sdk ->
                val isSelected = sdk.rootPath == settings.selectedFlutterVersion || sdk.rootPath == settings.selectedDartVersion
                StudioCard(accentColor = if (isSelected) StudioPrimary else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sdk.kind.name} ${sdk.version}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Dart: ${sdk.dartVersion} • Size: ${SdkManager.formatBytes(sdk.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (sdk.canExecuteDirectly) "RUNNABLE" else "DISK VERIFIED",
                            color = if (sdk.canExecuteDirectly) StudioSuccess else StudioWarning
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = sdk.executableCheckDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSelectActiveSdk(sdk) },
                            enabled = !isSelected
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSelected) "Active" else "Set Active")
                        }
                        OutlinedButton(onClick = { onDeleteSdk(sdk) }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = StudioError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }

        // Official Dart ARM64 Linux SDK Direct Installer
        item {
            SectionHeader(title = "Dart SDK (Linux ARM64 Direct)", icon = Icons.Filled.Download)
            StudioCard(accentColor = StudioSecondary) {
                Text(
                    text = "Official Dart ARM64 Release: ${catalog.latestDartArm64?.version ?: "Fetching latest..."}",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Downloads dartsdk-linux-arm64-release.zip from storage.googleapis.com/dart-archive and extracts to FlutterStudio/sdk/dart/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onInstallDartArm64,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("install_dart_arm64_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download & Extract Dart ARM64 SDK")
                }
            }
        }

        // Official Flutter Releases Catalog
        item {
            SectionHeader(
                title = "Official Flutter SDK Releases",
                trailing = {
                    IconButton(onClick = onLoadCatalog) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh catalog")
                    }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("stable", "beta", "dev").forEach { channel ->
                    FilterChip(
                        selected = catalog.selectedChannel == channel,
                        onClick = { onChannelSelected(channel) },
                        label = { Text(channel.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        if (catalog.isLoadingCatalog) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Fetching releases_linux.json from Google Cloud Storage...")
                }
            }
        }

        catalog.catalogError?.let { err ->
            item {
                StudioCard(accentColor = StudioError) {
                    Text("Unable to load Flutter catalog: $err", style = MaterialTheme.typography.bodySmall, color = StudioError)
                }
            }
        }

        val filteredReleases = catalog.releases
            .filter { it.channel == catalog.selectedChannel }
            .take(15)

        items(filteredReleases, key = { "${it.channel}_${it.version}_${it.hash}" }) { release ->
            val alreadyInstalled = installedSdks.any { it.kind == SdkKind.FLUTTER && it.version == release.version }
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flutter ${release.version}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Dart ${release.dartSdkVersion ?: "?"} • ${release.releaseDate?.take(10) ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onInstallFlutterRelease(release) },
                        enabled = !isBusy && !alreadyInstalled
                    ) {
                        Text(if (alreadyInstalled) "Installed" else "Install")
                    }
                }
            }
        }

        // Environment Variables
        item {
            SectionHeader(title = "Configured Environment Variables")
            StudioCard {
                envSnapshot.envVariables.forEach { (key, value) ->
                    Column(modifier = Modifier.padding(vertical = 3.dp)) {
                        Text(key, style = MaterialTheme.typography.labelMedium, color = StudioSecondary)
                        Text(
                            text = value,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
