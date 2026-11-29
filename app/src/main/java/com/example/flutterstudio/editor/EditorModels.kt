package com.example.flutterstudio.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

data class EditorTab(
    val filePath: String,
    val fileName: String,
    val language: CodeLanguage,
    val value: TextFieldValue,
    val savedContent: String,
    val undoStack: List<TextFieldValue> = emptyList(),
    val redoStack: List<TextFieldValue> = emptyList(),
    val diagnostics: List<CodeDiagnostic> = emptyList()
) {
    val isDirty: Boolean
        get() = value.text != savedContent
}

data class CompletionCandidate(
    val label: String,
    val insertText: String,
    val kind: String
)

data class FindReplaceState(
    val isVisible: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val caseSensitive: Boolean = false,
    val matchCount: Int = 0,
    val currentMatchIndex: Int = 0
)

object SmartEditorInput {

    private val AUTO_CLOSE_PAIRS = mapOf(
        '(' to ')',
        '{' to '}',
        '[' to ']',
        '"' to '"',
        '\'' to '\''
    )

    val FLUTTER_COMPLETIONS: List<CompletionCandidate> = listOf(
        CompletionCandidate("StatelessWidget", "class MyWidget extends StatelessWidget {\n  const MyWidget({super.key});\n\n  @override\n  Widget build(BuildContext context) {\n    return Container();\n  }\n}", "Snippet"),
        CompletionCandidate("StatefulWidget", "class MyStateful extends StatefulWidget {\n  const MyStateful({super.key});\n\n  @override\n  State<MyStateful> createState() => _MyStatefulState();\n}", "Snippet"),
        CompletionCandidate("Scaffold", "Scaffold(\n  appBar: AppBar(title: const Text('')),\n  body: const Center(child: Text('')),\n)", "Widget"),
        CompletionCandidate("Column", "Column(\n  mainAxisAlignment: MainAxisAlignment.center,\n  children: <Widget>[\n    \n  ],\n)", "Widget"),
        CompletionCandidate("Row", "Row(\n  mainAxisAlignment: MainAxisAlignment.spaceBetween,\n  children: <Widget>[\n    \n  ],\n)", "Widget"),
        CompletionCandidate("Container", "Container(\n  padding: const EdgeInsets.all(16),\n  child: \n)", "Widget"),
        CompletionCandidate("ElevatedButton", "ElevatedButton(\n  onPressed: () {},\n  child: const Text('Action'),\n)", "Widget"),
        CompletionCandidate("ListView.builder", "ListView.builder(\n  itemCount: items.length,\n  itemBuilder: (context, index) {\n    return ListTile(title: Text(items[index].toString()));\n  },\n)", "Widget"),
        CompletionCandidate("setState", "setState(() {\n  \n});", "Method"),
        CompletionCandidate("initState", "@override\nvoid initState() {\n  super.initState();\n}", "Lifecycle"),
        CompletionCandidate("dispose", "@override\nvoid dispose() {\n  super.dispose();\n}", "Lifecycle"),
        CompletionCandidate("MaterialApp", "MaterialApp(\n  debugShowCheckedModeBanner: false,\n  theme: ThemeData(useMaterial3: true),\n  home: const HomePage(),\n)", "Widget"),
        CompletionCandidate("Padding", "Padding(\n  padding: const EdgeInsets.all(16),\n  child: \n)", "Widget"),
        CompletionCandidate("SizedBox", "SizedBox(height: 16)", "Widget"),
        CompletionCandidate("Text", "Text('', style: Theme.of(context).textTheme.bodyMedium)", "Widget"),
        CompletionCandidate("FutureBuilder", "FutureBuilder(\n  future: ,\n  builder: (context, snapshot) {\n    if (!snapshot.hasData) return const CircularProgressIndicator();\n    return const SizedBox();\n  },\n)", "Widget"),
        CompletionCandidate("import material", "import 'package:flutter/material.dart';", "Import")
    )

    fun processValueChange(
        previous: TextFieldValue,
        incoming: TextFieldValue,
        tabSize: Int,
        enableSmartPairs: Boolean = true
    ): TextFieldValue {
        if (!enableSmartPairs) return incoming
        val oldText = previous.text
        val newText = incoming.text
        val delta = newText.length - oldText.length
        if (delta != 1 || !incoming.selection.collapsed) return incoming

        val cursor = incoming.selection.start
        if (cursor <= 0 || cursor > newText.length) return incoming
        val insertedChar = newText[cursor - 1]

        // Auto-indent on Enter
        if (insertedChar == '\n') {
            val textBeforeNewline = newText.substring(0, cursor - 1)
            val prevLineStart = textBeforeNewline.lastIndexOf('\n').let { if (it == -1) 0 else it + 1 }
            val prevLine = textBeforeNewline.substring(prevLineStart)
            val baseIndent = prevLine.takeWhile { it == ' ' }
            val prevTrimmed = prevLine.trimEnd()
            val opensBlock = prevTrimmed.endsWith("{") || prevTrimmed.endsWith("(") || prevTrimmed.endsWith("[")
            val indentUnit = " ".repeat(tabSize)
            val nextIndent = if (opensBlock) baseIndent + indentUnit else baseIndent
            val charAfter = newText.getOrNull(cursor)
            val closesBlockImmediately = opensBlock && (charAfter == '}' || charAfter == ')' || charAfter == ']')

            val updated = if (closesBlockImmediately) {
                val insertion = "$nextIndent\n$baseIndent"
                StringBuilder(newText).insert(cursor, insertion).toString()
            } else {
                StringBuilder(newText).insert(cursor, nextIndent).toString()
            }
            val nextCursor = cursor + nextIndent.length
            return incoming.copy(text = updated, selection = TextRange(nextCursor))
        }

        // Auto-closing brackets & quotes
        val closing = AUTO_CLOSE_PAIRS[insertedChar]
        if (closing != null) {
            val nextChar = newText.getOrNull(cursor)
            // Avoid doubling if typing closing quote over existing closing quote
            if ((insertedChar == '"' || insertedChar == '\'') && nextChar == insertedChar) {
                val stripped = StringBuilder(newText).deleteCharAt(cursor).toString()
                return incoming.copy(text = stripped, selection = TextRange(cursor))
            }
            if (nextChar == null || nextChar.isWhitespace() || nextChar in setOf(')', '}', ']', ',', ';')) {
                val withClose = StringBuilder(newText).insert(cursor, closing).toString()
                return incoming.copy(text = withClose, selection = TextRange(cursor))
            }
        }

        return incoming
    }

    fun currentWordPrefix(value: TextFieldValue): String {
        val cursor = value.selection.start.coerceIn(0, value.text.length)
        var start = cursor
        while (start > 0 && (value.text[start - 1].isLetterOrDigit() || value.text[start - 1] == '_' || value.text[start - 1] == '.')) {
            start--
        }
        return value.text.substring(start, cursor)
    }

    fun applyCompletion(value: TextFieldValue, candidate: CompletionCandidate): TextFieldValue {
        val cursor = value.selection.start.coerceIn(0, value.text.length)
        var start = cursor
        while (start > 0 && (value.text[start - 1].isLetterOrDigit() || value.text[start - 1] == '_' || value.text[start - 1] == '.')) {
            start--
        }
        val replaced = StringBuilder(value.text).replace(start, cursor, candidate.insertText).toString()
        val newPos = start + candidate.insertText.length
        return TextFieldValue(text = replaced, selection = TextRange(newPos))
    }
}
