package com.fishpix.app.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fishpix.app.data.ChatCard
import com.fishpix.app.data.ChatMessage
import com.fishpix.app.data.ChatSystemEvent
import com.fishpix.app.data.EmojiShortcodes
import com.fishpix.app.data.OnlineUser
import com.fishpix.app.data.ReactionItem
import com.fishpix.app.state.ChatConnection
import com.fishpix.app.state.ChatUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 判断一条消息是不是自己发的。
 *
 * 接口里 `author.userName` 是登录用户名，`author.userNickname` 才是昵称。
 * 之前拿昵称去比登录名，只要设置过昵称，自己的消息就全被判成别人的、跑到左栏。
 * `client` 只作为「这台设备用这个包发的」的兜底，不能当主判据。
 */
private fun isOwnMessage(message: ChatMessage, currentUserName: String): Boolean {
    if (currentUserName.isNotBlank() &&
        message.authorUserName.equals(currentUserName, ignoreCase = true)
    ) {
        return true
    }
    return message.authorUserName.isBlank() &&
        com.fishpix.app.data.FishpiApi.isOwnClient(message.client)
}

/** 同一个人 3 分钟内的连续纯文本消息：不重复头像和昵称，块间距也收紧。 */
private fun isContinuation(previous: ChatMessage?, current: ChatMessage): Boolean {
    if (previous == null) return false
    if (previous.type != "text" || current.type != "text") return false
    if (previous.authorUserName.isBlank()) return false
    if (!previous.authorUserName.equals(current.authorUserName, ignoreCase = true)) return false
    val gap = current.createdAt - previous.createdAt
    return gap in 0L..(3 * 60 * 1000L)
}

/** 传给 animateScrollToItem 的 scrollOffset：足够大就会被夹到最大滚动量，即列表贴底。 */
private const val BOTTOM_OFFSET = 100_000



/** 悬浮 CD 的直径；拖动边界也按它算。 */
private val DiscSize = 64.dp

/**
 * 聊天室。消息按接口真实字段渲染：
 * author / tail（小尾巴）/ reactions（表态）/ card（红包·音乐·天气）。
 *
 * [imeInset] 是键盘当前的底部内边距（逐帧变化）。列表的 contentPadding 跟着它变，
 * 所以必须**每一帧**重新贴底，只在「键盘开/关」翻转时滚一次会按旧内边距算目标位置、停在半空。
 *
 * [hasMoreOlder] / [loadingOlder] / [onLoadOlder] 驱动顶部的下拉加载历史消息。
 */

/** 聊天时间线上的一行：一条消息，或一条即时公告。 */
private sealed interface ChatRow {
    val key: String
    val time: Long

    data class Msg(val message: ChatMessage) : ChatRow {
        override val key: String get() = "m_${message.id}"
        override val time: Long get() = message.createdAt
    }

    data class Notice(val event: ChatSystemEvent) : ChatRow {
        override val key: String get() = "s_${event.id}"
        override val time: Long get() = event.createdAt
    }
}

/**
 * 聊天室的状态提示：没有消息 / 首次加载失败。
 *
 * 之前这里是 EmptyPanel / ErrorPanel —— 居中 64dp 圆图标 + 标题 + 副标题 + 黄色胶囊按钮，
 * 占满整页。三种完全不同的原因共用同一张脸，冷启动首帧还会误判成「加载完了但没有消息」，
 * 看起来就像「中间弹出来一块、带个黄色按钮」。
 *
 * 现在压成顶部一行灰字：状态不该是主角，聊天内容才是。重试只是可点的文字，不再铺黄色。
 */
