package com.example.flutterstudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.flutterstudio.ui.components.StatusPill
import com.example.flutterstudio.ui.screens.BuildManagerScreen
import com.example.flutterstudio.ui.screens.DashboardScreen
import com.example.flutterstudio.ui.screens.PreviewScreen
import com.example.flutterstudio.ui.screens.ProjectsScreen
import com.example.flutterstudio.ui.screens.SdkManagerScreen
import com.example.flutterstudio.ui.screens.SettingsScreen
import com.example.flutterstudio.ui.screens.TerminalScreen
import com.example.flutterstudio.ui.screens.WorkspaceScreen
import com.example.ui.theme.FlutterStudioTheme
import com.example.ui.theme.StudioPrimary
import com.example.ui.theme.StudioSecondary

object StudioRoutes {
    const val DASHBOARD = "dashboard"
    const val PROJECTS = "projects"
    const val WORKSPACE = "workspace"
    const val TERMINAL = "terminal"
    const val SDK = "sdk"
    const val BUILD = "build"
    const val PREVIEW = "preview"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PRIMARY_DESTINATIONS = listOf(
    NavDestination(StudioRoutes.DASHBOARD, "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(StudioRoutes.PROJECTS, "Projects", Icons.Filled.Folder, Icons.Outlined.Folder),
    NavDestination(StudioRoutes.WORKSPACE, "Editor", Icons.Filled.Code, Icons.Outlined.Code),
    NavDestination(StudioRoutes.TERMINAL, "Terminal", Icons.Filled.Terminal, Icons.Outlined.Terminal),
    NavDestination(StudioRoutes.SDK, "SDK", Icons.Filled.Download, Icons.Outlined.Download)
)

private val ALL_DESTINATIONS = PRIMARY_DESTINATIONS + listOf(
    NavDestination(StudioRoutes.BUILD, "Build", Icons.Filled.Build, Icons.Outlined.Build),
    NavDestination(StudioRoutes.PREVIEW, "Preview", Icons.Filled.Devices, Icons.Outlined.Devices),
    NavDestination(StudioRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlutterStudioApp(viewModel: StudioViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val recentBuilds by viewModel.recentBuilds.collectAsStateWithLifecycle()
    val installedSdks by viewModel.installedSdks.collectAsStateWithLifecycle()
    val installProgress by viewModel.sdkInstallProgress.collectAsStateWithLifecycle()
    val envSnapshot by viewModel.environmentSnapshot.collectAsStateWithLifecycle()
    val sdkCatalog by viewModel.sdkCatalog.collectAsStateWithLifecycle()
    val workspace by viewModel.workspace.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val processState by viewModel.processState.collectAsStateWithLifecycle()
    val terminalHistory by viewModel.terminalHistory.collectAsStateWithLifecycle()
    val buildState by viewModel.buildState.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var openCreateProjectModal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    FlutterStudioTheme(darkTheme = settings.isDarkTheme) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: StudioRoutes.DASHBOARD

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Flutter Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                activeProject?.let { proj ->
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(label = proj.name, color = StudioSecondary)
                                }
                            }
                        },
                        actions = {
                            if (!useRail) {
                                IconButton(
                                    onClick = { navigateTopLevel(StudioRoutes.BUILD) },
                                    modifier = Modifier.testTag("topbar_build_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Build,
                                        contentDescription = "Build Manager",
                                        tint = if (currentRoute == StudioRoutes.BUILD) StudioPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTopLevel(StudioRoutes.PREVIEW) },
                                    modifier = Modifier.testTag("topbar_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Devices,
                                        contentDescription = "Live Preview",
                                        tint = if (currentRoute == StudioRoutes.PREVIEW) StudioSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTopLevel(StudioRoutes.SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Settings",
                                        tint = if (currentRoute == StudioRoutes.SETTINGS) StudioPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            PRIMARY_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = StudioSecondary,
                                        selectedTextColor = StudioSecondary,
                                        indicatorColor = StudioPrimary.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            ALL_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) }
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = StudioRoutes.DASHBOARD,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(StudioRoutes.DASHBOARD) {
                                DashboardScreen(
                                    activeProject = activeProject,
                                    projects = projects,
                                    installedSdks = installedSdks,
                                    envSnapshot = envSnapshot,
                                    recentBuilds = recentBuilds,
                                    onCreateProjectClick = {
                                        openCreateProjectModal = true
                                        navigateTopLevel(StudioRoutes.PROJECTS)
                                    },
                                    onOpenProjectsClick = { navigateTopLevel(StudioRoutes.PROJECTS) },
                                    onOpenProjectInEditor = { project ->
                                        viewModel.openProject(project) {
                                            navigateTopLevel(StudioRoutes.WORKSPACE)
                                        }
                                    },
                                    onOpenTerminalClick = { navigateTopLevel(StudioRoutes.TERMINAL) },
                                    onOpenSdkManagerClick = { navigateTopLevel(StudioRoutes.SDK) },
                                    onOpenBuildClick = { navigateTopLevel(StudioRoutes.BUILD) }
                                )
                            }

                            composable(StudioRoutes.PROJECTS) {
                                ProjectsScreen(
                                    projects = projects,
                                    activeProject = activeProject,
                                    defaultProjectsDir = settings.projectsDirectory,
                                    installedSdks = installedSdks,
                                    openCreateDialogImmediately = openCreateProjectModal,
                                    onDismissCreateImmediate = { openCreateProjectModal = false },
                                    onCreateProject = { req ->
                                        viewModel.createProject(req) {
                                            navigateTopLevel(StudioRoutes.WORKSPACE)
                                        }
                                    },
                                    onOpenProject = { proj ->
                                        viewModel.openProject(proj) {
                                            navigateTopLevel(StudioRoutes.WORKSPACE)
                                        }
                                    },
                                    onRenameProject = viewModel::renameProject,
                                    onDeleteProject = viewModel::deleteProject,
                                    onImportZip = viewModel::importProjectZip,
                                    onExportZip = viewModel::exportProjectZip
                                )
                            }

                            composable(StudioRoutes.WORKSPACE) {
                                WorkspaceScreen(
                                    activeProject = activeProject,
                                    workspace = workspace,
                                    settings = settings,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::closeTab,
                                    onEditorValueChange = viewModel::onEditorValueChange,
                                    onApplyCompletion = viewModel::applyCompletion,
                                    onUndo = viewModel::undoActiveTab,
                                    onRedo = viewModel::redoActiveTab,
                                    onFormat = viewModel::formatActiveTab,
                                    onSave = viewModel::saveActiveTab,
                                    onToggleFindReplace = viewModel::toggleFindReplace,
                                    onFindQueryChange = viewModel::updateFindQuery,
                                    onReplaceQueryChange = viewModel::updateReplaceQuery,
                                    onToggleFindCaseSensitive = viewModel::toggleFindCaseSensitive,
                                    onFindNext = viewModel::findNextMatch,
                                    onReplaceAll = viewModel::replaceAllMatches,
                                    onBrowseDirectory = viewModel::browseDirectory,
                                    onNavigateUp = viewModel::navigateUpDirectory,
                                    onOpenFile = viewModel::openFileInEditor,
                                    onCreateFile = viewModel::createFileInCurrentDir,
                                    onCreateFolder = viewModel::createFolderInCurrentDir,
                                    onRenameNode = viewModel::renameFileNode,
                                    onDeleteNode = viewModel::deleteFileNode,
                                    onCopyNode = viewModel::copyFileToClipboard,
                                    onPasteClipboard = viewModel::pasteClipboardIntoCurrentDir,
                                    onSearchFiles = viewModel::searchProjectFiles,
                                    onSearchPubDev = viewModel::searchPubPackages,
                                    onAddPubPackage = viewModel::addPubDependency,
                                    onRemovePubPackage = viewModel::removePubDependency,
                                    onRunPubGet = {
                                        viewModel.runTerminalCommand("flutter pub get")
                                        navigateTopLevel(StudioRoutes.TERMINAL)
                                    },
                                    onNavigateToProjects = { navigateTopLevel(StudioRoutes.PROJECTS) }
                                )
                            }

                            composable(StudioRoutes.TERMINAL) {
                                TerminalScreen(
                                    lines = terminalLines,
                                    sessionState = processState,
                                    history = terminalHistory,
                                    settings = settings,
                                    onExecuteCommand = viewModel::runTerminalCommand,
                                    onStopProcess = viewModel::stopTerminalProcess,
                                    onClearOutput = viewModel::clearTerminal
                                )
                            }

                            composable(StudioRoutes.SDK) {
                                SdkManagerScreen(
                                    settings = settings,
                                    installedSdks = installedSdks,
                                    installProgress = installProgress,
                                    envSnapshot = envSnapshot,
                                    catalog = sdkCatalog,
                                    onRefreshEnvironment = { viewModel.refreshEnvironment() },
                                    onLoadCatalog = viewModel::loadOfficialSdkCatalog,
                                    onChannelSelected = viewModel::setSdkCatalogChannel,
                                    onInstallFlutterRelease = viewModel::installFlutterSdk,
                                    onInstallDartArm64 = viewModel::installDartArm64Sdk,
                                    onCancelInstall = viewModel::cancelSdkInstall,
                                    onSelectActiveSdk = viewModel::selectActiveSdk,
                                    onDeleteSdk = viewModel::deleteInstalledSdk
                                )
                            }

                            composable(StudioRoutes.BUILD) {
                                BuildManagerScreen(
                                    activeProject = activeProject,
                                    buildState = buildState,
                                    recentBuilds = recentBuilds,
                                    onStartBuild = viewModel::startBuild,
                                    onCancelBuild = viewModel::cancelBuild,
                                    onScanArtifacts = viewModel::scanBuildArtifacts,
                                    onExportArtifact = viewModel::exportBuildArtifact,
                                    onCreateShareIntent = viewModel::getShareArtifactIntent,
                                    onCreateInstallIntent = viewModel::getInstallArtifactIntent,
                                    onShowMessage = viewModel::emitMessage
                                )
                            }

                            composable(StudioRoutes.PREVIEW) {
                                PreviewScreen(
                                    activeProject = activeProject,
                                    previewState = previewState,
                                    onVmUrlChange = viewModel::updatePreviewVmUrl,
                                    onAdbHostChange = viewModel::updatePreviewAdbHost,
                                    onConnectVm = viewModel::connectVmService,
                                    onDisconnectVm = viewModel::disconnectVmService,
                                    onHotReload = viewModel::hotReloadPreview,
                                    onHotRestart = viewModel::hotRestartPreview,
                                    onCheckAdbDevices = viewModel::checkAdbDevices,
                                    onConnectAdbWireless = viewModel::connectAdbWireless,
                                    onClearLogs = viewModel::clearPreviewConsole,
                                    onRefreshWidgetTree = viewModel::refreshWidgetTree
                                )
                            }

                            composable(StudioRoutes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onSelectFontOption = viewModel::setEditorFontOption,
                                    onClearCaches = viewModel::clearAppCaches
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
