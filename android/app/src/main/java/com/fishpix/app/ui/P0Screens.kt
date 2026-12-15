package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.Breezemoon
import com.fishpix.app.data.Conversation
import com.fishpix.app.data.PrivateMessage
import com.fishpix.app.state.ArticleComposerViewModel
import com.fishpix.app.state.BreezemoonUiState
import com.fishpix.app.state.BreezemoonViewModel
import com.fishpix.app.state.ConversationUiState
import com.fishpix.app.state.ConversationViewModel
import com.fishpix.app.state.PostStatement
import com.fishpix.app.state.PostType
import com.fishpix.app.state.RegisterUiState
import com.fishpix.app.state.RegisterViewModel
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

// ═════════════════════════ P0-8 私信 ═════════════════════════

/**
 * 私信：会话列表与会话详情合在一个整页里。
 *
 * 有 activePeer 时显示会话内页（消息列表 + 输入框），否则显示会话列表。
 * 未登录必须挡登录；列表行对齐 UniApp message-list（扁平行 + 头像红点 + 右侧时间/角标）。
 */
@Composable
fun DirectMessageScreen(
    state: ConversationUiState,
    isLoggedIn: Boolean,
    onlineUserNames: Set<String> = emptySet(),
    contentPadding: PaddingValues,
    /** 列表比详情更贴顶栏，少留一段淡出区。 */
    listContentPadding: PaddingValues = contentPadding,
    onLogin: () -> Unit,
    onRefresh: () -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    onCloseConversation: () -> Unit,
    onSend: (String) -> Unit,
    onRetrySend: () -> Unit,
    onTransferVisible: (Boolean) -> Unit,
    onTransfer: (String, Int, String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenLink: (String) -> Unit = {},
    onPickImages: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    emojiContent: (@Composable (onPick: (String) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // 列表滚动状态提到外层：进会话详情时列表会暂时离开组合，
    // 若不提升 state，返回时 LazyColumn 会从顶部重开。
    val conversationListState = rememberLazyListState()
    if (!isLoggedIn || state.requiresLogin) {
        EmptyPanel(
            title = "登录后查看私信",
            description = "会话列表与聊天记录需要登录后才能读取",
            modifier = modifier.fillMaxSize().padding(contentPadding),
            systemName = "bubble.left.and.bubble.right",
            actionText = "去登录",
            onAction = onLogin,
        )
        return
    }
    if (state.activePeerId != null) {
        ConversationDetail(
            state = state,
            contentPadding = contentPadding,
            onBack = onCloseConversation,
            onSend = onSend,
            onRetrySend = onRetrySend,
            onTransferVisible = onTransferVisible,
            onTransfer = onTransfer,
            onOpenUser = onOpenUser,
            onOpenLink = onOpenLink,
            onPickImages = onPickImages,
            onTakePhoto = onTakePhoto,
            emojiContent = emojiContent,
            modifier = modifier,
        )
    } else {
        ConversationList(
            state = state,
            onlineUserNames = onlineUserNames,
            contentPadding = listContentPadding,
            listState = conversationListState,
            onRefresh = onRefresh,
            onOpenConversation = onOpenConversation,
            modifier = modifier,
        )
    }
}

@Composable
private fun ConversationList(
    state: ConversationUiState,
    onlineUserNames: Set<String>,
    contentPadding: PaddingValues,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.loading && state.conversations.isEmpty() -> Box(
            modifier = modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) { LoadingPanel(message = "正在读取私信…") }
        state.error != null && state.conversations.isEmpty() -> Box(
            modifier = modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            ErrorPanel(message = state.error, onAction = onRefresh)
        }
        state.conversations.isEmpty() -> Box(
            modifier = modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyPanel(
                title = "暂无私信消息",
                description = "从聊天室点别人的头像进主页，发第一条私信",
                actionText = "刷新",
                onAction = onRefresh,
            )
        }
        else -> LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            items(state.conversations, key = { it.peerId }) { conversation ->
                ConversationRow(
                    conversation = conversation,
                    online = conversation.peerOnline
                        ?: onlineUserNames.contains(conversation.peerUserName),
                    onClick = { onOpenConversation(conversation) },
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    online: Boolean,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val name = conversation.peerName.ifBlank { conversation.peerUserName }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.elevatedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Avatar(
                url = conversation.peerAvatarUrl,
                name = name.ifBlank { "友" },
                size = 48.dp,
            )
            if (conversation.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(FishPiColors.DangerInk)
                        .border(1.5.dp, colors.elevatedBackground, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name.ifBlank { "鱼友" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (online) Color(0xFF4CAF50) else colors.systemGray5)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (online) "在线" else "离线",
                        color = if (online) Color.White else colors.tertiaryContent,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 10.sp,
                            lineHeight = 10.sp,
                            color = if (online) Color.White else colors.tertiaryContent,
                            platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                                includeFontPadding = false,
                            ),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val previewBody = formatConversationPreview(conversation.lastMessagePreview)
                .ifBlank { "暂无消息" }
            Text(
                text = buildString {
                    if (conversation.lastMessageFromMe && previewBody != "暂无消息") {
                        append("我: ")
                    }
                    append(previewBody)
                },
                fontSize = 13.sp,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (conversation.lastMessageAt > 0) {
                    formatRelativeTime(conversation.lastMessageAt)
                } else {
                    ""
                },
                fontSize = 11.sp,
                color = colors.tertiaryContent,
            )
            if (conversation.unreadCount > 0) {
                Spacer(Modifier.height(6.dp))
                CountBadge(count = conversation.unreadCount)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(colors.separator),
    )
}

private enum class PmPanel { None, Actions, Emoji }

@Composable
private fun ConversationDetail(
    state: ConversationUiState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onRetrySend: () -> Unit,
    onTransferVisible: (Boolean) -> Unit,
    onTransfer: (String, Int, String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenLink: (String) -> Unit = {},
    onPickImages: () -> Unit,
    onTakePhoto: () -> Unit,
    emojiContent: (@Composable (onPick: (String) -> Unit) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val listState = rememberLazyListState()
    var input by remember(state.activePeerId) { mutableStateOf("") }
    var refocusToken by androidx.compose.runtime.mutableIntStateOf(0)
    var panel by remember(state.activePeerId) { mutableStateOf(PmPanel.None) }
    var imageViewer by remember { mutableStateOf<ImageViewerRequest?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    var keyboardWasVisible by remember { mutableStateOf(false) }

    // 键盘起来时收起表情/功能面板，两者占同一块位置。
    LaunchedEffect(imeBottom) {
        val visible = imeBottom > 0
        if (visible && !keyboardWasVisible && panel != PmPanel.None) {
            panel = PmPanel.None
        }
        keyboardWasVisible = visible
    }

    val togglePanel: (PmPanel) -> Unit = { target ->
        when {
            target == PmPanel.None -> panel = PmPanel.None
            panel == target -> {
                panel = PmPanel.None
                keyboard?.show()
            }
            else -> {
                focusManager.clearFocus(force = true)
                keyboard?.hide()
                panel = target
            }
        }
    }

    // 首屏先滚到最底再亮出来，避免「消息在中间闪一下再跳到底」。
    var threadReady by remember(state.activePeerId) { mutableStateOf(false) }
    val tailId = state.messages.lastOrNull()?.id
    LaunchedEffect(state.activePeerId, state.loadingMessages, state.messages.size, tailId) {
        if (state.loadingMessages) {
            threadReady = false
            return@LaunchedEffect
        }
        if (state.messages.isEmpty()) {
            threadReady = true
            return@LaunchedEffect
        }
        threadReady = false
        val spacerIndex = state.messages.size
        listState.scrollToItem(spacerIndex, 100_000)
        threadReady = true
    }
    LaunchedEffect(panel, imeBottom) {
        if (!threadReady || state.messages.isEmpty()) return@LaunchedEffect
        val spacerIndex = state.messages.size
        listState.scrollToItem(spacerIndex, 100_000)
    }

    // 列表只吃顶栏留白；底栏自己画输入区，并加 navigationBars，避免被系统手势条盖住。
    // 有面板时不再叠 imePadding，避免键盘收起动画期间面板被顶两次。
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .then(if (panel == PmPanel.None) Modifier.imePadding() else Modifier),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    // 未贴底前先藏起来，只留加载态，别让用户看见中间那一闪。
                    .graphicsLayer { alpha = if (threadReady) 1f else 0f },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding(),
                    bottom = 12.dp,
                ),
            ) {
                items(state.messages, key = { it.id.ifBlank { "at-${it.sentAt}" } }) { message ->
                    PrivateBubble(
                        message = message,
                        peerAvatarUrl = state.activePeerAvatarUrl,
                        peerName = state.activePeerName,
                        myAvatarUrl = state.myAvatarUrl,
                        onOpenImage = { urls, index ->
                            imageViewer = ImageViewerRequest(urls, index)
                        },
                        onOpenLink = onOpenLink,
                        onOpenUser = {
                            if (!message.fromMe && state.activePeerUserName.isNotBlank()) {
                                onOpenUser(state.activePeerUserName)
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            if (!threadReady) {
                LoadingPanel(
                    message = "正在读取聊天记录…",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding()),
                )
            }
        }

        state.error?.let { error ->
            Text(
                text = error,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevatedBackground)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // 输入栏在上、表情/功能面板在下：和聊天室一样，面板顶起输入框。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.separator),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.elevatedBackground),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.systemGray5)
                        .clickable { togglePanel(PmPanel.Emoji) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    SfIcon(systemName = "face.smiling", contentDescription = "表情", size = 18.dp)
                }
                Spacer(Modifier.width(6.dp))
                PlainTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        if (panel != PmPanel.None) panel = PmPanel.None
                    },
                    placeholder = "发私信…",
                    singleLine = false,
                    maxLines = 4,
                    // 发完还可能继续打，键盘别收；回车只换行，发送靠右侧按钮。
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    visualTransformation = EmojiDisplayTransformation,
                    refocusToken = refocusToken,
                    onFocus = {
                        if (panel != PmPanel.None) panel = PmPanel.None
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.systemGray5)
                        .clickable { togglePanel(PmPanel.Actions) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    SfIcon(systemName = "plus", contentDescription = "更多", size = 18.dp)
                }
                if (input.isNotBlank() || state.pendingContent.isNotBlank() || state.uploadingImage) {
                    Spacer(Modifier.width(6.dp))
                    PlainPillButton(
                        text = when {
                            state.uploadingImage -> "传图…"
                            state.sending -> "…"
                            else -> "发送"
                        },
                        onClick = {
                            if (state.pendingIdempotencyKey != null && state.pendingContent.isNotBlank()) {
                                onRetrySend()
                            } else {
                                onSend(input)
                                input = ""
                            }
                            refocusToken += 1
                        },
                        enabled = !state.sending && !state.uploadingImage,
                    )
                }
            }

            if (panel == PmPanel.Actions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PmActionTile("图片", "photo", Modifier.weight(1f)) {
                        panel = PmPanel.None
                        onPickImages()
                    }
                    PmActionTile("拍照", "camera", Modifier.weight(1f)) {
                        panel = PmPanel.None
                        onTakePhoto()
                    }
                    PmActionTile("转账", "banknote", Modifier.weight(1f)) {
                        panel = PmPanel.None
                        onTransferVisible(true)
                    }
                }
            }
            if (panel == PmPanel.Emoji && emojiContent != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    emojiContent { token ->
                        input += token
                        refocusToken += 1
                    }
                }
            }
        }
    }

    if (state.transferVisible) {
        TransferSheet(
            peerName = state.activePeerName,
            peerUserName = state.activePeerUserName,
            transferring = state.transferring,
            onDismiss = { onTransferVisible(false) },
            onSubmit = { userName, amount, memo ->
                onTransfer(userName, amount, memo)
            },
        )
    }

    // 大图查看：Dialog 盖过顶栏玻璃，和聊天室同一套。
    imageViewer?.let { request ->
        FishPiImageViewer(request = request, onDismiss = { imageViewer = null })
    }
}

@Composable
private fun PmActionTile(
    label: String,
    icon: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.systemGray5)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SfIcon(systemName = icon, contentDescription = null, size = 22.dp, tint = colors.content)
        Spacer(Modifier.height(6.dp))
        Text(text = label, fontSize = 12.sp, color = colors.content)
    }
}

@Composable
private fun PrivateBubble(
    message: PrivateMessage,
    peerAvatarUrl: String,
    peerName: String,
    myAvatarUrl: String,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenLink: (String) -> Unit = {},
    onOpenUser: () -> Unit,
) {
    val isDark = LocalFishPiDark.current
    val background = if (message.fromMe) {
        if (isDark) FishPiColors.OwnBubbleDark else FishPiColors.OwnBubble
    } else {
        if (isDark) FishPiColors.IncomingBubbleDark else FishPiColors.IncomingBubble
    }
    val foreground = if (message.fromMe) {
        if (isDark) FishPiColors.OwnBubbleTextDark else FishPiColors.OwnBubbleText
    } else {
        if (isDark) FishPiColors.IncomingBubbleTextDark else FishPiColors.IncomingBubbleText
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!message.fromMe) {
            Avatar(
                url = peerAvatarUrl,
                name = peerName.ifBlank { "友" },
                size = 36.dp,
                modifier = Modifier.clickable(onClick = onOpenUser),
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(background)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            ChatRichContent(
                raw = message.content,
                color = foreground,
                onOpenImage = onOpenImage,
                onOpenLink = onOpenLink,
            )
        }
        if (message.fromMe) {
            Spacer(Modifier.width(8.dp))
            Avatar(
                url = myAvatarUrl,
                name = "我",
                size = 36.dp,
            )
        }
    }
}

@Composable
private fun TransferSheet(
    peerName: String,
    peerUserName: String = "",
    transferring: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, Int, String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    var userName by remember { mutableStateOf(peerUserName) }
    var amount by remember { mutableStateOf("") }
    var memo by remember { mutableStateOf("") }
    val amountValue = amount.toIntOrNull() ?: 0
    val valid = userName.isNotBlank() && amountValue >= 2 && !transferring
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "转账积分",
        visible = true,
        fitContent = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = "对方：$peerName",
                fontSize = 12.sp,
                color = colors.secondaryContent,
            )
            Spacer(Modifier.height(10.dp))
            SheetField(label = "对方用户名") {
                PlainTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    placeholder = peerName,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            SheetField(label = "总额（含手续费，至少 2 积分）") {
                PlainTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() }.take(6) },
                    placeholder = "2",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            SheetField(label = "备注（可选）") {
                PlainTextField(
                    value = memo,
                    onValueChange = { memo = it.take(128) },
                    placeholder = "留言",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(14.dp))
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
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(8.dp))
                PlainPillButton(
                    text = if (transferring) "转账中…" else "转账",
                    onClick = { onSubmit(userName.ifBlank { peerName }, amountValue, memo.trim()) },
                    enabled = valid,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

// ═════════════════════════ P0-6 发帖 ═════════════════════════

/**
 * 发帖 / 编辑页（采样层）。
 *
 * 顺序对齐 UniApp `post.vue`：**先写标题/正文**，分类+标签放后头；
 * 取消/发布走玻璃层胶囊（不能放采样层），这里只留列表。
 * 键盘只抬列表（[imePadding]），绝不抬底栏——底栏在键盘弹出时由外壳收起。
 */
@Composable
fun ArticleComposerScreen(
    state: com.fishpix.app.state.ComposerUiState,
    contentPadding: PaddingValues,
    fullscreen: Boolean = false,
    onFullscreenChange: (Boolean) -> Unit = {},
    onUpdate: ((com.fishpix.app.state.ComposerUiState) -> com.fishpix.app.state.ComposerUiState) -> Unit,
    onInsertMarkdown: (prefix: String, suffix: String, cursor: Int) -> Unit,
    onPickImage: (cursor: Int) -> Unit,
    onPublished: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    var preview by remember { mutableStateOf(false) }
    var contentValue by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(state.content))
    }
    LaunchedEffect(state.content) {
        if (state.content != contentValue.text) {
            contentValue = contentValue.copy(text = state.content)
        }
    }
    LaunchedEffect(state.publishedArticleId) {
        state.publishedArticleId?.let(onPublished)
    }
    val toolbar: @Composable () -> Unit = {
        ComposerMarkdownToolbar(
            uploading = state.uploadingImage,
            preview = preview,
            fullscreen = fullscreen,
            onTogglePreview = { preview = !preview },
            onToggleFullscreen = { onFullscreenChange(!fullscreen) },
            onBold = {
                onInsertMarkdown("**", "**", contentValue.selection.start)
            },
            onItalic = {
                onInsertMarkdown("*", "*", contentValue.selection.start)
            },
            onHeading = {
                onInsertMarkdown("# ", "", contentValue.selection.start)
            },
            onList = {
                onInsertMarkdown("- ", "", contentValue.selection.start)
            },
            onLink = {
                onInsertMarkdown("[", "](url)", contentValue.selection.start)
            },
            onImage = {
                onPickImage(contentValue.selection.start)
            },
        )
    }
    // 全屏：整页就是正文输入框，分类/标签先靠边。
    if (fullscreen) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                )
                .imePadding(),
        ) {
            toolbar()
            Spacer(Modifier.height(8.dp))
            if (preview) {
                MiniMarkdown(
                    text = state.content.ifBlank { "（还没有内容）" },
                    bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 16.sp,
                        lineHeight = 26.sp,
                        color = colors.content,
                    ),
                    color = colors.content,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    showImages = true,
                    imageMinSize = 32.dp,
                    imageMaxWidth = 160.dp,
                    imageMaxHeight = 160.dp,
                )
            } else {
                ComposerContentField(
                    value = contentValue,
                    onValueChange = { next ->
                        contentValue = next
                        onUpdate { it.copy(content = next.text) }
                    },
                    placeholder = "全屏写正文…",
                    modifier = Modifier.weight(1f),
                    fillHeight = true,
                )
            }
        }
        return
    }
    // 整页铺满，顶/底让位只靠 LazyColumn contentPadding：内容能滚进顶栏玻璃下，模糊才看得见。
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 12.dp,
        ),
    ) {
        // ── 标题 ──
        item {
            ComposerCard {
                CompositionRow(label = "标题", hint = "${state.title.length}/255") {
                    FilledField(
                        value = state.title,
                        onValueChange = { v -> onUpdate { it.copy(title = v.take(255)) } },
                        placeholder = "起一个有信息量的标题",
                        singleLine = true,
                    )
                }
            }
        }
        // ── 正文（写作优先）──
        item {
            Spacer(Modifier.height(12.dp))
            ComposerCard {
                CompositionRow(
                    label = if (preview) "预览" else "正文",
                    hint = "${state.content.length} 字",
                ) {
                    if (preview) {
                        MiniMarkdown(
                            text = state.content.ifBlank { "（还没有内容）" },
                            bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                                color = colors.content,
                            ),
                            color = colors.content,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp),
                            showImages = true,
                            imageMinSize = 32.dp,
                            imageMaxWidth = 160.dp,
                            imageMaxHeight = 160.dp,
                        )
                    } else {
                        ComposerContentField(
                            value = contentValue,
                            onValueChange = { next ->
                                contentValue = next
                                onUpdate { it.copy(content = next.text) }
                            },
                            placeholder = "写点什么…工具栏可插图、加粗；正文按 Markdown 发布",
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                toolbar()
            }
        }
        // ── 分类 + 标签（写完再选）──
        item {
            Spacer(Modifier.height(12.dp))
            ComposerCard {
                Text(
                    text = "分类",
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PostType.entries.forEach { option ->
                        SheetToggleChip(
                            label = option.label,
                            selected = state.type == option,
                            enabled = !state.editing,
                            onClick = { onUpdate { it.copy(type = option) } },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                CompositionRow(
                    label = "标签",
                    hint = "${state.tagList.size}/4 个",
                ) {
                    FilledField(
                        value = state.tags,
                        onValueChange = { v -> onUpdate { it.copy(tags = v.take(255)) } },
                        placeholder = "逗号分隔，例如：摸鱼, 日常",
                        singleLine = true,
                    )
                }
            }
        }
        // ── 声明 ──
        item {
            Spacer(Modifier.height(12.dp))
            ComposerCard {
                Text(
                    text = "声明",
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PostStatement.entries.forEach { option ->
                        SheetToggleChip(
                            label = option.label,
                            selected = state.statement == option,
                            onClick = { onUpdate { it.copy(statement = option) } },
                        )
                    }
                }
            }
        }
        // ── 打赏区：打赏积分 + 打赏正文（付费内容）──
        item {
            Spacer(Modifier.height(12.dp))
            ComposerCard {
                Text(
                    text = "打赏设置",
                    fontSize = 12.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CompositionRow(
                    label = "打赏积分",
                    hint = "大于 0 才开启打赏",
                ) {
                    FilledField(
                        value = state.rewardPoint,
                        onValueChange = { v ->
                            onUpdate { it.copy(rewardPoint = v.filter { c -> c.isDigit() }.take(6)) }
                        },
                        placeholder = "例如 10，留空关闭打赏",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Spacer(Modifier.height(12.dp))
                CompositionRow(
                    label = "打赏正文",
                    hint = "开启后付费可见，至少 4 字",
                ) {
                    FilledField(
                        value = state.rewardContent,
                        onValueChange = { v -> onUpdate { it.copy(rewardContent = v.take(102400)) } },
                        placeholder = "写给打赏读者的补充内容…",
                        singleLine = false,
                        maxLines = 12,
                        minHeight = 96.dp,
                    )
                }
            }
        }
        // ── 开关 ──
        item {
            Spacer(Modifier.height(12.dp))
            ComposerCard(padding = 0.dp) {
                ComposerSwitchRow(
                    title = "匿名发布",
                    subtitle = "不显示你的昵称和头像",
                    checked = state.anonymous,
                    enabled = !state.editing,
                    onCheckedChange = { checked -> onUpdate { s -> s.copy(anonymous = checked) } },
                )
                ComposerDivider()
                ComposerSwitchRow(
                    title = "通知关注者",
                    subtitle = "发布后给他们推一条通知",
                    checked = state.notifyFollowers,
                    enabled = !state.editing,
                    onCheckedChange = { checked -> onUpdate { s -> s.copy(notifyFollowers = checked) } },
                )
                ComposerDivider()
                ComposerSwitchRow(
                    title = "展示在文章列表",
                    subtitle = "关掉就只有拿到链接的人能看到",
                    checked = state.showInList,
                    enabled = !state.editing,
                    onCheckedChange = { checked -> onUpdate { s -> s.copy(showInList = checked) } },
                )
                ComposerDivider()
                ComposerSwitchRow(
                    title = "允许评论",
                    subtitle = "关掉后评论区只读",
                    checked = state.commentable,
                    onCheckedChange = { checked -> onUpdate { s -> s.copy(commentable = checked) } },
                )
                if (!state.editing) {
                    ComposerDivider()
                    ComposerSwitchRow(
                        title = "水印",
                        subtitle = "文末附带「本文发自 FishPiX APP」；关掉就不加",
                        checked = state.appendWatermark,
                        onCheckedChange = { checked ->
                            onUpdate { s -> s.copy(appendWatermark = checked) }
                        },
                    )
                }
            }
        }
        item {
            state.error?.let { error ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

/** 正文多行编辑：用 TextFieldValue 保住光标，插图 / MD 才插得准。 */
@Composable
private fun ComposerContentField(
    value: androidx.compose.ui.text.input.TextFieldValue,
    onValueChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val colors = GlasmioTheme.colors
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
        color = colors.content,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier else Modifier.heightIn(min = 240.dp))
            .clip(RoundedCornerShape(13.dp))
            .background(colors.systemGray5.copy(alpha = 0.6f))
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.content),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.fillMaxSize() else Modifier.heightIn(min = 220.dp)),
            decorationBox = { inner ->
                Box {
                    if (value.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(color = colors.tertiaryContent),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

/** 对齐 UniApp 正文工具栏：图 / 粗体 / 斜体 / 标题 / 列表 / 链接 + 预览 / 全屏。 */
@Composable
private fun ComposerMarkdownToolbar(
    uploading: Boolean,
    preview: Boolean,
    fullscreen: Boolean,
    onTogglePreview: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onHeading: () -> Unit,
    onList: () -> Unit,
    onLink: () -> Unit,
    onImage: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ComposerToolIcon(
                systemName = "photo",
                label = if (uploading) "上传中" else "插图",
                enabled = !uploading && !preview,
                onClick = onImage,
            )
            ComposerToolIcon(systemName = "bold", label = "粗体", enabled = !preview, onClick = onBold)
            ComposerToolIcon(systemName = "italic", label = "斜体", enabled = !preview, onClick = onItalic)
            ComposerToolIcon(systemName = "textformat.size", label = "标题", enabled = !preview, onClick = onHeading)
            ComposerToolIcon(systemName = "list.bullet", label = "列表", enabled = !preview, onClick = onList)
            ComposerToolIcon(systemName = "link", label = "链接", enabled = !preview, onClick = onLink)
        }
        Text(
            text = if (preview) "编辑" else "预览",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = fishPiAccentInk(LocalFishPiDark.current),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onTogglePreview)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
        ComposerToolIcon(
            systemName = if (fullscreen) "arrow.down.right.and.arrow.up.left" else "arrow.up.left.and.arrow.down.right",
            label = if (fullscreen) "退出全屏" else "全屏",
            enabled = true,
            onClick = onToggleFullscreen,
        )
    }
}

@Composable
private fun ComposerToolIcon(
    systemName: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        SfIcon(
            systemName = systemName,
            contentDescription = label,
            size = 18.dp,
            tint = if (enabled) colors.secondaryContent else colors.tertiaryContent,
        )
    }
}

/** 发帖页的一块圆角卡片（浅灰底，不是玻璃：这一层在采样层里）。 */
@Composable
private fun ComposerCard(
    padding: androidx.compose.ui.unit.Dp = 14.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GlasmioTheme.colors.elevatedBackground)
            .padding(padding),
        content = content,
    )
}

/** 卡片内的一行：左标签 + 右计数，下面是填充式输入框。 */
@Composable
private fun CompositionRow(
    label: String,
    hint: String?,
    field: @Composable () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 12.sp, color = colors.secondaryContent)
        Spacer(Modifier.weight(1f))
        if (hint != null) {
            Text(text = hint, fontSize = 11.sp, color = colors.tertiaryContent)
        }
    }
    Spacer(Modifier.height(8.dp))
    field()
}

/** 填充式输入框：灰底 + 圆角，和聊天输入框同一套手感，但这里是表单。 */
@Composable
private fun FilledField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    minHeight: androidx.compose.ui.unit.Dp = 200.dp,
) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(colors.systemGray5.copy(alpha = 0.6f))
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .then(modifier),
        contentAlignment = Alignment.TopStart,
    ) {
        PlainTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth().let {
                if (!singleLine) it.heightIn(min = minHeight) else it
            },
        )
    }
}

