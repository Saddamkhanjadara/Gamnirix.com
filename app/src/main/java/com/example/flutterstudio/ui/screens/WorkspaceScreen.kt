package com.example.flutterstudio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flutterstudio.data.EditorFontOption
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.data.StudioSettings
import com.example.flutterstudio.editor.CodeDiagnostic
import com.example.flutterstudio.editor.CodeSyntaxVisualTransformation
import com.example.flutterstudio.editor.CompletionCandidate
import com.example.flutterstudio.editor.DiagnosticSeverity
import com.example.flutterstudio.editor.EditorTab
import com.example.flutterstudio.filemanager.FileNode
import com.example.flutterstudio.packages.PubSearchResultItem
import com.example.flutterstudio.ui.WorkspaceUiState
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.components.StudioCard
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning
import java.io.File

@Composable
fun WorkspaceScreen(
    activeProject: ProjectEntity?,
    workspace: WorkspaceUiState,
    settings: StudioSettings,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onEditorValueChange: (TextFieldValue) -> Unit,
    onApplyCompletion: (CompletionCandidate) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onSave: () -> Unit,
    onToggleFindReplace: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onToggleFindCaseSensitive: () -> Unit,
    onFindNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onBrowseDirectory: (File) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenFile: (File) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameNode: (FileNode, String) -> Unit,
    onDeleteNode: (FileNode) -> Unit,
    onCopyNode: (FileNode) -> Unit,
    onPasteClipboard: () -> Unit,
    onSearchFiles: (String) -> Unit,
    onSearchPubDev: (String) -> Unit,
    onAddPubPackage: (PubSearchResultItem, Boolean) -> Unit,
    onRemovePubPackage: (String) -> Unit,
    onRunPubGet: () -> Unit,
    onNavigateToProjects: () -> Unit
) {
    if (activeProject == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            StudioCard {
                Text("No Project Open", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Create or open a Flutter/Dart project to start editing code, managing files, and installing pub.dev packages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Button(onClick = onNavigateToProjects) {
                    Text("Go to Projects")
                }
            }
        }
        return
    }

    var compactPaneIndex by remember { mutableIntStateOf(0) } // 0=Editor, 1=Files, 2=Packages

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideLayout = maxWidth >= 740.dp

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    var sideTab by remember { mutableIntStateOf(0) }
                    TabRow(selectedTabIndex = sideTab) {
                        Tab(selected = sideTab == 0, onClick = { sideTab = 0 }, text = { Text("Files") })
                        Tab(selected = sideTab == 1, onClick = { sideTab = 1 }, text = { Text("Packages") })
                    }
                    if (sideTab == 0) {
                        FileExplorerPane(
                            project = activeProject,
                            workspace = workspace,
                            onBrowseDirectory = onBrowseDirectory,
                            onNavigateUp = onNavigateUp,
                            onOpenFile = onOpenFile,
                            onCreateFile = onCreateFile,
                            onCreateFolder = onCreateFolder,
                            onRenameNode = onRenameNode,
                            onDeleteNode = onDeleteNode,
                            onCopyNode = onCopyNode,
                            onPasteClipboard = onPasteClipboard,
                            onSearchFiles = onSearchFiles
                        )
                    } else {
                        PackageManagerPane(
                            workspace = workspace,
                            onSearchPubDev = onSearchPubDev,
                            onAddPackage = onAddPubPackage,
                            onRemovePackage = onRemovePubPackage,
                            onRunPubGet = onRunPubGet
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outline)
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    CodeEditorPane(
                        workspace = workspace,
                        settings = settings,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onEditorValueChange = onEditorValueChange,
                        onApplyCompletion = onApplyCompletion,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onFormat = onFormat,
                        onSave = onSave,
                        onToggleFindReplace = onToggleFindReplace,
                        onFindQueryChange = onFindQueryChange,
                        onReplaceQueryChange = onReplaceQueryChange,
                        onToggleFindCaseSensitive = onToggleFindCaseSensitive,
                        onFindNext = onFindNext,
                        onReplaceAll = onReplaceAll
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                TabRow(selectedTabIndex = compactPaneIndex) {
                    Tab(
                        selected = compactPaneIndex == 0,
                        onClick = { compactPaneIndex = 0 },
                        text = { Text("Editor (${workspace.openTabs.size})") },
                        modifier = Modifier.testTag("workspace_tab_editor")
                    )
                    Tab(
                        selected = compactPaneIndex == 1,
                        onClick = { compactPaneIndex = 1 },
                        text = { Text("Files") },
                        modifier = Modifier.testTag("workspace_tab_files")
                    )
                    Tab(
                        selected = compactPaneIndex == 2,
                        onClick = { compactPaneIndex = 2 },
                        text = { Text("Packages") },
                        modifier = Modifier.testTag("workspace_tab_packages")
                    )
                }

                when (compactPaneIndex) {
                    0 -> CodeEditorPane(
                        workspace = workspace,
                        settings = settings,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onEditorValueChange = onEditorValueChange,
                        onApplyCompletion = onApplyCompletion,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onFormat = onFormat,
                        onSave = onSave,
                        onToggleFindReplace = onToggleFindReplace,
                        onFindQueryChange = onFindQueryChange,
                        onReplaceQueryChange = onReplaceQueryChange,
                        onToggleFindCaseSensitive = onToggleFindCaseSensitive,
                        onFindNext = onFindNext,
                        onReplaceAll = onReplaceAll
                    )
                    1 -> FileExplorerPane(
                        project = activeProject,
                        workspace = workspace,
                        onBrowseDirectory = onBrowseDirectory,
                        onNavigateUp = onNavigateUp,
                        onOpenFile = { file ->
                            onOpenFile(file)
                            compactPaneIndex = 0
                        },
                        onCreateFile = onCreateFile,
                        onCreateFolder = onCreateFolder,
                        onRenameNode = onRenameNode,
                        onDeleteNode = onDeleteNode,
                        onCopyNode = onCopyNode,
                        onPasteClipboard = onPasteClipboard,
                        onSearchFiles = onSearchFiles
                    )
                    else -> PackageManagerPane(
                        workspace = workspace,
                        onSearchPubDev = onSearchPubDev,
                        onAddPackage = onAddPubPackage,
                        onRemovePackage = onRemovePubPackage,
                        onRunPubGet = onRunPubGet
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeEditorPane(
    workspace: WorkspaceUiState,
    settings: StudioSettings,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onEditorValueChange: (TextFieldValue) -> Unit,
    onApplyCompletion: (CompletionCandidate) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onSave: () -> Unit,
    onToggleFindReplace: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onToggleFindCaseSensitive: () -> Unit,
    onFindNext: () -> Unit,
    onReplaceAll: () -> Unit
) {
    val activeTab: EditorTab? = workspace.activeTab
    var showDiagnostics by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Multi-file tabs
        if (workspace.openTabs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(workspace.openTabs) { index, tab ->
                    val selected = index == workspace.activeTabIndex
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) StudioPrimary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (selected) StudioPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectTab(index) }
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tab.isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StudioSecondary)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = tab.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close ${tab.fileName}",
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { onCloseTab(index) }
                                .padding(2.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (activeTab == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Select a file from the Files tab to edit.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        // Action Toolbar
        val errorCount = activeTab.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
        val warningCount = activeTab.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onUndo, enabled = activeTab.undoStack.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRedo, enabled = activeTab.redoStack.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onFormat, modifier = Modifier.testTag("editor_format_button")) {
                    Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, contentDescription = "Format Code", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleFindReplace, modifier = Modifier.testTag("editor_find_button")) {
                    Icon(Icons.Filled.FindReplace, contentDescription = "Find and Replace", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onSave, modifier = Modifier.testTag("editor_save_button")) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = "Save File",
                        tint = if (activeTab.isDirty) StudioSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showDiagnostics = !showDiagnostics }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Diagnostics",
                    tint = when {
                        errorCount > 0 -> StudioError
                        warningCount > 0 -> StudioWarning
                        else -> StudioSuccess
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (errorCount == 0 && warningCount == 0) "Clean" else "${errorCount}E ${warningCount}W",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        errorCount > 0 -> StudioError
                        warningCount > 0 -> StudioWarning
                        else -> StudioSuccess
                    }
                )
            }
        }

        // Find & Replace Bar
        AnimatedVisibility(visible = workspace.findReplace.isVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = workspace.findReplace.findQuery,
                        onValueChange = onFindQueryChange,
                        label = { Text("Find (${workspace.findReplace.matchCount})") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = workspace.findReplace.replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        label = { Text("Replace") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = workspace.findReplace.caseSensitive,
                        onClick = onToggleFindCaseSensitive,
                        label = { Text("Aa") }
                    )
                    OutlinedButton(onClick = onFindNext) { Text("Next") }
                    Button(onClick = onReplaceAll) { Text("Replace All") }
                }
            }
        }

        // Expandable Diagnostics Panel
        AnimatedVisibility(visible = showDiagnostics && activeTab.diagnostics.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioError.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                activeTab.diagnostics.take(6).forEach { diag ->
                    DiagnosticRow(diag)
                }
            }
        }

        // Code Completion Strip
        AnimatedVisibility(visible = workspace.completionCandidates.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(workspace.completionCandidates) { candidate ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StudioPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.clickable { onApplyCompletion(candidate) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = candidate.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioSecondary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = candidate.kind,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Editor Canvas with synchronized Line Numbers & Syntax Highlighting
        val fontFamily = when (settings.editorFontFamily) {
            EditorFontOption.JETBRAINS_MONO -> JetBrainsMonoFamily
            EditorFontOption.SYSTEM_MONOSPACE -> FontFamily.Monospace
            EditorFontOption.INTER_SANS -> InterFamily
        }
        val fontSize = settings.editorFontSizeSp.sp
        val lineHeight = (settings.editorFontSizeSp + 6).sp
        val verticalScroll = rememberScrollState()
        val horizontalScroll = rememberScrollState()
        val linesCount = remember(activeTab.value.text) {
            activeTab.value.text.count { it == '\n' } + 1
        }
        val errorLines = remember(activeTab.diagnostics) {
            activeTab.diagnostics.map { it.line }.toSet()
        }

        val visualTransformation = remember(activeTab.language, settings.isDarkTheme) {
            CodeSyntaxVisualTransformation(activeTab.language, settings.isDarkTheme)
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (settings.isDarkTheme) Color(0xFF080A0F) else MaterialTheme.colorScheme.surface)
                .verticalScroll(verticalScroll)
        ) {
            // Line Number Gutter
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.End
            ) {
                for (lineNum in 1..linesCount) {
                    val hasError = lineNum in errorLines
                    Text(
                        text = lineNum.toString(),
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = if (hasError) StudioError else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            fontWeight = if (hasError) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            )

            // Main Code Text Field
            BasicTextField(
                value = activeTab.value,
                onValueChange = onEditorValueChange,
                visualTransformation = visualTransformation,
                textStyle = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = MaterialTheme.colorScheme.onBackground
                ),
                cursorBrush = SolidColor(StudioSecondary),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScroll)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("code_editor_input")
            )
        }
    }
}