@Composable
private fun ChatStatusLine(
    text: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = colors.secondaryContent,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
fun ChatScreen(
    state: ChatUiState,
    currentUserName: String,
    isLoggedIn: Boolean,
    contentPadding: PaddingValues,
    topBarInset: Dp,
    imeInset: Dp,
    onRequireLogin: () -> Unit,
    onRetry: () -> Unit,
    onLoadOlder: () -> Unit,
    onOpenUser: (String) -> Unit = {},
    /** 气泡里的站内 / 外链：交给主壳分流（文章、用户、清风、浏览器）。 */
    onOpenLink: (String) -> Unit = {},
    /** 长按消息：弹出贴气泡的操作横条（复制 / 引用 / @ / 复读 / 撤回）。 */
    onLongPressMessage: (MessageMenuTarget) -> Unit = {},
    /** 长按头像：对齐 UniApp `atUser`，把 `@登录名` 插进输入框。 */
    onAtUser: (String) -> Unit = {},
    /** 点红包卡片：打开红包详情（P0-3）。参数是红包消息 id（即红包 ID）。 */
    onOpenRedPacket: (ChatMessage) -> Unit = {},
    /** 用户是否正在翻历史（不在底部）：主壳据此把底部导航收起来，只留输入栏。 */
    onHistoryModeChange: (Boolean) -> Unit = {},
    /** 未读条数上报给主壳：回到底部的圆钮画在玻璃层里，显隐由主壳决定。 */
    onUnseenCountChange: (Int) -> Unit = {},
    /** 主壳里那枚圆钮点一下就把这个 token +1，这里接住并真正滚到底。 */
    scrollToBottomToken: Int = 0,
    /** 点掉「同账号连接数已满」提示。 */
    onDismissConnectionHint: () -> Unit = {},
    /**
     * 本页当前是否可见。
     *
     * 录音盘是个 12 秒一圈的无限动画：只要它被组合着，就会每帧请求一次窗口重绘。
     * 保留相邻页（beyondViewportPageCount = 1）之后，聊天室在别的 tab 下依然被组合，
     * 于是「文章页静止 18fps」——量到的其实是聊天室的唱片在转。隐藏时必须停。
     */
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (!isLoggedIn || state.requiresLogin) {
        // 与私信 /「我的」未登录态同一套 EmptyPanel，别再搞成列表行另一种风格。
        EmptyPanel(
            title = "登录后进入聊天室",
            description = "聊天消息与在线用户需要登录后读取；未登录仍可浏览文章",
            modifier = modifier.fillMaxSize().padding(contentPadding),
            systemName = "bubble.left.and.bubble.right",
            actionText = "去登录",
            onAction = onRequireLogin,
        )
        return
    }

    val listState = rememberLazyListState()
    val context = LocalContext.current
    val currentState by rememberUpdatedState(state)
    val currentUserName by rememberUpdatedState(currentUserName)

    // 用户是否停在列表底部（最后一条消息可见）。看历史时为 false，
    // 这时来新消息绝不能把他拽到底部，只在输入栏右上角浮一个回底圆钮。
    var atBottom by remember { mutableStateOf(true) }
    val currentAtBottom by rememberUpdatedState(atBottom)
    // 用户想待在最新（true）还是主动翻历史（false）。和 atBottom 的区别：
    // atBottom 是布局事实（内容一变长就可能变 false），这个是意图，只由手指上拖改写。
    var pinToLatest by remember { mutableStateOf(true) }
    var unseenCount by remember { mutableStateOf(0) }
    var seenMessageId by remember { mutableStateOf<String?>(null) }
    var lastMessageId by remember { mutableStateOf<String?>(null) }
    // 点开的大图；非空时整页盖一层查看器（可多图左右滑）。
    var imageViewer by remember { mutableStateOf<ImageViewerRequest?>(null) }
    // 正在播放的音乐卡片：右侧挂一张旋转的圆盘，点它停止。
    var nowPlaying by remember { mutableStateOf<NowPlaying?>(null) }
    val mediaPlayer = remember { android.media.MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer.release() }
            nowPlaying = null
        }
    }
    val stopMusic: () -> Unit = {
        runCatching { mediaPlayer.reset() }
        nowPlaying = null
    }
    val playMusic: (ChatCard) -> Unit = { card ->
        val url = musicPlayUrl(card.musicSource)
        if (url.isBlank()) {
            Toast.makeText(context, "这首歌没有可播放的地址", Toast.LENGTH_SHORT).show()
        } else {
            stopMusic()
            runCatching {
                mediaPlayer.reset()
                mediaPlayer.setDataSource(url)
                mediaPlayer.setOnErrorListener { _, _, _ ->
                    nowPlaying = null
                    Toast.makeText(context, "播放失败，换首歌试试", Toast.LENGTH_SHORT).show()
                    true
                }
                mediaPlayer.setOnPreparedListener { it.start() }
                mediaPlayer.prepareAsync()
                nowPlaying = NowPlaying(
                    title = card.musicTitle.ifBlank { "一首歌" },
                    coverUrl = card.musicCoverUrl,
                    url = url,
                )
            }.onFailure {
                nowPlaying = null
                Toast.makeText(context, "播放失败，换首歌试试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 消息与即时公告合成一条时间线：公告按 createdAt 插进消息之间，
    // 领取红包 / 有人进出房这类事件就落在它发生的位置，而不是全堆在末尾。
    val timeline = remember(state.messages, state.systemEvents) {
        val rows = ArrayList<ChatRow>(state.messages.size + state.systemEvents.size)
        state.messages.forEach { rows += ChatRow.Msg(it) }
        state.systemEvents.forEach { rows += ChatRow.Notice(it) }
        rows.sortBy { it.time }
        rows
    }
    // 贴底目标从「消息条数」变成「时间线条数」，否则尾部公告会挡住最后一条消息。
    val bottomIndex = timeline.size

    // ── 冷启动入场 ─────────────────────────────────────────────────────────
    // 首屏会先后到两批数据：先磁盘缓存（立刻可见），再网络最新页（覆盖）。
    // 两批都贴底，如果都播 animateScrollToItem，看到的就是「滑一下、停、再滑一下」，
    // 而第一次滑还是从列表顶部一路滑到底——这就是那个很丑的抖动。
    // 现在：首批先瞬时定位再淡入，之后 600ms 内也一律瞬时贴底，动画交给数据稳定之后。
    var entranceQuiet by remember { mutableStateOf(true) }
    var contentRevealed by remember { mutableStateOf(false) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentRevealed) 1f else 0f,
        animationSpec = tween(180),
        label = "chatEntrance",
    )
    LaunchedEffect(contentRevealed) {
        if (!contentRevealed) return@LaunchedEffect
        delay(600)
        entranceQuiet = false
    }
    suspend fun pinToBottom() {
        if (entranceQuiet) {
            listState.scrollToItem(bottomIndex, BOTTOM_OFFSET)
        } else {
            listState.animateScrollToItem(bottomIndex, BOTTOM_OFFSET)
        }
    }

    // 更早的消息是**插在第一条上面**的，不是换一页。LazyColumn 按索引记滚动位置，
    // 前面多插 N 条，正在读的那一行就往下挪 N 行——看起来就是「啪一下翻了页」。
    // 所以加载前记下「正在看的那一行」的 key 和屏幕内偏移，加载后把它顶回原位。
    var anchorKey by remember { mutableStateOf<String?>(null) }
    var anchorOffset by remember { mutableStateOf(0) }
    // 记下当时的「头部 key」与「条数」：只有头部变了 + 条数变多才是真的前插。
    // 否则尾部来一条新消息也会触发恢复，把正在读历史的人按回旧位置——
    // 表现就是「读着读着突然跳走，还以为回到了最新」。
    var anchorHeadKey by remember { mutableStateOf<String?>(null) }
    var anchorSize by remember { mutableStateOf(0) }
    val currentTimeline by rememberUpdatedState(timeline)
    val loadOlderAnchored: () -> Unit = {
        val index = listState.firstVisibleItemIndex
        // 列表第 0 项是顶部加载提示，时间线从第 1 项开始。
        // 已经滚到最顶（index == 0，视口里只有那行提示）时不能把锚点记成 null ——
        // 那样前插之后没人把位置顶回来，越拉历史视口就越往更早的地方滑（一路滑到几小时前）。
        // 这种时候就拿时间线第一条当锚点，并且偏移清零，等价于「保持在当前这批的最上面」。
        val timelineIndex = (index - 1).coerceAtLeast(0)
        anchorKey = currentTimeline.getOrNull(timelineIndex)?.key
        anchorOffset = if (index == 0) 0 else listState.firstVisibleItemScrollOffset
        anchorHeadKey = currentTimeline.firstOrNull()?.key
        anchorSize = currentTimeline.size
        onLoadOlder()
    }
    val currentAnchorAndLoad by rememberUpdatedState(loadOlderAnchored)

    // 滚到顶部附近就静默加载更早的一批。armed 保证一次「滚到顶」只加载一批；
    // 往下滚过几条才会重新武装，避免一口气把历史全拉完。
    // 注意必须走 currentAnchorAndLoad()，直接 onLoadOlder() 会漏记锚点，那就是「翻页」。
    var autoLoadArmed by remember { mutableStateOf(true) }
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
            val s = currentState
            if (index >= 3) autoLoadArmed = true
            if (index <= 1 && autoLoadArmed && s.hasMoreOlder && !s.loadingOlder) {
                autoLoadArmed = false
                currentAnchorAndLoad()
            }
        }
    }
    // 每次滚动都刷新「是否在底部」。停在底部时把未读清零，并记录当前最后一条已读。
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            // 重排的那一帧 layoutInfo 可能只有一两项，按 index 比大小会误判成「在底部」，
            // 于是下一条新消息就把正在读历史的人拽到底。这里补两道：列表要真的有内容、
            // 而且已经滚不动（canScrollForward=false）才算到底。
            total > 2 && !listState.canScrollForward && lastVisible >= total - 2
        }.collect { nearBottom ->
            atBottom = nearBottom
            if (nearBottom) {
                // 滑回底部就算「愿意待在最新」，后续内容变长继续跟着贴底。
                pinToLatest = true
                unseenCount = 0
                seenMessageId = currentState.messages.lastOrNull()?.id
            }
        }
    }
    // 新消息策略：首次加载 / 自己发的 / 用户本来就在底部 → 贴底；
    // 用户正翻历史 → 不滚动，累计未读条数，等他点按钮再回到底部。
    // 系统公告（有人进 / 出房间、红包被领）也算新内容：在底部要跟着往下滑，
    // 否则公告会落在视口之外，看起来像「系统消息不自动到底」。
    var lastNoticeId by remember { mutableStateOf<String?>(null) }
    val newestMessageId = state.messages.lastOrNull()?.id
    val newestNoticeId = state.systemEvents.lastOrNull()?.id
    LaunchedEffect(newestMessageId, newestNoticeId) {
        val messages = currentState.messages
        if (messages.isEmpty()) return@LaunchedEffect
        val newLastId = messages.last().id
        val noticeChanged = newestNoticeId != lastNoticeId
        lastNoticeId = newestNoticeId
        if (lastMessageId == null) {
            lastMessageId = newLastId
            seenMessageId = newLastId
            atBottom = true
            unseenCount = 0
            // 首批数据不播动画：瞬时定位后再淡入，用户只会看到内容已经停在底部。
            pinToBottom()
            contentRevealed = true
        } else if (newLastId != lastMessageId) {
            val last = messages.last()
            val isOwn = isOwnMessage(last, currentUserName)
            lastMessageId = newLastId
            // atBottom 是异步标记，可能因为重排误判；再核一次布局：
            // 视口里的最后一项必须已经贴近末尾，才允许自动滚到底。
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            val nearEnd = lastVisible >= layout.totalItemsCount - 4
            if ((currentAtBottom && nearEnd) || isOwn) {
                unseenCount = 0
                seenMessageId = newLastId
                atBottom = true
                pinToLatest = true
                pinToBottom()
            } else {
                val seenIndex = messages.indexOfFirst { it.id == seenMessageId }
                unseenCount = if (seenIndex >= 0) {
                    (messages.size - seenIndex - 1).coerceAtLeast(1)
                } else 1
            }
        } else if (noticeChanged) {
            // 只有公告变了：在底部就贴底，翻历史时只加未读提示，不抢滚动。
            if (currentAtBottom) {
                atBottom = true
                pinToBottom()
            } else {
                unseenCount = (unseenCount + 1).coerceAtLeast(1)
            }
        }
    }
    // 导航栏跟随滚动方向：往下滑（看更新的消息）立刻恢复，往上翻历史就收起。
    // 之前只有「回到底部」才恢复，往回滑一点导航不出来，很别扭。
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { listState.lastScrolledForward }
            .collect { forward -> if (forward) onHistoryModeChange(false) }
    }
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { listState.lastScrolledBackward }
            .collect { backward -> if (backward) onHistoryModeChange(true) }
    }
    LaunchedEffect(atBottom) {
        if (atBottom) onHistoryModeChange(false)
    }
    // 插完更早的消息后把锚点行顶回原位：视觉上就是内容从上面「长」出来，光标不动。
    // 判定必须严格：头部换了、条数还变多了，才算「前插」。尾部追加一律不碰滚动位置。
    LaunchedEffect(timeline) {
        val key = anchorKey ?: return@LaunchedEffect
        val newHead = timeline.firstOrNull()?.key
        if (newHead == anchorHeadKey || timeline.size <= anchorSize) return@LaunchedEffect
        val index = timeline.indexOfFirst { it.key == key }
        if (index < 0) return@LaunchedEffect
        anchorKey = null
        listState.requestScrollToItem(index + 1, anchorOffset)
    }
    // 键盘高度逐帧动画，contentPadding.bottom 跟着变；只在用户本来就在底部时重贴底，
    // 否则翻历史时键盘弹起也会把列表拽走。requestScrollToItem 不挂起，动画停稳后再补一次。
    val currentBottomIndex by rememberUpdatedState(bottomIndex)
    // 初次组合也会触发一次（imeInset 的初值），那时首批数据正在定位，
    // 这里再抢着滚一次就会和入场定位打架——表现同样是一入场抖一下。首轮直接跳过。
    var imeEffectArmed by remember { mutableStateOf(false) }
    LaunchedEffect(imeInset) {
        if (!imeEffectArmed) {
            imeEffectArmed = true
            return@LaunchedEffect
        }
        if (currentState.messages.isEmpty() || !currentAtBottom) return@LaunchedEffect
        listState.requestScrollToItem(currentBottomIndex, BOTTOM_OFFSET)
        delay(120)
        listState.animateScrollToItem(currentBottomIndex, BOTTOM_OFFSET)
    }
    // 底部留白是按面板实测高度算的：第一帧先用常量兜底，第二帧才拿到真值，
    // 中间还会因为话题行有无、键盘起落再变一次。留白一变，原本贴底的列表就差那么一截，
    // 最下面那条会被输入面板压住一点点。
    //
    // ⚠️ 判据必须是「布局里最后一项真的在视口最后」+「用户手指没在滑」。
    // 之前用 `atBottom` 这个异步标记，翻历史时它还没来得及更新，就会把人拽回底部
    // （表现：读历史读着读着突然跳最新，还弹一条「N 条新消息」）。
    // 手指往上拖 = 主动翻历史，关掉「保持贴底」；程序滚动（贴底、键盘、回底按钮）
    // 不经过这里，所以不会把自己误判成「用户离开了底部」。
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress to listState.lastScrolledBackward }
            .collect { (scrolling, backward) ->
                if (scrolling && backward) pinToLatest = false
            }
    }
    // 贴底不是「滚一次」，而是持续保持：消息反序列化进列表后图片/卡片还会陆续长高，
    // 每长高一点内容底边就往下走一截。这里的判据是「内容底边到可视底部的距离」，
    // 而不是 `canScrollForward` 这种布尔量。
    //
    // ⚠️ 为什么必须用距离：上一版用 (总项数, 最后可见项, canScrollForward) 三元组做判据，
    // 滚动与布局互相触发，形成一个自激循环——贴底一次、布局更新、再贴底……
    // 表现是界面静止时仍然每帧重绘（实测 4 秒 43 帧、100% 超时、GPU 单帧 10ms），
    // 整个聊天室长期只有 ~19fps。改成距离判据后，补到底距离就是 0，
    // snapshotFlow 不会再次发值，循环自然停下。
    LaunchedEffect(listState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return@snapshotFlow 0
            // viewportEndOffset 已经扣掉了 afterContentPadding（Compose 里
            // viewportEndOffset = 视口高 - afterContentPadding），所以直接用它与
            // 最后一项下边缘比较；再加一次 padding 会永远算成「差一截」。
            info.viewportEndOffset - (last.offset + last.size)
        }.collect { gap ->
            if (!pinToLatest || listState.isScrollInProgress) return@collect
            if (currentState.messages.isEmpty()) return@collect
            // 8px 容差：已经贴合就不再动，避免像素级抖动引起的反复布局。
            if (gap <= 8) return@collect
            listState.scrollToItem(currentBottomIndex, BOTTOM_OFFSET)
        }
    }

    // 「正在进入聊天室…」只在真的慢的时候出现：250ms 内到货就完全不闪这行字。
    // 之前 loading 初值就是 true，这行字每次冷启动都要闪一下，比空状态还碍眼。
    var showLoadingHint by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading, state.messages.isEmpty()) {
        if (state.loading && state.messages.isEmpty()) {
            delay(250)
            showLoadingHint = true
        } else {
            showLoadingHint = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            // 状态提示一律降级成顶部一行灰字：居中大图标 + 黄色胶囊只在开场抢视觉，
            // 而且三者文字不同、长得一样，用户根本分不清发生了什么。
            state.error != null && state.messages.isEmpty() -> ChatStatusLine(
                text = state.error.orEmpty(),
                actionText = "重试",
                onAction = onRetry,
                modifier = Modifier
                    .padding(contentPadding)
                    .align(Alignment.TopCenter),
            )
            state.messages.isEmpty() && state.loading -> if (showLoadingHint) {
                // 加载态要占满内容区并居中：之前只给了 TopCenter，64dp 的 logo 动画
                // 和文字就贴在顶栏下面，看起来像一条提示而不是「正在进入」。
                LoadingPanel(
                    message = "正在进入聊天室…",
                    modifier = Modifier
                        .padding(contentPadding)
                        .fillMaxSize(),
                )
            } else {
                // 快路径：什么都不画，避免闪一行字。缓存基本都在 250ms 内到。
                Spacer(Modifier.fillMaxSize())
            }
            state.messages.isEmpty() -> ChatStatusLine(
                text = "聊天室暂时没有消息，实时连接会自动同步。",
                modifier = Modifier
                    .padding(contentPadding)
                    .align(Alignment.TopCenter),
            )
            else -> {
                // 引用协议写的是登录名；列表里用昵称对照，渲染时换成「引用 @昵称」。
                val quoteNames = remember(state.messages) {
                    buildMap {
                        state.messages.forEach { message ->
                            val user = message.authorUserName.trim()
                            if (user.isEmpty()) return@forEach
                            val label = message.authorName.trim().ifBlank { user }
                            put(user.lowercase(), label)
                        }
                    }
                }
                LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(contentAlpha),
                contentPadding = contentPadding,
                // 间距由每一块自己给：连续消息 6dp、换人 14dp，统一 spacedBy 做不出这个差别。
                verticalArrangement = Arrangement.Top,
            ) {
                item {
                    ChatHistoryHeader(
                        loading = state.loadingOlder,
                        error = state.olderError,
                        visible = state.messages.isNotEmpty(),
                    )
                }
                itemsIndexed(timeline, key = { _, row -> row.key }) { index, row ->
                    when (row) {
                        is ChatRow.Msg -> ChatMessageRow(
                            message = row.message,
                            previous = (timeline.getOrNull(index - 1) as? ChatRow.Msg)?.message,
                            currentUserName = currentUserName,
                            quoteNameByUser = quoteNames,
                            onOpenUser = onOpenUser,
                            onAtUser = onAtUser,
                            onOpenImage = { urls, index ->
                                imageViewer = ImageViewerRequest(urls, index)
                            },
                            onOpenLink = onOpenLink,
                            onPlayMusic = playMusic,
                            onLongPress = onLongPressMessage,
                            onOpenRedPacket = onOpenRedPacket,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        is ChatRow.Notice -> ChatNoticeRow(
                            event = row.event,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                }
            }
        }
        // 同一账号实时连接数已满（最多 8 条，含网页/其他设备）：认证被服务端拒绝，
        // 顶部给出说明并让用户去关掉别处；重新连上后 ViewModel 会自动清掉这条提示。
        val connectionHint = state.connectionHint
        if (!connectionHint.isNullOrBlank()) {
            val isDark = LocalFishPiDark.current
            val hintInk = fishPiAccentInk(isDark)
            val hintBg = if (isDark) FishPiColors.Accent.copy(alpha = 0.16f) else Color(0xFFFFF6DF)
            val hintBorder = if (isDark) {
                FishPiColors.Accent.copy(alpha = 0.35f)
            } else {
                FishPiColors.Accent.copy(alpha = 0.60f)
            }
            val hintShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .padding(contentPadding)
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .clip(hintShape)
                    .background(hintBg)
                    .border(1.dp, hintBorder, hintShape)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SfIcon(
                    systemName = "exclamationmark.triangle",
                    contentDescription = null,
                    size = 16.dp,
                    tint = hintInk,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = connectionHint,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = hintInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "知道了",
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = hintInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismissConnectionHint)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        // 停在历史位置时来新消息：不抢滚动。回到底部的圆钮是 Glasmio 原生玻璃按钮，
        // 只能画在主壳的玻璃层里（玻璃控件放进采样层会让 backdrop 递归采样自己），
        // 所以这里只把未读条数上报上去，显隐交给主壳。
        LaunchedEffect(unseenCount) {
            onUnseenCountChange(unseenCount)
        }
        // 圆钮点一下 → 主壳把 token +1 → 这里真正滚到底，并清掉未读。
        LaunchedEffect(scrollToBottomToken) {
            if (scrollToBottomToken == 0) return@LaunchedEffect
            atBottom = true
            pinToLatest = true
            unseenCount = 0
            seenMessageId = currentState.messages.lastOrNull()?.id
            // 动画过程中还可能来新消息 / 底部留白刚变，动画会停在半路，
            // 所以动画结束后再补一次「请求贴底」，确保真的到了最后一行。
            listState.animateScrollToItem(currentBottomIndex, BOTTOM_OFFSET)
            listState.requestScrollToItem(currentBottomIndex, BOTTOM_OFFSET)
        }
        imageViewer?.let { request ->
            FishPiImageViewer(request = request, onDismiss = { imageViewer = null })
        }
        nowPlaying?.let { track ->
            // 悬浮 CD：默认贴在右侧中间，可以手指拖到任意位置，点盘面或右上角的叉都停。
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val colors = GlasmioTheme.colors
                val density = LocalDensity.current
                val discPx = with(density) { DiscSize.toPx() }
                val edgePx = with(density) { 8.dp.toPx() }
                val maxX = (constraints.maxWidth - discPx - edgePx).coerceAtLeast(edgePx)
                val maxY = (constraints.maxHeight - discPx - edgePx).coerceAtLeast(edgePx)
                val defaultX = maxX
                val defaultY = (constraints.maxHeight * 0.42f).coerceIn(edgePx, maxY)
                var spot by remember(track.url) { mutableStateOf<Offset?>(null) }
                val x = spot?.x ?: defaultX
                val y = spot?.y ?: defaultY
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .pointerInput(Unit) {
                            detectDragGestures { change, amount ->
                                change.consume()
                                val current = spot ?: Offset(defaultX, defaultY)
                                spot = Offset(
                                    x = (current.x + amount.x).coerceIn(edgePx, maxX),
                                    y = (current.y + amount.y).coerceIn(edgePx, maxY),
                                )
                            }
                        },
                ) {
                    NowPlayingDisc(
                        track = track,
                        onStop = stopMusic,
                        spinning = isActive,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    // 关闭角标：点一下整首歌就停，CD 收起。
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(colors.content)
                            .clickable(onClick = stopMusic),
                        contentAlignment = Alignment.Center,
                    ) {
                        SfIcon(
                            systemName = "xmark",
                            contentDescription = "关闭播放",
                            size = 9.dp,
                            tint = colors.groupedBackground,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 正在播放的圆形 CD：封面当唱片、匀速旋转，点击停止并收起。
 *
 * 没封面时画成黑胶唱片的同心圆纹 + 一个随角度转动的标记，否则纯色圆盘转不转都看不出来。
 *
 * 两点性能约定：
 * 1. 角度只在 `graphicsLayer { }` 的 lambda 里读。写成 `graphicsLayer(rotationZ = angle)`
 *    会把状态读在组合阶段，每帧重组整棵子树（连 AsyncImage 一起），实测掉到 18fps；
 *    改成 lambda 后读发生在绘制阶段，只重画这一层，不重组。
 * 2. 页面不可见时（[spinning] = false）根本不注册无限动画，否则被保留的相邻页
 *    会一直请求窗口重绘，害得别的 tab 也跟着掉帧。
 */
@Composable
private fun NowPlayingDisc(
    track: NowPlaying,
    onStop: () -> Unit,
    spinning: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val angle = if (spinning) {
        val transition = rememberInfiniteTransition(label = "disc")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle",
        )
    } else {
        null
    }
    Box(
        modifier = modifier
            .size(DiscSize)
            .clip(CircleShape)
            .background(colors.content.copy(alpha = 0.92f))
            .clickable(onClick = onStop),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(DiscSize)
                .graphicsLayer { rotationZ = angle?.value ?: 0f },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension / 2f
                listOf(0.9f, 0.76f, 0.62f, 0.48f).forEach { factor ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.13f),
                        radius = radius * factor,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                // 盘缘的标记点：让旋转看得出来
                drawCircle(
                    color = Color.White.copy(alpha = 0.75f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(size.width / 2f, radius * 0.25f),
                )
            }
            if (track.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = track.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape),
                )
            } else {
                SfIcon(
                    systemName = "music.note",
                    contentDescription = null,
                    size = 20.dp,
                    tint = Color.White.copy(alpha = 0.85f),
                )
            }
        }
        // 唱片中心孔
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(colors.content),
        )
    }
}

/**
 * 历史消息区顶部：加载中转圈 + 一句话，失败给可操作的提示，其余情况只占一点高度。
 * 之前只有一行很淡的文字、而且靠「离开顶部再回来」才会再触发，快速拉到底就看不出在加载。
 */
@Composable
private fun ChatHistoryHeader(loading: Boolean, error: String?, visible: Boolean) {
    val colors = GlasmioTheme.colors
    // 固定高度，提示来去都不改变列表高度，否则每次加载内容都会整体弹一下。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = (loading || error != null) && visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(160)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.4.dp,
                        color = colors.tertiaryContent,
                    )
                }
                Text(
                    text = if (error != null) {
                        "更早的消息没加载出来，再拉一次"
                    } else {
                        "正在加载更早的消息"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.5.sp,
                    color = colors.tertiaryContent,
                )
            }
        }
    }
}


