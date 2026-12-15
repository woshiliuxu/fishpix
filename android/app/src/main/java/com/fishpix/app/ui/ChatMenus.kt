package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.ChatMessage
import com.fishpix.app.data.OnlineUser
import com.fishpix.app.data.RedPacketClaim
import com.fishpix.app.data.RedPacketDetail
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import kotlin.math.roundToInt

/** 详情页未领取时主数字下的说明：和创建接口的 money 含义一致。 */
internal fun redPacketDetailMoneyCaption(type: String): String = when (type) {
    "average" -> "每份积分"
    "specify" -> "专属每份积分"
    "rockPaperScissors" -> "奖池积分"
    else -> "总积分"
}

// ═════════════════════════ P0-2 长按菜单 ═════════════════════════

/** 长按锚点：消息 + 它在窗口坐标系里的外接矩形；点在图片上时带上该图 URL。 */
data class MessageMenuTarget(
    val message: ChatMessage,
    val boundsInRoot: Rect,
    val imageUrl: String? = null,
)

/**
 * 贴着气泡的横向操作条（对齐 1.x / 微信）：
 * 表态 / 复制 / 引用 / @ / 复读；图片再加「表情包」；自己的消息再加撤回。
 * 优先摆在消息上方，空间不够就翻到下方；水平居中夹在气泡中线附近。
 */
@Composable
fun MessageActionBubble(
    target: MessageMenuTarget,
    isMine: Boolean,
    revoking: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onQuote: () -> Unit,
    onAtUser: () -> Unit,
    onRepeat: () -> Unit,
    onRevoke: () -> Unit,
    onReact: (() -> Unit)? = null,
    onAddEmoji: ((String) -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val density = LocalDensity.current
    val message = target.message
    val canRepeat = message.content.isNotBlank() &&
        message.card.kind.isBlank() &&
        message.type != "unavailable"
    val canAt = message.authorUserName.isNotBlank() && !isMine
    val emojiUrl = target.imageUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
    val canAddEmoji = emojiUrl != null && onAddEmoji != null
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val gap = with(density) { 10.dp.toPx() }
        val edge = with(density) { 10.dp.toPx() }
        val measured = menuSize.width > 0 && menuSize.height > 0
        val menuW = menuSize.width.toFloat().coerceAtLeast(1f)
        val menuH = menuSize.height.toFloat().coerceAtLeast(1f)
        val anchor = target.boundsInRoot
        val placeAbove = anchor.top >= menuH + gap + edge
        val y = if (placeAbove) {
            (anchor.top - menuH - gap).coerceAtLeast(edge)
        } else {
            (anchor.bottom + gap).coerceAtMost((screenH - menuH - edge).coerceAtLeast(edge))
        }
        val midX = (anchor.left + anchor.right) / 2f
        val x = (midX - menuW / 2f).coerceIn(edge, (screenW - menuW - edge).coerceAtLeast(edge))

        // 透明遮罩：点空白关闭，不抢视觉。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
        )
        // 首帧尺寸还是 0：先测再显示，避免「右边闪一下再跳到头顶」。
        Row(
            modifier = Modifier
                .onSizeChanged { menuSize = it }
                .offset {
                    if (measured) IntOffset(x.roundToInt(), y.roundToInt())
                    else IntOffset((-10_000), (-10_000))
                }
                .alpha(if (measured) 1f else 0f)
                .shadow(10.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(colors.elevatedBackground)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 按常用度：复制 / 引用 / @ / 复读 / 表情包，表态放后面；撤回（危险）仍垫底。
            BubbleMenuItem("doc.on.doc", "复制") { onDismiss(); onCopy() }
            BubbleMenuItem("arrowshape.turn.up.left", "引用") { onDismiss(); onQuote() }
            if (canAt) {
                BubbleMenuItem("at", "@") { onDismiss(); onAtUser() }
            }
            if (canRepeat) {
                BubbleMenuItem("arrow.clockwise", "复读") { onDismiss(); onRepeat() }
            }
            if (canAddEmoji) {
                BubbleMenuItem("photo.on.rectangle", "表情包") {
                    onDismiss()
                    onAddEmoji?.invoke(emojiUrl!!)
                }
            }
            if (onReact != null) {
                BubbleMenuItem("face.smiling", "表态") {
                    onDismiss()
                    onReact()
                }
            }
            if (isMine) {
                BubbleMenuItem(
                    systemName = "arrow.uturn.backward",
                    label = if (revoking) "…" else "撤回",
                    danger = true,
                    enabled = !revoking,
                ) { onDismiss(); onRevoke() }
            }
        }
    }
}

