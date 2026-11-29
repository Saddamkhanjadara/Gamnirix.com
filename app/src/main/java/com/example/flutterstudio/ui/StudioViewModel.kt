package com.example.flutterstudio.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.flutterstudio.build.BuildArtifact
import com.example.flutterstudio.build.BuildManager
import com.example.flutterstudio.build.BuildSessionState
import com.example.flutterstudio.build.BuildTarget
import com.example.flutterstudio.data.BuildRecordEntity
import com.example.flutterstudio.data.EditorFontOption
import com.example.flutterstudio.data.ProjectEntity
import com.example.flutterstudio.data.StudioDatabase
import com.example.flutterstudio.data.StudioPreferences
import com.example.flutterstudio.data.StudioSettings
import com.example.flutterstudio.data.TerminalHistoryEntity
import com.example.flutterstudio.editor.CodeAnalyzer
import com.example.flutterstudio.editor.CodeFormatter
import com.example.flutterstudio.editor.CodeLanguage
import com.example.flutterstudio.editor.CompletionCandidate
import com.example.flutterstudio.editor.EditorTab
import com.example.flutterstudio.editor.FindReplaceState
import com.example.flutterstudio.editor.SmartEditorInput
import com.example.flutterstudio.filemanager.FileNode
import com.example.flutterstudio.filemanager.FileRepository
import com.example.flutterstudio.filemanager.FileSearchMatch
import com.example.flutterstudio.packages.PubDependencyEntry
import com.example.flutterstudio.packages.PubPackageManager
import com.example.flutterstudio.packages.PubSearchResultItem
import com.example.flutterstudio.preview.PreviewManager
import com.example.flutterstudio.preview.PreviewState
import com.example.flutterstudio.projects.CreateProjectRequest
import com.example.flutterstudio.projects.ProjectManager
import com.example.flutterstudio.sdk.DartVersionResponse
import com.example.flutterstudio.sdk.DeviceEnvironmentSnapshot
import com.example.flutterstudio.sdk.FlutterReleaseEntry
import com.example.flutterstudio.sdk.InstalledSdkInfo
import com.example.flutterstudio.sdk.SdkInstallProgress
import com.example.flutterstudio.sdk.SdkManager
import com.example.flutterstudio.terminal.ProcessExecutor
import com.example.flutterstudio.terminal.ProcessSessionState
import com.example.flutterstudio.terminal.TerminalLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class WorkspaceUiState(
    val currentBrowseDir: String = "",
    val directoryEntries: List<FileNode> = emptyList(),
    val clipboardFilePath: String? = null,
    val fileSearchQuery: String = "",
    val fileSearchMatches: List<FileSearchMatch> = emptyList(),
    val openTabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = -1,
    val findReplace: FindReplaceState = FindReplaceState(),
    val completionCandidates: List<CompletionCandidate> = emptyList(),
    val projectSymbols: List<String> = emptyList(),
    val pubDependencies: List<PubDependencyEntry> = emptyList(),
    val pubSearchResults: List<PubSearchResultItem> = emptyList(),
    val isPubSearching: Boolean = false,
    val pubError: String? = null
) {
    val activeTab: EditorTab?
        get() = openTabs.getOrNull(activeTabIndex)
}