/** 自绘开关（GlasmioSwitch 是玻璃组件，不能出现在采样层里）。 */
@Composable
private fun ComposerSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                color = if (enabled) colors.content else colors.tertiaryContent,
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 11.5.sp, color = colors.tertiaryContent)
        }
        Spacer(Modifier.width(12.dp))
        PlainSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun PlainSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    !enabled -> colors.systemGray5.copy(alpha = 0.5f)
                    checked -> FishPiColors.Accent
                    else -> colors.systemGray5
                },
            )
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(androidx.compose.ui.graphics.Color.White),
        )
    }
}

@Composable
private fun ComposerDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp)
            .height(0.5.dp)
            .background(GlasmioTheme.colors.separator),
    )
}

// ═════════════════════════ P0-9 清风明月 ═════════════════════════

/** 清风明月全局流：列表 + 右下角发布按钮（发布走 BottomSheet）。 */
@Composable
fun BreezemoonScreen(
    state: BreezemoonUiState,
    contentPadding: PaddingValues,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onComposerVisible: (Boolean) -> Unit,
    onPost: (String) -> Unit,
    onOpenUser: (String) -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val bottomVisible = remember {
        androidx.compose.runtime.derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ==
                listState.layoutInfo.totalItemsCount - 1
        }
    }
    LaunchedEffect(bottomVisible.value) {
        if (bottomVisible.value && state.hasMore && !state.loading) onLoadMore()
    }
    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.loading && state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) { LoadingPanel(message = "正在读取清风明月…") }
            state.error != null && state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) { ErrorPanel(message = state.error, onAction = onRetry) }
            state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyPanel(
                    title = "还没有清风明月",
                    description = "全局第一条动态就在不远的将来",
                    actionText = "刷新",
                    onAction = onRetry,
                )
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                item { Spacer(Modifier.height(8.dp)) }
                items(state.items, key = { it.id }) { moon ->
                    BreezemoonRow(moon, onOpenUser = onOpenUser, onOpenLink = onOpenLink)
                }
                when {
                    state.loadingMore -> item { LoadingPanel(message = "加载中…") }
                    !state.hasMore -> item { ListEndHint() }
                }
                // 玻璃层右下角发布圆钮占位（底距 28 + 钮高 52 + 余量）。
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        // 发布钮画在玻璃层（ShellGlassOverlay），采样层不能放 Glass 控件。
    }

    if (state.composerVisible) {
        BreezemoonComposerSheet(
            posting = state.posting,
            error = state.error,
            onDismiss = { onComposerVisible(false) },
            onPost = onPost,
        )
    }
}