/**
 * 即时公告：居中一行淡色文字，不占一个消息气泡的位置。
 * 红包被领取、有人进出房间都走这里；它只实时推、不入历史。
 */
@Composable
private fun ChatNoticeRow(event: ChatSystemEvent, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    Row(
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
    ) {
        Text(
            text = event.text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = colors.tertiaryContent,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 当前话题：输入面板顶部的一行，`#` + 话题 + 一个引用小图标。
 *
 * 整行可点，点了把话题作为引用填进输入框；改话题放在右侧「+」的操作面板里，
 * 不再挂一个语义不明的「改」字。
 */
@Composable
internal fun ChatTopicRow(
    topic: String,
    onQuote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (topic.isBlank()) return
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onQuote)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        SfIcon(
            systemName = "number",
            contentDescription = null,
            size = 12.dp,
            tint = colors.tertiaryContent,
        )
        Text(
            text = topic,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 11.5.sp,
            color = colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 5.dp),
        )
        SfIcon(
            systemName = "arrowshape.turn.up.left",
            contentDescription = "引用话题",
            size = 11.dp,
            tint = colors.tertiaryContent,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    previous: ChatMessage?,
    currentUserName: String,
    quoteNameByUser: Map<String, String> = emptyMap(),
    onOpenUser: (String) -> Unit,
    onAtUser: (String) -> Unit = {},
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: (String) -> Unit = {},
    onPlayMusic: (ChatCard) -> Unit = {},
    /** 长按整行弹消息菜单；撤回只对自己的消息开放（在菜单里判断）。 */
    onLongPress: (MessageMenuTarget) -> Unit = {},
    /** 点红包卡片：整个消息 id 就是红包 ID。 */
    onOpenRedPacket: (ChatMessage) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val own = isOwnMessage(message, currentUserName)
    val outgoing = own
    val grouped = !outgoing && isContinuation(previous, message)
    val avatarSize = if (outgoing) 32.dp else 36.dp
    // 个人页要拿登录用户名当路径；服务端对不可读消息不返回作者，就退化成不响应点击。
    val openProfile: () -> Unit = { onOpenUser(message.authorUserName) }
    // 协议 @ 必须写登录名；长按头像对齐 UniApp atUser。
    val atUser: () -> Unit = { onAtUser(message.authorUserName) }
    val canUseAvatar = message.authorUserName.isNotBlank()
    val avatarModifier = Modifier.combinedClickable(
        enabled = canUseAvatar,
        onClick = openProfile,
        onLongClick = atUser,
    )
    var rowBounds by remember { mutableStateOf(Rect.Zero) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                rowBounds = coords.boundsInRoot()
            }
            .combinedClickable(
                onLongClick = {
                    // 整行长按：若正文有图，也带上首张图 URL，胶囊才能出「表情包」。
                    onLongPress(
                        MessageMenuTarget(
                            message = message,
                            boundsInRoot = rowBounds,
                            imageUrl = firstChatImageUrl(message.content),
                        ),
                    )
                },
                onClick = {},
            )
            .padding(top = if (grouped) 6.dp else 14.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!outgoing) {
            if (grouped) {
                // 连续消息不重复头像，但保留占位，气泡左边缘和上一条对齐。
                Spacer(Modifier.width(avatarSize + 10.dp))
            } else {
                Avatar(
                    url = message.authorAvatarUrl,
                    name = message.authorName,
                    size = avatarSize,
                    modifier = avatarModifier,
                )
                Spacer(Modifier.width(10.dp))
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(0.82f),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            if (!grouped) {
                MessageHeader(message, outgoing, openProfile)
            }

            when {
                message.card.kind.isNotBlank() -> ChatCardView(
                    card = message.card,
                    onPlayMusic = onPlayMusic,
                    onClickCard = { if (message.card.kind == "redPacket") onOpenRedPacket(message) },
                )
                message.type == "unavailable" -> Text(
                    text = "这条消息暂时无法读取",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlasmioTheme.colors.tertiaryContent,
                )
                else -> {
                    MessageBubble(
                        message = message,
                        outgoing = outgoing,
                        onOpenImage = onOpenImage,
                        onOpenLink = onOpenLink,
                        quoteNameByUser = quoteNameByUser,
                        onLongPressImage = { url, bounds ->
                            onLongPress(
                                MessageMenuTarget(
                                    message = message,
                                    boundsInRoot = bounds,
                                    imageUrl = url,
                                ),
                            )
                        },
                    )
                }
            }

            // 小尾巴（tail.text，单行纯文本）
            if (message.tail.isNotBlank()) {
                Text(
                    text = message.tail,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.5.sp,
                    color = GlasmioTheme.colors.tertiaryContent,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }

            // 表态汇总：每种表情一条（多人可叠加）；单人只能占其中一种。
            val reactionChips = message.reactions.summary.filter { it.count > 0 }
            if (reactionChips.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    reactionChips.take(8).forEach { ReactionChip(it) }
                }
            }
        }

        if (outgoing) {
            Spacer(Modifier.width(8.dp))
            Avatar(
                url = message.authorAvatarUrl,
                name = message.authorName,
                size = avatarSize,
                modifier = avatarModifier,
            )
        }
    }
}

/**
 * 昵称 + 时间同行。
 *
 * 之前时间是气泡下面的独立一行、还带「Web PC网页端」这种设备字样，结果每条消息多占一行，
 * 而这行时间又紧贴着下一条的昵称，看起来像时间挂在昵称上方。现在时间并进昵称行，
 * 设备信息只在长按菜单里出现。
 */
@Composable
private fun MessageHeader(
    message: ChatMessage,
    outgoing: Boolean,
    onOpenProfile: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val time = formatBubbleTime(message.createdAt)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .padding(
                start = if (outgoing) 0.dp else 2.dp,
                end = if (outgoing) 2.dp else 0.dp,
                bottom = 4.dp,
            )
            .clickable(
                enabled = message.authorUserName.isNotBlank(),
                onClick = onOpenProfile,
            ),
    ) {
        if (outgoing) {
            // 自己消息只留时间：右边这条一定是自己发的，不需要再写一次「我」。
            if (time.isNotBlank()) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.5.sp,
                    color = colors.tertiaryContent,
                )
            }
        } else {
            Text(
                text = message.authorName,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (time.isNotBlank()) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.5.sp,
                    color = colors.tertiaryContent,
                )
            }
        }
    }
}