@Composable
private fun BubbleMenuItem(
    systemName: String,
    label: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val tint = when {
        !enabled -> colors.tertiaryContent
        danger -> MaterialTheme.colorScheme.error
        else -> colors.content
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        SfIcon(
            systemName = systemName,
            contentDescription = label,
            size = 18.dp,
            tint = tint,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = label, fontSize = 11.sp, color = tint)
    }
}

@Composable
internal fun SheetMenuIcon(systemName: String, danger: Boolean = false) {
    SfIcon(
        systemName = systemName,
        contentDescription = null,
        size = 18.dp,
        tint = if (danger) MaterialTheme.colorScheme.error else GlasmioTheme.colors.content,
    )
}

// ═════════════════════════ P0-3 发红包 ═════════════════════════

/** 红包类型（与服务端枚举一致）。 */
enum class RedPacketKind(val key: String, val label: String, val hint: String) {
    Random("random", "拼手气", "总额固定，手气随机"),
    Average("average", "普通", "每人金额相同"),
    Specify("specify", "专属", "指定人领取"),
    Heartbeat("heartbeat", "心跳", "抢到最后的可能翻倍或失去"),
    RockPaperScissors("rockPaperScissors", "猜拳", "双方出拳定输赢"),
}

private fun gestureLabel(g: Int): String = when (g) {
    0 -> "石头"
    1 -> "剪刀"
    2 -> "布"
    else -> ""
}

/**
 * 发红包 sheet。
 *
 * 校验（与服务端一致的第一道防线）：
 *  - 金额 32–10240；拼手气/普通/心跳 count 1–100（心跳 ≥5）；猜拳 count=1；
 *  - 专属红包必须选接收人（从在线用户里选）；心跳 / 猜拳要勾「接受风险」。
 */
