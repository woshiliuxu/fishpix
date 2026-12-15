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

sealed interface RealtimeEvent {
    data object Connecting : RealtimeEvent
    data object Connected : RealtimeEvent
    data object Disconnected : RealtimeEvent
    data object AuthRequired : RealtimeEvent
    /** 认证后没等到 ready 就被断开：同一账号连接数满了。 */
    data object ConnectionLimited : RealtimeEvent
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
    private var connected = false
    private var opening = false
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var pongTimeoutJob: Job? = null
    private var reconnectJob: Job? = null
    private var ticket: String? = null
    private var attempts = 0
    private var generation = 0
    private var awaitingPong = false
    private var authExpiresAt = 0L
    /** 已发出 authenticate，还在等 ready；此时被断开基本就是连接数满了（服务端只回 close）。 */
    private var awaitingAuth = false
    private var authSentAt = 0L

    fun start(coroutineScope: CoroutineScope) {
        if (active) return
        scope = coroutineScope
        active = true
        attempts = 0
        open()
    }

    fun stop() {
        active = false
        connected = false
        opening = false
        awaitingPong = false
        awaitingAuth = false
        authSentAt = 0L
        generation++
        heartbeatJob?.cancel()
        heartbeatJob = null
        pongTimeoutJob?.cancel()
        pongTimeoutJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        webSocket?.close(1000, "离开聊天室")
        webSocket = null
        ticket = null
    }