@Composable
private fun BreezemoonComposerSheet(
    posting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onPost: (String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    var content by remember { mutableStateOf("") }
    val valid = content.isNotBlank() && content.length <= BREEZEMOON_MAX && !posting
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "发布清风明月",
        visible = true,
        fitContent = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = "短动态，1–512 字。支持 #话题# 标签。",
                fontSize = 12.sp,
                color = colors.secondaryContent,
            )
            Spacer(Modifier.height(10.dp))
            PlainTextField(
                value = content,
                onValueChange = { content = it.take(BREEZEMOON_MAX) },
                placeholder = "今天摸鱼摸了什么？",
                singleLine = false,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().height(160.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "${content.length}/512",
                    fontSize = 11.sp,
                    color = colors.tertiaryContent,
                )
            }
            error?.let {
                Text(
                    text = it,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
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
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(8.dp))
                PlainPillButton(
                    text = if (posting) "发布中…" else "发布",
                    onClick = { onPost(content.trim()) },
                    enabled = valid,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** 清风明月正文长度上限（与 Models.BreezemoonMaxLength 一致，写死避免多带依赖）。 */
private const val BREEZEMOON_MAX = 512

// ═════════════════════════ P0-10 注册 ═════════════════════════

/** 注册页：两步（申请短信 → 验证码 + 密码）。与登录页同一套白底行内输入。 */
@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onLoadOptions: () -> Unit,
    onUpdate: ((RegisterUiState) -> RegisterUiState) -> Unit,
    onRequestSms: () -> Unit,
    onComplete: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    LaunchedEffect(Unit) { onLoadOptions() }
    val cardShape = RoundedCornerShape(22.dp)
    Box(modifier = modifier.fillMaxSize()) {
        AuthAmbientBackground()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
        ) {
            item {
                Text(
                    text = "‹ 返回登录",
                    fontSize = 13.sp,
                    color = fishPiAccentInk(LocalFishPiDark.current),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDone)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(48.dp))
                AuthBrandHeader(
                    title = "注册账号",
                    subtitle = "需要能接收短信的手机号",
                )
                Spacer(Modifier.height(22.dp))
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.elevatedBackground)
                        .padding(vertical = 6.dp),
                ) {
                    when (state.step) {
                        1 -> {
                            AuthFieldRow(
                                label = "用户名",
                                value = state.userName,
                                onValueChange = { v -> onUpdate { it.copy(userName = v) } },
                                placeholder = "字母数字连字符，1–64 位",
                                autoFocus = true,
                            )
                            AuthFieldDivider()
                            AuthFieldRow(
                                label = "手机号",
                                value = state.phone,
                                onValueChange = { v ->
                                    onUpdate { it.copy(phone = v.filter { c -> c.isDigit() }.take(11)) }
                                },
                                placeholder = "11 位手机号",
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone,
                                ),
                            )
                            AuthFieldDivider()
                            AuthFieldRow(
                                label = if (state.options?.invitationRequired == true) "邀请码" else "邀请码",
                                value = state.invitecode,
                                onValueChange = { v -> onUpdate { it.copy(invitecode = v.take(16)) } },
                                placeholder = if (state.options?.invitationRequired == true) {
                                    "必填，16 位"
                                } else {
                                    "可选，16 位"
                                },
                            )
                            AuthFieldDivider()
                            AuthFieldRow(
                                label = "邀请人",
                                value = state.referral,
                                onValueChange = { v -> onUpdate { it.copy(referral = v.take(64)) } },
                                placeholder = "可选，推荐人用户名",
                            )
                        }
                        2 -> {
                            Text(
                                text = "验证码已发送到 ${state.phone}",
                                fontSize = 12.sp,
                                color = colors.secondaryContent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                            AuthFieldDivider()
                            AuthFieldRow(
                                label = "验证码",
                                value = state.code,
                                onValueChange = { v ->
                                    onUpdate { it.copy(code = v.filter { c -> c.isDigit() }.take(6)) }
                                },
                                placeholder = "6 位短信验证码",
                                autoFocus = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
                                ),
                            )
                            AuthFieldDivider()
                            AuthFieldRow(
                                label = "密码",
                                value = state.password,
                                onValueChange = { v -> onUpdate { it.copy(password = v) } },
                                placeholder = "登录密码",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                                ),
                            )
                        }
                        else -> {
                            Text(
                                text = "注册成功！用这个账号登录即可。",
                                fontSize = 14.sp,
                                color = FishPiColors.GoodInk,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                        }
                    }
                    if (state.error != null) {
                        Text(
                            text = state.error,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                when (state.step) {
                    1 -> {
                        Text(
                            text = "注册即代表同意摸鱼派用户协议。",
                            fontSize = 12.sp,
                            color = colors.tertiaryContent,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        AuthPrimaryButton(
                            text = when {
                                state.countdown > 0 -> "${state.countdown}s 后可重发"
                                else -> "发送验证码"
                            },
                            loadingText = "发送中…",
                            loading = state.requesting,
                            enabled = state.countdown == 0,
                            onClick = onRequestSms,
                        )
                    }
                    2 -> AuthPrimaryButton(
                        text = "完成注册",
                        loadingText = "注册中…",
                        loading = state.completing,
                        onClick = onComplete,
                    )
                    else -> AuthPrimaryButton(
                        text = "去登录",
                        loadingText = "去登录",
                        loading = false,
                        onClick = onDone,
                    )
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

// ═════════════════════════ P0-11 关于页 ═════════════════════════

/**
 * 关于页：Logo、版本、检查更新、致谢 Glasmio、免责说明。
 *
 * 启动时的自动检查在 FishPiApp 里触发；弹窗也由主壳画。
 * 反馈优先应用内私信维护者，GitHub Issues 作备选。
 */
@Composable
fun AboutScreen(
    versionName: String,
    checking: Boolean,
    upToDate: Boolean,
    onCheckUpdate: () -> Unit,
    contentPadding: PaddingValues,
    onOpenUrl: (String) -> Unit,
    /** 应用内私信反馈：参数是摸鱼派用户名（mada888 / otis1026）。 */
    onOpenFeedbackDm: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Spacer(Modifier.height(18.dp)) }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.fishpix.app.R.drawable.ic_brand),
                    contentDescription = "FishPiX",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "FishPiX",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.content,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v$versionName",
                    fontSize = 13.sp,
                    color = colors.secondaryContent,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "摸鱼派第三方开源客户端",
                    fontSize = 13.sp,
                    color = colors.tertiaryContent,
                )
            }
        }
        item {
            Spacer(Modifier.height(22.dp))
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = if (checking) "正在检查更新…" else "检查更新",
                    subtitle = when {
                        checking -> null
                        upToDate -> "已经是最新版本"
                        else -> "去 GitHub Releases 看看有没有新版"
                    },
                    leading = { SheetMenuIcon("arrow.down.circle") },
                    showTopSeparator = false,
                    onClick = { if (!checking) onCheckUpdate() },
                )
                GlasmioListRow(
                    title = "项目主页",
                    subtitle = "GitHub 仓库与 Release 下载",
                    leading = { SheetMenuIcon("link") },
                    onClick = { onOpenUrl("https://github.com/woshiliuxu/fishpix") },
                )
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            GlasmioSectionTitle("反馈")
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = "私信 mada888",
                    subtitle = "应用内直接发私信（需登录）",
                    leading = { SheetMenuIcon("paperplane") },
                    showTopSeparator = false,
                    onClick = { onOpenFeedbackDm("mada888") },
                )
                GlasmioListRow(
                    title = "私信 otis1026",
                    subtitle = "应用内直接发私信（需登录）",
                    leading = { SheetMenuIcon("paperplane") },
                    onClick = { onOpenFeedbackDm("otis1026") },
                )
                GlasmioListRow(
                    title = "GitHub Issues",
                    subtitle = "提交问题或功能建议",
                    leading = { SheetMenuIcon("exclamationmark.bubble") },
                    onClick = { onOpenUrl("https://github.com/woshiliuxu/fishpix/issues") },
                )
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            GlasmioSectionTitle("致谢")
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = "感谢 Glasmio UI 框架开源",
                    subtitle = "本应用界面基于 Glasmio 构建",
                    leading = { SheetMenuIcon("heart") },
                    showTopSeparator = false,
                    showDisclosure = true,
                    onClick = { onOpenUrl("https://github.com/NEORUAA/Glasmio") },
                )
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "本应用是摸鱼派（fishpi.cn）的第三方开源公益客户端，" +
                    "非官方、不收费、不收集任何个人信息。" +
                    "登录凭据仅保存在本机用于访问摸鱼派；本地缓存仅存于应用私有目录。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
