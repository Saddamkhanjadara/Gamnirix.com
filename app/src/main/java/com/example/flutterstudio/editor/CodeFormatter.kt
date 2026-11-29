package com.example.flutterstudio.editor

import org.json.JSONArray
import org.json.JSONObject

object CodeFormatter {

    fun format(content: String, language: CodeLanguage, tabSize: Int = 2): String {
        return when (language) {
            CodeLanguage.JSON -> formatJson(content, tabSize)
            CodeLanguage.DART, CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.GRADLE ->
                formatBraceLanguage(content, tabSize)
            CodeLanguage.YAML -> content.lines().joinToString("\n") { it.trimEnd() }.trimEnd() + "\n"
            CodeLanguage.XML -> formatXml(content, tabSize)
            CodeLanguage.PLAIN -> content
        }
    }

    private fun formatJson(content: String, tabSize: Int): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return content
        return runCatching {
            if (trimmed.startsWith("[")) {
                JSONArray(trimmed).toString(tabSize) + "\n"
            } else {
                JSONObject(trimmed).toString(tabSize) + "\n"
            }
        }.getOrDefault(content)
    }

    private fun formatBraceLanguage(content: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize)
        val out = StringBuilder()
        var indentLevel = 0
        val lines = content.replace("\r\n", "\n").split('\n')

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                out.append('\n')
                continue
            }
            val leadingClosers = trimmed.takeWhile { it == '}' || it == ')' || it == ']' }.length
            val lineIndent = (indentLevel - leadingClosers).coerceAtLeast(0)
            out.append(indentUnit.repeat(lineIndent)).append(trimmed).append('\n')

            var delta = 0
            var inString: Char? = null
            var i = 0
            while (i < trimmed.length) {
                val c = trimmed[i]
                if (inString != null) {
                    if (c == '\\' && i + 1 < trimmed.length) {
                        i += 2
                        continue
                    }
                    if (c == inString) inString = null
                    i++
                    continue
                }
                if (c == '/' && i + 1 < trimmed.length && trimmed[i + 1] == '/') break
                if (c == '\'' || c == '"') {
                    inString = c
                } else when (c) {
                    '{', '(', '[' -> delta++
                    '}', ')', ']' -> delta--
                }
                i++
            }
            indentLevel = (indentLevel + delta).coerceAtLeast(0)
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun formatXml(content: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize)
        val lines = content.replace("\r\n", "\n").split('\n')
        var indent = 0
        val out = StringBuilder()
        for (raw in lines) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            if (t.startsWith("</")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out.append(indentUnit.repeat(indent)).append(t).append('\n')
            if (t.startsWith("<") && !t.startsWith("</") && !t.startsWith("<?") && !t.startsWith("<!") &&
                !t.endsWith("/>") && !t.contains("</")
            ) {
                indent++
            }
        }
        return out.toString()
    }
}