/**
 * 消息气泡：四角统一圆角，方向只靠左右位置和底色。
 * 不渲染官方的异形气泡、贴纸和会员样式。
 *
 * 纯图片消息不套气泡：套上会在图片四周留一圈白底。
 */
@Composable
private fun MessageBubble(
    message: ChatMessage,
    outgoing: Boolean,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenLink: (String) -> Unit = {},
    quoteNameByUser: Map<String, String> = emptyMap(),
    onLongPressImage: (url: String, boundsInRoot: Rect) -> Unit = { _, _ -> },
) {
    val isDark = LocalFishPiDark.current
    val background = when {
        outgoing -> if (isDark) FishPiColors.OwnBubbleDark else FishPiColors.OwnBubble
        else -> if (isDark) FishPiColors.IncomingBubbleDark else FishPiColors.IncomingBubble
    }
    val foreground = when {
        outgoing -> if (isDark) FishPiColors.OwnBubbleTextDark else FishPiColors.OwnBubbleText
        else -> if (isDark) FishPiColors.IncomingBubbleTextDark else FishPiColors.IncomingBubbleText
    }
    val onlyImages = remember(message.content) {
        val normalized = normalizeRichText(message.content).trim()
        normalized.isNotBlank() &&
            MarkdownImage.containsMatchIn(normalized) &&
            MarkdownImage.replace(normalized, "")
                .replace(ZeroWidthChars, "")
                .isBlank()
    }
    if (onlyImages) {
        ChatRichContent(
            message.content,
            foreground,
            onOpenImage,
            onOpenLink,
            onLongPressImage,
            quoteNameByUser,
        )
        return
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        ChatRichContent(
            message.content,
            foreground,
            onOpenImage,
            onOpenLink,
            onLongPressImage,
            quoteNameByUser,
        )
    }
}