data class SdkCatalogUiState(
    val isLoadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val baseUrl: String = "https://storage.googleapis.com/flutter_infra_release/releases",
    val selectedChannel: String = "stable",
    val releases: List<FlutterReleaseEntry> = emptyList(),
    val latestDartArm64: DartVersionResponse? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StudioDatabase.getInstance(application)
    private val preferences = StudioPreferences(application)
    private val sdkManager = SdkManager(application)
    private val projectManager = ProjectManager(application, database.projectDao())
    private val fileRepository = FileRepository()
    private val pubPackageManager = PubPackageManager()
    private val processExecutor = ProcessExecutor(
        sdkManager = sdkManager,
        historyDao = database.terminalHistoryDao(),
        initialWorkingDir = projectManager.defaultProjectsDir()
    )
    private val buildManager = BuildManager(application, processExecutor, database.buildRecordDao())
    private val previewManager = PreviewManager(processExecutor)

    val settings: StateFlow<StudioSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioSettings())

    val projects: StateFlow<List<ProjectEntity>> = projectManager.projectsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentBuilds: StateFlow<List<BuildRecordEntity>> = buildManager.recentBuildsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val terminalHistory: StateFlow<List<TerminalHistoryEntity>> = database.terminalHistoryDao()
        .observeHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeProject: StateFlow<ProjectEntity?> = combine(projects, settings) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeProjectId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val installedSdks: StateFlow<List<InstalledSdkInfo>> = sdkManager.installedSdks
    val sdkInstallProgress: StateFlow<SdkInstallProgress> = sdkManager.installProgress
    val environmentSnapshot: StateFlow<DeviceEnvironmentSnapshot> = sdkManager.environmentSnapshot
    val terminalLines: StateFlow<List<TerminalLine>> = processExecutor.lines
    val processState: StateFlow<ProcessSessionState> = processExecutor.sessionState
    val buildState: StateFlow<BuildSessionState> = buildManager.state
    val previewState: StateFlow<PreviewState> = previewManager.state

    private val _workspace = MutableStateFlow(WorkspaceUiState())
    val workspace: StateFlow<WorkspaceUiState> = _workspace.asStateFlow()

    private val _sdkCatalog = MutableStateFlow(SdkCatalogUiState())
    val sdkCatalog: StateFlow<SdkCatalogUiState> = _sdkCatalog.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var autoSaveJob: Job? = null

    init {
        viewModelScope.launch {
            val currentSettings = preferences.settingsFlow.first()
            refreshEnvironment(currentSettings)
            val initialProject = database.projectDao().observeProjects().first().let { list ->
                list.firstOrNull { it.id == currentSettings.activeProjectId } ?: list.firstOrNull()
            }
            if (initialProject != null) {
                openProjectInternal(initialProject, openMainFile = true)
            }
        }
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    // --- SDK Manager ---

    fun refreshEnvironment(currentSettings: StudioSettings = settings.value) {
        viewModelScope.launch {
            sdkManager.refreshEnvironmentSnapshot(
                sdkRootDir = File(currentSettings.sdkDirectory.ifBlank { sdkManager.defaultSdkRoot().absolutePath }),
                projectsDir = File(currentSettings.projectsDirectory.ifBlank { projectManager.defaultProjectsDir().absolutePath }),
                customToolchainPrefix = currentSettings.customToolchainPrefix,
                selectedFlutterPath = currentSettings.selectedFlutterVersion.ifBlank { null },
                selectedDartPath = currentSettings.selectedDartVersion.ifBlank { null }
            )
        }
    }

    fun loadOfficialSdkCatalog() {
        viewModelScope.launch {
            _sdkCatalog.value = _sdkCatalog.value.copy(isLoadingCatalog = true, catalogError = null)
            val flutterResult = sdkManager.fetchOfficialFlutterReleases()
            val dartResult = sdkManager.fetchLatestDartArm64Version("stable")

            flutterResult.onSuccess { response ->
                _sdkCatalog.value = _sdkCatalog.value.copy(
                    isLoadingCatalog = false,
                    baseUrl = response.baseUrl,
                    releases = response.releases.take(120),
                    latestDartArm64 = dartResult.getOrNull()
                )
            }.onFailure { err ->
                _sdkCatalog.value = _sdkCatalog.value.copy(
                    isLoadingCatalog = false,
                    catalogError = err.message ?: "Failed to load official Flutter release catalog",
                    latestDartArm64 = dartResult.getOrNull()
                )
            }
        }
    }

    fun setSdkCatalogChannel(channel: String) {
        _sdkCatalog.value = _sdkCatalog.value.copy(selectedChannel = channel)
    }

    fun installFlutterSdk(release: FlutterReleaseEntry) {
        viewModelScope.launch {
            val sdkRoot = File(settings.value.sdkDirectory.ifBlank { sdkManager.defaultSdkRoot().absolutePath })
            val result = sdkManager.installFlutterSdk(release, _sdkCatalog.value.baseUrl, sdkRoot)
            result.onSuccess { info ->
                preferences.update { it.copy(selectedFlutterVersion = info.rootPath) }
                refreshEnvironment()
                emitMessage("Installed Flutter ${info.version}")
            }.onFailure { err ->
                emitMessage("SDK install failed: ${err.message}")
            }
        }
    }

    fun installDartArm64Sdk() {
        viewModelScope.launch {
            val sdkRoot = File(settings.value.sdkDirectory.ifBlank { sdkManager.defaultSdkRoot().absolutePath })
            val version = _sdkCatalog.value.latestDartArm64?.version ?: "latest"
            val result = sdkManager.installDartArm64Sdk("stable", version, sdkRoot)
            result.onSuccess { info ->
                preferences.update { it.copy(selectedDartVersion = info.rootPath) }
                refreshEnvironment()
                emitMessage("Installed Dart ARM64 ${info.version}")
            }.onFailure { err ->
                emitMessage("Dart SDK install failed: ${err.message}")
            }
        }
    }

    fun selectActiveSdk(info: InstalledSdkInfo) {
        viewModelScope.launch {
            preferences.update {
                if (info.kind == com.example.flutterstudio.sdk.SdkKind.FLUTTER) {
                    it.copy(selectedFlutterVersion = info.rootPath)
                } else {
                    it.copy(selectedDartVersion = info.rootPath)
                }
            }
            refreshEnvironment()
            emitMessage("Active SDK set to ${info.version}")
        }
    }

    fun deleteInstalledSdk(info: InstalledSdkInfo) {
        viewModelScope.launch {
            val sdkRoot = File(settings.value.sdkDirectory.ifBlank { sdkManager.defaultSdkRoot().absolutePath })
            sdkManager.deleteSdk(info, sdkRoot)
            refreshEnvironment()
            emitMessage("Removed SDK ${info.version}")
        }
    }

    fun cancelSdkInstall() {
        sdkManager.cancelActiveInstallation()
    }

    // --- Projects ---

    fun createProject(request: CreateProjectRequest, onCreated: (ProjectEntity) -> Unit = {}) {
        viewModelScope.launch {
            projectManager.createProject(request).onSuccess { entity ->
                openProjectInternal(entity, openMainFile = true)
                emitMessage("Created ${entity.name}")
                onCreated(entity)
            }.onFailure { err ->
                emitMessage("Create failed: ${err.message}")
            }
        }
    }

    fun openProject(project: ProjectEntity, onOpened: () -> Unit = {}) {
        viewModelScope.launch {
            openProjectInternal(project, openMainFile = true)
            onOpened()
        }
    }

    private suspend fun openProjectInternal(project: ProjectEntity, openMainFile: Boolean) {
        projectManager.markOpened(project)
        preferences.update { it.copy(activeProjectId = project.id) }
        val root = File(project.path)
        processExecutor.setWorkingDirectory(root)
        val entries = fileRepository.listDirectory(root, root)
        val symbols = withContext(Dispatchers.IO) { CodeAnalyzer.extractProjectDartSymbols(root) }
        val deps = pubPackageManager.readDependencies(File(root, "pubspec.yaml"))

        _workspace.value = _workspace.value.copy(
            currentBrowseDir = root.absolutePath,
            directoryEntries = entries,
            projectSymbols = symbols,
            pubDependencies = deps,
            openTabs = emptyList(),
            activeTabIndex = -1
        )
        buildManager.scanArtifacts(project)
        previewManager.inspectProjectWidgetTree(project.path)

        if (openMainFile) {
            val mainDart = File(root, "lib/main.dart")
            val fallbackDart = File(root, "bin").listFiles()?.firstOrNull { it.extension == "dart" }
            val pubspec = File(root, "pubspec.yaml")
            val target = listOf(mainDart, fallbackDart, pubspec).firstOrNull { it != null && it.exists() }
            if (target != null) {
                openFileInEditor(target)
            }
        }
    }

    fun renameProject(project: ProjectEntity, newName: String) {
        viewModelScope.launch {
            projectManager.renameProject(project, newName).onSuccess { updated ->
                if (activeProject.value?.id == updated.id) {
                    openProjectInternal(updated, openMainFile = false)
                }
                emitMessage("Renamed project to ${updated.name}")
            }.onFailure { err ->
                emitMessage("Rename failed: ${err.message}")
            }
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            projectManager.deleteProject(project, deleteFiles = true)
            if (activeProject.value?.id == project.id) {
                _workspace.value = WorkspaceUiState()
            }
            emitMessage("Deleted ${project.name}")
        }
    }

    fun importProjectZip(uri: Uri) {
        viewModelScope.launch {
            val destRoot = File(settings.value.projectsDirectory.ifBlank { projectManager.defaultProjectsDir().absolutePath })
            projectManager.importZipProject(uri, destRoot).onSuccess { entity ->
                openProjectInternal(entity, openMainFile = true)
                emitMessage("Imported ${entity.name}")
            }.onFailure { err ->
                emitMessage("Import failed: ${err.message}")
            }
        }
    }

    fun exportProjectZip(project: ProjectEntity, outputUri: Uri) {
        viewModelScope.launch {
            projectManager.exportProjectZip(project, outputUri).onSuccess { count ->
                emitMessage("Exported $count files to ZIP")
            }.onFailure { err ->
                emitMessage("Export failed: ${err.message}")
            }
        }
    }

    // --- File Explorer ---

    fun browseDirectory(dir: File) {
        val root = activeProject.value?.let { File(it.path) } ?: return
        viewModelScope.launch {
            val entries = fileRepository.listDirectory(root, dir)
            _workspace.value = _workspace.value.copy(
                currentBrowseDir = dir.absolutePath,
                directoryEntries = entries
            )
        }
    }

    fun navigateUpDirectory() {
        val root = activeProject.value?.let { File(it.path) } ?: return
        val current = File(_workspace.value.currentBrowseDir)
        if (current.absolutePath != root.absolutePath && current.parentFile != null) {
            browseDirectory(current.parentFile!!)
        }
    }

    fun createFileInCurrentDir(name: String) {
        val currentDir = File(_workspace.value.currentBrowseDir)
        viewModelScope.launch {
            fileRepository.createFile(currentDir, name).onSuccess { created ->
                browseDirectory(currentDir)
                openFileInEditor(created)
                emitMessage("Created ${created.name}")
            }.onFailure { emitMessage("Error: ${it.message}") }
        }
    }

    fun createFolderInCurrentDir(name: String) {
        val currentDir = File(_workspace.value.currentBrowseDir)
        viewModelScope.launch {
            fileRepository.createFolder(currentDir, name).onSuccess { created ->
                browseDirectory(currentDir)
                emitMessage("Created folder ${created.name}")
            }.onFailure { emitMessage("Error: ${it.message}") }
        }
    }

    fun renameFileNode(node: FileNode, newName: String) {
        viewModelScope.launch {
            fileRepository.rename(File(node.path), newName).onSuccess { renamed ->
                val updatedTabs = _workspace.value.openTabs.map { tab ->
                    if (tab.filePath == node.path) {
                        tab.copy(
                            filePath = renamed.absolutePath,
                            fileName = renamed.name,
                            language = CodeLanguage.fromExtension(renamed.extension)
                        )
                    } else tab
                }
                _workspace.value = _workspace.value.copy(openTabs = updatedTabs)
                browseDirectory(File(_workspace.value.currentBrowseDir))
                emitMessage("Renamed to ${renamed.name}")
            }.onFailure { emitMessage("Rename error: ${it.message}") }
        }
    }

    fun deleteFileNode(node: FileNode) {
        viewModelScope.launch {
            fileRepository.delete(File(node.path)).onSuccess {
                val filteredTabs = _workspace.value.openTabs.filterNot { it.filePath == node.path }
                val nextIdx = if (filteredTabs.isEmpty()) -1 else _workspace.value.activeTabIndex.coerceAtMost(filteredTabs.lastIndex)
                _workspace.value = _workspace.value.copy(openTabs = filteredTabs, activeTabIndex = nextIdx)
                browseDirectory(File(_workspace.value.currentBrowseDir))
                emitMessage("Deleted ${node.name}")
            }.onFailure { emitMessage("Delete error: ${it.message}") }
        }
    }

    fun copyFileToClipboard(node: FileNode) {
        _workspace.value = _workspace.value.copy(clipboardFilePath = node.path)
        emitMessage("Copied ${node.name} to clipboard")
    }

    fun pasteClipboardIntoCurrentDir() {
        val srcPath = _workspace.value.clipboardFilePath ?: return
        val destDir = File(_workspace.value.currentBrowseDir)
        viewModelScope.launch {
            fileRepository.copyInto(File(srcPath), destDir).onSuccess { pasted ->
                browseDirectory(destDir)
                emitMessage("Pasted ${pasted.name}")
            }.onFailure { emitMessage("Paste failed: ${it.message}") }
        }
    }

    fun searchProjectFiles(query: String) {
        _workspace.value = _workspace.value.copy(fileSearchQuery = query)
        val root = activeProject.value?.let { File(it.path) } ?: return
        if (query.isBlank()) {
            _workspace.value = _workspace.value.copy(fileSearchMatches = emptyList())
            return
        }
        viewModelScope.launch {
            val matches = fileRepository.searchFiles(root, query)
            _workspace.value = _workspace.value.copy(fileSearchMatches = matches)
        }
    }

    // --- Code Editor ---

    fun openFileInEditor(file: File) {
        val existingIdx = _workspace.value.openTabs.indexOfFirst { it.filePath == file.absolutePath }
        if (existingIdx != -1) {
            _workspace.value = _workspace.value.copy(activeTabIndex = existingIdx)
            return
        }
        viewModelScope.launch {
            fileRepository.readFileText(file).onSuccess { text ->
                val lang = CodeLanguage.fromExtension(file.extension)
                val diagnostics = withContext(Dispatchers.Default) { CodeAnalyzer.analyze(text, lang) }
                val tab = EditorTab(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    language = lang,
                    value = TextFieldValue(text, TextRange(0)),
                    savedContent = text,
                    diagnostics = diagnostics
                )
                val nextTabs = _workspace.value.openTabs + tab
                _workspace.value = _workspace.value.copy(
                    openTabs = nextTabs,
                    activeTabIndex = nextTabs.lastIndex
                )
            }.onFailure { err ->
                emitMessage("Cannot open ${file.name}: ${err.message}")
            }
        }
    }

    fun selectTab(index: Int) {
        if (index in _workspace.value.openTabs.indices) {
            _workspace.value = _workspace.value.copy(activeTabIndex = index)
        }
    }

    fun closeTab(index: Int) {
        val tabs = _workspace.value.openTabs.toMutableList()
        if (index !in tabs.indices) return
        tabs.removeAt(index)
        val nextIdx = when {
            tabs.isEmpty() -> -1
            _workspace.value.activeTabIndex >= tabs.size -> tabs.lastIndex
            else -> _workspace.value.activeTabIndex
        }
        _workspace.value = _workspace.value.copy(openTabs = tabs, activeTabIndex = nextIdx)
    }

    fun onEditorValueChange(incoming: TextFieldValue) {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        val tabSize = settings.value.tabSize
        val processed = SmartEditorInput.processValueChange(tab.value, incoming, tabSize)

        val textChanged = processed.text != tab.value.text
        val nextUndo = if (textChanged) {
            (tab.undoStack + tab.value).takeLast(if (settings.value.lowMemoryMode) 25 else 60)
        } else tab.undoStack
        val nextRedo = if (textChanged) emptyList() else tab.redoStack

        val diagnostics = if (textChanged) {
            CodeAnalyzer.analyze(processed.text, tab.language)
        } else tab.diagnostics

        val updatedTab = tab.copy(
            value = processed,
            undoStack = nextUndo,
            redoStack = nextRedo,
            diagnostics = diagnostics
        )
        val nextTabs = _workspace.value.openTabs.toMutableList()
        nextTabs[idx] = updatedTab

        val completions = computeCompletions(processed, tab.language)
        _workspace.value = _workspace.value.copy(
            openTabs = nextTabs,
            completionCandidates = completions
        )

        if (textChanged && settings.value.autoSaveEnabled) {
            scheduleAutoSave(updatedTab.filePath)
        }
    }

    private fun computeCompletions(value: TextFieldValue, language: CodeLanguage): List<CompletionCandidate> {
        if (language != CodeLanguage.DART) return emptyList()
        val prefix = SmartEditorInput.currentWordPrefix(value)
        if (prefix.length < 2) return emptyList()
        val symbolCandidates = _workspace.value.projectSymbols.map {
            CompletionCandidate(it, it, "Symbol")
        }
        return (SmartEditorInput.FLUTTER_COMPLETIONS + symbolCandidates)
            .distinctBy { it.label }
            .filter { it.label.startsWith(prefix, ignoreCase = true) }
            .take(8)
    }

    fun applyCompletion(candidate: CompletionCandidate) {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        val updatedValue = SmartEditorInput.applyCompletion(tab.value, candidate)
        onEditorValueChange(updatedValue.copy())
        _workspace.value = _workspace.value.copy(completionCandidates = emptyList())
    }

    fun undoActiveTab() {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        val prev = tab.undoStack.lastOrNull() ?: return
        val nextTab = tab.copy(
            value = prev,
            undoStack = tab.undoStack.dropLast(1),
            redoStack = (tab.redoStack + tab.value).takeLast(40),
            diagnostics = CodeAnalyzer.analyze(prev.text, tab.language)
        )
        val nextTabs = _workspace.value.openTabs.toMutableList()
        nextTabs[idx] = nextTab
        _workspace.value = _workspace.value.copy(openTabs = nextTabs)
    }

    fun redoActiveTab() {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        val next = tab.redoStack.lastOrNull() ?: return
        val nextTab = tab.copy(
            value = next,
            undoStack = (tab.undoStack + tab.value).takeLast(60),
            redoStack = tab.redoStack.dropLast(1),
            diagnostics = CodeAnalyzer.analyze(next.text, tab.language)
        )
        val nextTabs = _workspace.value.openTabs.toMutableList()
        nextTabs[idx] = nextTab
        _workspace.value = _workspace.value.copy(openTabs = nextTabs)
    }

    fun formatActiveTab() {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        val formatted = CodeFormatter.format(tab.value.text, tab.language, settings.value.tabSize)
        onEditorValueChange(TextFieldValue(formatted, TextRange(formatted.length.coerceAtMost(tab.value.selection.start))))
        emitMessage("Formatted ${tab.fileName}")
    }

    fun saveActiveTab() {
        val idx = _workspace.value.activeTabIndex
        val tab = _workspace.value.openTabs.getOrNull(idx) ?: return
        saveTabInternal(tab.filePath)
    }

    private fun scheduleAutoSave(filePath: String) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1400L)
            saveTabInternal(filePath, silent = true)
        }
    }

    private fun saveTabInternal(filePath: String, silent: Boolean = false) {
        viewModelScope.launch {
            val idx = _workspace.value.openTabs.indexOfFirst { it.filePath == filePath }
            val tab = _workspace.value.openTabs.getOrNull(idx) ?: return@launch
            fileRepository.writeFileText(File(tab.filePath), tab.value.text).onSuccess {
                val updated = tab.copy(savedContent = tab.value.text)
                val nextTabs = _workspace.value.openTabs.toMutableList()
                if (idx in nextTabs.indices) {
                    nextTabs[idx] = updated
                    _workspace.value = _workspace.value.copy(openTabs = nextTabs)
                }
                if (tab.fileName == "main.dart") {
                    previewManager.inspectProjectWidgetTree(activeProject.value?.path)
                }
                if (tab.fileName == "pubspec.yaml") {
                    val deps = pubPackageManager.readDependencies(File(tab.filePath))
                    _workspace.value = _workspace.value.copy(pubDependencies = deps)
                }
                if (!silent) emitMessage("Saved ${tab.fileName}")
            }.onFailure { err ->
                emitMessage("Save failed: ${err.message}")
            }
        }
    }

    // --- Find & Replace ---

    fun toggleFindReplace() {
        val cur = _workspace.value.findReplace
        _workspace.value = _workspace.value.copy(findReplace = cur.copy(isVisible = !cur.isVisible))
        recalculateFindMatches()
    }

    fun updateFindQuery(query: String) {
        _workspace.value = _workspace.value.copy(
            findReplace = _workspace.value.findReplace.copy(findQuery = query, currentMatchIndex = 0)
        )
        recalculateFindMatches()
    }

    fun updateReplaceQuery(query: String) {
        _workspace.value = _workspace.value.copy(
            findReplace = _workspace.value.findReplace.copy(replaceQuery = query)
        )
    }

    fun toggleFindCaseSensitive() {
        val cur = _workspace.value.findReplace
        _workspace.value = _workspace.value.copy(
            findReplace = cur.copy(caseSensitive = !cur.caseSensitive, currentMatchIndex = 0)
        )
        recalculateFindMatches()
    }

    private fun recalculateFindMatches() {
        val tab = _workspace.value.activeTab ?: return
        val fr = _workspace.value.findReplace
        if (fr.findQuery.isEmpty()) {
            _workspace.value = _workspace.value.copy(findReplace = fr.copy(matchCount = 0))
            return
        }
        val matches = findAllOccurrences(tab.value.text, fr.findQuery, !fr.caseSensitive)
        _workspace.value = _workspace.value.copy(
            findReplace = fr.copy(
                matchCount = matches.size,
                currentMatchIndex = if (matches.isEmpty()) 0 else fr.currentMatchIndex.coerceIn(0, matches.lastIndex)
            )
        )
    }

    fun findNextMatch() {
        val tab = _workspace.value.activeTab ?: return
        val fr = _workspace.value.findReplace
        val matches = findAllOccurrences(tab.value.text, fr.findQuery, !fr.caseSensitive)
        if (matches.isEmpty()) return
        val nextIdx = (fr.currentMatchIndex + 1) % matches.size
        val start = matches[nextIdx]
        val end = start + fr.findQuery.length
        val tabIdx = _workspace.value.activeTabIndex
        val nextTabs = _workspace.value.openTabs.toMutableList()
        nextTabs[tabIdx] = tab.copy(value = tab.value.copy(selection = TextRange(start, end)))
        _workspace.value = _workspace.value.copy(
            openTabs = nextTabs,
            findReplace = fr.copy(matchCount = matches.size, currentMatchIndex = nextIdx)
        )
    }

    fun replaceAllMatches() {
        val tab = _workspace.value.activeTab ?: return
        val fr = _workspace.value.findReplace
        if (fr.findQuery.isEmpty()) return
        val replaced = tab.value.text.replace(fr.findQuery, fr.replaceQuery, ignoreCase = !fr.caseSensitive)
        onEditorValueChange(TextFieldValue(replaced, TextRange(0)))
        recalculateFindMatches()
        emitMessage("Replaced all matches of '${fr.findQuery}'")
    }

    private fun findAllOccurrences(text: String, query: String, ignoreCase: Boolean): List<Int> {
        if (query.isEmpty()) return emptyList()
        val list = mutableListOf<Int>()
        var idx = text.indexOf(query, 0, ignoreCase)
        while (idx >= 0) {
            list.add(idx)
            idx = text.indexOf(query, idx + query.length, ignoreCase)
        }
        return list
    }

    // --- Package Manager ---

    fun searchPubPackages(query: String) {
        viewModelScope.launch {
            _workspace.value = _workspace.value.copy(isPubSearching = true, pubError = null)
            pubPackageManager.searchPubDev(query).onSuccess { items ->
                _workspace.value = _workspace.value.copy(isPubSearching = false, pubSearchResults = items)
            }.onFailure { err ->
                _workspace.value = _workspace.value.copy(
                    isPubSearching = false,
                    pubError = err.message ?: "Failed to query pub.dev"
                )
            }
        }
    }

    fun addPubDependency(pkg: PubSearchResultItem, isDev: Boolean = false) {
        val root = activeProject.value?.let { File(it.path) } ?: return
        val pubspec = File(root, "pubspec.yaml")
        viewModelScope.launch {
            pubPackageManager.addOrUpdateDependency(pubspec, pkg.name, pkg.latestVersion, isDev)
                .onSuccess { updatedYaml ->
                    val deps = pubPackageManager.readDependencies(pubspec)
                    val updatedTabs = _workspace.value.openTabs.map { tab ->
                        if (tab.filePath == pubspec.absolutePath) {
                            tab.copy(value = TextFieldValue(updatedYaml), savedContent = updatedYaml)
                        } else tab
                    }
                    _workspace.value = _workspace.value.copy(pubDependencies = deps, openTabs = updatedTabs)
                    emitMessage("Added ${pkg.name}: ^${pkg.latestVersion} to pubspec.yaml")
                }
                .onFailure { err -> emitMessage("Failed updating pubspec.yaml: ${err.message}") }
        }
    }

    fun removePubDependency(packageName: String) {
        val root = activeProject.value?.let { File(it.path) } ?: return
        val pubspec = File(root, "pubspec.yaml")
        viewModelScope.launch {
            pubPackageManager.removeDependency(pubspec, packageName).onSuccess { updatedYaml ->
                val deps = pubPackageManager.readDependencies(pubspec)
                val updatedTabs = _workspace.value.openTabs.map { tab ->
                    if (tab.filePath == pubspec.absolutePath) {
                        tab.copy(value = TextFieldValue(updatedYaml), savedContent = updatedYaml)
                    } else tab
                }
                _workspace.value = _workspace.value.copy(pubDependencies = deps, openTabs = updatedTabs)
                emitMessage("Removed $packageName from pubspec.yaml")
            }
        }
    }

    // --- Terminal ---

    fun runTerminalCommand(command: String) {
        activeProject.value?.let { File(it.path) }?.takeIf { it.exists() }?.let {
            processExecutor.setWorkingDirectory(it)
        }
        processExecutor.executeAsync(
            scope = viewModelScope,
            rawCommand = command,
            shellPath = settings.value.terminalShellPath,
            customToolchainPrefix = settings.value.customToolchainPrefix
        )
    }

    fun stopTerminalProcess() {
        processExecutor.stopActiveProcess()
    }

    fun clearTerminal() {
        processExecutor.clearOutput()
    }

    // --- Build System ---

    fun startBuild(target: BuildTarget) {
        val project = activeProject.value
        if (project == null) {
            emitMessage("Open or create a Flutter project before building.")
            return
        }
        viewModelScope.launch {
            val record = buildManager.runBuild(
                project = project,
                target = target,
                shellPath = settings.value.terminalShellPath,
                customToolchainPrefix = settings.value.customToolchainPrefix
            )
            emitMessage(
                when (record.status) {
                    "SUCCESS" -> "Build succeeded!"
                    "ENVIRONMENT_BLOCKED" -> "Build blocked by host environment — see Build Logs"
                    else -> "Build finished (${record.status})"
                }
            )
        }
    }

    fun cancelBuild() {
        buildManager.cancelBuild()
    }

    fun scanBuildArtifacts() {
        viewModelScope.launch {
            buildManager.scanArtifacts(activeProject.value)
        }
    }

    fun exportBuildArtifact(artifact: BuildArtifact, destUri: Uri) {
        viewModelScope.launch {
            buildManager.exportArtifactToUri(artifact, destUri).onSuccess { bytes ->
                emitMessage("Exported ${artifact.fileName} (${bytes / 1024} KB)")
            }.onFailure { err ->
                emitMessage("Export failed: ${err.message}")
            }
        }
    }

    fun getShareArtifactIntent(artifact: BuildArtifact): Result<Intent> = buildManager.createShareIntent(artifact)

    fun getInstallArtifactIntent(artifact: BuildArtifact): Result<Intent> = buildManager.createInstallIntent(artifact)

    // --- Live Preview & VM Service ---

    fun updatePreviewVmUrl(url: String) = previewManager.updateVmUrl(url)
    fun updatePreviewAdbHost(host: String) = previewManager.updateAdbHost(host)
    fun connectVmService(url: String) = previewManager.connectVmService(url)
    fun disconnectVmService() = previewManager.disconnectVmService()
    fun hotReloadPreview() = previewManager.triggerHotReload()
    fun hotRestartPreview() = previewManager.triggerHotRestart()
    fun clearPreviewConsole() = previewManager.clearDebugLogs()
    fun refreshWidgetTree() = previewManager.inspectProjectWidgetTree(activeProject.value?.path)
    fun checkAdbDevices() = previewManager.checkAdbDevices(
        viewModelScope,
        settings.value.terminalShellPath,
        settings.value.customToolchainPrefix
    )
    fun connectAdbWireless(host: String) = previewManager.connectAdbWireless(
        viewModelScope,
        host,
        settings.value.terminalShellPath,
        settings.value.customToolchainPrefix
    )

    // --- Settings ---

    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        viewModelScope.launch {
            preferences.update(transform)
            refreshEnvironment()
        }
    }

    fun setEditorFontOption(option: EditorFontOption) {
        updateSettings { it.copy(editorFontFamily = option) }
    }

    fun clearAppCaches() {
        viewModelScope.launch(Dispatchers.IO) {
            getApplication<Application>().cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            emitMessage("Cleared temporary download and build caches")
        }
    }
}
