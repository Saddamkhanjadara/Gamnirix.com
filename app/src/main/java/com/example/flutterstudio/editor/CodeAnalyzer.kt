package com.example.flutterstudio.editor

import android.util.Xml
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader

enum class DiagnosticSeverity {
    ERROR,
    WARNING
}

data class CodeDiagnostic(
    val line: Int,
    val column: Int,
    val severity: DiagnosticSeverity,
    val message: String
)

object CodeAnalyzer {

    fun analyze(content: String, language: CodeLanguage): List<CodeDiagnostic> {
        return when (language) {
            CodeLanguage.JSON -> analyzeJson(content)
            CodeLanguage.XML -> analyzeXml(content)
            CodeLanguage.YAML -> analyzeYaml(content)
            CodeLanguage.DART, CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.GRADLE ->
                analyzeBracesAndSyntax(content, checkDartSemicolons = (language == CodeLanguage.DART))
            CodeLanguage.PLAIN -> emptyList()
        }
    }

    private fun analyzeJson(content: String): List<CodeDiagnostic> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            emptyList()
        } catch (e: JSONException) {
            val msg = e.message ?: "Invalid JSON syntax"
            val charIndex = Regex("""character (\d+)""").find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val line = if (charIndex != null) {
                trimmed.take(charIndex.coerceAtMost(trimmed.length)).count { it == '\n' } + 1
            } else 1
            listOf(CodeDiagnostic(line = line, column = 1, severity = DiagnosticSeverity.ERROR, message = msg))
        }
    }

    private fun analyzeXml(content: String): List<CodeDiagnostic> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(content))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                event = parser.next()
            }
            emptyList()
        } catch (e: Exception) {
            val line = Regex("""line:?\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(e.message.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
            listOf(
                CodeDiagnostic(
                    line = line,
                    column = 1,
                    severity = DiagnosticSeverity.ERROR,
                    message = e.message ?: "Malformed XML"
                )
            )
        }
    }

    private fun analyzeYaml(content: String): List<CodeDiagnostic> {
        val diagnostics = mutableListOf<CodeDiagnostic>()
        content.lines().forEachIndexed { idx, line ->
            val lineNum = idx + 1
            if (line.contains('\t')) {
                diagnostics.add(
                    CodeDiagnostic(
                        line = lineNum,
                        column = line.indexOf('\t') + 1,
                        severity = DiagnosticSeverity.ERROR,
                        message = "YAML prohibits tab characters; use spaces for indentation"
                    )
                )
            }
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("-") && !trimmed.contains(":")) {
                diagnostics.add(
                    CodeDiagnostic(
                        line = lineNum,
                        column = 1,
                        severity = DiagnosticSeverity.WARNING,
                        message = "Expected 'key: value' mapping in YAML"
                    )
                )
            }
        }
        return diagnostics
    }

    private fun analyzeBracesAndSyntax(
        content: String,
        checkDartSemicolons: Boolean
    ): List<CodeDiagnostic> {
        val diagnostics = mutableListOf<CodeDiagnostic>()
        val stack = ArrayDeque<Triple<Char, Int, Int>>() // char, line, col
        var line = 1
        var col = 1
        var i = 0
        val n = content.length
        var inLineComment = false
        var inBlockComment = false
        var stringQuote: Char? = null
        var stringStartLine = 1

        while (i < n) {
            val c = content[i]
            if (c == '\n') {
                if (stringQuote != null && !inBlockComment) {
                    diagnostics.add(
                        CodeDiagnostic(
                            line = stringStartLine,
                            column = 1,
                            severity = DiagnosticSeverity.ERROR,
                            message = "Unterminated string literal"
                        )
                    )
                    stringQuote = null
                }
                inLineComment = false
                line++
                col = 1
                i++
                continue
            }

            if (inLineComment) {
                i++; col++; continue
            }
            if (inBlockComment) {
                if (c == '*' && i + 1 < n && content[i + 1] == '/') {
                    inBlockComment = false
                    i += 2; col += 2; continue
                }
                i++; col++; continue
            }
            if (stringQuote != null) {
                if (c == '\\' && i + 1 < n) {
                    i += 2; col += 2; continue
                }
                if (c == stringQuote) {
                    stringQuote = null
                }
                i++; col++; continue
            }

            if (c == '/' && i + 1 < n && content[i + 1] == '/') {
                inLineComment = true
                i += 2; col += 2; continue
            }
            if (c == '/' && i + 1 < n && content[i + 1] == '*') {
                inBlockComment = true
                i += 2; col += 2; continue
            }
            if (c == '\'' || c == '"') {
                stringQuote = c
                stringStartLine = line
                i++; col++; continue
            }

            when (c) {
                '(', '{', '[' -> stack.addLast(Triple(c, line, col))
                ')', '}', ']' -> {
                    val expectedOpen = when (c) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isEmpty()) {
                        diagnostics.add(
                            CodeDiagnostic(line, col, DiagnosticSeverity.ERROR, "Unexpected closing '$c'")
                        )
                    } else {
                        val top = stack.last()
                        if (top.first != expectedOpen) {
                            diagnostics.add(
                                CodeDiagnostic(
                                    line,
                                    col,
                                    DiagnosticSeverity.ERROR,
                                    "Mismatched '$c' (expected closing for '${top.first}' from line ${top.second})"
                                )
                            )
                        } else {
                            stack.removeLast()
                        }
                    }
                }
            }
            i++
            col++
        }

        if (inBlockComment) {
            diagnostics.add(CodeDiagnostic(line, col, DiagnosticSeverity.ERROR, "Unclosed block comment /* ... */"))
        }
        while (stack.isNotEmpty()) {
            val unclosed = stack.removeLast()
            diagnostics.add(
                CodeDiagnostic(
                    line = unclosed.second,
                    column = unclosed.third,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed '${unclosed.first}'"
                )
            )
        }

        if (checkDartSemicolons) {
            val lines = content.lines()
            lines.forEachIndexed { idx, raw ->
                val t = raw.trim()
                if (t.isNotEmpty() &&
                    !t.startsWith("//") &&
                    !t.startsWith("/*") &&
                    !t.startsWith("*") &&
                    !t.startsWith("@") &&
                    !t.startsWith("class ") &&
                    !t.startsWith("enum ") &&
                    !t.startsWith("mixin ") &&
                    !t.startsWith("if ") &&
                    !t.startsWith("else") &&
                    !t.startsWith("for ") &&
                    !t.startsWith("while ") &&
                    !t.startsWith("switch ") &&
                    !t.startsWith("case ") &&
                    !t.startsWith("default:") &&
                    !t.startsWith("try") &&
                    !t.startsWith("catch") &&
                    !t.startsWith("finally") &&
                    (t.startsWith("import ") || t.startsWith("return ") || t.startsWith("final ") || t.startsWith("const ") || t.startsWith("var ")) &&
                    !t.endsWith(";") &&
                    !t.endsWith("{") &&
                    !t.endsWith("(") &&
                    !t.endsWith("[") &&
                    !t.endsWith(",") &&
                    !t.endsWith("=>")
                ) {
                    val nextNonEmpty = lines.drop(idx + 1).firstOrNull { it.trim().isNotEmpty() }?.trim().orEmpty()
                    if (!nextNonEmpty.startsWith(".") && !nextNonEmpty.startsWith(")") && !nextNonEmpty.startsWith(";")) {
                        diagnostics.add(
                            CodeDiagnostic(
                                line = idx + 1,
                                column = raw.length.coerceAtLeast(1),
                                severity = DiagnosticSeverity.WARNING,
                                message = "Possible missing ';' at end of Dart statement"
                            )
                        )
                    }
                }
            }
        }

        return diagnostics.sortedBy { it.line }
    }

    fun extractProjectDartSymbols(projectRoot: File): List<String> {
        if (!projectRoot.exists()) return emptyList()
        val symbols = linkedSetOf<String>()
        val classRegex = Regex("""\b(?:class|enum|mixin|typedef)\s+([A-Za-z_][A-Za-z0-9_]*)""")
        val fnRegex = Regex("""\b(?:void|Future<[^>]+>|Widget|String|int|double|bool)\s+([a-zA-Z_][a-zA-Z0-9_]*)\s*\(""")

        projectRoot.walkTopDown()
            .onEnter { it.name !in setOf(".dart_tool", "build", ".git") }
            .filter { it.isFile && it.extension == "dart" && it.length() < 200_000L }
            .take(30)
            .forEach { file ->
                runCatching {
                    val text = file.readText()
                    classRegex.findAll(text).forEach { symbols.add(it.groupValues[1]) }
                    fnRegex.findAll(text).forEach { symbols.add(it.groupValues[1]) }
                }
            }
        return symbols.toList()
    }
}