/** 今天的消息只显示 HH:mm，更早的带上日期。 */
private fun formatBubbleTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val format = if (isSameDay(timestamp, System.currentTimeMillis())) "HH:mm" else "MM-dd HH:mm"
    return java.text.SimpleDateFormat(format, java.util.Locale.getDefault())
        .format(java.util.Date(timestamp))
}

private fun isSameDay(a: Long, b: Long): Boolean {
    val calendar = java.util.Calendar.getInstance()
    val dayA = calendar.apply { timeInMillis = a }.get(java.util.Calendar.DAY_OF_YEAR)
    val yearA = calendar.get(java.util.Calendar.YEAR)
    calendar.timeInMillis = b
    return dayA == calendar.get(java.util.Calendar.DAY_OF_YEAR) &&
        yearA == calendar.get(java.util.Calendar.YEAR)
}

/**
 * 聊天正文。
 *
 * 接口给的 `content` 是 **Markdown**（服务端另给一份渲染好的 `contentHtml`，我们不用它，
 * 因为没有 HTML 渲染器）。所以文字段走真正的 Markdown 渲染器：加粗、链接、引用、
 * 代码块、列表都能出来；图片单独拆出来用 AsyncImage 画，好控制尺寸、也能点开看大图。
 *
 * 顺序：清洗裸 HTML → 把 `:别名:` 短码换成表情字符 → 按 `![alt](url)` 切成
 * 「文字块 / 图片组」交替 → 连续图片合成 2 列网格。
 */
