package com.example.flutterstudio.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.SyntaxColorsDark
import com.example.ui.theme.SyntaxColorsLight

enum class CodeLanguage {
    DART,
    YAML,
    JSON,
    XML,
    KOTLIN,
    JAVA,
    GRADLE,
    PLAIN;

    companion object {
        fun fromExtension(ext: String): CodeLanguage = when (ext.lowercase()) {
            "dart" -> DART
            "yaml", "yml" -> YAML
            "json" -> JSON
            "xml", "plist" -> XML
            "kt", "kts" -> KOTLIN
            "java" -> JAVA
            "gradle" -> GRADLE
            else -> PLAIN
        }
    }
}

class CodeSyntaxVisualTransformation(
    private val language: CodeLanguage,
    private val isDarkTheme: Boolean
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language, isDarkTheme)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

object SyntaxHighlighter {

    private val DART_KEYWORDS = setOf(
        "abstract", "as", "assert", "async", "await", "base", "break", "case", "catch",
        "class", "const", "continue", "covariant", "default", "deferred", "do", "dynamic",
        "else", "enum", "export", "extends", "extension", "external", "factory", "false",
        "final", "finally", "for", "Function", "get", "hide", "if", "implements", "import",
        "in", "interface", "is", "late", "library", "mixin", "new", "null", "on", "operator",
        "part", "required", "rethrow", "return", "sealed", "set", "show", "static", "super",
        "switch", "sync", "this", "throw", "true", "try", "typedef", "var", "void", "when",
        "while", "with", "yield"
    )