@Composable
fun RedPacketComposerSheet(
    onlineUsers: List<OnlineUser>,
    sending: Boolean,
    error: String? = null,
    onDismiss: () -> Unit,
    onSend: (type: String, money: Int, count: Int, message: String, recipientIds: List<String>, gesture: Int?) -> Unit,
) {
    val colors = GlasmioTheme.colors
    var kind by remember { mutableStateOf(RedPacketKind.Random) }
    var money by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var selectedRecipients by remember { mutableStateOf(setOf<OnlineUser>()) }
    var gesture by remember { mutableIntStateOf(0) }
    var riskAccepted by remember { mutableStateOf(false) }

    val moneyValue = money.toIntOrNull() ?: 0
    val countValue = count.toIntOrNull() ?: 1
    val effectiveCount = when (kind) {
        RedPacketKind.Specify -> selectedRecipients.size
        RedPacketKind.RockPaperScissors -> 1
        else -> countValue.coerceIn(1, 100)
    }
    val moneyError = when {
        kind == RedPacketKind.RockPaperScissors && moneyValue < 256 -> "猜拳红包至少 256 积分"
        moneyValue < 32 -> "积分至少 32"
        moneyValue > 10240 -> "积分最多 10240"
        else -> null
    }
    val countError = when {
        kind == RedPacketKind.Heartbeat && countValue < 5 -> "心跳红包至少 5 个"
        else -> null
    }
    val canSubmit = moneyError == null && countError == null && !sending &&
        (kind != RedPacketKind.Specify || selectedRecipients.isNotEmpty()) &&
        (kind != RedPacketKind.Heartbeat && kind != RedPacketKind.RockPaperScissors || riskAccepted)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "发红包",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // 金额放最前、字号放大，贴近微信发红包的视觉重心。
            Text(
                text = if (kind == RedPacketKind.Average || kind == RedPacketKind.Specify) "每份积分" else "总积分",
                fontSize = 12.sp,
                color = colors.secondaryContent,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                FishPiColors.RedPacketTop.copy(alpha = 0.12f),
                                colors.systemGray5,
                            ),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                PlainTextField(
                    value = money,
                    onValueChange = { money = it.filter { c -> c.isDigit() }.take(5) },
                    placeholder = "32 - 10240",
                    singleLine = true,
                    autoFocus = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailing = {
                        Text(
                            text = "积分",
                            fontSize = 14.sp,
                            color = FishPiColors.RedPacketTop,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (moneyError != null) {
                Text(
                    text = moneyError,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(text = "红包类型", fontSize = 12.sp, color = colors.secondaryContent)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RedPacketKind.entries.take(3).forEach { option ->
                    SheetToggleChip(
                        label = option.label,
                        selected = kind == option,
                        modifier = Modifier.weight(1f),
                        onClick = { kind = option },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RedPacketKind.entries.drop(3).forEach { option ->
                    SheetToggleChip(
                        label = option.label,
                        selected = kind == option,
                        modifier = Modifier.weight(1f),
                        onClick = { kind = option },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = kind.hint,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.5.sp,
                color = colors.tertiaryContent,
            )

            if (kind != RedPacketKind.Specify && kind != RedPacketKind.RockPaperScissors) {
                Spacer(Modifier.height(10.dp))
                SheetField(label = "个数${if (kind == RedPacketKind.Heartbeat) "（至少 5）" else ""}") {
                    PlainTextField(
                        value = count,
                        onValueChange = { count = it.filter { c -> c.isDigit() }.take(3) },
                        placeholder = "1 - 100",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (countError != null) {
                    Text(
                        text = countError,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SheetField(label = "留言（可选，最多 20 字）") {
                PlainTextField(
                    value = message,
                    onValueChange = { message = it.take(20) },
                    placeholder = "摸鱼者，事竟成！",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 专属红包：从在线用户选接收人。
            if (kind == RedPacketKind.Specify) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "接收人（从在线用户里选，${selectedRecipients.size} 人）",
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                )
                Spacer(Modifier.height(6.dp))
                if (onlineUsers.isEmpty()) {
                    Text(
                        text = "在线列表还没就绪，稍后再试",
                        fontSize = 12.sp,
                        color = colors.tertiaryContent,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        onlineUsers.take(20).forEach { user ->
                            RedPacketRecipientRow(
                                user = user,
                                selected = user in selectedRecipients,
                                onToggle = {
                                    selectedRecipients = if (user in selectedRecipients) {
                                        selectedRecipients - user
                                    } else {
                                        selectedRecipients + user
                                    }
                                },
                                modifier = Modifier,
                            )
                        }
                    }
                }
            }

            // 猜拳手势。
            if (kind == RedPacketKind.RockPaperScissors) {
                Spacer(Modifier.height(12.dp))
                Text(text = "我出", fontSize = 12.sp, color = colors.secondaryContent)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 2).forEach { g ->
                        SheetToggleChip(
                            label = gestureLabel(g),
                            selected = gesture == g,
                            modifier = Modifier.weight(1f),
                            onClick = { gesture = g },
                        )
                    }
                }
            }

            // 风险确认（心跳 / 猜拳）。
            if (kind == RedPacketKind.Heartbeat || kind == RedPacketKind.RockPaperScissors) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SheetToggleChip(
                        label = if (riskAccepted) "已接受风险" else "接受扣积分风险",
                        selected = riskAccepted,
                        modifier = Modifier.weight(1f),
                        onClick = { riskAccepted = !riskAccepted },
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "取消",
                    fontSize = 14.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.systemGray5)
                        .clickable(enabled = !sending, onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(8.dp))
                PlainPillButton(
                    text = if (sending) "发送中…" else "塞钱进红包",
                    onClick = {
                        onSend(
                            kind.key,
                            moneyValue,
                            effectiveCount,
                            message.trim(),
                            selectedRecipients.map { it.id },
                            if (kind == RedPacketKind.RockPaperScissors) gesture else null,
                        )
                    },
                    enabled = canSubmit,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/**
 * 专属红包接收人点选行：自包含可点块。
 */
@Composable
fun RedPacketRecipientRow(
    user: OnlineUser,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) FishPiColors.Accent.copy(alpha = 0.18f) else colors.systemGray5.copy(alpha = 0.5f))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Avatar(url = user.avatarUrl, name = user.userName, size = 26.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = user.userName,
            fontSize = 13.sp,
            color = colors.content,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            SfIcon(
                systemName = "checkmark",
                contentDescription = "已选",
                size = 14.dp,
                tint = fishPiAccentInk(LocalFishPiDark.current),
            )
        }
    }
}

/**
 * 小圆角选项 chip。
 *
 * ⚠️ 之前这里只有背景和文字、**没有 clickable**，于是所有用到它的地方（发帖类型 / 声明 /
 * 匿名开关、红包类型、猜拳手势）看着像按钮、点下去毫无反应。点击行为就在这颗 chip 本身，
 * 谁用谁传 onClick 即可。
 */
@Composable
internal fun SheetToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) FishPiColors.Accent else colors.systemGray5)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = when {
                !enabled -> colors.tertiaryContent
                selected -> FishPiColors.OnAccent
                else -> colors.content
            },
            maxLines = 1,
        )
    }
}

@Composable
internal fun SheetField(label: String, field: @Composable () -> Unit) {
    Column {
        Text(
            text = label,
            fontSize = 12.sp,
            color = GlasmioTheme.colors.secondaryContent,
        )
        Spacer(Modifier.height(6.dp))
        field()
    }
}

// ═════════════════════════ P0-3 红包详情 ═════════════════════════

/**
 * 红包详情 sheet。
 *
 * 点开红包就算拆开：普通 / 专属 / 心跳在 ViewModel 里一到详情就自动领，
 * 这里只负责把结果（金额、领取记录）呈现出来。猜拳红包必须由人先出拳，
 * 所以它保留一行手势选择 + 一颗「出拳开红包」。
 */
@Composable
fun RedPacketDetailSheet(
    detail: RedPacketDetail,
    loading: Boolean,
    claiming: Boolean = false,
    claimedAmount: Int?,
    myUserName: String,
    onClaim: (gesture: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val isRockPaper = detail.type == RedPacketKind.RockPaperScissors.key
    var myGesture by remember(detail.id) { mutableIntStateOf(0) }
    val alreadyClaimed = claimedAmount != null ||
        detail.claimedByMe ||
        detail.claims.any { it.userName == myUserName && myUserName.isNotBlank() }
    val soldOut = detail.count > 0 && detail.got >= detail.count && !alreadyClaimed
    val earned = claimedAmount ?: detail.myClaimAmount

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "红包详情",
        visible = true,
        fitContent = true,
    ) {
        if (loading) {
            Box(
                modifier = Modifier.fillMaxWidth().height(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "读取红包…", fontSize = 13.sp, color = colors.secondaryContent)
            }
            return@GlasmioBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 红包卡头部：发红包的人 + 留言 + 进度，金额单独一行（领到了才是主角）。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(FishPiColors.RedPacketTop, FishPiColors.RedPacketBottom),
                        ),
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(22.dp))
                SfIcon(
                    systemName = "gift.fill",
                    contentDescription = null,
                    size = 36.dp,
                    tint = Color.White,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = detail.message.ifBlank { "一起摸鱼" },
                    fontSize = 15.sp,
                    color = Color.White,
                )
                if (detail.senderName.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${detail.senderName} 的红包",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
                Spacer(Modifier.height(16.dp))

                // 中部主数字：领到了显示积分，没领到显示「拆开中」/「已领完」。
                when {
                    claiming -> Text(
                        text = "拆开中…",
                        fontSize = 22.sp,
                        color = Color.White,
                    )
                    earned != null && alreadyClaimed -> Text(
                        text = "$earned",
                        fontSize = 40.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = Color.White,
                    )
                    soldOut -> Text(
                        text = "已领完",
                        fontSize = 22.sp,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    else -> {
                        // 未领取也要把金额亮出来：猜拳/心跳要出拳、扣分前必须看得见奖池。
                        val shown = if (detail.averageMoney > 0) detail.averageMoney else detail.money
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (shown > 0) "$shown" else "??",
                                fontSize = 34.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = Color.White,
                            )
                            if (shown > 0) {
                                Text(
                                    text = redPacketDetailMoneyCaption(detail.type),
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
                if (earned != null && alreadyClaimed) {
                    Text(
                        text = "积分",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${redPacketTypeLabel(detail.type)} · ${detail.got}/${detail.count} 已领",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(16.dp))
            }

            // 猜拳红包：只有自己还没领、且还没被领完时才出拳；已被别人猜完就别再出拳了。
            if (isRockPaper && !alreadyClaimed && !soldOut) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (detail.money > 0) {
                        "奖池 ${detail.money} 积分 · 出拳定金额，赢家多拿"
                    } else {
                        "出拳定金额，赢家多拿"
                    },
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 2).forEach { g ->
                        SheetToggleChip(
                            label = gestureLabel(g),
                            selected = myGesture == g,
                            modifier = Modifier.weight(1f),
                            onClick = { myGesture = g },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PlainPillButton(
                    text = if (claiming) "出拳中…" else "出拳开红包",
                    onClick = { if (!claiming) onClaim(myGesture) },
                    enabled = !claiming,
                )
            }

            // 领取记录：可滚动（100 人时必须有滚动条区域，不能整页撑爆）。
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "领取记录",
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                )
                Text(
                    text = "${detail.got}/${detail.count.coerceAtLeast(detail.claims.size)}",
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                )
            }
            Spacer(Modifier.height(6.dp))
            if (detail.claims.isEmpty()) {
                Text(
                    text = if (soldOut) "暂无公开领取记录" else "还没有人领取",
                    fontSize = 13.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                )
            } else {
                val bestAmount = detail.claims.maxOfOrNull { it.amount } ?: Int.MIN_VALUE
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.systemGray5.copy(alpha = 0.55f))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                ) {
                    detail.claims.forEachIndexed { index, claim ->
                        RedPacketClaimRow(
                            claim = claim,
                            isMine = claim.userName.isNotBlank() &&
                                claim.userName == myUserName,
                            isBest = claim.amount == bestAmount &&
                                bestAmount > 0 &&
                                detail.claims.count { it.amount == bestAmount } == 1,
                        )
                        if (index != detail.claims.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 54.dp)
                                    .height(0.5.dp)
                                    .background(colors.separator),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RedPacketClaimRow(
    claim: RedPacketClaim,
    isMine: Boolean,
    isBest: Boolean,
) {
    val colors = GlasmioTheme.colors
    val name = claim.displayName.ifBlank { claim.userName }.ifBlank { "摸鱼友" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(url = claim.avatarUrl, name = name, size = 34.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    fontSize = 14.sp,
                    color = if (isMine) fishPiAccentInk(LocalFishPiDark.current) else colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isBest) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "手气王",
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        color = fishPiAccentInk(LocalFishPiDark.current),
                        style = LocalTextStyle.current.merge(
                            TextStyle(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(FishPiColors.Accent.copy(alpha = 0.22f))
                            // 对齐 UniApp lucky-icon（约 2×5dp）与 TagChip：上下对称、别贴死字。
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
            val meta = listOfNotNull(
                claim.claimedAt.takeIf { it > 0 }?.let { formatRelativeTime(it) },
                claim.gesture?.let { "出了${gestureLabel(it)}" },
                claim.result.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = colors.tertiaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = "${claim.amount} 积分",
            fontSize = 14.sp,
            color = when {
                claim.amount < 0 -> MaterialTheme.colorScheme.error
                isBest -> fishPiAccentInk(LocalFishPiDark.current)
                else -> colors.content
            },
        )
    }
}