@Composable
private fun DiagnosticRow(diag: CodeDiagnostic) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "L${diag.line}:${diag.column}",
            style = MaterialTheme.typography.labelSmall,
            color = if (diag.severity == DiagnosticSeverity.ERROR) StudioError else StudioWarning
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = diag.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FileExplorerPane(
    project: ProjectEntity,
    workspace: WorkspaceUiState,
    onBrowseDirectory: (File) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenFile: (File) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameNode: (FileNode, String) -> Unit,
    onDeleteNode: (FileNode) -> Unit,
    onCopyNode: (FileNode) -> Unit,
    onPasteClipboard: () -> Unit,
    onSearchFiles: (String) -> Unit
) {
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameNodeTarget by remember { mutableStateOf<FileNode?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                val atRoot = workspace.currentBrowseDir == project.path
                if (!atRoot) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up directory")
                    }
                }
                Text(
                    text = File(workspace.currentBrowseDir.ifBlank { project.path }).name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row {
                if (workspace.clipboardFilePath != null) {
                    IconButton(onClick = onPasteClipboard) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "Paste", tint = StudioSecondary)
                    }
                }
                IconButton(onClick = { showNewFileDialog = true }, modifier = Modifier.testTag("create_file_button")) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = "New File")
                }
                IconButton(onClick = { showNewFolderDialog = true }, modifier = Modifier.testTag("create_folder_button")) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "New Folder")
                }
            }
        }

        OutlinedTextField(
            value = workspace.fileSearchQuery,
            onValueChange = onSearchFiles,
            placeholder = { Text("Search files or code...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        if (workspace.fileSearchQuery.isNotBlank()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(workspace.fileSearchMatches) { match ->
                    StudioCard(
                        modifier = Modifier.clickable { onOpenFile(File(match.file.path)) }
                    ) {
                        Text(match.file.relativePath, style = MaterialTheme.typography.labelMedium, color = StudioSecondary)
                        if (match.lineNumber != null) {
                            Text("Line ${match.lineNumber}: ${match.linePreview}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(workspace.directoryEntries, key = { it.path }) { node ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                val f = File(node.path)
                                if (node.isDirectory) onBrowseDirectory(f) else onOpenFile(f)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (node.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                            contentDescription = null,
                            tint = if (node.isDirectory) StudioPrimary else StudioSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(node.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!node.isDirectory) {
                                Text("${node.sizeBytes} B", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { onCopyNode(node) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { renameNodeTarget = node }) {
                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDeleteNode(node) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = StudioError, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        SingleInputDialog(
            title = "New File",
            label = "Filename (e.g. home_screen.dart)",
            initial = "",
            onDismiss = { showNewFileDialog = false },
            onConfirm = {
                showNewFileDialog = false
                onCreateFile(it)
            }
        )
    }
    if (showNewFolderDialog) {
        SingleInputDialog(
            title = "New Folder",
            label = "Folder name",
            initial = "",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = {
                showNewFolderDialog = false
                onCreateFolder(it)
            }
        )
    }
    renameNodeTarget?.let { node ->
        SingleInputDialog(
            title = "Rename '${node.name}'",
            label = "New name",
            initial = node.name,
            onDismiss = { renameNodeTarget = null },
            onConfirm = {
                onRenameNode(node, it)
                renameNodeTarget = null
            }
        )
    }
}

@Composable
private fun PackageManagerPane(
    workspace: WorkspaceUiState,
    onSearchPubDev: (String) -> Unit,
    onAddPackage: (PubSearchResultItem, Boolean) -> Unit,
    onRemovePackage: (String) -> Unit,
    onRunPubGet: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Inventory2, contentDescription = null, tint = StudioSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("pubspec.yaml Dependencies", style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(onClick = onRunPubGet) {
                    Text("flutter pub get")
                }
            }
        }

        if (workspace.pubDependencies.isEmpty()) {
            item {
                StudioCard {
                    Text("No third-party dependencies in pubspec.yaml yet.", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            items(workspace.pubDependencies, key = { "${it.isDev}_${it.name}" }) { dep ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dep.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${dep.versionConstraint} • ${if (dep.isDev) "dev_dependencies" else "dependencies"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemovePackage(dep.name) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${dep.name}", tint = StudioError)
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Search pub.dev Registry", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("e.g. provider, riverpod, dio, http") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onSearchPubDev(query) }) {
                    Text("Search")
                }
            }
        }

        if (workspace.isPubSearching) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Querying https://pub.dev/api/search...", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        workspace.pubError?.let { err ->
            item {
                StatusPill(label = err, color = StudioError)
            }
        }

        items(workspace.pubSearchResults, key = { it.name }) { pkg ->
            StudioCard {
                Text("${pkg.name}  v${pkg.latestVersion}", style = MaterialTheme.typography.titleSmall, color = StudioSecondary)
                if (pkg.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(pkg.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onAddPackage(pkg, false) }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Dependency")
                    }
                    OutlinedButton(onClick = { onAddPackage(pkg, true) }) {
                        Text("Add Dev")
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleInputDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }) { Text("Confirm") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