private val MarkdownImage = Regex("""!\[([^\]]*)]\(([^)\s]+)\)""")

/** 零宽字符与 BOM：服务端图片消息里常夹这些东西，判空白时要先剔除。 */
private val ZeroWidthChars = Regex("""[\s\u200B\u200C\u200D\uFEFF]""")

/** 消息正文里第一张可用图（HTTPS），供长按胶囊「加入表情包」。 */
private fun firstChatImageUrl(raw: String): String? {
    val content = EmojiShortcodes.expandImageShortcodes(normalizeRichText(raw))
    return MarkdownImage.findAll(content).map { absoluteUrl(it.groupValues[2]) }
        .firstOrNull { it.startsWith("https://", ignoreCase = true) }
}

/** 图片最大边长：单图对齐评论区表情上限，多图每格略小。 */
private val SingleImageMax = 120.dp
private val GridImageSize = 96.dp

private sealed interface ChatBlock {
    data class Textual(val text: String) : ChatBlock
    data class Images(val urls: List<String>) : ChatBlock
}

/** 把清洗后的 Markdown 切成文字块与图片组，连续图片会合并成一个网格。 */
private fun splitChatBlocks(content: String): List<ChatBlock> {
    val blocks = mutableListOf<ChatBlock>()
    val pending = mutableListOf<String>()
    fun flushImages() {
        if (pending.isNotEmpty()) {
            blocks += ChatBlock.Images(pending.toList())
            pending.clear()
        }
    }
    var cursor = 0
    MarkdownImage.findAll(content).forEach { match ->
        val before = content.substring(cursor, match.range.first).trim()
        if (before.isNotBlank()) {
            flushImages()
            blocks += ChatBlock.Textual(before)
        }
        pending += absoluteUrl(match.groupValues[2])
        cursor = match.range.last + 1
    }
    val rest = content.substring(cursor).trim()
    if (rest.isNotBlank()) {
        flushImages()
        blocks += ChatBlock.Textual(rest)
    } else {
        flushImages()
    }
    return blocks
}

/** 解析后的引用块：引用人、摘要文字、保留的图片，以及引用之后的回复正文。 */
private data class ChatQuoteBlock(
    val name: String,
    val text: String,
    val imageUrls: List<String>,
    val rest: String,
)

/**
 * 识别消息开头的引用协议（`##### 引用 @xxx` + `> ...` 引用行）。
 *
 * 引用块里的图片以前会被 splitChatBlocks 拽到引用外面变成普通图片；
 * 现在单独解析成引用卡片内的缩略图，正文只渲染引用之后的回复内容。
 */
