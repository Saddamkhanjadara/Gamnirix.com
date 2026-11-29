package com.example.flutterstudio.sdk

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

class SdkManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val releasesAdapter = moshi.adapter(FlutterReleasesResponse::class.java)
    private val dartVersionAdapter = moshi.adapter(DartVersionResponse::class.java)

    private val _installProgress = MutableStateFlow(SdkInstallProgress())
    val installProgress: StateFlow<SdkInstallProgress> = _installProgress.asStateFlow()

    private val _installedSdks = MutableStateFlow<List<InstalledSdkInfo>>(emptyList())
    val installedSdks: StateFlow<List<InstalledSdkInfo>> = _installedSdks.asStateFlow()

    private val _environmentSnapshot = MutableStateFlow(DeviceEnvironmentSnapshot())
    val environmentSnapshot: StateFlow<DeviceEnvironmentSnapshot> = _environmentSnapshot.asStateFlow()

    @Volatile
    private var activeInstallJob: Job? = null

    fun defaultSdkRoot(): File = File(context.filesDir, "FlutterStudio/sdk")

    suspend fun fetchOfficialFlutterReleases(): Result<FlutterReleasesResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://storage.googleapis.com/flutter_infra_release/releases/releases_linux.json")
                .header("User-Agent", "FlutterStudio-Android/1.0")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: Failed to fetch Flutter releases manifest")
                }
                val body = response.body?.string() ?: throw IOException("Empty releases response")
                releasesAdapter.fromJson(body) ?: throw IOException("Unable to parse releases_linux.json")
            }
        }
    }

    suspend fun fetchLatestDartArm64Version(channel: String = "stable"): Result<DartVersionResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://storage.googleapis.com/dart-archive/channels/$channel/release/latest/VERSION")
                .header("User-Agent", "FlutterStudio-Android/1.0")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: Failed to fetch Dart SDK version")
                }
                val body = response.body?.string() ?: throw IOException("Empty Dart VERSION response")
                dartVersionAdapter.fromJson(body) ?: throw IOException("Unable to parse Dart VERSION JSON")
            }
        }
    }

    suspend fun installFlutterSdk(
        release: FlutterReleaseEntry,
        baseUrl: String,
        sdkRootDir: File = defaultSdkRoot()
    ): Result<InstalledSdkInfo> = withContext(Dispatchers.IO) {
        activeInstallJob = currentCoroutineContext()[Job]
        val downloadUrl = if (release.archive.startsWith("http")) {
            release.archive
        } else {
            "${baseUrl.trimEnd('/')}/${release.archive.trimStart('/')}"
        }
        val archiveFile = File(context.cacheDir, "flutter_${release.version.replace('/', '_')}.tar.xz")
        val targetVersionDir = File(sdkRootDir, "flutter/${release.version}")

        try {
            sdkRootDir.mkdirs()
            downloadFileWithProgress(
                url = downloadUrl,
                destination = archiveFile,
                sdkKind = SdkKind.FLUTTER,
                version = release.version
            )

            if (!release.sha256.isNullOrBlank()) {
                _installProgress.value = _installProgress.value.copy(
                    stage = InstallStage.VERIFYING,
                    message = "Verifying SHA-256 checksum..."
                )
                val actualSha256 = computeSha256(archiveFile)
                if (!actualSha256.equals(release.sha256, ignoreCase = true)) {
                    throw IOException("SHA-256 mismatch: expected ${release.sha256}, got $actualSha256")
                }
            }

            if (targetVersionDir.exists()) {
                targetVersionDir.deleteRecursively()
            }
            targetVersionDir.mkdirs()

            extractTarXz(
                archiveFile = archiveFile,
                destinationRoot = targetVersionDir,
                stripLeadingDirectory = "flutter",
                sdkKind = SdkKind.FLUTTER,
                version = release.version
            )

            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.CONFIGURING,
                message = "Configuring executable permissions and environment paths..."
            )
            configureExecutableBits(File(targetVersionDir, "bin"))
            configureExecutableBits(File(targetVersionDir, "bin/cache/dart-sdk/bin"))

            val info = inspectFlutterSdkDirectory(targetVersionDir)
                ?: throw IOException("Extracted archive is missing expected Flutter SDK structure")

            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.COMPLETED,
                message = "Flutter ${info.version} installed at ${info.rootPath}"
            )
            scanInstalledSdks(sdkRootDir)
            Result.success(info)
        } catch (ce: CancellationException) {
            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.CANCELLED,
                message = "Installation cancelled",
                error = null
            )
            throw ce
        } catch (t: Throwable) {
            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.FAILED,
                message = "Installation failed",
                error = t.message ?: t.javaClass.simpleName
            )
            Result.failure(t)
        } finally {
            archiveFile.delete()
            activeInstallJob = null
        }
    }

    suspend fun installDartArm64Sdk(
        channel: String = "stable",
        versionLabel: String,
        sdkRootDir: File = defaultSdkRoot()
    ): Result<InstalledSdkInfo> = withContext(Dispatchers.IO) {
        activeInstallJob = currentCoroutineContext()[Job]
        val downloadUrl =
            "https://storage.googleapis.com/dart-archive/channels/$channel/release/latest/sdk/dartsdk-linux-arm64-release.zip"
        val archiveFile = File(context.cacheDir, "dart_arm64_${versionLabel}.zip")
        val targetVersionDir = File(sdkRootDir, "dart/$versionLabel")

        try {
            sdkRootDir.mkdirs()
            downloadFileWithProgress(
                url = downloadUrl,
                destination = archiveFile,
                sdkKind = SdkKind.DART_ARM64,
                version = versionLabel
            )

            if (targetVersionDir.exists()) {
                targetVersionDir.deleteRecursively()
            }
            targetVersionDir.mkdirs()

            extractZip(
                archiveFile = archiveFile,
                destinationRoot = targetVersionDir,
                stripLeadingDirectory = "dart-sdk",
                sdkKind = SdkKind.DART_ARM64,
                version = versionLabel
            )

            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.CONFIGURING,
                message = "Configuring Dart ARM64 binary permissions..."
            )
            configureExecutableBits(File(targetVersionDir, "bin"))

            val info = inspectDartSdkDirectory(targetVersionDir)
                ?: throw IOException("Extracted Dart SDK missing bin/dart")

            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.COMPLETED,
                message = "Dart ARM64 ${info.version} installed at ${info.rootPath}"
            )
            scanInstalledSdks(sdkRootDir)
            Result.success(info)
        } catch (ce: CancellationException) {
            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.CANCELLED,
                message = "Download cancelled"
            )
            throw ce
        } catch (t: Throwable) {
            _installProgress.value = _installProgress.value.copy(
                stage = InstallStage.FAILED,
                message = "Dart SDK install failed",
                error = t.message ?: t.javaClass.simpleName
            )
            Result.failure(t)
        } finally {
            archiveFile.delete()
            activeInstallJob = null
        }
    }

    fun cancelActiveInstallation() {
        activeInstallJob?.cancel()
    }

    fun resetProgress() {
        _installProgress.value = SdkInstallProgress()
    }

    private suspend fun downloadFileWithProgress(
        url: String,
        destination: File,
        sdkKind: SdkKind,
        version: String
    ) {
        _installProgress.value = SdkInstallProgress(
            sdkKind = sdkKind,
            targetVersion = version,
            stage = InstallStage.DOWNLOADING,
            message = "Connecting to storage.googleapis.com..."
        )

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "FlutterStudio-Android/1.0")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val body = response.body ?: throw IOException("Empty download stream")
            val totalBytes = body.contentLength()
            var downloaded = 0L
            val buffer = ByteArray(32 * 1024)
            var lastUiEmit = 0L

            body.byteStream().use { input ->
                FileOutputStream(destination).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastUiEmit >= 120L) {
                            lastUiEmit = now
                            _installProgress.value = SdkInstallProgress(
                                sdkKind = sdkKind,
                                targetVersion = version,
                                stage = InstallStage.DOWNLOADING,
                                bytesDownloaded = downloaded,
                                totalBytes = totalBytes,
                                message = "Downloading official archive..."
                            )
                        }
                    }
                }
            }
            _installProgress.value = _installProgress.value.copy(
                bytesDownloaded = downloaded,
                totalBytes = if (totalBytes > 0) totalBytes else downloaded
            )
        }
    }

    private suspend fun extractTarXz(
        archiveFile: File,
        destinationRoot: File,
        stripLeadingDirectory: String,
        sdkKind: SdkKind,
        version: String
    ) {
        val canonicalRoot = destinationRoot.canonicalPath + File.separator
        var fileCount = 0
        var lastEmit = 0L

        BufferedInputStream(FileInputStream(archiveFile), 64 * 1024).use { buffered ->
            XZCompressorInputStream(buffered).use { xzIn ->
                TarArchiveInputStream(xzIn).use { tarIn ->
                    val buffer = ByteArray(32 * 1024)
                    var entry: TarArchiveEntry? = tarIn.nextEntry
                    while (entry != null) {
                        currentCoroutineContext().ensureActive()
                        val rawName = entry.name.trimStart('.', '/')
                        val cleanName = if (rawName.startsWith("$stripLeadingDirectory/")) {
                            rawName.removePrefix("$stripLeadingDirectory/")
                        } else if (rawName == stripLeadingDirectory) {
                            ""
                        } else {
                            rawName
                        }

                        if (cleanName.isNotEmpty()) {
                            val outFile = File(destinationRoot, cleanName)
                            if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                                throw SecurityException("Blocked unsafe tar path: ${entry.name}")
                            }

                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else if (entry.isSymbolicLink) {
                                outFile.parentFile?.mkdirs()
                                // Attempt native POSIX symlink; fallback cleanly if filesystem forbids it
                                runCatching {
                                    android.system.Os.symlink(entry.linkName, outFile.absolutePath)
                                }
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { out ->
                                    while (true) {
                                        val len = tarIn.read(buffer)
                                        if (len <= 0) break
                                        out.write(buffer, 0, len)
                                    }
                                }
                                if ((entry.mode and 0x49) != 0) {
                                    outFile.setExecutable(true, false)
                                }
                            }
                            fileCount++
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                _installProgress.value = _installProgress.value.copy(
                                    sdkKind = sdkKind,
                                    targetVersion = version,
                                    stage = InstallStage.EXTRACTING,
                                    extractedFilesCount = fileCount,
                                    currentEntry = cleanName,
                                    message = "Extracting $fileCount files..."
                                )
                            }
                        }
                        entry = tarIn.nextEntry
                    }
                }
            }
        }
    }

    private suspend fun extractZip(
        archiveFile: File,
        destinationRoot: File,
        stripLeadingDirectory: String,
        sdkKind: SdkKind,
        version: String
    ) {
        val canonicalRoot = destinationRoot.canonicalPath + File.separator
        var fileCount = 0
        var lastEmit = 0L

        ZipInputStream(BufferedInputStream(FileInputStream(archiveFile), 64 * 1024)).use { zipIn ->
            val buffer = ByteArray(32 * 1024)
            var entry = zipIn.nextEntry
            while (entry != null) {
                currentCoroutineContext().ensureActive()
                val rawName = entry.name.trimStart('.', '/')
                val cleanName = if (rawName.startsWith("$stripLeadingDirectory/")) {
                    rawName.removePrefix("$stripLeadingDirectory/")
                } else if (rawName == stripLeadingDirectory) {
                    ""
                } else {
                    rawName
                }

                if (cleanName.isNotEmpty()) {
                    val outFile = File(destinationRoot, cleanName)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("Blocked unsafe zip path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out ->
                            while (true) {
                                val len = zipIn.read(buffer)
                                if (len <= 0) break
                                out.write(buffer, 0, len)
                            }
                        }
                        if (cleanName.startsWith("bin/")) {
                            outFile.setExecutable(true, false)
                        }
                    }
                    fileCount++
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 100L) {
                        lastEmit = now
                        _installProgress.value = _installProgress.value.copy(
                            sdkKind = sdkKind,
                            targetVersion = version,
                            stage = InstallStage.EXTRACTING,
                            extractedFilesCount = fileCount,
                            currentEntry = cleanName,
                            message = "Extracting $fileCount files..."
                        )
                    }
                }
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
        }
    }

    private fun configureExecutableBits(binDir: File) {
        if (!binDir.exists() || !binDir.isDirectory) return
        binDir.listFiles()?.forEach { file ->
            if (file.isFile) {
                file.setExecutable(true, false)
            }
        }
    }

    suspend fun scanInstalledSdks(sdkRootDir: File = defaultSdkRoot()): List<InstalledSdkInfo> =
        withContext(Dispatchers.IO) {
            val found = mutableListOf<InstalledSdkInfo>()
            val flutterDir = File(sdkRootDir, "flutter")
            if (flutterDir.exists() && flutterDir.isDirectory) {
                flutterDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    inspectFlutterSdkDirectory(dir)?.let { found.add(it) }
                }
            }
            val dartDir = File(sdkRootDir, "dart")
            if (dartDir.exists() && dartDir.isDirectory) {
                dartDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    inspectDartSdkDirectory(dir)?.let { found.add(it) }
                }
            }
            _installedSdks.value = found.sortedByDescending { it.version }
            found
        }

    suspend fun deleteSdk(info: InstalledSdkInfo, sdkRootDir: File = defaultSdkRoot()): Boolean =
        withContext(Dispatchers.IO) {
            val deleted = File(info.rootPath).deleteRecursively()
            scanInstalledSdks(sdkRootDir)
            deleted
        }

    private fun inspectFlutterSdkDirectory(dir: File): InstalledSdkInfo? {
        val flutterBin = File(dir, "bin/flutter")
        val versionFile = File(dir, "version")
        val pubspec = File(dir, "packages/flutter/pubspec.yaml")
        if (!flutterBin.exists() && !pubspec.exists()) return null

        val flutterVersion = if (versionFile.exists()) {
            versionFile.readText().trim().ifEmpty { dir.name }
        } else {
            dir.name
        }
        val dartVersionFile = File(dir, "bin/cache/dart-sdk/version")
        val dartVersion = if (dartVersionFile.exists()) {
            dartVersionFile.readText().trim()
        } else {
            "Bundled on first precache"
        }

        val dartBin = File(dir, "bin/cache/dart-sdk/bin/dart")
        val (canExec, execDetail) = probeBinaryExecution(if (dartBin.exists()) dartBin else flutterBin)

        return InstalledSdkInfo(
            id = "flutter_$flutterVersion",
            kind = SdkKind.FLUTTER,
            version = flutterVersion,
            dartVersion = dartVersion,
            rootPath = dir.absolutePath,
            binaryPath = flutterBin.absolutePath,
            sizeBytes = calculateDirectorySize(dir),
            isVerifiedOnDisk = flutterBin.exists() && pubspec.exists(),
            executableCheckDetail = execDetail,
            canExecuteDirectly = canExec
        )
    }

    private fun inspectDartSdkDirectory(dir: File): InstalledSdkInfo? {
        val dartBin = File(dir, "bin/dart")
        if (!dartBin.exists()) return null
        val versionFile = File(dir, "version")
        val version = if (versionFile.exists()) versionFile.readText().trim() else dir.name
        val (canExec, execDetail) = probeBinaryExecution(dartBin)

        return InstalledSdkInfo(
            id = "dart_$version",
            kind = SdkKind.DART_ARM64,
            version = version,
            dartVersion = version,
            rootPath = dir.absolutePath,
            binaryPath = dartBin.absolutePath,
            sizeBytes = calculateDirectorySize(dir),
            isVerifiedOnDisk = dartBin.exists(),
            executableCheckDetail = execDetail,
            canExecuteDirectly = canExec
        )
    }

    private fun probeBinaryExecution(binary: File): Pair<Boolean, String> {
        if (!binary.exists()) return false to "Binary missing at ${binary.absolutePath}"
        return try {
            val process = ProcessBuilder(binary.absolutePath, "--version")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            val code = process.waitFor()
            if (code == 0) {
                true to output.ifEmpty { "Executed cleanly (exit 0)" }
            } else {
                false to "Exit $code: ${output.take(180)}"
            }
        } catch (e: IOException) {
            val msg = e.message ?: "IOException"
            val hint = when {
                msg.contains("Permission denied", ignoreCase = true) || msg.contains("error=13") ->
                    "Blocked by Android SELinux W^X (app_data_file noexec on API 29+). Requires PRoot/Termux toolchain bridge."
                msg.contains("No such file", ignoreCase = true) || msg.contains("error=2") ->
                    "Missing Linux dynamic linker (/lib/ld-linux-*) or incompatible x86_64/glibc ELF on Android Bionic."
                else -> msg
            }
            false to hint
        }
    }

    suspend fun refreshEnvironmentSnapshot(
        sdkRootDir: File,
        projectsDir: File,
        customToolchainPrefix: String,
        selectedFlutterPath: String?,
        selectedDartPath: String?
    ): DeviceEnvironmentSnapshot = withContext(Dispatchers.IO) {
        val sdks = scanInstalledSdks(sdkRootDir)
        val activeFlutter = sdks.firstOrNull { it.kind == SdkKind.FLUTTER && (selectedFlutterPath.isNullOrBlank() || it.rootPath == selectedFlutterPath) }
        val activeDart = sdks.firstOrNull { it.kind == SdkKind.DART_ARM64 && (selectedDartPath.isNullOrBlank() || it.rootPath == selectedDartPath) }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeBytes = statFs.availableBytes
        val totalBytes = statFs.totalBytes

        val termuxInstalled = runCatching {
            context.packageManager.getPackageInfo("com.termux", 0)
            true
        }.getOrDefault(false)
        val termuxUsr = File("/data/data/com.termux/files/usr/bin")
        val termuxExists = termuxUsr.exists() && termuxUsr.isDirectory

        val pubCache = File(sdkRootDir, ".pub-cache").apply { mkdirs() }
        val gradleHome = File(sdkRootDir, ".gradle").apply { mkdirs() }

        val pathSegments = buildList {
            activeFlutter?.let { add("${it.rootPath}/bin") }
            activeDart?.let { add("${it.rootPath}/bin") }
            if (customToolchainPrefix.isNotBlank()) add("${customToolchainPrefix.trimEnd('/')}/bin")
            if (termuxExists) add(termuxUsr.absolutePath)
            add("/system/bin")
            add("/system/xbin")
        }.joinToString(":")

        val envMap = linkedMapOf(
            "FLUTTER_ROOT" to (activeFlutter?.rootPath ?: "(not installed)"),
            "DART_SDK" to (activeDart?.rootPath ?: activeFlutter?.let { "${it.rootPath}/bin/cache/dart-sdk" } ?: "(not installed)"),
            "PUB_CACHE" to pubCache.absolutePath,
            "GRADLE_USER_HOME" to gradleHome.absolutePath,
            "PROJECTS_DIR" to projectsDir.absolutePath,
            "PATH" to pathSegments,
            "JAVA_HOME" to (System.getProperty("java.home") ?: "/system"),
            "TERM" to "xterm-256color"
        )

        val shellOk = File("/system/bin/sh").exists()
        val sdkFootprint = calculateDirectorySize(sdkRootDir)

        val checks = buildList {
            add(
                DoctorCheckItem(
                    title = "Flutter SDK Archive & Tree",
                    status = when {
                        activeFlutter == null -> DoctorStatus.WARNING
                        activeFlutter.canExecuteDirectly -> DoctorStatus.PASS
                        else -> DoctorStatus.BLOCKED
                    },
                    summary = when {
                        activeFlutter == null -> "No Flutter SDK downloaded yet in ${sdkRootDir.absolutePath}"
                        activeFlutter.canExecuteDirectly -> "Flutter ${activeFlutter.version} verified & executable"
                        else -> "Flutter ${activeFlutter.version} extracted on disk, host execution blocked"
                    },
                    details = buildList {
                        if (activeFlutter != null) {
                            add("Root: ${activeFlutter.rootPath}")
                            add("Dart bundled: ${activeFlutter.dartVersion}")
                            add("Host probe: ${activeFlutter.executableCheckDetail}")
                        } else {
                            add("Use SDK Manager to download an official Flutter release.")
                        }
                    }
                )
            )

            add(
                DoctorCheckItem(
                    title = "Dart SDK (Linux ARM64)",
                    status = when {
                        activeDart == null -> DoctorStatus.WARNING
                        activeDart.canExecuteDirectly -> DoctorStatus.PASS
                        else -> DoctorStatus.BLOCKED
                    },
                    summary = when {
                        activeDart == null -> "Standalone Dart ARM64 SDK not installed"
                        activeDart.canExecuteDirectly -> "Dart ${activeDart.version} runnable"
                        else -> "Dart ${activeDart.version} installed; requires glibc/PRoot bridge on Android"
                    },
                    details = listOfNotNull(
                        activeDart?.let { "Binary: ${it.binaryPath}" },
                        activeDart?.executableCheckDetail
                    )
                )
            )

            add(
                DoctorCheckItem(
                    title = "Android Host & Toolchain Environment",
                    status = if (customToolchainPrefix.isNotBlank() || termuxExists) DoctorStatus.PASS else DoctorStatus.WARNING,
                    summary = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • ${Build.SUPPORTED_ABIS.joinToString()}",
                    details = listOf(
                        "SELinux W^X (API 29+): Blocks direct exec() of binaries inside app filesDir",
                        "Desktop Linux Flutter SDK uses x86_64 glibc; Android uses ARM64 Bionic",
                        "Termux app detected: ${if (termuxInstalled) "Yes" else "No"}",
                        "Custom PRoot/Toolchain prefix: ${customToolchainPrefix.ifBlank { "Not configured (Settings)" }}",
                        "Java Runtime: ${System.getProperty("java.version") ?: "Android ART"} (${System.getProperty("java.vm.name") ?: "Dalvik"})"
                    )
                )
            )

            add(
                DoctorCheckItem(
                    title = "Storage, Memory & Build Workspace",
                    status = if (freeBytes > 1_500_000_000L) DoctorStatus.PASS else DoctorStatus.WARNING,
                    summary = "Free Storage: ${formatBytes(freeBytes)} • RAM: ${formatBytes(memInfo.availMem)} / ${formatBytes(memInfo.totalMem)}",
                    details = listOf(
                        "SDK footprint: ${formatBytes(sdkFootprint)}",
                        "Shell /system/bin/sh: ${if (shellOk) "Available" else "Missing"}"
                    )
                )
            )
        }

        val snapshot = DeviceEnvironmentSnapshot(
            deviceAbis = Build.SUPPORTED_ABIS.toList(),
            androidApiLevel = Build.VERSION.SDK_INT,
            androidVersion = Build.VERSION.RELEASE ?: "",
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            freeStorageBytes = freeBytes,
            totalStorageBytes = totalBytes,
            javaVersion = System.getProperty("java.version") ?: "ART",
            javaVmName = System.getProperty("java.vm.name") ?: "Dalvik",
            shellAvailable = shellOk,
            termuxInstalled = termuxInstalled,
            termuxPrefixExists = termuxExists,
            customToolchainPath = customToolchainPrefix,
            sdkDirectory = sdkRootDir.absolutePath,
            sdkFootprintBytes = sdkFootprint,
            envVariables = envMap,
            doctorChecks = checks
        )
        _environmentSnapshot.value = snapshot
        snapshot
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val read = fis.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        fun calculateDirectorySize(file: File): Long {
            if (!file.exists()) return 0L
            if (file.isFile) return file.length()
            var total = 0L
            file.listFiles()?.forEach { child ->
                total += calculateDirectorySize(child)
            }
            return total
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return "%.1f KB".format(kb)
            val mb = kb / 1024.0
            if (mb < 1024) return "%.1f MB".format(mb)
            val gb = mb / 1024.0
            return "%.2f GB".format(gb)
        }
    }
}