    private val KOTLIN_JAVA_KEYWORDS = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var", "if",
        "else", "when", "for", "while", "do", "return", "true", "false", "null", "public",
        "private", "protected", "internal", "override", "open", "abstract", "sealed", "data",
        "suspend", "void", "static", "final", "new", "extends", "implements", "try", "catch",
        "finally", "throw", "throws", "plugins", "android", "dependencies", "implementation",
        "defaultConfig", "buildTypes", "compileSdk", "minSdk", "targetSdk", "namespace", "def"
    )

    private val FLUTTER_TYPES = setOf(
        "Widget", "StatelessWidget", "StatefulWidget", "State", "BuildContext", "Key",
        "MaterialApp", "Scaffold", "AppBar", "Column", "Row", "Container", "Center",
        "Padding", "SizedBox", "Expanded", "Flexible", "Stack", "Positioned", "ListView",
        "GridView", "Card", "Text", "Icon", "Icons", "ElevatedButton", "FilledButton",
        "OutlinedButton", "TextButton", "IconButton", "FloatingActionButton", "TextField",
        "NavigationBar", "NavigationDestination", "ThemeData", "ColorScheme", "Color",
        "Colors", "TextStyle", "EdgeInsets", "BorderRadius", "BoxDecoration", "Alignment",
        "MainAxisAlignment", "CrossAxisAlignment", "Future", "Stream", "List", "Map", "Set",
        "String", "int", "double", "bool", "num", "Object", "WidgetTester", "IndexedStack"
    )

    fun highlight(code: String, language: CodeLanguage, isDarkTheme: Boolean): AnnotatedString {
        // Memory guard for very large files on 4GB RAM devices: highlight up to 45k chars safely
        if (code.length > 45_000 || language == CodeLanguage.PLAIN) {
            return AnnotatedString(code)
        }

        val palette = if (isDarkTheme) {
            Palette(
                keyword = SyntaxColorsDark.keyword,
                type = SyntaxColorsDark.typeOrWidget,
                string = SyntaxColorsDark.stringLiteral,
                number = SyntaxColorsDark.numberLiteral,
                comment = SyntaxColorsDark.comment,
                annotation = SyntaxColorsDark.annotation,
                function = SyntaxColorsDark.functionCall,
                xmlTag = SyntaxColorsDark.xmlTag,
                xmlAttr = SyntaxColorsDark.xmlAttribute,
                yamlKey = SyntaxColorsDark.yamlKey
            )
        } else {
            Palette(
                keyword = SyntaxColorsLight.keyword,
                type = SyntaxColorsLight.typeOrWidget,
                string = SyntaxColorsLight.stringLiteral,
                number = SyntaxColorsLight.numberLiteral,
                comment = SyntaxColorsLight.comment,
                annotation = SyntaxColorsLight.annotation,
                function = SyntaxColorsLight.functionCall,
                xmlTag = SyntaxColorsLight.xmlTag,
                xmlAttr = SyntaxColorsLight.xmlAttribute,
                yamlKey = SyntaxColorsLight.yamlKey
            )
        }

        return buildAnnotatedString {
            append(code)
            when (language) {
                CodeLanguage.DART, CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.GRADLE ->
                    highlightCStyleLanguage(code, language, palette)
                CodeLanguage.YAML -> highlightYaml(code, palette)
                CodeLanguage.JSON -> highlightJson(code, palette)
                CodeLanguage.XML -> highlightXml(code, palette)
                CodeLanguage.PLAIN -> Unit
            }
        }
    }

    private fun AnnotatedString.Builder.highlightCStyleLanguage(
        code: String,
        language: CodeLanguage,
        p: Palette
    ) {
        val keywords = if (language == CodeLanguage.DART) DART_KEYWORDS else KOTLIN_JAVA_KEYWORDS
        var i = 0
        val n = code.length

        while (i < n) {
            val c = code[i]
            // Line comment
            if (c == '/' && i + 1 < n && code[i + 1] == '/') {
                val end = code.indexOf('\n', i).let { if (it == -1) n else it }
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // Block comment
            if (c == '/' && i + 1 < n && code[i + 1] == '*') {
                val end = code.indexOf("*/", i + 2).let { if (it == -1) n else it + 2 }
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // Strings (' or ")
            if (c == '\'' || c == '"') {
                val start = i
                val quote = c
                i++
                while (i < n) {
                    if (code[i] == '\\' && i + 1 < n) {
                        i += 2
                        continue
                    }
                    if (code[i] == quote) {
                        i++
                        break
                    }
                    if (code[i] == '\n') break
                    i++
                }
                addStyle(SpanStyle(color = p.string), start, i)
                continue
            }
            // Annotations (@override, @Composable)
            if (c == '@') {
                val start = i
                i++
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                addStyle(SpanStyle(color = p.annotation), start, i)
                continue
            }
            // Numbers (including hex 0xFF7C4DFF)
            if (c.isDigit()) {
                val start = i
                if (c == '0' && i + 1 < n && (code[i + 1] == 'x' || code[i + 1] == 'X')) {
                    i += 2
                    while (i < n && code[i] in "0123456789abcdefABCDEF") i++
                } else {
                    while (i < n && (code[i].isDigit() || code[i] == '.')) i++
                }
                addStyle(SpanStyle(color = p.number), start, i)
                continue
            }
            // Identifiers / Keywords / Types
            if (c.isLetter() || c == '_') {
                val start = i
                i++
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                val word = code.substring(start, i)
                when {
                    word in keywords -> addStyle(
                        SpanStyle(color = p.keyword, fontWeight = FontWeight.SemiBold),
                        start,
                        i
                    )
                    word in FLUTTER_TYPES || (word.first().isUpperCase() && word.any { it.isLowerCase() }) ->
                        addStyle(SpanStyle(color = p.type), start, i)
                    i < n && code[i] == '(' ->
                        addStyle(SpanStyle(color = p.function), start, i)
                }
                continue
            }
            i++
        }
    }

    private fun AnnotatedString.Builder.highlightYaml(code: String, p: Palette) {
        var lineStart = 0
        val n = code.length
        while (lineStart < n) {
            val lineEnd = code.indexOf('\n', lineStart).let { if (it == -1) n else it }
            val line = code.substring(lineStart, lineEnd)
            val hashIdx = line.indexOf('#')
            val trimmed = line.trimStart()
            if (trimmed.startsWith("#")) {
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), lineStart, lineEnd)
            } else {
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0) {
                    val keyStart = line.indexOfFirst { !it.isWhitespace() && it != '-' }.coerceAtLeast(0)
                    if (keyStart < colonIdx) {
                        addStyle(
                            SpanStyle(color = p.yamlKey, fontWeight = FontWeight.SemiBold),
                            lineStart + keyStart,
                            lineStart + colonIdx
                        )
                    }
                    val valueOffset = lineStart + colonIdx + 1
                    val valueEnd = if (hashIdx > colonIdx) lineStart + hashIdx else lineEnd
                    val valueText = code.substring(valueOffset, valueEnd).trim()
                    if (valueText.startsWith("'") || valueText.startsWith("\"")) {
                        addStyle(SpanStyle(color = p.string), valueOffset, valueEnd)
                    } else if (valueText == "true" || valueText == "false" || valueText == "null") {
                        addStyle(SpanStyle(color = p.keyword), valueOffset, valueEnd)
                    } else if (valueText.startsWith("^") || valueText.firstOrNull()?.isDigit() == true) {
                        addStyle(SpanStyle(color = p.number), valueOffset, valueEnd)
                    }
                }
                if (hashIdx >= 0) {
                    addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), lineStart + hashIdx, lineEnd)
                }
            }
            lineStart = lineEnd + 1
        }
    }

    private fun AnnotatedString.Builder.highlightJson(code: String, p: Palette) {
        var i = 0
        val n = code.length
        while (i < n) {
            val c = code[i]
            if (c == '"') {
                val start = i
                i++
                while (i < n) {
                    if (code[i] == '\\' && i + 1 < n) {
                        i += 2
                        continue
                    }
                    if (code[i] == '"') {
                        i++
                        break
                    }
                    i++
                }
                var lookAhead = i
                while (lookAhead < n && code[lookAhead].isWhitespace()) lookAhead++
                val isKey = lookAhead < n && code[lookAhead] == ':'
                addStyle(
                    SpanStyle(
                        color = if (isKey) p.yamlKey else p.string,
                        fontWeight = if (isKey) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    start,
                    i
                )
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < n && code[i + 1].isDigit())) {
                val start = i
                i++
                while (i < n && (code[i].isDigit() || code[i] in ".eE+-")) i++
                addStyle(SpanStyle(color = p.number), start, i)
                continue
            }
            if (c.isLetter()) {
                val start = i
                while (i < n && code[i].isLetter()) i++
                val word = code.substring(start, i)
                if (word == "true" || word == "false" || word == "null") {
                    addStyle(SpanStyle(color = p.keyword, fontWeight = FontWeight.SemiBold), start, i)
                }
                continue
            }
            i++
        }
    }

    private fun AnnotatedString.Builder.highlightXml(code: String, p: Palette) {
        var i = 0
        val n = code.length
        while (i < n) {
            if (code.startsWith("<!--", i)) {
                val end = code.indexOf("-->", i + 4).let { if (it == -1) n else it + 3 }
                addStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            if (code[i] == '<') {
                val tagStart = i
                val tagEnd = code.indexOf('>', i).let { if (it == -1) n else it + 1 }
                val tagContent = code.substring(tagStart, tagEnd)
                var nameEnd = 1
                if (nameEnd < tagContent.length && (tagContent[nameEnd] == '/' || tagContent[nameEnd] == '?')) nameEnd++
                while (nameEnd < tagContent.length && !tagContent[nameEnd].isWhitespace() && tagContent[nameEnd] !in "/>?") {
                    nameEnd++
                }
                addStyle(SpanStyle(color = p.xmlTag, fontWeight = FontWeight.SemiBold), tagStart, tagStart + nameEnd)

                var j = nameEnd
                while (j < tagContent.length) {
                    if (tagContent[j] == '"') {
                        val sStart = j
                        j++
                        while (j < tagContent.length && tagContent[j] != '"') j++
                        if (j < tagContent.length) j++
                        addStyle(SpanStyle(color = p.string), tagStart + sStart, tagStart + j)
                        continue
                    }
                    if (tagContent[j].isLetter() || tagContent[j] == ':') {
                        val aStart = j
                        while (j < tagContent.length && tagContent[j] !in "= \t\n/>") j++
                        if (j < tagContent.length && tagContent[j] == '=') {
                            addStyle(SpanStyle(color = p.xmlAttr), tagStart + aStart, tagStart + j)
                        }
                        continue
                    }
                    j++
                }
                i = tagEnd
                continue
            }
            i++
        }
    }

    private data class Palette(
        val keyword: androidx.compose.ui.graphics.Color,
        val type: androidx.compose.ui.graphics.Color,
        val string: androidx.compose.ui.graphics.Color,
        val number: androidx.compose.ui.graphics.Color,
        val comment: androidx.compose.ui.graphics.Color,
        val annotation: androidx.compose.ui.graphics.Color,
        val function: androidx.compose.ui.graphics.Color,
        val xmlTag: androidx.compose.ui.graphics.Color,
        val xmlAttr: androidx.compose.ui.graphics.Color,
        val yamlKey: androidx.compose.ui.graphics.Color
    )
}
