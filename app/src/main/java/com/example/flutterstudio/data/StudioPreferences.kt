package com.example.flutterstudio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "flutter_studio_settings")

enum class EditorFontOption(val displayName: String) {
    JETBRAINS_MONO("JetBrains Mono"),
    SYSTEM_MONOSPACE("System Monospace"),
    INTER_SANS("Inter Sans")
}

data class StudioSettings(
    val isDarkTheme: Boolean = true,
    val editorFontSizeSp: Int = 13,
    val editorFontFamily: EditorFontOption = EditorFontOption.JETBRAINS_MONO,
    val tabSize: Int = 2,
    val autoSaveEnabled: Boolean = true,
    val terminalFontSizeSp: Int = 12,
    val terminalShellPath: String = "/system/bin/sh",
    val customToolchainPrefix: String = "",
    val sdkDirectory: String = "",
    val projectsDirectory: String = "",
    val buildOutputSubdir: String = "build/app/outputs/flutter-apk",
    val activeProjectId: String? = null,
    val selectedFlutterVersion: String = "",
    val selectedDartVersion: String = "",
    val lowMemoryMode: Boolean = false
)

class StudioPreferences(private val context: Context) {

    private val defaultSdkDir: String
        get() = File(context.filesDir, "FlutterStudio/sdk").absolutePath

    private val defaultProjectsDir: String
        get() = File(context.filesDir, "FlutterStudio/projects").absolutePath

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_FONT_FAMILY = stringPreferencesKey("editor_font_family")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val TERMINAL_FONT_SIZE = intPreferencesKey("terminal_font_size")
        val TERMINAL_SHELL_PATH = stringPreferencesKey("terminal_shell_path")
        val CUSTOM_TOOLCHAIN_PREFIX = stringPreferencesKey("custom_toolchain_prefix")
        val SDK_DIRECTORY = stringPreferencesKey("sdk_directory")
        val PROJECTS_DIRECTORY = stringPreferencesKey("projects_directory")
        val BUILD_OUTPUT_SUBDIR = stringPreferencesKey("build_output_subdir")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val SELECTED_FLUTTER_VERSION = stringPreferencesKey("selected_flutter_version")
        val SELECTED_DART_VERSION = stringPreferencesKey("selected_dart_version")
        val LOW_MEMORY_MODE = booleanPreferencesKey("low_memory_mode")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val fontName = prefs[Keys.EDITOR_FONT_FAMILY] ?: EditorFontOption.JETBRAINS_MONO.name
        val fontOption = runCatching { EditorFontOption.valueOf(fontName) }
            .getOrDefault(EditorFontOption.JETBRAINS_MONO)

        StudioSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            editorFontSizeSp = (prefs[Keys.EDITOR_FONT_SIZE] ?: 13).coerceIn(10, 22),
            editorFontFamily = fontOption,
            tabSize = (prefs[Keys.TAB_SIZE] ?: 2).let { if (it == 4) 4 else 2 },
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            terminalFontSizeSp = (prefs[Keys.TERMINAL_FONT_SIZE] ?: 12).coerceIn(10, 20),
            terminalShellPath = prefs[Keys.TERMINAL_SHELL_PATH] ?: "/system/bin/sh",
            customToolchainPrefix = prefs[Keys.CUSTOM_TOOLCHAIN_PREFIX] ?: "",
            sdkDirectory = prefs[Keys.SDK_DIRECTORY] ?: defaultSdkDir,
            projectsDirectory = prefs[Keys.PROJECTS_DIRECTORY] ?: defaultProjectsDir,
            buildOutputSubdir = prefs[Keys.BUILD_OUTPUT_SUBDIR] ?: "build/app/outputs/flutter-apk",
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID],
            selectedFlutterVersion = prefs[Keys.SELECTED_FLUTTER_VERSION] ?: "",
            selectedDartVersion = prefs[Keys.SELECTED_DART_VERSION] ?: "",
            lowMemoryMode = prefs[Keys.LOW_MEMORY_MODE] ?: false
        )
    }

    suspend fun update(transform: (StudioSettings) -> StudioSettings) {
        context.studioDataStore.edit { prefs ->
            val current = StudioSettings(
                isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
                editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
                editorFontFamily = runCatching {
                    EditorFontOption.valueOf(prefs[Keys.EDITOR_FONT_FAMILY] ?: EditorFontOption.JETBRAINS_MONO.name)
                }.getOrDefault(EditorFontOption.JETBRAINS_MONO),
                tabSize = prefs[Keys.TAB_SIZE] ?: 2,
                autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
                terminalFontSizeSp = prefs[Keys.TERMINAL_FONT_SIZE] ?: 12,
                terminalShellPath = prefs[Keys.TERMINAL_SHELL_PATH] ?: "/system/bin/sh",
                customToolchainPrefix = prefs[Keys.CUSTOM_TOOLCHAIN_PREFIX] ?: "",
                sdkDirectory = prefs[Keys.SDK_DIRECTORY] ?: defaultSdkDir,
                projectsDirectory = prefs[Keys.PROJECTS_DIRECTORY] ?: defaultProjectsDir,
                buildOutputSubdir = prefs[Keys.BUILD_OUTPUT_SUBDIR] ?: "build/app/outputs/flutter-apk",
                activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID],
                selectedFlutterVersion = prefs[Keys.SELECTED_FLUTTER_VERSION] ?: "",
                selectedDartVersion = prefs[Keys.SELECTED_DART_VERSION] ?: "",
                lowMemoryMode = prefs[Keys.LOW_MEMORY_MODE] ?: false
            )
            val next = transform(current)
            prefs[Keys.DARK_THEME] = next.isDarkTheme
            prefs[Keys.EDITOR_FONT_SIZE] = next.editorFontSizeSp
            prefs[Keys.EDITOR_FONT_FAMILY] = next.editorFontFamily.name
            prefs[Keys.TAB_SIZE] = next.tabSize
            prefs[Keys.AUTO_SAVE] = next.autoSaveEnabled
            prefs[Keys.TERMINAL_FONT_SIZE] = next.terminalFontSizeSp
            prefs[Keys.TERMINAL_SHELL_PATH] = next.terminalShellPath
            prefs[Keys.CUSTOM_TOOLCHAIN_PREFIX] = next.customToolchainPrefix
            prefs[Keys.SDK_DIRECTORY] = next.sdkDirectory
            prefs[Keys.PROJECTS_DIRECTORY] = next.projectsDirectory
            prefs[Keys.BUILD_OUTPUT_SUBDIR] = next.buildOutputSubdir
            if (next.activeProjectId != null) {
                prefs[Keys.ACTIVE_PROJECT_ID] = next.activeProjectId
            } else {
                prefs.remove(Keys.ACTIVE_PROJECT_ID)
            }
            prefs[Keys.SELECTED_FLUTTER_VERSION] = next.selectedFlutterVersion
            prefs[Keys.SELECTED_DART_VERSION] = next.selectedDartVersion
            prefs[Keys.LOW_MEMORY_MODE] = next.lowMemoryMode
        }
    }
}
