package dev.anonymous.webrtc_audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

class WebSocketSignalingRepositoryImpl(
    private val serverUrl: String
) : WebSocketListener(), SignalingRepository {

    private val client = OkHttpClient()
    private lateinit var webSocket: WebSocket

    private val _messages = MutableSharedFlow<SignalingMessage>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private val messages = _messages.asSharedFlow()

    init {
        connect()
    }

    private fun connect() {
        val request = Request.Builder()
            .url(serverUrl)
            .build()
        webSocket = client.newWebSocket(request, this)
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        println("🔗 WS connected")
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        val json = JSONObject(text)

        val sdpMLineIndex = if (json.has("sdpMLineIndex")) {
            json.getInt("sdpMLineIndex")
        } else {
            null
        }

        val msg = SignalingMessage(
            type = json.getString("type"),
            sdp = json.optString("sdp").takeIf { it.isNotBlank() },
            candidate = json.optString("candidate").takeIf { it.isNotBlank() },
            sdpMid = json.optString("sdpMid").takeIf { it.isNotBlank() },
            sdpMLineIndex = sdpMLineIndex
        )
        _messages.tryEmit(msg)
    }


    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        println("⚠ WS error: ${t.message}")
    }

    override fun observeMessages(): Flow<SignalingMessage> = messages

    override suspend fun send(message: SignalingMessage) {
        withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("type", message.type)
                message.sdp?.let { put("sdp", it) }
                message.candidate?.let { put("candidate", it) }
                message.sdpMid?.let { put("sdpMid", it) }
                message.sdpMLineIndex?.let { put("sdpMLineIndex", it) }
            }
            webSocket.send(json.toString())
        }
    }

    override fun disconnect() {
        webSocket.close(1000, "Bye")
    }
}
