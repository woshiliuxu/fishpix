package com.fishpix.app.data

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 单会话私聊通道。
 *
 * UniApp 用的是 `wss://fishpi.cn/chat-channel?apiKey=&toUser=`，
 * 这里的 `apiKey` 必须是 `/api/getKey` 返回的 Key，不是 V3 Bearer。
 * 正文按纯文本发出；对方那端靠这条连接实时收到。
 */
class PrivateChatSocket(
    private val onFrame: (String) -> Unit,
) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var scope: CoroutineScope? = null
    private var socket: WebSocket? = null
    private var active = false
    private var opened = false
    private var apiKey = ""
    private var toUser = ""
    private var attempts = 0
    private var openGate = CompletableDeferred<Boolean>()
    private val sendLock = Mutex()

    fun start(coroutineScope: CoroutineScope, apiKey: String, toUser: String) {
        stop()
        if (apiKey.isBlank() || toUser.isBlank()) return
        scope = coroutineScope
        this.apiKey = apiKey
        this.toUser = toUser
        active = true
        openGate = CompletableDeferred()
        connect()
    }

    fun stop() {
        active = false
        opened = false
        attempts = 0
        if (!openGate.isCompleted) openGate.complete(false)
        socket?.close(1000, "离开会话")
        socket = null
    }

    val isOpen: Boolean get() = opened && socket != null

    /**
     * 等连接就绪再发。打开会话后立刻点发送时，握手通常还没完，
     * 这里最多等几秒，连上就发出去。
     */
    suspend fun sendWhenReady(text: String, timeoutMs: Long = 8_000): Boolean = sendLock.withLock {
        if (!active) return false
        if (!opened) {
            if (socket == null) connect()
            val ready = withTimeoutOrNull(timeoutMs) { openGate.await() } == true
            if (!ready) return false
        }
        val current = socket ?: return false
        return current.send(text)
    }

    private fun connect() {
        val key = URLEncoder.encode(apiKey, Charsets.UTF_8.name())
        val user = URLEncoder.encode(toUser, Charsets.UTF_8.name())
        val url = "wss://fishpi.cn/chat-channel?apiKey=$key&toUser=$user"
        Log.i(TAG, "连接私聊 $toUser")
        if (openGate.isCompleted) openGate = CompletableDeferred()
        socket = client.newWebSocket(Request.Builder().url(url).build(), listener)
    }

    private fun scheduleReconnect() {
        if (!active) return
        val seconds = when {
            attempts <= 0 -> 1L
            attempts == 1 -> 2L
            attempts == 2 -> 4L
            else -> 8L
        }
        attempts += 1
        scope?.launch {
            delay(seconds * 1_000)
            if (active) connect()
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (!active || webSocket !== socket) return
            opened = true
            attempts = 0
            Log.i(TAG, "私聊已连接 $toUser")
            if (!openGate.isCompleted) openGate.complete(true)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!active || webSocket !== socket) return
            if (text.isNotBlank()) onFrame(text)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (webSocket !== socket) return
            opened = false
            Log.w(TAG, "私聊断开 $toUser：$code $reason")
            if (!openGate.isCompleted) openGate.complete(false)
            openGate = CompletableDeferred()
            scheduleReconnect()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (webSocket !== socket) return
            opened = false
            Log.w(TAG, "私聊失败 $toUser：${t.javaClass.simpleName} ${t.message}")
            if (!openGate.isCompleted) openGate.complete(false)
            openGate = CompletableDeferred()
            scheduleReconnect()
        }
    }

    private companion object {
        const val TAG = "FishPiX-PmSocket"
    }
}
