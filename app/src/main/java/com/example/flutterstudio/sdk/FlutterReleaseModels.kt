package com.example.flutterstudio.sdk

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class FlutterReleasesResponse(
    @Json(name = "base_url") val baseUrl: String = "https://storage.googleapis.com/flutter_infra_release/releases",
    @Json(name = "current_release") val currentRelease: CurrentRelease? = null,
    @Json(name = "releases") val releases: List<FlutterReleaseEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CurrentRelease(
    @Json(name = "stable") val stable: String? = null,
    @Json(name = "beta") val beta: String? = null,
    @Json(name = "dev") val dev: String? = null
)

@JsonClass(generateAdapter = true)
data class FlutterReleaseEntry(
    @Json(name = "hash") val hash: String = "",
    @Json(name = "channel") val channel: String = "",
    @Json(name = "version") val version: String = "",
    @Json(name = "dart_sdk_version") val dartSdkVersion: String? = null,
    @Json(name = "dart_sdk_arch") val dartSdkArch: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "archive") val archive: String = "",
    @Json(name = "sha256") val sha256: String? = null
)

@JsonClass(generateAdapter = true)
data class DartVersionResponse(
    @Json(name = "date") val date: String? = null,
    @Json(name = "version") val version: String = "",
    @Json(name = "revision") val revision: String? = null
)

enum class SdkKind {
    FLUTTER,
    DART_ARM64
}

enum class InstallStage {
    IDLE,
    DOWNLOADING,
    VERIFYING,
    EXTRACTING,
    CONFIGURING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class SdkInstallProgress(
    val sdkKind: SdkKind = SdkKind.FLUTTER,
    val targetVersion: String = "",
    val stage: InstallStage = InstallStage.IDLE,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val extractedFilesCount: Int = 0,
    val currentEntry: String = "",
    val message: String = "",
    val error: String? = null
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class InstalledSdkInfo(
    val id: String,
    val kind: SdkKind,
    val version: String,
    val dartVersion: String,
    val rootPath: String,
    val binaryPath: String,
    val sizeBytes: Long,
    val isVerifiedOnDisk: Boolean,
    val executableCheckDetail: String,
    val canExecuteDirectly: Boolean
)

data class DoctorCheckItem(
    val title: String,
    val status: DoctorStatus,
    val summary: String,
    val details: List<String> = emptyList()
)

enum class DoctorStatus {
    PASS,
    WARNING,
    BLOCKED
}

data class DeviceEnvironmentSnapshot(
    val deviceAbis: List<String> = emptyList(),
    val androidApiLevel: Int = 0,
    val androidVersion: String = "",
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val javaVersion: String = "",
    val javaVmName: String = "",
    val shellAvailable: Boolean = false,
    val termuxInstalled: Boolean = false,
    val termuxPrefixExists: Boolean = false,
    val customToolchainPath: String = "",
    val sdkDirectory: String = "",
    val sdkFootprintBytes: Long = 0L,
    val envVariables: Map<String, String> = emptyMap(),
    val doctorChecks: List<DoctorCheckItem> = emptyList()
)