private fun parseChatQuoteBlock(content: String): ChatQuoteBlock? {
    val lines = content.replace("\r\n", "\n").split('\n')
    val firstIndex = lines.indexOfFirst { it.isNotBlank() }
    if (firstIndex < 0) return null
    val header = lines[firstIndex].trim()
    if (!header.contains("引用 @")) return null
    val name = Regex("""引用\s+@([^\s\[]+)""").find(header)?.groupValues?.get(1).orEmpty()
    val quoteLines = mutableListOf<String>()
    var index = firstIndex + 1
    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trimStart()
        if (trimmed.startsWith(">")) {
            quoteLines += trimmed.removePrefix(">").removePrefix(" ")
            index++
        } else if (trimmed.isEmpty() && quoteLines.isEmpty()) {
            index++
        } else {
            break
        }
    }
    if (quoteLines.isEmpty()) return null
    val body = quoteLines.joinToString("\n").trim()
    val images = MarkdownImage.findAll(body)
        .map { absoluteUrl(it.groupValues[2]) }
        .filter { it.isNotBlank() }
        .distinct()
        .toList()
    val text = body.replace(MarkdownImage, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
    val rest = lines.drop(index).joinToString("\n").trim()
    return ChatQuoteBlock(
        name = name.ifBlank { "摸鱼友" },
        text = text,
        imageUrls = images,
        rest = rest,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatQuoteCard(
    quote: ChatQuoteBlock,
    color: Color,
    onOpenImage: (List<String>, Int) -> Unit,
    onLongPressImage: (String, Rect) -> Unit,
) {
    Column(
        modifier = Modifier
            // 不铺满：引用短句时卡片按内容收窄，气泡才不会右侧空一大块。
            .clip(RoundedCornerShape(10.dp))
            // 用正文色做半透明底，深色自己的气泡 / 浅色对方气泡都能自然适配。
            .background(color.copy(alpha = 0.09f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = "引用 @${quote.name}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = color.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (quote.imageUrls.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                quote.imageUrls.take(2).forEachIndexed { index, url ->
                    var bounds by remember(url) { mutableStateOf(Rect.Zero) }
                    AsyncImage(
                        model = url,
                        contentDescription = "引用图片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color.copy(alpha = 0.08f))
                            .onGloballyPositioned { coordinates -> bounds = coordinates.boundsInRoot() }
                            .combinedClickable(
                                onClick = { onOpenImage(quote.imageUrls, index) },
                                onLongClick = { onLongPressImage(url, bounds) },
                            ),
                    )
                }
            }
        }
        if (quote.text.isNotBlank()) {
            Text(
                text = quote.text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = color.copy(alpha = 0.88f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChatBlocksContent(
    content: String,
    color: Color,
    textStyle: androidx.compose.ui.text.TextStyle,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenLink: ((String) -> Unit)?,
    onLongPressImage: (String, Rect) -> Unit,
) {
    val blocks = remember(content) { splitChatBlocks(content) }
    // 整条消息里的图合成一组，预览时可左右滑（对齐 UniApp previewImage urls）。
    val gallery = remember(blocks) {
        blocks.filterIsInstance<ChatBlock.Images>().flatMap { it.urls }
    }
    if (blocks.size == 1 && blocks.first() is ChatBlock.Textual) {
        MarkdownText((blocks.first() as ChatBlock.Textual).text, color, textStyle, onOpenLink)
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is ChatBlock.Textual -> MarkdownText(block.text, color, textStyle, onOpenLink)
                is ChatBlock.Images -> ChatImageGroup(
                    urls = block.urls,
                    gallery = gallery,
                    onOpenImage = onOpenImage,
                    onLongPressImage = onLongPressImage,
                )
            }
        }
    }
}

@Composable
internal fun ChatRichContent(
    raw: String,
    color: Color,
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: ((String) -> Unit)? = null,
    onLongPressImage: (url: String, boundsInRoot: Rect) -> Unit = { _, _ -> },
    quoteNameByUser: Map<String, String> = emptyMap(),
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        color = color,
    )
    if (raw.isBlank()) {
        Text(text = "［非文本消息］", style = textStyle)
        return
    }
    // 服务端会在消息里塞裸 HTML（空锚点 <div id="IceNet-…">、<img> 等），
    // 不清洗的话气泡里会直接显示标签源码。
    val content = remember(raw, quoteNameByUser) {
        // 先洗 HTML，再把 :trollface: 这类图片短码扩成 ![](cdn)，才能进图片块。
        // 引用头 / 正文 @登录名 换成当前列表里能对上的昵称。
        resolveChatQuoteDisplayNames(
            EmojiShortcodes.expandImageShortcodes(normalizeRichText(raw)),
            quoteNameByUser,
        )
    }
    if (content.isBlank()) {
        Text(text = "［非文本消息］", style = textStyle)
        return
    }
    val quote = remember(content) { parseChatQuoteBlock(content) }
    if (quote != null) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChatQuoteCard(
                quote = quote,
                color = color,
                onOpenImage = onOpenImage,
                onLongPressImage = onLongPressImage,
            )
            if (quote.rest.isNotBlank()) {
                ChatBlocksContent(
                    content = quote.rest,
                    color = color,
                    textStyle = textStyle,
                    onOpenImage = onOpenImage,
                    onOpenLink = onOpenLink,
                    onLongPressImage = onLongPressImage,
                )
            }
        }
        return
    }
    ChatBlocksContent(
        content = content,
        color = color,
        textStyle = textStyle,
        onOpenImage = onOpenImage,
        onOpenLink = onOpenLink,
        onLongPressImage = onLongPressImage,
    )
}

/** 图片组：单图按自身比例收到上限内，多图排 2 列方格；单击看大图，长按出消息胶囊。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatImageGroup(
    urls: List<String>,
    gallery: List<String>,
    onOpenImage: (List<String>, Int) -> Unit,
    onLongPressImage: (url: String, boundsInRoot: Rect) -> Unit = { _, _ -> },
) {
    val colors = GlasmioTheme.colors
    if (urls.isEmpty()) return
    val open: (String) -> Unit = { url ->
        val list = gallery.ifEmpty { urls }
        val index = list.indexOf(url).let { if (it >= 0) it else 0 }
        onOpenImage(list, index)
    }
    if (urls.size == 1) {
        val url = urls.first()
        var imageBounds by remember(url) { mutableStateOf(Rect.Zero) }
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                // 不给固定宽度：AsyncImage 会按图片自身尺寸收敛，灰底才能贴着图。
                .widthIn(max = SingleImageMax)
                .heightIn(max = SingleImageMax)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.systemGray5)
                .onGloballyPositioned { imageBounds = it.boundsInRoot() }
                .combinedClickable(
                    onClick = { open(url) },
                    onLongClick = { onLongPressImage(url, imageBounds) },
                ),
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        urls.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { url ->
                    var imageBounds by remember(url) { mutableStateOf(Rect.Zero) }
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(GridImageSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.systemGray5)
                            .onGloballyPositioned { imageBounds = it.boundsInRoot() }
                            .combinedClickable(
                                onClick = { open(url) },
                                onLongClick = { onLongPressImage(url, imageBounds) },
                            ),
                    )
                }
                if (row.size == 1) Spacer(Modifier.size(GridImageSize))
            }
        }
    }
}

/** 正在播放的音乐：标题、封面、实际音频地址。 */
private data class NowPlaying(val title: String, val coverUrl: String, val url: String)

/** 卡片里的 `music.source` 可能是网易云数字 ID，也可能直接是音频地址。 */
private fun musicPlayUrl(source: String): String {
    val raw = source.trim()
    if (raw.isEmpty()) return ""
    // http:// 一律升级成 https：app 关掉了明文流量，MediaPlayer 拿到 http 会直接报错不播。
    if (raw.startsWith("http://")) return "https://" + raw.removePrefix("http://")
    if (raw.startsWith("https://")) return raw
    if (raw.all { it.isDigit() }) return "https://music.163.com/song/media/outer/url?id=$raw.mp3"
    return ""
}

/**
 * 气泡正文：表情短码换成字符后交给轻量 Markdown 渲染。
 *
 * 不再用 `multiplatform-markdown-renderer`：那个库只要挂上去就每帧重绘
 * （实测固定两个字的输入也 100% 掉帧），聊天室因此长期停在 ~19fps。
 * [MiniMarkdown] 是纯 Text，没有任何动画。
 */
@Composable
private fun MarkdownText(
    text: String,
    color: Color,
    textStyle: androidx.compose.ui.text.TextStyle,
    onOpenLink: ((String) -> Unit)? = null,
) {
    val rendered = remember(text) { EmojiShortcodes.render(text) }
    if (rendered.isBlank()) return
    MiniMarkdown(
        text = rendered,
        bodyStyle = textStyle,
        color = color,
        // 聊天气泡里的标题只比正文大一点，不能像文章那样分六级。
        headingScale = 1.06f,
        blockSpacing = 8.dp,
        showImages = false,
        onOpenLink = onOpenLink,
    )
}

@Composable
private fun ReactionChip(item: ReactionItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (item.selected) FishPiColors.AccentSoft else FishPiColors.NeutralSoft
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text = item.emoji, fontSize = 12.sp)
        Text(
            text = item.count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.5.sp,
            color = if (item.selected) {
                fishPiAccentInk(LocalFishPiDark.current)
            } else {
                GlasmioTheme.colors.secondaryContent
            },
        )
    }
}

/** 聊天卡片：redPacket / music / weather 三种，普通消息不会走到这里。 */
@Composable
private fun ChatCardView(
    card: ChatCard,
    onPlayMusic: (ChatCard) -> Unit,
    onClickCard: () -> Unit = {},
) {
    when (card.kind) {
        "redPacket" -> RedPacketCard(card, onClickCard)
        "music" -> MusicCard(card, onPlayMusic)
        "weather" -> WeatherCard(card)
    }
}

