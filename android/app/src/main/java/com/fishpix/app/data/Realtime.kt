package com.fishpix.app.data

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

sealed interface RealtimeEvent {
    data object Connecting : RealtimeEvent
    data object Connected : RealtimeEvent
    data object Disconnected : RealtimeEvent
    data object AuthRequired : RealtimeEvent
    data class SyncRequired(val reason: String) : RealtimeEvent
    data object TopicChanged : RealtimeEvent
    data class Error(val message: String) : RealtimeEvent
    /** 聊天室即时公告：红包被领取、有人进出房间。 */
    data class SystemEvent(val event: ChatSystemEvent) : RealtimeEvent
    /** 撤回：`chat.message.deleted` 带 messageId，对齐 UniApp 立刻从列表拿掉。 */
    data class MessageDeleted(val messageId: String) : RealtimeEvent
}

/** 聊天室的一条即时公告。`id` 用于去重（事件可能合并或重复推送）。 */
data class ChatSystemEvent(
    val id: String,
    /** `claim` 红包被领取 / `join` 进入 / `leave` 离开。 */
    val kind: String,
    /** 展示文本，由作者与类型拼好。 */
    val text: String,
    val createdAt: Long,
)

/** 即时公告里的 `actor` / `sender` 只有用户名和昵称，昵称优先。 */
private fun JSONObject.briefName(): String =
    optString("userNickname").ifBlank { optString("userName") }

/** `chat.red_packet.claimed`：谁领了谁的红包、领到第几份。 */
private fun parseRedPacketClaim(frame: JSONObject): ChatSystemEvent? {
    val data = frame.optJSONObject("data") ?: return null
    val id = data.optString("id")
    if (id.isBlank()) return null
    val actor = data.optJSONObject("actor")?.briefName().orEmpty()
    val sender = data.optJSONObject("sender")?.briefName().orEmpty()
    val got = data.optInt("got")
    val count = data.optInt("count")
    val progress = if (count > 0) "（$got/$count）" else ""
    val text = when {
        actor.isNotBlank() && sender.isNotBlank() ->
            "「$actor」领取了「$sender」的红包$progress"
        actor.isNotBlank() -> "「$actor」领取了一个红包$progress"
        else -> "有人领取了一个红包$progress"
    }
    return ChatSystemEvent(
        id = id,
        kind = "claim",
        text = text,
        createdAt = data.optLong("createdAt"),
    )
}

/** `chat.presence.changed`：有人进房 / 离房，座驾进场时服务端会带 `text`。 */
private fun parsePresence(frame: JSONObject): ChatSystemEvent? {
    val data = frame.optJSONObject("data") ?: return null
    val id = data.optString("id")
    if (id.isBlank()) return null
    val actor = data.optJSONObject("actor")?.briefName().orEmpty()
    val kind = data.optString("kind")
    val text = data.optString("text").ifBlank {
        when (kind) {
            "join" -> if (actor.isNotBlank()) "「$actor」进入了聊天室" else "有人进入了聊天室"
            "leave" -> if (actor.isNotBlank()) "「$actor」离开了聊天室" else "有人离开了聊天室"
            else -> ""
        }
    }
    if (text.isBlank()) return null
    return ChatSystemEvent(
        id = id,
        kind = kind.ifBlank { "presence" },
        text = text,
        createdAt = data.optLong("createdAt"),
    )
}

class ChatRealtimeClient(private val api: FishpiApi) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

    private var scope: CoroutineScope? = null
    private var active = false
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var ticket: String? = null

    fun start(coroutineScope: CoroutineScope) {
        if (active) return
        scope = coroutineScope
        active = true
        open()
    }

    fun stop() {
        active = false
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        webSocket?.close(1000, "离开聊天室")
        webSocket = null
        ticket = null
    }

    private fun emit(event: RealtimeEvent) {
        val owner = scope
        if (owner != null) owner.launch { _events.emit(event) }
        else _events.tryEmit(event)
    }

    private fun frame(type: String, block: JSONObject.() -> Unit = {}): String =
        JSONObject().put("type", type).apply(block).toString()

    private fun open() {
        val owner = scope ?: return
        webSocket = null
        owner.launch(Dispatchers.IO) {
            try {
                emit(RealtimeEvent.Connecting)
                val issued = api.getChatRealtimeTicket()
                if (issued.ticket.isBlank()) {
                    throw ApiException("invalid_ticket", 200, "实时票据为空")
                }
                // 票据是网络请求，期间可能已经 stop()；不要再把已关闭的连接重新挂上。
                if (!active) return@launch
                ticket = issued.ticket
                val url = if (issued.path.startsWith("ws")) {
                    issued.path
                } else {
                    "wss://fishpi.cn${issued.path}"
                }
                val request = Request.Builder().url(url).build()
                webSocket = client.newWebSocket(request, listener)
            } catch (error: ApiException) {
                if (error.httpCode == 401) {
                    emit(RealtimeEvent.AuthRequired)
                    active = false
                } else {
                    emit(RealtimeEvent.Error(error.message))
                    scheduleReconnect(error.message)
                }
            } catch (error: Exception) {
                emit(RealtimeEvent.Error(error.message ?: "实时连接失败"))
                scheduleReconnect(error.message ?: "实时连接失败")
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope?.launch(Dispatchers.IO) {
            while (isActive) {
                delay(25_000)
                webSocket?.send(frame("ping"))
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnect(reason: String) {
        if (!active) return
        reconnectJob?.cancel()
        reconnectJob = scope?.launch {
            delay(3_000)
            if (active) {
                emit(RealtimeEvent.Disconnected)
                open()
            }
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
                    webSocket.send(frame("authenticate") { put("ticket", issued) })
                }
                "ready" -> {
                    webSocket.send(frame("chat.presence") { put("active", true) })
                    startHeartbeat()
                    emit(RealtimeEvent.Connected)
                    emit(RealtimeEvent.SyncRequired("ready"))
                }
                "pong" -> Unit
                "chat.topic_changed" -> emit(RealtimeEvent.TopicChanged)
                // 即时公告：不进历史、断线不补，只能靠 UI 现场展示。
                "chat.red_packet.claimed" -> parseRedPacketClaim(message)?.let {
                    emit(RealtimeEvent.SystemEvent(it))
                }
                "chat.presence.changed" -> parsePresence(message)?.let {
                    emit(RealtimeEvent.SystemEvent(it))
                }
                "chat.message.deleted" -> {
                    val id = message.optJSONObject("data")?.optString("messageId").orEmpty()
                    if (id.isNotBlank()) emit(RealtimeEvent.MessageDeleted(id))
                    else emit(RealtimeEvent.SyncRequired(type))
                }
                "chat.sync_required",
                "chat.message.created",
                "chat.message.updated",
                "chat.message.reactions",
                -> emit(RealtimeEvent.SyncRequired(type))
                else -> Unit
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            stopHeartbeat()
            emit(RealtimeEvent.Disconnected)
            scheduleReconnect(reason)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            stopHeartbeat()
            emit(RealtimeEvent.Disconnected)
            scheduleReconnect(t.message ?: "连接中断")
        }
    }
}
