package com.example.flutterstudio.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.projects.CreateProjectRequest
import com.example.flutterstudio.projects.ProjectTemplate
import com.example.flutterstudio.projects.ProjectType
import com.example.flutterstudio.sdk.InstalledSdkInfo
import com.example.flutterstudio.sdk.SdkKind
import com.example.flutterstudio.ui.components.SectionHeader
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    activeProject: ProjectEntity?,
    defaultProjectsDir: String,
    installedSdks: List<InstalledSdkInfo>,
    openCreateDialogImmediately: Boolean = false,
    onDismissCreateImmediate: () -> Unit = {},
    onCreateProject: (CreateProjectRequest) -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onRenameProject: (ProjectEntity, String) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onImportZip: (android.net.Uri) -> Unit,
    onExportZip: (ProjectEntity, android.net.Uri) -> Unit
) {
    var showCreateDialog by remember(openCreateDialogImmediately) {
        mutableStateOf(openCreateDialogImmediately)
    }
    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var exportTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportZip(uri)
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val project = exportTarget
        if (uri != null && project != null) {
            onExportZip(project, uri)
        }
        exportTarget = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        SectionHeader(
            title = "Project Manager",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                        modifier = Modifier.testTag("import_zip_button")
                    ) {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import ZIP")
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("new_project_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New")
                    }
                }
            }
        )

        Spacer(Modifier.height(12.dp))

        if (projects.isEmpty()) {
            StudioCard {
                Text("No Flutter or Dart projects found.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tap 'New' to scaffold a Flutter or Dart project or 'Import ZIP' to open an existing repository.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(projects, key = { it.id }) { project ->
                    val isActive = project.id == activeProject?.id
                    StudioCard(
                        modifier = Modifier.clickable { onOpenProject(project) },
                        accentColor = if (isActive) StudioPrimary else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Spacer(Modifier.width(8.dp))
                                        StatusPill(label = "ACTIVE", color = StudioSecondary)
                                    }
                                }
                                Text(
                                    text = "${project.packageName} • ${project.template}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = project.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = project.projectType,
                                color = if (project.projectType == "FLUTTER") StudioSecondary else StudioPrimary
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(onClick = { onOpenProject(project) }) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Editor")
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        exportTarget = project
                                        exportZipLauncher.launch("${project.name}.zip")
                                    }
                                ) {
                                    Icon(Icons.Filled.FileUpload, contentDescription = "Export ZIP")
                                }
                                IconButton(onClick = { renameTarget = project }) {
                                    Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename project")
                                }
                                IconButton(onClick = { deleteTarget = project }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete project", tint = StudioError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            defaultDir = defaultProjectsDir,
            installedSdks = installedSdks,
            onDismiss = {
                showCreateDialog = false
                onDismissCreateImmediate()
            },
            onConfirm = { req ->
                showCreateDialog = false
                onDismissCreateImmediate()
                onCreateProject(req)
            }
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(target, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete '${target.name}'?") },
            text = { Text("This will permanently remove all source files in ${target.path}.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(target)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CreateProjectDialog(
    defaultDir: String,
    installedSdks: List<InstalledSdkInfo>,
    onDismiss: () -> Unit,
    onConfirm: (CreateProjectRequest) -> Unit
) {
    var projectType by remember { mutableStateOf(ProjectType.FLUTTER) }
    var template by remember { mutableStateOf(ProjectTemplate.COUNTER_APP) }
    var projectName by remember { mutableStateOf("my_flutter_app") }
    var organization by remember { mutableStateOf("com.example") }
    var packageName by remember { mutableStateOf("com.example.my_flutter_app") }
    var flutterVersion by remember {
        mutableStateOf(installedSdks.firstOrNull { it.kind == SdkKind.FLUTTER }?.version ?: "3.24.0")
    }
    var dartVersion by remember {
        mutableStateOf(installedSdks.firstOrNull()?.dartVersion?.takeIf { !it.contains("Bundled") } ?: "3.5.0")
    }
    var location by remember { mutableStateOf(defaultDir) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Project") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectType.entries.forEach { type ->
                        FilterChip(
                            selected = projectType == type,
                            onClick = {
                                projectType = type
                                template = ProjectTemplate.entries.first { it.type == type }
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                Text("Template", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectTemplate.entries.filter { it.type == projectType }.forEach { tpl ->
                        FilterChip(
                            selected = template == tpl,
                            onClick = { template = tpl },
                            label = { Text("${tpl.title} — ${tpl.subtitle}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = projectName,
                    onValueChange = {
                        projectName = it
                        val slug = it.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
                        packageName = "$organization.${slug.ifEmpty { "app" }}"
                    },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = organization,
                    onValueChange = {
                        organization = it
                        val slug = projectName.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
                        packageName = "$it.${slug.ifEmpty { "app" }}"
                    },
                    label = { Text("Organization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Package Name / Application ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = flutterVersion,
                        onValueChange = { flutterVersion = it },
                        label = { Text("Flutter Ver") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dartVersion,
                        onValueChange = { dartVersion = it },
                        label = { Text("Dart Ver") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Project Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        CreateProjectRequest(
                            projectName = projectName,
                            packageName = packageName,
                            organization = organization,
                            flutterVersion = flutterVersion,
                            dartVersion = dartVersion,
                            parentDirectory = location,
                            projectType = projectType,
                            template = template
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_create_project_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
