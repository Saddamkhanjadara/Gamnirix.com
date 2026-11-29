package com.example.flutterstudio.build

enum class BuildTarget(val title: String, val command: String, val outputHint: String) {
    DEBUG_APK("Debug APK", "flutter build apk --debug", "build/app/outputs/flutter-apk/app-debug.apk"),
    RELEASE_APK("Release APK", "flutter build apk --release", "build/app/outputs/flutter-apk/app-release.apk"),
    APP_BUNDLE("Android App Bundle", "flutter build appbundle --release", "build/app/outputs/bundle/release/app-release.aab")
}

data class BuildArtifact(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isBundle: Boolean,
    val packageId: String? = null,
    val versionName: String? = null
)

data class BuildSessionState(
    val isBuilding: Boolean = false,
    val activeTarget: BuildTarget = BuildTarget.DEBUG_APK,
    val stageLabel: String = "Idle",
    val logs: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val exitCode: Int? = null,
    val durationMs: Long = 0L,
    val artifacts: List<BuildArtifact> = emptyList()
)
