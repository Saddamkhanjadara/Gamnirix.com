package com.example.flutterstudio.projects

import android.content.Context
import android.net.Uri
import com.example.flutterstudio.data.ProjectDao
import com.example.flutterstudio.data.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ProjectManager(
    private val context: Context,
    private val projectDao: ProjectDao
) {
    val projectsFlow: Flow<List<ProjectEntity>> = projectDao.observeProjects()

    fun defaultProjectsDir(): File = File(context.filesDir, "FlutterStudio/projects").apply { mkdirs() }

    suspend fun createProject(request: CreateProjectRequest): Result<ProjectEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = sanitizeProjectSlug(request.projectName)
            require(cleanName.isNotBlank()) { "Project name must contain letters or digits" }

            val parentDir = File(request.parentDirectory).apply { mkdirs() }
            val projectDir = File(parentDir, cleanName)
            if (projectDir.exists() && projectDir.list()?.isNotEmpty() == true) {
                throw IOException("Directory already exists and is not empty: ${projectDir.absolutePath}")
            }
            projectDir.mkdirs()

            val org = request.organization.trim().ifBlank { "com.example" }
            val pkg = request.packageName.trim().ifBlank { "$org.$cleanName" }
            val dartSdkConstraint = request.dartVersion.ifBlank { ">=3.3.0 <4.0.0" }
            val flutterVer = request.flutterVersion.ifBlank { "3.24.0" }

            when (request.projectType) {
                ProjectType.FLUTTER -> scaffoldFlutterProject(
                    dir = projectDir,
                    appSlug = cleanName,
                    packageName = pkg,
                    organization = org,
                    dartConstraint = formatDartConstraint(dartSdkConstraint),
                    template = request.template
                )
                ProjectType.DART -> scaffoldDartProject(
                    dir = projectDir,
                    appSlug = cleanName,
                    dartConstraint = formatDartConstraint(dartSdkConstraint),
                    template = request.template
                )
            }

            val now = System.currentTimeMillis()
            val entity = ProjectEntity(
                id = UUID.randomUUID().toString(),
                name = request.projectName.trim(),
                packageName = pkg,
                organization = org,
                path = projectDir.absolutePath,
                projectType = request.projectType.name,
                template = request.template.name,
                flutterVersion = flutterVer,
                dartVersion = request.dartVersion.ifBlank { "3.5.0" },
                createdAt = now,
                lastOpenedAt = now
            )
            projectDao.upsert(entity)
            entity
        }
    }

    suspend fun markOpened(project: ProjectEntity) = withContext(Dispatchers.IO) {
        projectDao.update(project.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun renameProject(project: ProjectEntity, newName: String): Result<ProjectEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = newName.trim()
            require(cleanTitle.isNotEmpty()) { "Name cannot be empty" }
            val oldDir = File(project.path)
            val newSlug = sanitizeProjectSlug(cleanTitle)
            val targetDir = File(oldDir.parentFile ?: defaultProjectsDir(), newSlug)
            val finalDir = if (oldDir.exists() && oldDir != targetDir && !targetDir.exists()) {
                if (oldDir.renameTo(targetDir)) targetDir else oldDir
            } else {
                oldDir
            }
            val updated = project.copy(name = cleanTitle, path = finalDir.absolutePath)
            projectDao.update(updated)
            updated
        }
    }

    suspend fun deleteProject(project: ProjectEntity, deleteFiles: Boolean = true) = withContext(Dispatchers.IO) {
        if (deleteFiles) {
            File(project.path).deleteRecursively()
        }
        projectDao.delete(project)
    }

    suspend fun importZipProject(zipUri: Uri, destinationRoot: File = defaultProjectsDir()): Result<ProjectEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                destinationRoot.mkdirs()
                val tempExtract = File(context.cacheDir, "zip_import_${System.currentTimeMillis()}").apply { mkdirs() }
                try {
                    val canonicalRoot = tempExtract.canonicalPath + File.separator
                    context.contentResolver.openInputStream(zipUri)?.use { raw ->
                        ZipInputStream(BufferedInputStream(raw)).use { zis ->
                            val buffer = ByteArray(16 * 1024)
                            var entry = zis.nextEntry
                            while (entry != null) {
                                val outFile = File(tempExtract, entry.name)
                                if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                                    throw SecurityException("Unsafe ZIP path: ${entry.name}")
                                }
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    outFile.outputStream().use { out ->
                                        while (true) {
                                            val len = zis.read(buffer)
                                            if (len <= 0) break
                                            out.write(buffer, 0, len)
                                        }
                                    }
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    } ?: throw IOException("Unable to open selected ZIP archive")

                    val projectSourceRoot = locatePubspecRoot(tempExtract) ?: tempExtract
                    val pubspec = File(projectSourceRoot, "pubspec.yaml")
                    val parsedName = if (pubspec.exists()) {
                        parseYamlScalar(pubspec.readText(), "name")
                    } else {
                        null
                    }
                    val folderSlug = sanitizeProjectSlug(parsedName ?: "imported_project")
                    var targetDir = File(destinationRoot, folderSlug)
                    var suffix = 1
                    while (targetDir.exists()) {
                        targetDir = File(destinationRoot, "${folderSlug}_$suffix")
                        suffix++
                    }
                    projectSourceRoot.copyRecursively(targetDir, overwrite = true)

                    val isFlutter = pubspec.exists() && pubspec.readText().contains("flutter:")
                    val now = System.currentTimeMillis()
                    val entity = ProjectEntity(
                        id = UUID.randomUUID().toString(),
                        name = parsedName ?: targetDir.name,
                        packageName = "com.example.${targetDir.name}",
                        organization = "com.example",
                        path = targetDir.absolutePath,
                        projectType = if (isFlutter) ProjectType.FLUTTER.name else ProjectType.DART.name,
                        template = "IMPORTED_ZIP",
                        flutterVersion = "Imported",
                        dartVersion = ">=3.0.0",
                        createdAt = now,
                        lastOpenedAt = now
                    )
                    projectDao.upsert(entity)
                    entity
                } finally {
                    tempExtract.deleteRecursively()
                }
            }
        }

    suspend fun exportProjectZip(project: ProjectEntity, outputUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceDir = File(project.path)
            if (!sourceDir.exists()) throw IOException("Project folder does not exist: ${project.path}")

            var filesWritten = 0L
            context.contentResolver.openOutputStream(outputUri)?.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    val rootPrefix = sourceDir.name
                    val buffer = ByteArray(16 * 1024)
                    sourceDir.walkTopDown()
                        .filter { file ->
                            val rel = file.relativeTo(sourceDir).path
                            !rel.startsWith(".dart_tool") && !rel.startsWith("build${File.separator}")
                        }
                        .forEach { file ->
                            val relPath = file.relativeTo(sourceDir).path.replace(File.separatorChar, '/')
                            if (relPath.isNotEmpty()) {
                                val entryName = if (file.isDirectory) "$rootPrefix/$relPath/" else "$rootPrefix/$relPath"
                                zos.putNextEntry(ZipEntry(entryName))
                                if (file.isFile) {
                                    FileInputStream(file).use { fis ->
                                        while (true) {
                                            val len = fis.read(buffer)
                                            if (len <= 0) break
                                            zos.write(buffer, 0, len)
                                        }
                                    }
                                    filesWritten++
                                }
                                zos.closeEntry()
                            }
                        }
                }
            } ?: throw IOException("Unable to open destination file for ZIP export")
            filesWritten
        }
    }

    private fun locatePubspecRoot(root: File): File? {
        if (File(root, "pubspec.yaml").exists()) return root
        return root.listFiles()?.firstOrNull { it.isDirectory && File(it, "pubspec.yaml").exists() }
    }

    private fun parseYamlScalar(yaml: String, key: String): String? {
        val regex = Regex("""^$key\s*:\s*['"]?([a-zA-Z0-9_\-]+)['"]?""", RegexOption.MULTILINE)
        return regex.find(yaml)?.groupValues?.getOrNull(1)
    }

    private fun formatDartConstraint(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith(">") || trimmed.startsWith("^")) trimmed else "^$trimmed"
    }

    private fun scaffoldFlutterProject(
        dir: File,
        appSlug: String,
        packageName: String,
        organization: String,
        dartConstraint: String,
        template: ProjectTemplate
    ) {
        val libDir = File(dir, "lib").apply { mkdirs() }
        val testDir = File(dir, "test").apply { mkdirs() }
        val androidAppDir = File(dir, "android/app").apply { mkdirs() }
        val pkgPath = packageName.replace('.', '/')
        val kotlinDir = File(androidAppDir, "src/main/kotlin/$pkgPath").apply { mkdirs() }
        File(androidAppDir, "src/main/res/values").mkdirs()

        File(dir, "pubspec.yaml").writeText(
            """
            name: $appSlug
            description: "Created in Flutter Studio on Android."
            publish_to: 'none'
            version: 1.0.0+1

            environment:
              sdk: '$dartConstraint'

            dependencies:
              flutter:
                sdk: flutter
              cupertino_icons: ^1.0.8

            dev_dependencies:
              flutter_test:
                sdk: flutter
              flutter_lints: ^4.0.0

            flutter:
              uses-material-design: true
            """.trimIndent() + "\n"
        )

        File(dir, "analysis_options.yaml").writeText(
            """
            include: package:flutter_lints/flutter.yaml

            linter:
              rules:
                prefer_const_constructors: true
                avoid_print: false
            """.trimIndent() + "\n"
        )

        File(dir, ".gitignore").writeText(
            """
            .dart_tool/
            .packages
            build/
            .flutter-plugins
            .flutter-plugins-dependencies
            """.trimIndent() + "\n"
        )

        File(dir, "README.md").writeText("# $appSlug\n\nFlutter application created with Flutter Studio.\n")

        val mainDart = when (template) {
            ProjectTemplate.MATERIAL3_STARTER -> material3StarterDart(appSlug)
            ProjectTemplate.EMPTY_FLUTTER -> emptyFlutterDart(appSlug)
            else -> counterAppDart(appSlug)
        }
        File(libDir, "main.dart").writeText(mainDart)

        File(testDir, "widget_test.dart").writeText(
            """
            import 'package:flutter_test/flutter_test.dart';
            import 'package:$appSlug/main.dart';

            void main() {
              testWidgets('App boots smoke test', (WidgetTester tester) async {
                await tester.pumpWidget(const MyApp());
                expect(find.byType(MyApp), findsOneWidget);
              });
            }
            """.trimIndent() + "\n"
        )

        File(dir, "android/settings.gradle").writeText(
            """
            pluginManagement {
                def flutterSdkPath = {
                    def properties = new Properties()
                    file("local.properties").withInputStream { properties.load(it) }
                    return properties.getProperty("flutter.sdk")
                }()
                includeBuild("${'$'}flutterSdkPath/packages/flutter_tools/gradle")
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            plugins {
                id "dev.flutter.flutter-plugin-loader" version "1.0.0"
                id "com.android.application" version "8.5.2" apply false
                id "org.jetbrains.kotlin.android" version "2.0.20" apply false
            }
            include ":app"
            """.trimIndent() + "\n"
        )

        File(dir, "android/build.gradle").writeText(
            """
            allprojects {
                repositories {
                    google()
                    mavenCentral()
                }
            }
            """.trimIndent() + "\n"
        )

        File(androidAppDir, "build.gradle").writeText(
            """
            plugins {
                id "com.android.application"
                id "kotlin-android"
                id "dev.flutter.flutter-gradle-plugin"
            }

            android {
                namespace "$packageName"
                compileSdk flutter.compileSdkVersion

                defaultConfig {
                    applicationId "$packageName"
                    minSdk flutter.minSdkVersion
                    targetSdk flutter.targetSdkVersion
                    versionCode 1
                    versionName "1.0.0"
                }

                buildTypes {
                    release {
                        signingConfig signingConfigs.debug
                    }
                }
            }

            flutter {
                source "../.."
            }
            """.trimIndent() + "\n"
        )

        File(androidAppDir, "src/main/AndroidManifest.xml").writeText(
            """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application
                    android:label="$appSlug"
                    android:name="${'$'}{applicationName}"
                    android:icon="@mipmap/ic_launcher">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true"
                        android:launchMode="singleTop"
                        android:theme="@style/LaunchTheme"
                        android:configChanges="orientation|keyboardHidden|keyboard|screenSize|locale|layoutDirection|fontScale|screenLayout|density|uiMode"
                        android:hardwareAccelerated="true"
                        android:windowSoftInputMode="adjustResize">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN"/>
                            <category android:name="android.intent.category.LAUNCHER"/>
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
            """.trimIndent() + "\n"
        )

        File(kotlinDir, "MainActivity.kt").writeText(
            """
            package $packageName

            import io.flutter.embedding.android.FlutterActivity

            class MainActivity : FlutterActivity()
            """.trimIndent() + "\n"
        )
    }

    private fun scaffoldDartProject(
        dir: File,
        appSlug: String,
        dartConstraint: String,
        template: ProjectTemplate
    ) {
        val binDir = File(dir, "bin").apply { mkdirs() }
        val libDir = File(dir, "lib").apply { mkdirs() }
        val testDir = File(dir, "test").apply { mkdirs() }

        File(dir, "pubspec.yaml").writeText(
            """
            name: $appSlug
            description: "Dart project created with Flutter Studio."
            version: 1.0.0

            environment:
              sdk: '$dartConstraint'

            dev_dependencies:
              lints: ^4.0.0
              test: ^1.25.0
            """.trimIndent() + "\n"
        )

        File(libDir, "$appSlug.dart").writeText(
            """
            int calculateSum(int a, int b) {
              return a + b;
            }
            """.trimIndent() + "\n"
        )

        if (template == ProjectTemplate.DART_CLI) {
            File(binDir, "$appSlug.dart").writeText(
                """
                import 'package:$appSlug/$appSlug.dart' as lib;

                void main(List<String> arguments) {
                  final result = lib.calculateSum(21, 21);
                  print('Hello from $appSlug! Result: ${'$'}result');
                }
                """.trimIndent() + "\n"
            )
        }

        File(testDir, "${appSlug}_test.dart").writeText(
            """
            import 'package:$appSlug/$appSlug.dart';
            import 'package:test/test.dart';

            void main() {
              test('calculateSum returns sum', () {
                expect(calculateSum(20, 22), 42);
              });
            }
            """.trimIndent() + "\n"
        )
    }

    private fun counterAppDart(appSlug: String): String = """
import 'package:flutter/material.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '$appSlug',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: const Color(0xFF7C4DFF),
          brightness: Brightness.dark,
        ),
        useMaterial3: true,
      ),
      home: const HomePage(title: '$appSlug'),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key, required this.title});
  final String title;

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  int _counter = 0;

  void _incrementCounter() {
    setState(() {
      _counter++;
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(widget.title),
      ),
      body: Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: <Widget>[
            const Text('Button pressed count:'),
            Text(
              '${'$'}_counter',
              style: Theme.of(context).textTheme.headlineMedium,
            ),
          ],
        ),
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: _incrementCounter,
        tooltip: 'Increment',
        child: const Icon(Icons.add),
      ),
    );
  }
}
""".trimIndent() + "\n"

    private fun material3StarterDart(appSlug: String): String = """
import 'package:flutter/material.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '$appSlug',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF00D4FF)),
        useMaterial3: true,
      ),
      home: const DashboardShell(),
    );
  }
}

class DashboardShell extends StatefulWidget {
  const DashboardShell({super.key});

  @override
  State<DashboardShell> createState() => _DashboardShellState();
}

class _DashboardShellState extends State<DashboardShell> {
  int _index = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('$appSlug')),
      body: IndexedStack(
        index: _index,
        children: const [
          Center(child: Text('Workspace Overview')),
          Center(child: Text('Activity Feed')),
          Center(child: Text('Preferences')),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (value) => setState(() => _index = value),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), label: 'Home'),
          NavigationDestination(icon: Icon(Icons.bolt_outlined), label: 'Activity'),
          NavigationDestination(icon: Icon(Icons.tune_outlined), label: 'Settings'),
        ],
      ),
    );
  }
}
""".trimIndent() + "\n"

    private fun emptyFlutterDart(appSlug: String): String = """
import 'package:flutter/material.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '$appSlug',
      home: const Scaffold(
        body: Center(
          child: Text('Hello, $appSlug'),
        ),
      ),
    );
  }
}
""".trimIndent() + "\n"

    companion object {
        fun sanitizeProjectSlug(raw: String): String {
            val lower = raw.trim().lowercase()
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
            return if (lower.isEmpty()) "flutter_app" else if (lower.first().isDigit()) "app_$lower" else lower
        }
    }
}
