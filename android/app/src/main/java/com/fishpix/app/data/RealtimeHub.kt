package com.fishpix.app.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 「变更信号」频道。
 *
 * 和 [ChatRealtimeClient] 订阅的 chat 频道不同，这几个频道的帧**不携带内容**：
 * 只有 `notifications.changed` / `messages.changed` 配上 `data: {}`。
 * 所以收到帧的唯一含义是「去 REST 重读一次」，不是「这条帧里有正文」。
 *
 * `article` 和 `breezemoons` 属于「按页面挂载」的频道（只在对应页面存在时才值得连），
 * 暂不放进这里的长连接集合，等 P1 做详情页实时时再按需接入。
 */
enum class RealtimeChannel(val label: String) {
    Notifications("通知"),
    Messages("私信"),
}

/** 一个频道上收到的一条信号。`type` 是服务端原始帧类型。 */
data class ChannelSignal(
    val channel: RealtimeChannel,
    val type: String,
    /** 连接建立（含重连成功）时也会发一条 `connected`，用于补拉断线期间漏掉的内容。 */
    val connected: Boolean = false,
)

/**
 * 单个频道的 WebSocket 连接。
 *
 * 与 `ChatRealtimeClient` 走同一套服务端协议：票据 → `authentication.required` →
 * `authenticate` → `ready` → 每 25 秒 `ping`（连续 60 秒没有 ping 服务端会断开）。
 * 票据一次性、`ready` 里的 `expiresAt` 到点也会断，所以断线后一律重新取票再连。
 *
 * 重连退避按文档建议的 3 → 6 → 12 → 30 → 60 秒递增，避免服务端 503
 * （`realtime_unavailable`）时反复打点。
 */
private class SignalConnection(
    private val client: OkHttpClient,
    private val api: FishpiApi,
    private val channel: RealtimeChannel,
    private val onSignal: (ChannelSignal) -> Unit,
) {
    private var scope: CoroutineScope? = null
    private var active = false
    private var socket: WebSocket? = null
    private var ticket: String? = null
    private var heartbeatJob: Job? = null
    private var retryJob: Job? = null
    private var attempts = 0

    fun start(coroutineScope: CoroutineScope) {
        if (active) return
        scope = coroutineScope
        active = true
        connect()
    }

    fun stop() {
        active = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        retryJob?.cancel()
        retryJob = null
        socket?.close(1000, "离开应用")
        socket = null
        ticket = null
    }

    private fun connect() {
        val owner = scope ?: return
        socket = null
        owner.launch(Dispatchers.IO) {
            try {
                val issued = when (channel) {
                    RealtimeChannel.Notifications -> api.getNotificationsRealtimeTicket()
                    RealtimeChannel.Messages -> api.getMessagesRealtimeTicket()
                }
                // 取票是网络请求，期间可能已经 stop()；不要再把票挂到已关闭的连接上。
                if (!active) return@launch
                if (issued.ticket.isBlank()) {
                    throw ApiException("invalid_ticket", 200, "实时票据为空")
                }
                ticket = issued.ticket
                val url = if (issued.path.startsWith("ws")) {
                    issued.path
                } else {
                    "wss://fishpi.cn${issued.path}"
                }
                socket = client.newWebSocket(Request.Builder().url(url).build(), listener)
            } catch (error: ApiException) {
                Log.w(TAG, "${channel.label}频道取票失败：${error.apiCode}(${error.httpCode})")
                // 401 说明票据都取不到，重连也没用，等下次登录态变化再启动。
                if (error.httpCode == 401) {
                    active = false
                } else {
                    scheduleReconnect()
                }
            } catch (error: Exception) {
                Log.w(TAG, "${channel.label}频道连接异常：${error.javaClass.simpleName}")
                scheduleReconnect()
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope?.launch(Dispatchers.IO) {
            while (isActive) {
                delay(25_000)
                socket?.send("""{"type":"ping"}""")
            }
        }
    }

    private fun scheduleReconnect() {
        if (!active) return
        retryJob?.cancel()
        val seconds = when {
            attempts <= 0 -> 3L
            attempts == 1 -> 6L
            attempts == 2 -> 12L
            attempts == 3 -> 30L
            else -> 60L
        }
        attempts += 1
        retryJob = scope?.launch {
            delay(seconds * 1_000)
            if (active) connect()
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) = Unit

        override fun onMessage(webSocket: WebSocket, text: String) {
            val message = try {
                JSONObject(text)
            } catch (_: Exception) {
                return
            }
            when (val type = message.optString("type")) {
                "authentication.required" -> {
                    val issued = ticket.orEmpty()
                    webSocket.send(
                        JSONObject()
                            .put("type", "authenticate")
                            .put("ticket", issued)
                            .toString()
                    )
                }
                "ready" -> {
                    attempts = 0
                    startHeartbeat()
                    Log.i(TAG, "${channel.label}频道已就绪")
                    // 断线期间的帧不保证补发，所以连上就当一次「可能错过内容」处理。
                    onSignal(ChannelSignal(channel, "connected", connected = true))
                }
                "pong" -> Unit
                "notifications.changed" ->
                    if (channel == RealtimeChannel.Notifications) {
                        onSignal(ChannelSignal(channel, type))
                    }
                "messages.changed" ->
                    if (channel == RealtimeChannel.Messages) {
                        onSignal(ChannelSignal(channel, type))
                    }
                else -> Unit
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            heartbeatJob?.cancel()
            scheduleReconnect()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            heartbeatJob?.cancel()
            Log.w(TAG, "${channel.label}频道断开：${t.javaClass.simpleName}，准备重连")
            scheduleReconnect()
        }
    }

    private companion object {
        const val TAG = "FishPiX-Realtime"
    }
}

/**
 * 应用内实时信号总入口。
 *
 * 只在一个地方 `start` / `stop`（跟随登录态），避免每个页面各自连一条 WebSocket。
 * 断线重连、心跳、退避都在 [SignalConnection] 内部处理，上层只消费 [signals]。
 */
class RealtimeHub(private val api: FishpiApi) {
    // 长连接不需要读超时，否则服务端安静时会被 OkHttp 主动断开。
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    // 信号只是「去重读」的提示，丢了可以靠下次重连补齐，故用 tryEmit 不阻塞。
    private val _signals = MutableSharedFlow<ChannelSignal>(extraBufferCapacity = 32)
    val signals: SharedFlow<ChannelSignal> = _signals.asSharedFlow()

    private var scope: CoroutineScope? = null
    private val connections = mutableListOf<SignalConnection>()

    fun start(coroutineScope: CoroutineScope) {
        if (scope != null) return
        scope = coroutineScope
        for (channel in RealtimeChannel.entries) {
            val connection = SignalConnection(client, api, channel) { signal ->
                _signals.tryEmit(signal)
            }
            connections += connection
            connection.start(coroutineScope)
        }
    }

    fun stop() {
        connections.forEach { it.stop() }
        connections.clear()
        scope = null
    }
}
