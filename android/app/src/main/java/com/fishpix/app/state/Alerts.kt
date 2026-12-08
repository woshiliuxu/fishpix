package com.fishpix.app.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fishpix.app.data.ChannelSignal
import com.fishpix.app.data.ConversationRepository
import com.fishpix.app.data.NotificationRepository
import com.fishpix.app.data.NotificationItem
import com.fishpix.app.data.RealtimeChannel
import com.fishpix.app.data.RealtimeHub
import com.fishpix.app.data.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 应用内提示的类别，决定横幅图标。 */
enum class AlertKind { Mention, Reply, Comment, Point, Follow, System, Message }

/**
 * 一条应用内提示。
 *
 * [target] 为 null 表示只告知、不跳转。
 * [peerId] 有值时点横幅打开对应私信会话。
 */
data class InAppAlert(
    val id: String,
    val kind: AlertKind,
    val title: String,
    val body: String,
    val target: AppTab? = AppTab.Notifications,
    val peerId: String? = null,
    val peerName: String = "",
)

/**
 * 应用内提示队列。
 *
 * 只保留「当前该显示的那一条」：横幅是瞬时提示，不是通知中心，
 * 多条同时到达时合并成一条并标出总数，其余靠通知页的未读数呈现。
 *
 * 同一 id 60 秒内不重复弹——服务端明确说事件可能合并或重复推送。
 */
class AlertCenter {
    private val _current = MutableStateFlow<InAppAlert?>(null)
    val current: StateFlow<InAppAlert?> = _current.asStateFlow()

    private val recentlyShown = LinkedHashMap<String, Long>()

    fun push(alerts: List<InAppAlert>) {
        if (alerts.isEmpty()) return
        val now = System.currentTimeMillis()
        recentlyShown.entries.removeAll { now - it.value > DEDUPE_WINDOW_MS }
        val fresh = alerts.filter { recentlyShown[it.id] == null }
        if (fresh.isEmpty()) return
        fresh.forEach { recentlyShown[it.id] = now }
        val head = fresh.first()
        _current.value = if (fresh.size > 1) {
            head.copy(title = "${head.title}（共 ${fresh.size} 条）")
        } else {
            head
        }
    }

    fun dismiss(id: String) {
        // 只有当前这条被收起时才清空，避免「新提示刚到、旧提示的定时器把它关掉」。
        if (_current.value?.id == id) _current.value = null
    }

    fun clear() {
        _current.value = null
        recentlyShown.clear()
    }

    private companion object {
        const val DEDUPE_WINDOW_MS = 60_000L
    }
}

/**
 * 应用内实时的装配点。
 *
 * 职责：跟随登录态启停 [RealtimeHub]，把「某个频道变了」的信号翻成一次重读，
 * 再翻成一条可展示的 [InAppAlert]。
 *
 * 为什么不是 NotificationViewModel 兼任：通知页在别的 tab 时它仍然常驻，
 * 但它的 state 只服务于通知列表；横幅是全局的，必须独立于页面。
 */