@Composable
private fun RedPacketCard(card: ChatCard, onClick: () -> Unit = {}) {
    // 全部领完（份数 > 0 且已领数 >= 总份数）才换成压暗的封面；自己领过但还有剩余仍保持鲜红。
    val soldOut = card.rpCount > 0 && card.rpGot >= card.rpCount
    val gradient = if (soldOut) {
        listOf(FishPiColors.RedPacketDoneTop, FishPiColors.RedPacketDoneBottom)
    } else {
        listOf(FishPiColors.RedPacketTop, FishPiColors.RedPacketBottom)
    }
    // 渐变必须铺在整块卡片上：只铺上半部分的话，下半部分那条半透明黑
    // 会透出页面底色，变成一块灰条。
    Column(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(gradient))
            .clickable(enabled = onClick != {}, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
        ) {
            SfIcon(
                systemName = "gift.fill",
                contentDescription = null,
                size = 30.dp,
                tint = if (soldOut) FishPiColors.RedPacketDoneInk.copy(alpha = 0.9f) else Color.White,
            )
            Spacer(Modifier.width(11.dp))
            Column {
                Text(
                    text = card.rpMessage.ifBlank { "一起摸鱼" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (soldOut) FishPiColors.RedPacketDoneInk else Color.White,
                    maxLines = 1,
                )
                Text(
                    text = "摸鱼派红包 · ${redPacketTypeLabel(card.rpType)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = if (soldOut) FishPiColors.RedPacketDoneInk.copy(alpha = 0.78f)
                    else Color.White.copy(alpha = 0.82f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (soldOut) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.18f))
                .padding(horizontal = 15.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (card.rpMoney > 0) redPacketCardMoneyText(card) else "",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.5.sp,
                fontWeight = if (card.rpMoney > 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (soldOut) FishPiColors.RedPacketDoneInk else Color(0xFFFFE08A),
                maxLines = 1,
            )
            Text(
                text = if (soldOut) "已领完 ${card.rpGot}/${card.rpCount}" else "已领 ${card.rpGot}/${card.rpCount} 份",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.5.sp,
                color = if (soldOut) FishPiColors.RedPacketDoneInk.copy(alpha = 0.88f)
                else Color.White.copy(alpha = 0.92f),
                maxLines = 1,
            )
        }
    }
}

/** 卡片上的金额：普通/专属是每份金额，其余类型是总额；猜拳明确写奖池。 */
private fun redPacketCardMoneyText(card: ChatCard): String = when (card.rpType) {
    "average" -> "${card.rpMoney} 积分/份"
    "specify" -> "${card.rpMoney} 积分/份"
    "rockPaperScissors" -> "奖池 ${card.rpMoney} 积分"
    else -> "${card.rpMoney} 积分"
}

internal fun redPacketTypeLabel(type: String): String = when (type) {
    "random" -> "随机"
    "average" -> "平分"
    "specify" -> "指定"
    "heartbeat" -> "心跳"
    "rockPaperScissors" -> "猜拳"
    "dice" -> "骰子"
    else -> "红包"
}

@Composable
private fun MusicCard(card: ChatCard, onPlayMusic: (ChatCard) -> Unit) {
    val colors = GlasmioTheme.colors
    val playable = musicPlayUrl(card.musicSource).isNotBlank()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.elevatedBackground)
            .clickable { onPlayMusic(card) }
            .padding(11.dp),
    ) {
        // 封面加载失败时 AsyncImage 是透明的，底下垫一个音符占位，
        // 免得像之前那样只剩一块灰方块。
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.systemGray5),
            contentAlignment = Alignment.Center,
        ) {
            SfIcon(
                systemName = "music.note",
                contentDescription = null,
                size = 20.dp,
                tint = colors.tertiaryContent,
            )
            if (card.musicCoverUrl.isNotBlank()) {
                AsyncImage(
                    model = card.musicCoverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.musicTitle.ifBlank { "一首歌" },
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.musicFrom.ifBlank { if (playable) "点一下播放" else "无音频地址" },
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                maxLines = 1,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (playable) colors.content.copy(alpha = 0.1f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            SfIcon(
                systemName = "play.fill",
                contentDescription = "播放",
                size = 13.dp,
                tint = if (playable) colors.content else colors.tertiaryContent,
            )
        }
    }
}

@Composable
private fun WeatherCard(card: ChatCard) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.elevatedBackground)
            .padding(14.dp),
    ) {
        Text(
            text = card.weatherDate.ifBlank { "天气" },
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = colors.tertiaryContent,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = card.weatherTemp.ifBlank { "--" },
            style = MaterialTheme.typography.headlineMedium,
            color = colors.content,
        )
        Text(
            text = listOf(
                card.weatherFeel.takeIf { it.isNotBlank() },
                "最高 ${card.weatherMax}".takeIf { card.weatherMax.isNotBlank() },
                "最低 ${card.weatherMin}".takeIf { card.weatherMin.isNotBlank() },
            ).filterNotNull().joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.5.sp,
            color = colors.secondaryContent,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * 在线用户弹窗。
 *
 * 之前是一张长分组列表，几十个人要滚很久，也看不出「多少人在线」这件事本身。
 * 现在：顶部一个大的在线人数 + 连接状态，下面四列头像宫格，一屏能看到更多。
 * 名单来自 GET /chat/online-users，服务端定时采样，所以把采样时间也标出来。
 */
@Composable
fun OnlineUsersSheet(
    users: List<OnlineUser>,
    total: Int,
    sampledAt: Long,
    complete: Boolean,
    connection: ChatConnection,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onOpenUser: (String) -> Unit = {},
) {
    val colors = GlasmioTheme.colors
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "在线用户",
        visible = true,
        topBarBlurProgress = 1f,
        topBar = {
            GlasmioSheetTopToolbar(
                title = "在线用户",
                navigation = {
                    GlasmioSheetToolbarButton(onClick = onDismiss) {
                        SfIcon(
                            systemName = "xmark",
                            contentDescription = "关闭",
                            size = 18.dp,
                        )
                    }
                },
                actions = {
                    GlasmioSheetToolbarButton(onClick = onRefresh) {
                        SfIcon(
                            systemName = "arrow.clockwise",
                            contentDescription = "重新同步",
                            size = 18.dp,
                        )
                    }
                },
            )
        },
    ) {
        // 这个 CompositionLocal 是 sheet 在**内容 lambda 里**才提供的，
        // 在 GlasmioBottomSheet 外面读只会拿到默认的 0。
        val sheetPadding = LocalGlasmioSheetContentPadding.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 头部必须让出 sheet 顶栏的高度，否则会被玻璃工具栏盖住。
                // 顶栏下面还有一条 34dp 的渐进模糊淡出带，一并让出去，文字才是清晰的。
                .padding(top = sheetPadding.calculateTopPadding() + 34.dp),
        ) {
            // 头部：在线人数是这一页的主角
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "人在线",
                        style = MaterialTheme.typography.bodyLarge,
                        fontSize = 15.sp,
                        color = colors.secondaryContent,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        StatusDot(connection = connection)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = connection.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.5.sp,
                            color = colors.secondaryContent,
                        )
                    }
                }
                Text(
                    text = buildString {
                        if (sampledAt > 0L) append("名单采样于 ${formatChatTime(sampledAt)}")
                        if (!complete) {
                            if (isNotEmpty()) append(" · ")
                            append("部分节点尚未返回")
                        }
                        if (isEmpty()) append("名单由服务端定时采样")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (connection == ChatConnection.Limited) {
                    Text(
                        text = "同一账号的连接数已满，请关闭其他设备或网页上的摸鱼派",
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 12.5.sp,
                        color = fishPiAccentInk(LocalFishPiDark.current),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (users.isEmpty()) {
                EmptyPanel(
                    title = "暂时没有在线用户",
                    description = "保持聊天室连接，稍后重新打开",
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp + sheetPadding.calculateBottomPadding(),
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(users, key = { it.id }) { user ->
                        OnlineUserCell(user = user, onOpenUser = onOpenUser)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineUserCell(user: OnlineUser, onOpenUser: (String) -> Unit) {
    val colors = GlasmioTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onOpenUser(user.userName) },
    ) {
        Avatar(
            url = user.avatarUrl,
            name = user.userName,
            size = 56.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = user.userName.ifBlank { "未命名" },
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