    /**
     * 回到前台时调用：还在连着就立即 ping 探活（6 秒无 pong 强制重建），
     * 已经断了但还在退避等待就跳过等待立刻重连，避免亮屏后红黄灯转半天。
     */
    fun onAppForeground() {
        if (!active) return
        val owner = scope ?: return
        if (connected) {
            Log.i(TAG, "onAppForeground: 探活")
            awaitingPong = true
            webSocket?.send(frame("ping"))
            pongTimeoutJob?.cancel()
            pongTimeoutJob = owner.launch(Dispatchers.IO) {
                delay(6_000)
                if (awaitingPong && connected && active) {
                    Log.w(TAG, "前台探活超时，重建连接")
                    connected = false
                    webSocket?.cancel()
                }
            }
        } else if (!opening) {
            Log.i(TAG, "onAppForeground: 立即重连")
            reconnectJob?.cancel()
            reconnectJob = null
            open()
        }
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
        if (!active || opening) return
        opening = true
        owner.launch(Dispatchers.IO) {
            try {
                Log.i(TAG, "open: 取聊天室票据")
                emit(RealtimeEvent.Connecting)
                val issued = api.getChatRealtimeTicket()
                Log.i(TAG, "open: 取票成功 path=${issued.path} ticketLen=${issued.ticket.length}")
                if (issued.ticket.isBlank()) {
                    throw ApiException("invalid_ticket", 200, "实时票据为空")
                }
                // 票据是网络请求，期间可能已经 stop()；不要再把已关闭的连接重新挂上。
                if (!active) {
                    opening = false
                    return@launch
                }
                ticket = issued.ticket
                val url = if (issued.path.startsWith("ws")) {
                    issued.path
                } else {
                    "wss://fishpi.cn${issued.path}"
                }
                val request = Request.Builder().url(url).build()
                val gen = ++generation
                awaitingAuth = false
                authSentAt = 0L
                Log.i(TAG, "open: 建立 WebSocket $url gen=$gen")
                webSocket = client.newWebSocket(request, ChatListener(gen))
                opening = false
            } catch (error: ApiException) {
                opening = false
                Log.w(TAG, "open: 取票失败 ${error.apiCode}(${error.httpCode}) ${error.message}")
                if (error.httpCode == 401) {
                    active = false
                    connected = false
                    emit(RealtimeEvent.AuthRequired)
                } else {
                    emit(RealtimeEvent.Error(error.message))
                    scheduleReconnect(error.message)
                }
            } catch (error: Exception) {
                opening = false
                Log.w(TAG, "open: 连接准备异常 ${error.javaClass.simpleName}: ${error.message}")
                emit(RealtimeEvent.Error(error.message ?: "实时连接失败"))
                scheduleReconnect(error.message ?: "实时连接失败")
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        pongTimeoutJob?.cancel()
        awaitingPong = false
        heartbeatJob = scope?.launch(Dispatchers.IO) {
            while (isActive) {
                delay(25_000)
                if (!connected) break
                awaitingPong = true
                webSocket?.send(frame("ping"))
                pongTimeoutJob?.cancel()
                pongTimeoutJob = scope?.launch(Dispatchers.IO) {
                    delay(12_000)
                    if (awaitingPong && connected && active) {
                        Log.w(TAG, "心跳超时（12 秒无 pong），重建连接")
                        connected = false
                        webSocket?.cancel()
                    }
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        pongTimeoutJob?.cancel()
        pongTimeoutJob = null
        awaitingPong = false
    }

    private fun scheduleReconnect(reason: String) {
        if (!active) return
        // 退避 3 → 6 → 12 → 30 → 60 秒，对齐 RealtimeHub，避免服务端异常时每 3 秒狂打。
        val delayMs = when (attempts) {
            0 -> 3_000L
            1 -> 6_000L
            2 -> 12_000L
            3 -> 30_000L
            else -> 60_000L
        }
        attempts += 1
        Log.i(TAG, "scheduleReconnect: ${delayMs}ms 后重连（$reason）")
        reconnectJob?.cancel()
        reconnectJob = scope?.launch {
            delay(delayMs)
            if (active) open()
        }
    }

    private fun handleDisconnect(reason: String, planned: Boolean) {
        if (!active) return
        // 票据已发、还没收到 ready 就在极短时间内断开：服务端对认证失败只做 remove/close，
        // 不发错误帧；最常见的就是同账号连接数达到上限（8 条），被拒在 authenticate 这一步。
        val authRejected = awaitingAuth && authSentAt > 0 &&
            System.currentTimeMillis() - authSentAt <= AUTH_REJECT_WINDOW_MS
        awaitingAuth = false
        authSentAt = 0L
        connected = false
        opening = false
        stopHeartbeat()
        if (authRejected) {
            Log.w(TAG, "handleDisconnect(authRejected): $reason")
            emit(RealtimeEvent.ConnectionLimited)
            // 连接数没释放前重试也没用，拉长间隔避免红黄灯狂闪和反复取票；
            // 用户关掉其他设备/网页后最多 15 秒自动恢复，回前台时也会立刻重连。
            reconnectJob?.cancel()
            reconnectJob = scope?.launch {
                delay(15_000)
                if (active) open()
            }
            return
        }
        emit(RealtimeEvent.Disconnected)
        // 正常到期（1000）或服务端在授权到期时断开：快速重连；异常掉线按退避。
        if (planned || (authExpiresAt > 0 && System.currentTimeMillis() >= authExpiresAt - 2_000)) {
            Log.i(TAG, "handleDisconnect(planned): $reason")
            reconnectJob?.cancel()
            reconnectJob = scope?.launch {
                delay(300)
                if (active) {
                    // 正常轮换不增加失败退避次数。
                    attempts = 0
                    open()
                }
            }
        } else {
            Log.w(TAG, "handleDisconnect: $reason")
            scheduleReconnect(reason)
        }
    }

    private inner class ChatListener(private val gen: Int) : WebSocketListener() {
        private fun current(): Boolean = active && gen == generation

        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (!current()) return
            Log.i(TAG, "onOpen: HTTP ${response.code}")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!current()) return
            val message = try {
                JSONObject(text)
            } catch (_: Exception) {
                Log.w(TAG, "onMessage: 非 JSON 帧 len=${text.length}")
                return
            }
            when (val type = message.optString("type")) {
                "authentication.required" -> {
                    Log.i(TAG, "onMessage: authentication.required")
                    val issued = ticket.orEmpty()
                    val sent = webSocket.send(frame("authenticate") { put("ticket", issued) })
                    awaitingAuth = true
                    authSentAt = System.currentTimeMillis()
                    Log.i(TAG, "authenticate send=$sent ticketLen=${issued.length}")
                }
                "ready" -> {
                    awaitingAuth = false
                    authSentAt = 0L
                    val data = message.optJSONObject("data")
                    authExpiresAt = data?.optLong("expiresAt") ?: 0L
                    Log.i(TAG, "onMessage: ready data=$data")
                    val sentPresence = webSocket.send(frame("chat.presence") { put("active", true) })
                    Log.i(TAG, "chat.presence send=$sentPresence")
                    awaitingPong = false
                    attempts = 0
                    connected = true
                    reconnectJob?.cancel()
                    reconnectJob = null
                    startHeartbeat()
                    emit(RealtimeEvent.Connected)
                    emit(RealtimeEvent.SyncRequired("ready"))
                }
                "pong" -> {
                    awaitingPong = false
                    pongTimeoutJob?.cancel()
                    pongTimeoutJob = null
                }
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
            if (!current()) return
            Log.i(TAG, "onClosing: code=$code reason=$reason")
            webSocket.close(1000, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!current()) return
            Log.i(TAG, "onClosed: code=$code reason=$reason")
            handleDisconnect("onClosed code=$code reason=$reason", planned = code == 1000)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!current()) return
            val body = runCatching { response?.body?.string()?.take(200) }.getOrNull()
            Log.w(TAG, "onFailure: ${t.javaClass.simpleName}: ${t.message} response=${response?.code} body=$body")
            handleDisconnect("${t.javaClass.simpleName}: ${t.message}", planned = false)
        }
    }

    private companion object {
        const val TAG = "FishPiX-ChatWS"
        const val AUTH_REJECT_WINDOW_MS = 3_000L
    }
}