class AlertViewModel(
    private val hub: RealtimeHub,
    private val repository: NotificationRepository,
    private val conversations: ConversationRepository,
    private val alertCenter: AlertCenter,
) : ViewModel() {
    /** 当前要展示的那一条（同一时刻只展示一条，多条到达时合并计数）。 */
    val alert: StateFlow<InAppAlert?> = alertCenter.current

    private var observing = false
    private var started = false

    /** 已知通知 id。首个快照只记录、不弹，否则冷启动会把历史未读全弹一遍。 */
    private val knownIds = LinkedHashSet<String>()
    private var primed = false
    private val knownUnread = LinkedHashMap<String, Int>()
    private var messagesPrimed = false

    /**
     * 人已经在私信 tab（列表或会话）时，别再弹「有人给你发消息」——
     * 列表自己会刷新，弹横幅纯属打扰。
     */
    @Volatile
    private var suppressPmAlerts = false

    /**
     * 连接建立后的静默期。
     *
     * 服务端在「连接刚建立」时可能补推一帧 `changed`（它不区分「你刚连上」和
     * 「真的来了新东西」），冷启动就会凭空弹一条「收到新消息」。这里给一个
     * 15 秒宽限：期间照常刷新数据、更新角标，但绝不弹横幅。
     */
    private var quietUntil = 0L

    fun setSuppressPmAlerts(suppress: Boolean) {
        suppressPmAlerts = suppress
    }

    fun start(session: SessionManager) {
        if (observing) return
        observing = true
        var boundUser = session.userName.value

        viewModelScope.launch {
            session.token.collect { token ->
                val hasToken = !token.isNullOrBlank()
                if (hasToken && !started) {
                    started = true
                    boundUser = session.userName.value
                    quietUntil = System.currentTimeMillis() + QUIET_PERIOD_MS
                    hub.start(viewModelScope)
                } else if (!hasToken) {
                    started = false
                    boundUser = ""
                    hub.stop()
                    knownIds.clear()
                    primed = false
                    knownUnread.clear()
                    messagesPrimed = false
                    quietUntil = 0L
                    alertCenter.clear()
                }
            }
        }

        viewModelScope.launch {
            session.userName.collect { user ->
                if (!started) return@collect
                if (user.isBlank() || user.equals(boundUser, ignoreCase = true)) return@collect
                boundUser = user
                hub.stop()
                knownIds.clear()
                primed = false
                knownUnread.clear()
                messagesPrimed = false
                quietUntil = System.currentTimeMillis() + QUIET_PERIOD_MS
                alertCenter.clear()
                hub.start(viewModelScope)
            }
        }

        viewModelScope.launch {
            hub.signals.collect(::handleSignal)
        }
    }

    /** 横幅自动收起或用户点了之后调用。 */
    fun dismiss(id: String) = alertCenter.dismiss(id)

    private suspend fun handleSignal(signal: ChannelSignal) {
        Log.i(TAG, "频道信号：${signal.channel.label}/${signal.type}")
        // 每次（重）连上都要重新给一段静默期。
        // 服务端在连接建立后会把「当前有变化」补推一次，不区分「你刚连上」和「真的来了新东西」；
        // 只给冷启动设静默期的话，断线重连就会凭空弹一条「收到新私信」。
        if (signal.connected) {
            quietUntil = System.currentTimeMillis() + QUIET_PERIOD_MS
            // 连上时先记下当前未读，后面的 changed 才能跟这份快照比，而不是把第一条真消息当成基线吃掉。
            when (signal.channel) {
                RealtimeChannel.Notifications -> if (!primed) refreshNotifications()
                RealtimeChannel.Messages -> if (!messagesPrimed) refreshPrivateMessages()
            }
            return
        }
        when (signal.channel) {
            RealtimeChannel.Notifications -> refreshNotifications()
            RealtimeChannel.Messages -> refreshPrivateMessages()
        }
    }

    /**
     * 通知帧不带内容，收到后重读第一页再和已知 id 做差。
     *
     * 只拉 `all` 第一页：新通知一定出现在最前面，翻到第二页时头部已经够用；
     * 未读数的变化由通知页自己刷新，这里不重复拉。
     */
    private suspend fun refreshNotifications() {
        val page = runCatching { repository.load(type = NotificationCategory.All.key, status = "all") }
            .getOrNull() ?: return
        if (page.items.isEmpty()) return

        if (!primed) {
            page.items.forEach { knownIds += it.id }
            primed = true
            return
        }

        val fresh = page.items.filter { it.id !in knownIds && !it.hasRead }
        page.items.forEach { knownIds += it.id }
        if (knownIds.size > MAX_KNOWN_IDS) {
            // 只留最近的一批，防止长时间前台运行把集合撑大。
            val keep = knownIds.toList().takeLast(MAX_KNOWN_IDS)
            knownIds.clear()
            knownIds.addAll(keep)
        }
        if (fresh.isEmpty()) return
        if (inQuietPeriod()) {
            Log.i(TAG, "启动静默期内收到 ${fresh.size} 条新通知，只更新不弹横幅")
            return
        }
        Log.i(TAG, "收到 ${fresh.size} 条新通知，弹出横幅：${fresh.first().id}")
        alertCenter.push(fresh.map(::toAlert))
    }

    /**
     * 私信帧不带正文。比对会话未读数，只有真的多了未读才弹「有人给你发消息」。
     * 点横幅带上 peerId，进私信并打开那个人的会话。
     */
    private suspend fun refreshPrivateMessages() {
        val items = runCatching { conversations.loadConversations().first }.getOrNull() ?: return
        if (!messagesPrimed) {
            items.forEach { knownUnread[it.peerId] = it.unreadCount }
            messagesPrimed = true
            return
        }
        val fresh = items.filter { it.unreadCount > (knownUnread[it.peerId] ?: 0) }
        items.forEach { knownUnread[it.peerId] = it.unreadCount }
        if (fresh.isEmpty() || inQuietPeriod() || suppressPmAlerts) return
        val head = fresh.first()
        val name = head.peerName.ifBlank { head.peerUserName }.ifBlank { "鱼友" }
        alertCenter.push(
            listOf(
                InAppAlert(
                    id = "pm-${head.peerId}-${head.lastMessageAt}-${head.unreadCount}",
                    kind = AlertKind.Message,
                    title = "有人给你发消息",
                    body = "$name：${head.lastMessagePreview.ifBlank { "发来一条私信" }}",
                    target = AppTab.Messages,
                    peerId = head.peerId,
                    peerName = name,
                ),
            ),
        )
    }

    /** 连接刚建立的一小段时间内不弹横幅，避免冷启动凭空冒出一条提示。 */
    private fun inQuietPeriod(): Boolean = System.currentTimeMillis() < quietUntil

    private fun toAlert(item: NotificationItem): InAppAlert {
        val kind = when (item.category) {
            "at" -> AlertKind.Mention
            "reply" -> AlertKind.Reply
            "commented" -> AlertKind.Comment
            "point" -> AlertKind.Point
            "following" -> AlertKind.Follow
            else -> AlertKind.System
        }
        // 标题沿用服务端给的（「聊天室有人提到了你」这类），缺少时按类别兜底。
        val title = item.title.ifBlank { kind.defaultTitle() }
        val body = item.description.ifBlank { item.articleTitle }
        return InAppAlert(
            id = item.id,
            kind = kind,
            title = title,
            body = body,
            target = AppTab.Notifications,
        )
    }

    private fun AlertKind.defaultTitle(): String = when (this) {
        AlertKind.Mention -> "有人提到了你"
        AlertKind.Reply -> "收到新回复"
        AlertKind.Comment -> "收到新评论"
        AlertKind.Point -> "积分变动"
        AlertKind.Follow -> "有人关注了你"
        AlertKind.System -> "系统通知"
        AlertKind.Message -> "收到新私信"
    }

    private companion object {
        const val TAG = "FishPiX-Alert"
        const val MAX_KNOWN_IDS = 200

        /** 冷启动静默期：期间只刷新数据，不弹横幅。 */
        const val QUIET_PERIOD_MS = 15_000L
    }
}
