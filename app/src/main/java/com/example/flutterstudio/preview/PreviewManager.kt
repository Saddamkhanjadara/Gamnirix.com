package com.example.flutterstudio.preview

import com.example.flutterstudio.terminal.ProcessExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class PreviewState(
    val vmServiceUrl: String = "ws://127.0.0.1:8181/ws",
    val adbTargetHost: String = "127.0.0.1:5555",
    val isConnected: Boolean = false,
    val isolateId: String? = null,
    val connectionStatus: String = "Disconnected • Ready to connect to Dart VM Service",
    val debugLogs: List<String> = emptyList(),
    val widgetTree: List<WidgetTreeNode> = emptyList()
)

data class WidgetTreeNode(
    val name: String,
    val lineNumber: Int,
    val depth: Int,
    val details: String
)

class PreviewManager(
    private val processExecutor: ProcessExecutor
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val rpcCounter = AtomicInteger(1)
    private var activeWebSocket: WebSocket? = null

    private val _state = MutableStateFlow(PreviewState())
    val state: StateFlow<PreviewState> = _state.asStateFlow()

    fun updateVmUrl(url: String) {
        _state.value = _state.value.copy(vmServiceUrl = url)
    }

    fun updateAdbHost(host: String) {
        _state.value = _state.value.copy(adbTargetHost = host)
    }

    fun connectVmService(url: String) {
        disconnectVmService()
        val normalized = url.trim().let {
            when {
                it.startsWith("http://") -> "ws://" + it.removePrefix("http://").trimEnd('/') + "/ws"
                it.startsWith("https://") -> "wss://" + it.removePrefix("https://").trimEnd('/') + "/ws"
                else -> it
            }
        }
        _state.value = _state.value.copy(
            vmServiceUrl = normalized,
            connectionStatus = "Connecting to $normalized..."
        )
        appendDebugLog("Connecting to Dart VM Service at $normalized...")

        val request = runCatching { Request.Builder().url(normalized).build() }.getOrElse { err ->
            _state.value = _state.value.copy(
                isConnected = false,
                connectionStatus = "Invalid WebSocket URL: ${err.message}"
            )
            return
        }

        activeWebSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _state.value = _state.value.copy(
                    isConnected = true,
                    connectionStatus = "Connected to Dart VM Service"
                )
                appendDebugLog("VM Service WebSocket connected.")
                sendRpc("getVM")
                sendRpc("streamListen", JSONObject().put("streamId", "Stdout"))
                sendRpc("streamListen", JSONObject().put("streamId", "Stderr"))
                sendRpc("streamListen", JSONObject().put("streamId", "Extension"))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleVmMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _state.value = _state.value.copy(
                    isConnected = false,
                    isolateId = null,
                    connectionStatus = "Connection failed: ${t.message ?: "Host unreachable"}"
                )
                appendDebugLog("[VM Error] ${t.message ?: t.javaClass.simpleName}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _state.value = _state.value.copy(
                    isConnected = false,
                    isolateId = null,
                    connectionStatus = "Disconnected ($code ${reason.ifBlank { "closed" }})"
                )
                appendDebugLog("VM Service closed ($code).")
            }
        })
    }

    fun disconnectVmService() {
        activeWebSocket?.close(1000, "User disconnected")
        activeWebSocket = null
        _state.value = _state.value.copy(
            isConnected = false,
            isolateId = null,
            connectionStatus = "Disconnected"
        )
    }

    fun triggerHotReload() {
        val isolate = _state.value.isolateId
        if (!_state.value.isConnected || isolate == null) {
            appendDebugLog("[Hot Reload] Not connected to a live Flutter Isolate.")
            return
        }
        appendDebugLog("Sending reloadSources to isolate $isolate...")
        sendRpc("reloadSources", JSONObject().put("isolateId", isolate))
    }

    fun triggerHotRestart() {
        val isolate = _state.value.isolateId
        if (!_state.value.isConnected || isolate == null) {
            appendDebugLog("[Hot Restart] Not connected to a live Flutter Isolate.")
            return
        }
        appendDebugLog("Sending ext.flutter.reassemble to isolate $isolate...")
        sendRpc("ext.flutter.reassemble", JSONObject().put("isolateId", isolate))
    }

    fun checkAdbDevices(scope: CoroutineScope, shellPath: String, customToolchainPrefix: String) {
        scope.launch(Dispatchers.IO) {
            appendDebugLog("$ adb devices")
            processExecutor.executeBlocking("adb devices -l", shellPath, customToolchainPrefix) { line, _ ->
                appendDebugLog(line)
            }
        }
    }

    fun connectAdbWireless(scope: CoroutineScope, host: String, shellPath: String, customToolchainPrefix: String) {
        scope.launch(Dispatchers.IO) {
            val target = host.trim()
            if (target.isEmpty()) return@launch
            appendDebugLog("$ adb connect $target")
            processExecutor.executeBlocking("adb connect $target", shellPath, customToolchainPrefix) { line, _ ->
                appendDebugLog(line)
            }
        }
    }

    fun clearDebugLogs() {
        _state.value = _state.value.copy(debugLogs = emptyList())
    }

    fun inspectProjectWidgetTree(projectPath: String?) {
        if (projectPath.isNullOrBlank()) {
            _state.value = _state.value.copy(widgetTree = emptyList())
            return
        }
        val mainDart = File(projectPath, "lib/main.dart")
        if (!mainDart.exists()) {
            _state.value = _state.value.copy(widgetTree = emptyList())
            return
        }
        val content = runCatching { mainDart.readText() }.getOrDefault("")
        _state.value = _state.value.copy(widgetTree = parseDartWidgetTree(content))
    }

    private fun sendRpc(method: String, params: JSONObject? = null) {
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", rpcCounter.getAndIncrement().toString())
            .put("method", method)
        if (params != null) {
            payload.put("params", params)
        }
        activeWebSocket?.send(payload.toString())
    }

    private fun handleVmMessage(raw: String) {
        runCatching {
            val json = JSONObject(raw)
            if (json.has("result")) {
                val res = json.getJSONObject("result")
                if (res.optString("type") == "VM") {
                    val isolates = res.optJSONArray("isolates")
                    if (isolates != null && isolates.length() > 0) {
                        val firstId = isolates.getJSONObject(0).optString("id")
                        if (firstId.isNotBlank()) {
                            _state.value = _state.value.copy(isolateId = firstId)
                            appendDebugLog("Attached to isolate: $firstId")
                        }
                    }
                } else if (res.optString("type") == "ReloadReport") {
                    val ok = res.optBoolean("success", false)
                    appendDebugLog("Hot Reload result: ${if (ok) "SUCCESS" else "FAILED"}")
                }
            } else if (json.has("method") && json.optString("method") == "streamNotify") {
                val params = json.optJSONObject("params")
                val streamId = params?.optString("streamId").orEmpty()
                val event = params?.optJSONObject("event")
                val kind = event?.optString("kind").orEmpty()
                val bytesB64 = event?.optString("bytes").orEmpty()
                if (bytesB64.isNotBlank()) {
                    val decoded = String(android.util.Base64.decode(bytesB64, android.util.Base64.DEFAULT))
                    appendDebugLog("[$streamId] ${decoded.trimEnd()}")
                } else if (kind.isNotBlank()) {
                    appendDebugLog("[$streamId] $kind")
                }
            } else if (json.has("error")) {
                val err = json.getJSONObject("error")
                appendDebugLog("[RPC Error] ${err.optString("message")}")
            }
        }
    }

    private fun appendDebugLog(line: String) {
        val next = (_state.value.debugLogs + line).takeLast(300)
        _state.value = _state.value.copy(debugLogs = next)
    }

    companion object {
        private val WIDGET_CALL_REGEX = Regex("""\b([A-Z][A-Za-z0-9_]*)\s*\(""")
        private val NON_WIDGET_TYPES = setOf(
            "BuildContext", "Widget", "State", "Color", "EdgeInsets", "BorderRadius",
            "MainAxisAlignment", "CrossAxisAlignment", "ThemeData", "ColorScheme", "TextStyle", "Key"
        )

        fun parseDartWidgetTree(source: String): List<WidgetTreeNode> {
            val nodes = mutableListOf<WidgetTreeNode>()
            val lines = source.lines()
            var braceDepth = 0
            lines.forEachIndexed { idx, raw ->
                val trimmed = raw.trim()
                if (!trimmed.startsWith("//") && !trimmed.startsWith("class ") && !trimmed.startsWith("import ")) {
                    WIDGET_CALL_REGEX.findAll(trimmed).forEach { match ->
                        val name = match.groupValues[1]
                        if (name !in NON_WIDGET_TYPES) {
                            nodes.add(
                                WidgetTreeNode(
                                    name = name,
                                    lineNumber = idx + 1,
                                    depth = (braceDepth / 2).coerceIn(0, 6),
                                    details = trimmed.take(64)
                                )
                            )
                        }
                    }
                }
                braceDepth += raw.count { it == '(' || it == '{' }
                braceDepth -= raw.count { it == ')' || it == '}' }
                if (braceDepth < 0) braceDepth = 0
            }
            return nodes.take(60)
        }
    }
}
