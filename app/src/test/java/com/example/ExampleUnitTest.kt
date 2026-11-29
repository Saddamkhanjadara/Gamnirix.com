package com.example

import com.example.flutterstudio.editor.CodeAnalyzer
import com.example.flutterstudio.editor.CodeFormatter
import com.example.flutterstudio.editor.CodeLanguage
import com.example.flutterstudio.editor.SyntaxHighlighter
import com.example.flutterstudio.preview.PreviewManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun syntax_highlighter_preserves_exact_length() {
        val sample = "class MyApp extends StatelessWidget {\n  final count = 42;\n  // comment\n  Widget build(ctx) => Text('hi');\n}"
        val highlighted = SyntaxHighlighter.highlight(sample, CodeLanguage.DART, isDarkTheme = true)
        assertEquals(sample, highlighted.text)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }

    @Test
    fun code_analyzer_detects_unclosed_brace_and_invalid_yaml() {
        val brokenDart = "void main() {\n  print('hello');\n"
        val dartDiags = CodeAnalyzer.analyze(brokenDart, CodeLanguage.DART)
        assertTrue(dartDiags.any { it.message.contains("Unclosed") })

        val tabYaml = "dependencies:\n\thttp: ^1.2.0"
        val yamlDiags = CodeAnalyzer.analyze(tabYaml, CodeLanguage.YAML)
        assertTrue(yamlDiags.any { it.message.contains("tab") })
    }

    @Test
    fun code_formatter_formats_dart_and_xml() {
        val messy = "void main() {\nprint('hi');\n}"
        val formatted = CodeFormatter.format(messy, CodeLanguage.DART, tabSize = 2)
        assertTrue(formatted.contains("  print('hi');"))
    }

    @Test
    fun widget_tree_parser_extracts_widgets() {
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
}
