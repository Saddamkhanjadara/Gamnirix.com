package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.flutterstudio.data.StudioDatabase
import com.example.flutterstudio.editor.CodeAnalyzer
import com.example.flutterstudio.editor.CodeFormatter
import com.example.flutterstudio.editor.CodeLanguage
import com.example.flutterstudio.editor.SyntaxHighlighter
import com.example.flutterstudio.preview.PreviewManager
import com.example.flutterstudio.projects.CreateProjectRequest
import com.example.flutterstudio.projects.ProjectManager
import com.example.flutterstudio.projects.ProjectTemplate
import com.example.flutterstudio.projects.ProjectType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Flutter Studio", appName)
    }

    @Test
    fun `syntax highlighter preserves exact text length`() {
        val sample = "class MyApp extends StatelessWidget {\n  final count = 42;\n  // comment\n  Widget build(ctx) => Text('hi');\n}"
        val highlighted = SyntaxHighlighter.highlight(sample, CodeLanguage.DART, isDarkTheme = true)
        assertEquals(sample, highlighted.text)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }

    @Test
    fun `code analyzer detects unclosed brace in dart and invalid json`() {
        val brokenDart = "void main() {\n  print('hello');\n"
        val dartDiags = CodeAnalyzer.analyze(brokenDart, CodeLanguage.DART)
        assertTrue(dartDiags.any { it.message.contains("Unclosed") })

        val brokenJson = """{"name": "flutter",}"""
        val jsonDiags = CodeAnalyzer.analyze(brokenJson, CodeLanguage.JSON)
        assertTrue(jsonDiags.isNotEmpty())
    }

    @Test
    fun `code formatter normalizes dart indentation`() {
        val messy = "void main() {\nprint('hi');\n}"
        val formatted = CodeFormatter.format(messy, CodeLanguage.DART, tabSize = 2)
        assertTrue(formatted.contains("  print('hi');"))
    }

    @Test
    fun `preview parser extracts flutter widgets from main dart`() {
        val code = """
            Widget build(BuildContext context) {
              return MaterialApp(
                home: Scaffold(
                  body: Center(child: Text('Hi')),
                ),
              );
            }
        """.trimIndent()
        val tree = PreviewManager.parseDartWidgetTree(code)
        val names = tree.map { it.name }
        assertTrue("MaterialApp" in names)
        assertTrue("Scaffold" in names)
        assertTrue("Text" in names)
    }

    @Test
    fun `project manager creates real flutter files on disk`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = StudioDatabase.getInstance(context)
        val manager = ProjectManager(context, db.projectDao())
        val tempRoot = File(context.cacheDir, "test_projects_${System.currentTimeMillis()}").apply { mkdirs() }

        val result = manager.createProject(
            CreateProjectRequest(
                projectName = "Demo Studio App",
                packageName = "com.example.demo_studio_app",
                organization = "com.example",
                flutterVersion = "3.24.0",
                dartVersion = "3.5.0",
                parentDirectory = tempRoot.absolutePath,
                projectType = ProjectType.FLUTTER,
                template = ProjectTemplate.COUNTER_APP
            )
        )
        assertTrue(result.isSuccess)
        val entity = result.getOrThrow()
        assertTrue(File(entity.path, "pubspec.yaml").exists())
        assertTrue(File(entity.path, "lib/main.dart").exists())
        assertTrue(File(entity.path, "android/app/build.gradle").exists())
        tempRoot.deleteRecursively()
    }
}
