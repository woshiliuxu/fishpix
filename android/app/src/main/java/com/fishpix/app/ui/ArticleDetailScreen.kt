package com.fishpix.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.fishpix.app.data.EmojiItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.ArticleDetail
import com.fishpix.app.data.Comment
import com.fishpix.app.state.ArticleUiState
import kotlinx.coroutines.launch
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow

/**
 * 文章详情 —— 独立的阅读页。
 *
 * 旧版把详情塞进文章 tab 的 HorizontalPager，Pager 吞掉垂直手势导致正文滑不动；
 * 从「我的」进详情还必须切 tab，列表被销毁重建。现在它是 FishPiApp 里最上层的
 * 全局叠层，任何入口进详情都不切 tab，返回自然回到原页：
 *  - 唯一滚动容器是 LazyColumn，头部 / 正文 / 页脚各占独立 item，不嵌 Pager；
 *  - 正文标题滚出顶栏后，顶栏才显示文章标题；
 *  - 正文走自研轻量渲染 [MiniMarkdown]（原第三方 Markdown 库会把整页拖成持续重绘）。
 */
@Composable
internal fun ArticleDetailScreen(
    state: ArticleUiState,
    commentState: com.fishpix.app.state.CommentUiState,
    interactionState: com.fishpix.app.state.InteractionUiState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenUser: (String) -> Unit,
    // ── P0-4 / P0-5 回调 ──
    onLoadMoreComments: () -> Unit = {},
    onOpenCommentInput: () -> Unit = {},
    onReplyTo: (com.fishpix.app.data.Comment) -> Unit = {},
    onDeleteComment: (com.fishpix.app.data.Comment) -> Unit = {},
    onThankComment: (com.fishpix.app.data.Comment) -> Unit = {},
    onVoteComment: (com.fishpix.app.data.Comment) -> Unit = {},
    onCommentReaction: (com.fishpix.app.data.Comment, String) -> Unit = { _, _ -> },
    onOpenReactionPicker: () -> Unit = {},
    /** 打赏解锁确认（对齐 UniApp 二次确认）。 */
    onRewardRequest: () -> Unit = {},
    /** 悬浮胶囊「评论」跳转信号：值变化即滚到评论区（P0-5 重做）。 */
    commentsJumpTick: Int = 0,
    /** 向上滑阅读时收起胶囊，向下滑再露出。 */
    onCapsuleVisible: (Boolean) -> Unit = {},
    /** 沉浸阅读：向下滑隐藏系统状态栏，向上滑 / 回顶恢复。 */
    onStatusBarHiddenChange: (Boolean) -> Unit = {},
    /** 正文 / 评论里的链接：站内文章·用户，或外链确认。 */
    onOpenLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var imageViewer by remember { mutableStateOf<ImageViewerRequest?>(null) }
    var videoRequest by remember { mutableStateOf<VideoPlayRequest?>(null) }
    var inlineTrigger by remember { mutableStateOf<InlineVideoTrigger?>(null) }
    // 正文里已有的视频卡片：点「B站链接」时优先滚到卡片原位播放，没有卡片才进全屏。
    val articleVideoUrls = remember(state.detail) {
        state.detail?.let { detail ->
            extractVideoUrls(displayRichText(detail.contentHtml, detail.content))
        }.orEmpty()
    }
    val openImages: (List<String>, Int) -> Unit = { urls, index ->
        imageViewer = ImageViewerRequest(urls, index)
    }
    // 文章里的「B站链接」、评论里的播放器链接都直接进播放器，不再弹外链确认。
    val openLink: (String) -> Unit = { raw ->
        val bili = parseBilibiliVideo(raw)
        if (bili != null) {
            val matched = articleVideoUrls.firstOrNull {
                parseBilibiliVideo(it)?.bvid.equals(bili.bvid, ignoreCase = true)
            }
            if (matched != null) {
                inlineTrigger = InlineVideoTrigger(
                    bvid = bili.bvid,
                    url = matched,
                    nonce = (inlineTrigger?.nonce ?: 0) + 1,
                )
            } else {
                videoRequest = VideoPlayRequest(rawUrl = raw, bilibili = bili)
            }
        } else {
            onOpenLink(raw)
        }
    }
    // 悬浮胶囊「评论」→ 滚到评论区标题（header / 正文 / 互动条之后）。
    LaunchedEffect(commentsJumpTick) {
        if (commentsJumpTick == 0) return@LaunchedEffect
        val total = listState.layoutInfo.totalItemsCount
        if (total <= 0) return@LaunchedEffect
        val niceBlock = if (commentState.niceComments.isEmpty()) 0 else 1 + commentState.niceComments.size
        val target = (3 + niceBlock).coerceIn(0, total - 1)
        listState.animateScrollToItem(target)
    }
    // 换文章时回到顶部（从「我的」进和从列表进共用同一个详情叠层）。
    LaunchedEffect(state.selectedArticleId) {
        onCapsuleVisible(true)
        onStatusBarHiddenChange(false)
        inlineTrigger = null
        listState.scrollToItem(0)
    }
    val statusBarCallback by rememberUpdatedState(onStatusBarHiddenChange)
    val capsuleCallback by rememberUpdatedState(onCapsuleVisible)
    // 上滑（读更多）藏胶囊 + 隐藏状态栏，下滑 / 回顶再出来。
    LaunchedEffect(listState, state.selectedArticleId) {
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        var hidden = false
        fun emitHidden(value: Boolean) {
            if (value != hidden) {
                hidden = value
                statusBarCallback(value)
            }
        }
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            if (index == 0 && offset < 24) {
                capsuleCallback(true)
                emitHidden(false)
            } else {
                val delta = (index - lastIndex) * 10_000 + (offset - lastOffset)
                when {
                    delta > 12 -> {
                        capsuleCallback(false)
                        // 正文已经滚开一段再隐藏，避免刚碰到列表手一抖状态栏就没了。
                        if (index > 0 || offset > 120) emitHidden(true)
                    }
                    delta < -12 -> {
                        capsuleCallback(true)
                        emitHidden(false)
                    }
                }
            }
            lastIndex = index
            lastOffset = offset
        }
    }
    val commentThreads = remember(commentState.comments) {
        nestCommentThreads(commentState.comments)
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        when {
            state.loadingDetail -> item {
                LoadingPanel(message = "正在读取文章正文…")
            }
            state.detailError != null -> item {
                ErrorPanel(message = state.detailError.orEmpty(), onAction = onRetry)
            }
            state.detail != null -> {
                val detail = state.detail
                item {
                    ArticleDetailHeader(
                        detail = detail,
                        heat = state.detailHeat,
                        onOpenUser = onOpenUser,
                    )
                }
                item {
                    ArticleDetailBody(
                        detail = detail,
                        rewarding = state.rewarding,
                        onRewardRequest = onRewardRequest,
                        onOpenImage = openImages,
                        onOpenLink = openLink,
                        inlineVideoTrigger = inlineTrigger,
                    )
                }
                // 动作按钮只留底部胶囊；页面上只保留表态汇总（对齐 UniApp）。
                item {
                    ArticleReactionSummary(
                        interaction = interactionState,
                        onOpenReactionPicker = onOpenReactionPicker,
                    )
                }
                if (commentState.niceComments.isNotEmpty()) {
                    item(key = "nice-head") {
                        CommentSectionTitle("优质评论")
                    }
                    items(commentState.niceComments, key = { "nice-${it.id}" }) { comment ->
                        CommentItem(
                            comment = comment,
                            nice = true,
                            isMine = comment.isMine,
                            isAuthor = comment.authorUserName.isNotBlank() &&
                                comment.authorUserName == detail.summary.authorUserName,
                            onOpenUser = onOpenUser,
                            onReplyTo = onReplyTo,
                            onDelete = onDeleteComment,
                            onThank = onThankComment,
                            onVote = onVoteComment,
                            onReaction = onCommentReaction,
                            onOpenImage = openImages,
                            onOpenLink = openLink,
                        )
                    }
                }
                item(key = "cmt-head") {
                    CommentSectionTitle(
                        title = "评论 (${detail.summary.commentCount})",
                    )
                }
                items(commentThreads, key = { it.root.id }) { thread ->
                    CommentThreadBlock(
                        thread = thread,
                        articleAuthorUserName = detail.summary.authorUserName,
                        onOpenUser = onOpenUser,
                        onReplyTo = onReplyTo,
                        onDelete = onDeleteComment,
                        onThank = onThankComment,
                        onVote = onVoteComment,
                        onReaction = onCommentReaction,
                        onOpenImage = openImages,
                        onOpenLink = openLink,
                    )
                }
                item {
                    CommentsFooter(
                        commentState = commentState,
                        onLoadMore = onLoadMoreComments,
                        onRetry = onRetry,
                    )
                }
                // 头部已有时间 / 阅读 / 评论，底部不再重复「发布于…」；只留胶囊避让空位。
                item { Spacer(Modifier.height(72.dp)) }
            }
            else -> item {
                EmptyPanel(
                    title = "文章未打开",
                    description = "返回列表后重新选择一篇文章",
                    actionText = "返回",
                    onAction = onBack,
                )
            }
        }
    }
    imageViewer?.let { request ->
        FishPiImageViewer(request = request, onDismiss = { imageViewer = null })
    }
    videoRequest?.let { request ->
        VideoPlayerDialog(
            request = request,
            onDismiss = { videoRequest = null },
        )
    }
    }
}

/** 头部：大标题 → 作者行（头像+时间 / 阅读统计）→ 标签。对齐 1.x 详情，不用设置页那种 ListRow。 */
@Composable
private fun ArticleDetailHeader(
    detail: ArticleDetail,
    heat: Int?,
    onOpenUser: (String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val summary = detail.summary
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(6.dp))
        if (summary.stick.active || summary.perfect || summary.anonymous) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (summary.stick.active) {
                    Badge(
                        text = if (summary.stick.permanent) "永久置顶" else "置顶",
                        tone = BadgeTone.Accent,
                    )
                }
                if (summary.perfect) Badge(text = "优选", tone = BadgeTone.Good)
                if (summary.anonymous) Badge(text = "匿名")
            }
            Spacer(Modifier.height(10.dp))
        }

        Text(
            text = com.fishpix.app.data.EmojiShortcodes.displayTitle(
                summary.title.ifBlank { "无标题文章" },
            ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            color = colors.content,
        )
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = summary.authorUserName.isNotBlank()) {
                    onOpenUser(summary.authorUserName)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(
                url = summary.authorAvatarUrl,
                name = summary.authorName.ifBlank { "匿" },
                size = 36.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.authorName.ifBlank { "匿名用户" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRelativeTime(summary.createdAt),
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SfIcon(
                        systemName = "eye",
                        contentDescription = null,
                        size = 13.dp,
                        tint = colors.tertiaryContent,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = formatCount(summary.viewCount),
                        fontSize = 12.sp,
                        color = colors.tertiaryContent,
                    )
                }
                Spacer(Modifier.height(4.dp))
                val extra = buildList {
                    add("${summary.commentCount} 评论")
                    heat?.takeIf { it > 0 }?.let { add("热度 $it") }
                }.joinToString(" · ")
                if (extra.isNotBlank()) {
                    Text(text = extra, fontSize = 12.sp, color = colors.tertiaryContent)
                }
            }
        }

        if (summary.tagList.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.tagList.take(8).forEach { TagChip(it, accent = true) }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** 正文：Markdown（contentFormat=markdown/thought），引用块淡化由 [MiniMarkdown] 处理。 */
@Composable
private fun ArticleDetailBody(
    detail: ArticleDetail,
    rewarding: Boolean,
    onRewardRequest: () -> Unit,
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: (String) -> Unit = {},
    inlineVideoTrigger: InlineVideoTrigger? = null,
) {
    val colors = GlasmioTheme.colors
    val isThought = detail.contentFormat.equals("thought", ignoreCase = true)
    // 对齐网页版 ArticleView.vue 的 .body：15px / 行高 1.85。
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp,
        lineHeight = 27.75.sp,
        color = colors.content,
    )
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        if (isThought) {
            // 思绪帖的 contentHtml 为空、需要播放器回放，第一版降级为原文文本。
            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "思绪帖",
                    subtitle = "原文回放，第一版暂以文本展示",
                    leading = {
                        SfIcon(
                            systemName = "waveform",
                            contentDescription = null,
                            size = 20.dp,
                        )
                    },
                    showTopSeparator = false,
                    showDisclosure = false,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = normalizeRichText(detail.content).ifBlank { "（正文为空）" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryContent,
            )
        } else {
            // 文档：展示用 contentHtml。源 Markdown 只在 HTML 为空时兜底。
            val markdown = remember(detail.content, detail.contentHtml) {
                displayRichText(detail.contentHtml, detail.content)
            }
            if (markdown.isBlank()) {
                Text(
                    text = "这篇正文暂时没有可显示的内容",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.tertiaryContent,
                )
            } else {
                ArticleMarkdown(
                    text = markdown,
                    bodyStyle = bodyStyle,
                    color = colors.content,
                    modifier = Modifier.fillMaxWidth(),
                    imageMaxHeight = 520.dp,
                    onImageClick = { url -> openMarkdownImages(markdown, url, onOpenImage) },
                    onOpenLink = onOpenLink,
                    inlineVideoTrigger = inlineVideoTrigger,
                )
            }
        }
        // 打赏区：对齐 UniApp locked / unlocked 两态。
        val hasReward = detail.rewardPoint > 0 ||
            detail.rewardContent.isNotBlank() ||
            detail.rewardContentHtml.isNotBlank()
        if (hasReward) {
            Spacer(Modifier.height(18.dp))
            ArticleRewardSection(
                detail = detail,
                bodyStyle = bodyStyle,
                rewarding = rewarding,
                onRewardRequest = onRewardRequest,
                onOpenImage = onOpenImage,
                onOpenLink = onOpenLink,
            )
        }
    }
}

/**
 * UniApp `reward-section`（`pages/article/detail.vue`）：
 * - 白色圆角卡片 + 45° 橙色斜条纹底纹
 * - 未打赏：奶油黄虚线框（锁图标 + 文案 / 积分 / 打赏人数 + 橙色胶囊「打赏可见」）
 * - 已打赏 / 作者：正文 + 虚线分隔 + 右下橙色胶囊「N人打赏 / 已解锁打赏内容」
 *
 * 暗夜沿用同一结构：卡片用暗色底、奶油黄换薄橙底、文字橙提亮，保证可读。
 */
@Composable
private fun ArticleRewardSection(
    detail: ArticleDetail,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    rewarding: Boolean,
    onRewardRequest: () -> Unit,
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: (String) -> Unit = {},
) {
    val colors = GlasmioTheme.colors
    val reward = remember(detail.rewardContent, detail.rewardContentHtml) {
        displayRichText(detail.rewardContentHtml, detail.rewardContent)
    }
    val unlocked = detail.rewarded && reward.isNotBlank()
    val dark = LocalFishPiDark.current
    val cardShape = RoundedCornerShape(14.dp)
    val cardBg = if (dark) Color(0xFF232323) else Color.White
    val lockedBg = if (dark) Color(0xFFFF9A2E).copy(alpha = 0.10f) else Color(0xFFFFF8E1)
    // 文字 / 图标橙：亮底上用深橙压对比度，暗夜提亮。
    val orangeInk = if (dark) Color(0xFFFFB35C) else Color(0xFFC25A00)
    val iconOrange = if (dark) Color(0xFFFFB35C) else Color(0xFFFF8000)
    val dashed = if (dark) {
        Color(0xFFFFB35C).copy(alpha = 0.42f)
    } else {
        Color(0xFFFF8000).copy(alpha = 0.34f)
    }
    val stripeColor = if (dark) Color(0xFFFFB35C) else Color(0xFFFF8000)
    val btnBg = if (dark) Color(0xFFFFB04D) else Color(0xFFFF8A1F)
    val btnInk = Color(0xFF3A1D00)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .rewardStripes(stripeColor, if (dark) 0.055f else 0.045f)
            .padding(12.dp),
    ) {
        if (unlocked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                MiniMarkdown(
                    text = reward,
                    bodyStyle = bodyStyle,
                    color = colors.content,
                    modifier = Modifier.fillMaxWidth(),
                    blockSpacing = 10.dp,
                    headingScale = 1.15f,
                    showImages = true,
                    imageMaxHeight = 420.dp,
                    onImageClick = { url -> openMarkdownImages(reward, url, onOpenImage) },
                    onOpenLink = onOpenLink,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .dashedLine(dashed),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (detail.rewardedCnt > 0) {
                        "${detail.rewardedCnt}人打赏"
                    } else {
                        "已解锁打赏内容"
                    },
                    fontSize = 12.sp,
                    color = orangeInk,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0xFFFF9A2E).copy(alpha = if (dark) 0.16f else 0.13f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(lockedBg)
                    .dashedRoundedBorder(dashed, 10.dp)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SfIcon(
                    systemName = "lock",
                    contentDescription = null,
                    size = 26.dp,
                    tint = iconOrange,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "此内容需打赏后可见",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.content,
                    )
                    if (detail.rewardPoint > 0) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${detail.rewardPoint} 积分",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = orangeInk,
                        )
                    }
                    if (detail.rewardedCnt > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${detail.rewardedCnt}人已打赏",
                            fontSize = 12.sp,
                            color = colors.tertiaryContent,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(btnBg)
                        .clickable(enabled = !rewarding, onClick = onRewardRequest)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = if (rewarding) "处理中…" else "打赏可见",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = btnInk,
                    )
                }
            }
        }
    }
}

/** UniApp `.reward-section::before`：45° 橙色斜条纹。 */
private fun Modifier.rewardStripes(color: Color, alpha: Float): Modifier = drawBehind {
    val stripe = 6.dp.toPx()
    val period = stripe * 2f
    val h = size.height
    val lineColor = color.copy(alpha = alpha)
    var x = -h
    while (x < size.width + h) {
        drawLine(
            color = lineColor,
            start = Offset(x, 0f),
            end = Offset(x + h, h),
            strokeWidth = stripe,
            cap = StrokeCap.Butt,
        )
        x += period
    }
}

/** 圆角虚线边框（UniApp `.reward-locked` 的 1px dashed）。 */
private fun Modifier.dashedRoundedBorder(
    color: Color,
    radius: Dp,
    strokeWidth: Dp = 1.dp,
): Modifier = drawBehind {
    val stroke = strokeWidth.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                0f,
            ),
        ),
    )
}

/** 水平虚线分隔（UniApp `.reward-footer` 的 1px dashed 顶边）。 */
private fun Modifier.dashedLine(color: Color): Modifier = drawBehind {
    val y = size.height / 2f
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(
            floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
            0f,
        ),
    )
}

/**
 * 文章 / 评论正文 → MiniMarkdown。
 *
 * UniApp 直接用 HTML `rich-text`，链接文案原样保留。
 * 我们这边要转成 Markdown：优先用带真实标题的源（多数时候是 `content` 的 `[标题](url)`），
 * HTML 只有在 Markdown 源为空时才顶上；最后再把「查看文章 / 裸 URL」标签用另一侧补回来。
 */
private fun displayRichText(html: String, source: String): String {
    val mdRaw = source.trim()
    val htmlRaw = html.trim()
    // 正文 Markdown 源是权威：HTML 只用来补全链接标题；以前在源里没有链接/标题时优先取 HTML，
    // 段落被粗剥成换行，是「间距忽远忽近」的来源。
    val preferred = if (mdRaw.isNotBlank()) mdRaw else htmlRaw
    val secondary = when {
        preferred === mdRaw -> htmlRaw
        else -> mdRaw
    }
    var text = normalizeArticleRichText(preferred)
    if (secondary.isNotBlank() && secondary != preferred) {
        text = enrichArticleLinkLabels(text, normalizeArticleRichText(secondary))
    }
    return com.fishpix.app.data.EmojiShortcodes.render(
        com.fishpix.app.data.EmojiShortcodes.expandImageShortcodes(text),
    )
}

private fun looksLikeMarkdownWithLinks(text: String): Boolean =
    text.contains("](") || text.contains("![") || text.lines().any { it.trimStart().startsWith("#") }

/**
 * 把「查看文章 / 裸 URL」这类占位链文案，换成另一份正文里同 URL 的真实标题。
 */
private fun enrichArticleLinkLabels(primary: String, secondary: String): String {
    if (primary.isBlank() || secondary.isBlank()) return primary
    val labelByUrl = LinkedHashMap<String, String>()
    val link = Regex("""\[([^]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
    link.findAll(secondary).forEach { m ->
        val label = m.groupValues[1].trim()
        val url = m.groupValues[2].trim()
        if (label.isBlank() || isWeakLinkLabel(label)) return@forEach
        labelByUrl.putIfAbsent(absoluteUrl(url), label)
    }
    if (labelByUrl.isEmpty()) return primary
    return link.replace(primary) { m ->
        val label = m.groupValues[1].trim()
        val url = absoluteUrl(m.groupValues[2].trim())
        val better = labelByUrl[url]
        if (better != null && isWeakLinkLabel(label)) "[$better]($url)" else m.value
    }
}

private fun isWeakLinkLabel(label: String): Boolean {
    val t = label.trim()
    if (t.isEmpty()) return true
    if (t == "查看文章" || t == "打开链接") return true
    return t.startsWith("http://", ignoreCase = true) ||
        t.startsWith("https://", ignoreCase = true) ||
        t.startsWith("//") ||
        t.startsWith("fishpi.cn", ignoreCase = true) ||
        t.startsWith("new.fishpi.cn", ignoreCase = true) ||
        t.startsWith("/article/")
}

@Composable
private fun CommentSectionTitle(title: String) {
    val colors = GlasmioTheme.colors
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Spacer(Modifier.height(16.dp))
        // 暗色下大块灰条很刺眼；用细分隔线把评论区和正文分开即可。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.separator),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.content,
        )
        Spacer(Modifier.height(4.dp))
    }
}

// ═════════════════════════ P0-4 / P0-5 组件 ═════════════════════════

/** 内置的表态兜底表情（服务端目录拉不到时用）。 */
internal val FallbackReactionEmojis = listOf(
    com.fishpix.app.data.ReactionItem("smile", "😀", 0, false),
    com.fishpix.app.data.ReactionItem("thumbsup", "👍", 0, false),
    com.fishpix.app.data.ReactionItem("heart", "❤️", 0, false),
    com.fishpix.app.data.ReactionItem("joy", "😂", 0, false),
    com.fishpix.app.data.ReactionItem("thinking", "🤔", 0, false),
    com.fishpix.app.data.ReactionItem("clap", "👏", 0, false),
)

/** 正文下方只画表态汇总；点赞 / 感谢 / 写评论等动作在底部胶囊，不重复。 */
@Composable
private fun ArticleReactionSummary(
    interaction: com.fishpix.app.state.InteractionUiState,
    onOpenReactionPicker: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    if (interaction.reactions.summary.isEmpty()) {
        Spacer(Modifier.height(4.dp))
        return
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            interaction.reactions.summary.take(8).forEach { item ->
                Text(
                    text = "${item.emoji} ${item.count}".trim(),
                    fontSize = 13.sp,
                    color = if (item.selected) fishPiAccentInk(LocalFishPiDark.current) else colors.secondaryContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (item.selected) FishPiColors.AccentSoft
                            else colors.separator.copy(alpha = 0.5f),
                        )
                        .clickable(onClick = onOpenReactionPicker)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** 主评论 + 挂在它下面的回复（对齐 UniApp：回复嵌套在主评下）。 */
private data class CommentThread(
    val root: Comment,
    val replies: List<Comment>,
)

/** 把扁平评论列表收成主评线程；找不到父节点的回复降级成独立主评。 */
private fun nestCommentThreads(flat: List<Comment>): List<CommentThread> {
    if (flat.isEmpty()) return emptyList()
    val byId = flat.associateBy { it.id }
    val roots = flat.filter { it.parentId.isBlank() }
    val rootIds = roots.mapTo(HashSet()) { it.id }

    fun rootIdOf(comment: Comment): String? {
        var current = comment
        var guard = 0
        while (current.parentId.isNotBlank() && guard++ < 24) {
            if (current.parentId in rootIds) return current.parentId
            val parent = byId[current.parentId] ?: return null
            current = parent
        }
        return current.id.takeIf { it in rootIds }
    }

    val replies = linkedMapOf<String, MutableList<Comment>>()
    val orphans = mutableListOf<Comment>()
    for (comment in flat) {
        if (comment.parentId.isBlank()) continue
        val rootId = rootIdOf(comment)
        if (rootId == null) {
            orphans += comment
        } else {
            replies.getOrPut(rootId) { mutableListOf() }.add(comment)
        }
    }
    val threads = roots.map { root ->
        CommentThread(
            root = root,
            replies = replies[root.id].orEmpty().sortedBy { it.createdAt },
        )
    }.toMutableList()
    orphans.forEach { orphan ->
        threads += CommentThread(root = orphan, replies = emptyList())
    }
    return threads
}

@Composable
private fun CommentThreadBlock(
    thread: CommentThread,
    articleAuthorUserName: String,
    onOpenUser: (String) -> Unit,
    onReplyTo: (Comment) -> Unit,
    onDelete: (Comment) -> Unit,
    onThank: (Comment) -> Unit,
    onVote: (Comment) -> Unit,
    onReaction: (Comment, String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: (String) -> Unit = {},
) {
    var expanded by remember(thread.root.id) { mutableStateOf(false) }
    val visibleReplies = if (expanded || thread.replies.size <= 2) {
        thread.replies
    } else {
        thread.replies.take(2)
    }
    val byId = remember(thread) {
        (listOf(thread.root) + thread.replies).associateBy { it.id }
    }
    Column {
        CommentItem(
            comment = thread.root,
            nice = false,
            isMine = thread.root.isMine,
            isAuthor = thread.root.authorUserName.isNotBlank() &&
                thread.root.authorUserName == articleAuthorUserName,
            replyToName = null,
            onOpenUser = onOpenUser,
            onReplyTo = onReplyTo,
            onDelete = onDelete,
            onThank = onThank,
            onVote = onVote,
            onReaction = onReaction,
            onOpenImage = onOpenImage,
            onOpenLink = onOpenLink,
        )
        visibleReplies.forEach { reply ->
            val parent = byId[reply.parentId]
            val replyToName = when {
                parent == null -> null
                parent.id == thread.root.id -> null
                else -> parent.authorName.ifBlank { parent.authorUserName }
            }
            CommentItem(
                comment = reply,
                nice = false,
                isMine = reply.isMine,
                isAuthor = reply.authorUserName.isNotBlank() &&
                    reply.authorUserName == articleAuthorUserName,
                isReply = true,
                replyToName = replyToName,
                onOpenUser = onOpenUser,
                onReplyTo = onReplyTo,
                onDelete = onDelete,
                onThank = onThank,
                onVote = onVote,
                onReaction = onReaction,
                onOpenImage = onOpenImage,
                onOpenLink = onOpenLink,
            )
        }
        if (thread.replies.size > 2) {
            Text(
                text = if (expanded) {
                    "收起回复"
                } else {
                    "展开全部 ${thread.replies.size} 条回复"
                },
                fontSize = 12.sp,
                color = fishPiAccentInk(LocalFishPiDark.current),
                modifier = Modifier
                    .padding(start = 56.dp, top = 2.dp, bottom = 6.dp)
                    .clickable { expanded = !expanded },
            )
        }
    }
}

/**
 * 单条评论。对齐 1.x：头像与昵称一行，正文和底栏相对头像缩进；
 * 时间+回复在左，赞/感谢/表态在右。优质评论用淡底卡片。
 */
@Composable
private fun CommentItem(
    comment: Comment,
    nice: Boolean,
    isMine: Boolean,
    isAuthor: Boolean,
    onOpenUser: (String) -> Unit,
    onReplyTo: (Comment) -> Unit,
    onDelete: (Comment) -> Unit,
    onThank: (Comment) -> Unit,
    onVote: (Comment) -> Unit,
    onReaction: (Comment, String) -> Unit,
    isReply: Boolean = false,
    replyToName: String? = null,
    onOpenImage: (List<String>, Int) -> Unit = { _, _ -> },
    onOpenLink: (String) -> Unit = {},
) {
    val colors = GlasmioTheme.colors
    val indent = if (isReply) 28.dp else 40.dp
    val markdown = remember(comment.content, comment.contentHtml) {
        displayRichText(comment.contentHtml, comment.content).ifBlank { "（无内容）" }
    }
    Column(
        modifier = Modifier
            .padding(
                start = if (isReply) 40.dp else 16.dp,
                end = 16.dp,
                top = if (isReply) 2.dp else 6.dp,
                bottom = if (isReply) 2.dp else 6.dp,
            )
            .then(
                if (nice) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.elevatedBackground)
                        .padding(12.dp)
                } else if (isReply) {
                    // 暗色下 separator@28% 会抬成一块显眼灰底；压到很轻的白罩，只留一点层级。
                    val replyBg = if (LocalFishPiDark.current) {
                        Color.White.copy(alpha = 0.045f)
                    } else {
                        colors.separator.copy(alpha = 0.22f)
                    }
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(replyBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(enabled = comment.authorUserName.isNotBlank()) {
                onOpenUser(comment.authorUserName)
            },
        ) {
            Avatar(
                url = comment.authorAvatarUrl,
                name = comment.authorName.ifBlank { "匿" },
                size = 32.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = comment.authorName.ifBlank { "匿名用户" },
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isAuthor) {
                Spacer(Modifier.width(6.dp))
                Badge(text = "作者", tone = BadgeTone.Accent)
            }
            if (nice) {
                Spacer(Modifier.width(6.dp))
                Badge(text = "优质", tone = BadgeTone.Good)
            }
        }
        if (!replyToName.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "回复 @$replyToName",
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(start = indent),
            )
        }
        Spacer(Modifier.height(6.dp))
        // 评论表情：对齐 UniApp 插入表情 max-width≈100px，避免 fillMaxWidth 撑满屏。
        MiniMarkdown(
            text = markdown,
            bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = colors.content,
            ),
            color = colors.content,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indent),
            blockSpacing = 6.dp,
            headingScale = 1.1f,
            showImages = true,
            imageMinSize = 32.dp,
            imageMaxWidth = 120.dp,
            imageMaxHeight = 120.dp,
            onImageClick = { url -> openMarkdownImages(markdown, url, onOpenImage) },
            onOpenLink = onOpenLink,
        )
        if (comment.reactions.summary.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.padding(start = indent),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                comment.reactions.summary.take(5).forEach { item ->
                    Text(
                        text = "${item.emoji} ${item.count}".trim(),
                        fontSize = 12.sp,
                        color = if (item.selected) fishPiAccentInk(LocalFishPiDark.current) else colors.secondaryContent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (item.selected) FishPiColors.AccentSoft
                                else colors.separator.copy(alpha = 0.45f),
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indent),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = comment.createdAt.takeIf { it > 0 }?.let { formatRelativeTime(it) }.orEmpty(),
                fontSize = 11.sp,
                color = colors.tertiaryContent,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "回复",
                fontSize = 12.sp,
                color = colors.secondaryContent,
                modifier = Modifier.clickable { onReplyTo(comment) },
            )
            Spacer(Modifier.weight(1f))
            CommentAction(
                systemName = if (comment.voteState == 1) "hand.thumbsup.fill" else "hand.thumbsup",
                label = comment.voteCount.takeIf { it > 0 }?.toString() ?: "",
                active = comment.voteState == 1,
                onClick = { onVote(comment) },
            )
            Spacer(Modifier.width(12.dp))
            CommentAction(
                systemName = if (comment.thanked) "heart.fill" else "heart",
                label = comment.thanksCount.takeIf { it > 0 }?.toString() ?: "",
                active = comment.thanked,
                onClick = { onThank(comment) },
                enabled = !comment.thanked,
            )
            Spacer(Modifier.width(12.dp))
            CommentAction(
                systemName = "face.smiling",
                label = "",
                active = comment.reactions.currentUserReaction.isNotBlank(),
                onClick = {
                    onReaction(comment, comment.reactions.currentUserReaction.ifBlank { "smile" })
                },
            )
            if (isMine) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "删除",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.clickable { onDelete(comment) },
                )
            }
        }
        // 评论之间不再画实线：暗色下 1dp separator 太抢眼；靠间距分组即可。
        // 正文 / 评论区的分隔仍用 CommentSectionTitle 那根 0.5dp 线。
    }
}

@Composable
private fun CommentAction(
    systemName: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    val tint = if (active) fishPiAccentInk(LocalFishPiDark.current) else colors.tertiaryContent
    FeedbackPressable(
        onClick = onClick,
        enabled = enabled,
        active = active,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .then(
                    if (active) {
                        Modifier.background(FishPiColors.AccentSoft, RoundedCornerShape(8.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 5.dp, vertical = 3.dp),
        ) {
            SfIcon(
                systemName = systemName,
                contentDescription = null,
                size = 14.dp,
                tint = tint,
            )
            if (label.isNotBlank()) {
                Spacer(Modifier.width(3.dp))
                Text(text = label, fontSize = 12.sp, color = tint)
            }
        }
    }
}

/** 评论区脚部：空状态 / 加载更多。写评论走底部胶囊。 */
@Composable
private fun CommentsFooter(
    commentState: com.fishpix.app.state.CommentUiState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        when {
            commentState.loading -> LoadingPanel(message = "正在读取评论…")
            commentState.error != null && commentState.comments.isEmpty() ->
                ErrorPanel(message = commentState.error, onAction = onRetry)
            commentState.comments.isEmpty() && commentState.niceComments.isEmpty() -> Text(
                text = "还没有评论，抢个沙发",
                fontSize = 13.sp,
                color = colors.tertiaryContent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            )
        }
        if (commentState.hasMore) {
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (commentState.loadingMore) "加载中…" else "更多评论",
                    fontSize = 13.sp,
                    color = fishPiAccentInk(LocalFishPiDark.current),
                    modifier = Modifier.clickable(enabled = !commentState.loadingMore, onClick = onLoadMore),
                )
            }
        } else if (
            !commentState.loading &&
            commentState.error == null &&
            (commentState.comments.isNotEmpty() || commentState.niceComments.isNotEmpty())
        ) {
            ListEndHint()
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** 点正文/评论里的一张图时，带上同段 Markdown 全部图片，预览可左右滑。 */
private fun openMarkdownImages(
    markdown: String,
    clickedUrl: String,
    onOpenImage: (List<String>, Int) -> Unit,
) {
    val abs = absoluteUrl(clickedUrl)
    val gallery = markdownImageUrls(markdown)
    val urls = gallery.ifEmpty { listOf(abs) }
    val index = urls.indexOf(abs).let { if (it >= 0) it else 0 }
    onOpenImage(urls, index)
}

/**
 * 独立评论弹层：看评论不把正文滚走，关掉后正文位置原样保留。
 *
 * 底部固定输入栏：点输入框直接打字发送，图片 / 表情 / 匿名都收在同一栏里；
 * 点某条评论的「回复」也在本弹层内直接回复（上方出现回复对象，可取消）。
 */
@Composable
internal fun ArticleCommentsSheet(
    commentState: com.fishpix.app.state.CommentUiState,
    articleAuthorUserName: String,
    emojiState: com.fishpix.app.state.EmojiUiState,
    onDismiss: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenUser: (String) -> Unit,
    onReplyTo: (Comment) -> Unit,
    onDelete: (Comment) -> Unit,
    onThank: (Comment) -> Unit,
    onVote: (Comment) -> Unit,
    onReaction: (Comment, String) -> Unit,
    onCancelReply: () -> Unit,
    onAnonymousChange: (Boolean) -> Unit,
    onUploadImage: suspend (Uri) -> String,
    onEnsureEmoji: () -> Unit,
    onLoadEmojiGroup: (String) -> Unit,
    onRetryEmoji: () -> Unit,
    onAddEmojiFromUri: suspend (Uri) -> String,
    onDeleteEmoji: suspend (EmojiItem) -> String,
    onEmojiFlash: (String) -> Unit = {},
    onSubmitComment: (String) -> Unit,
    /** 打开弹层时是否立刻聚焦输入栏并弹键盘（胶囊「写」/ 回复评论进）。 */
    autoFocusInput: Boolean = false,
    onOpenLink: (String) -> Unit = {},
) {
    val colors = GlasmioTheme.colors
    val threads = remember(commentState.comments) { nestCommentThreads(commentState.comments) }
    var imageViewer by remember { mutableStateOf<ImageViewerRequest?>(null) }
    val openImages: (List<String>, Int) -> Unit = { urls, index -> imageViewer = ImageViewerRequest(urls, index) }
    val sheetListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var draft by remember { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    var refocusToken by remember { mutableIntStateOf(0) }
    var pendingSubmit by remember { mutableStateOf(false) }
    val busy = commentState.posting || commentState.uploadingImage

    fun submit(text: String = draft) {
        if (busy || text.isBlank()) return
        pendingSubmit = true
        onSubmitComment(text)
    }

    // 发表成功后清空草稿；失败保留内容，错误显示在输入栏上方。
    LaunchedEffect(commentState.posting) {
        if (!commentState.posting && pendingSubmit) {
            pendingSubmit = false
            if (commentState.postError == null) {
                draft = ""
                showEmoji = false
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val md = onUploadImage(uri)
                val next = draft + md
                draft = next
                // 对齐 UniApp：插图后内容非空就直接发。
                submit(next)
            } catch (_: Exception) {
                // 错误已写进 commentState.postError
            }
        }
    }

    val nearBottom by remember {
        derivedStateOf {
            val info = sheetListState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 2
        }
    }
    // 弹窗滚到底自动续拉下一页；失败后停住，页脚提供重试，避免死循环。
    LaunchedEffect(
        nearBottom, commentState.hasMore, commentState.loadingMore, commentState.loading,
        commentState.error, commentState.comments.size, commentState.niceComments.size,
    ) {
        if (nearBottom && commentState.hasMore && !commentState.loadingMore && !commentState.loading &&
            commentState.error == null &&
            (commentState.comments.isNotEmpty() || commentState.niceComments.isNotEmpty())
        ) {
            onLoadMore()
        }
    }
    // 弹窗固定占屏高约 80%（顶部留 20%）；键盘弹起时把高度压矮，输入栏始终在键盘上方。
    val density = LocalDensity.current
    val imeDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val sheetHeight = (screenHeight * 0.8f - 40.dp - imeDp).coerceAtLeast(260.dp)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "全部评论",
        visible = true,
        fitContent = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth().height(sheetHeight)) {
            LazyColumn(
                state = sheetListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val empty = commentState.comments.isEmpty() && commentState.niceComments.isEmpty()
                if (commentState.loading && empty) {
                    item(key = "sheet-loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            LoadingPanel(message = "正在读取评论…")
                        }
                    }
                } else if (commentState.error != null && empty) {
                    item(key = "sheet-error") {
                        ErrorPanel(message = commentState.error, onAction = onRetry)
                    }
                } else if (empty) {
                    item(key = "sheet-empty") {
                        Text(
                            text = "还没有评论，抢个沙发",
                            fontSize = 13.sp,
                            color = colors.tertiaryContent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        )
                    }
                }
                if (commentState.niceComments.isNotEmpty()) {
                    item(key = "sheet-nice-head") { CommentSectionTitle("优质评论") }
                    items(commentState.niceComments, key = { "sheet-nice-${it.id}" }) { comment ->
                        CommentItem(
                            comment = comment,
                            nice = true,
                            isMine = comment.isMine,
                            isAuthor = comment.authorUserName.isNotBlank() &&
                                comment.authorUserName == articleAuthorUserName,
                            onOpenUser = onOpenUser,
                            onReplyTo = { target ->
                                onReplyTo(target)
                                showEmoji = false
                                refocusToken++
                            },
                            onDelete = onDelete,
                            onThank = onThank,
                            onVote = onVote,
                            onReaction = onReaction,
                            onOpenImage = openImages,
                            onOpenLink = onOpenLink,
                        )
                    }
                }
                items(threads, key = { "sheet-thread-${it.root.id}" }) { thread ->
                    CommentThreadBlock(
                        thread = thread,
                        articleAuthorUserName = articleAuthorUserName,
                        onOpenUser = onOpenUser,
                        onReplyTo = { target ->
                            onReplyTo(target)
                            showEmoji = false
                            refocusToken++
                        },
                        onDelete = onDelete,
                        onThank = onThank,
                        onVote = onVote,
                        onReaction = onReaction,
                        onOpenImage = openImages,
                        onOpenLink = onOpenLink,
                    )
                }
                item(key = "sheet-footer") {
                    val hasAny = commentState.comments.isNotEmpty() || commentState.niceComments.isNotEmpty()
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when {
                            commentState.loadingMore -> Text(
                                text = "正在加载更多…",
                                fontSize = 13.sp,
                                color = colors.tertiaryContent,
                            )
                            commentState.error != null && hasAny -> Text(
                                text = "加载失败，点此重试",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable(onClick = onLoadMore),
                            )
                            !commentState.hasMore && !commentState.loading && commentState.error == null && hasAny ->
                                ListEndHint()
                        }
                    }
                }
            }

            // 输入栏上方：错误 / 回复对象。
            commentState.postError?.let { error ->
                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            commentState.replyTo?.let { reply ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "回复 @${reply.authorName.ifBlank { "匿名用户" }}：" +
                            reply.content.take(30),
                        fontSize = 12.sp,
                        color = colors.secondaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "取消",
                        fontSize = 12.sp,
                        color = fishPiAccentInk(LocalFishPiDark.current),
                        modifier = Modifier
                            .clickable(onClick = onCancelReply)
                            .padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                    )
                }
            }

            // 底部固定输入栏：图片 / 表情 / 匿名 + 输入框 + 发送。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FeedbackPressable(
                    onClick = {
                        showEmoji = false
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5),
                ) {
                    SfIcon(
                        systemName = "photo",
                        contentDescription = "上传图片",
                        size = 18.dp,
                        tint = colors.secondaryContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
                FeedbackPressable(
                    onClick = {
                        if (showEmoji) {
                            showEmoji = false
                            refocusToken++
                        } else {
                            keyboard?.hide()
                            onEnsureEmoji()
                            showEmoji = true
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (showEmoji) FishPiColors.Accent.copy(alpha = 0.28f)
                            else colors.systemGray5,
                        ),
                ) {
                    SfIcon(
                        systemName = "face.smiling",
                        contentDescription = "表情",
                        size = 18.dp,
                        tint = if (showEmoji) fishPiAccentInk(LocalFishPiDark.current) else colors.secondaryContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
                FeedbackPressable(
                    onClick = { onAnonymousChange(!commentState.anonymous) },
                    enabled = !busy,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (commentState.anonymous) FishPiColors.Accent.copy(alpha = 0.28f)
                            else colors.systemGray5,
                        ),
                ) {
                    Text(
                        text = "匿名",
                        fontSize = 12.sp,
                        color = if (commentState.anonymous) {
                            fishPiAccentInk(LocalFishPiDark.current)
                        } else {
                            colors.secondaryContent
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                    )
                }
                PlainTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        if (showEmoji) showEmoji = false
                    },
                    placeholder = if (commentState.replyTo != null) "回复对方…" else "说点什么…",
                    enabled = !busy,
                    singleLine = false,
                    minLines = 1,
                    maxLines = 4,
                    autoFocus = autoFocusInput,
                    autoFocusDelayMs = 320L,
                    refocusToken = refocusToken,
                    onFocus = { if (showEmoji) showEmoji = false },
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
                FeedbackPressable(
                    onClick = { submit() },
                    enabled = !busy && draft.isNotBlank(),
                    strongHaptic = true,
                ) {
                    Text(
                        text = when {
                            commentState.uploadingImage -> "上传中"
                            commentState.posting -> "发送中"
                            else -> "发送"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!busy && draft.isNotBlank()) FishPiColors.OnAccent else colors.tertiaryContent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (!busy && draft.isNotBlank()) FishPiColors.Accent
                                else colors.systemGray5,
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
            if (showEmoji) {
                EmojiPickerBody(
                    state = emojiState,
                    onPickText = { token ->
                        draft += token
                        showEmoji = false
                        refocusToken++
                    },
                    onPickImage = { name, url ->
                        draft += "![${name.ifBlank { "表情" }}]($url)"
                        showEmoji = false
                        refocusToken++
                    },
                    onLoadGroup = onLoadEmojiGroup,
                    onRetry = onRetryEmoji,
                    onAddFromUri = onAddEmojiFromUri,
                    onDelete = onDeleteEmoji,
                    onFlash = onEmojiFlash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
            }
        }
    }
    imageViewer?.let { request ->
        FishPiImageViewer(request = request, onDismiss = { imageViewer = null })
    }
}

/**
 * 文章分享面板：复制链接 / 直接发到聊天室（可带一句留言）。
 * 发送时不切页、不动聊天室输入框草稿，成功关闭并给轻提示。
 */
@Composable
internal fun ArticleShareSheet(
    title: String,
    url: String,
    onCopyLink: () -> Unit,
    onSendToChat: suspend (String) -> Unit,
    onSent: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val scope = rememberCoroutineScope()
    var toChat by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val displayTitle = title.ifBlank { "无标题文章" }

    GlasmioBottomSheet(
        onDismissRequest = { if (!sending) onDismiss() },
        title = if (toChat) "分享到聊天室" else "分享文章",
        visible = true,
        fitContent = true,
    ) {
        if (!toChat) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text(
                    text = displayTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
                GlasmioGroupedList(framed = false) {
                    GlasmioListRow(
                        title = "复制链接",
                        subtitle = url,
                        leading = { SheetMenuIcon("link") },
                        showTopSeparator = false,
                        onClick = {
                            onCopyLink()
                            onDismiss()
                        },
                    )
                    GlasmioListRow(
                        title = "分享到聊天室",
                        subtitle = "直接发到聊天室，可以带上一句话",
                        leading = { SheetMenuIcon("paperplane") },
                        onClick = { toChat = true },
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.systemGray5.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = displayTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = url,
                        fontSize = 11.sp,
                        color = colors.tertiaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                PlainTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        error = null
                    },
                    placeholder = "说点什么…（可选）",
                    enabled = !sending,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    autoFocus = true,
                    autoFocusDelayMs = 320L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
                error?.let { message0 ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message0,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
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
                            .clickable(enabled = !sending) {
                                toChat = false
                                error = null
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    PlainPillButton(
                        text = if (sending) "发送中…" else "发送",
                        enabled = !sending,
                        onClick = {
                            val safeTitle = title.ifBlank { "文章" }
                                .replace('[', '【')
                                .replace(']', '】')
                            val link = "[$safeTitle]($url)"
                            val content = message.trim().let {
                                if (it.isBlank()) link else "$it\n\n$link"
                            }
                            sending = true
                            error = null
                            scope.launch {
                                val result = runCatching { onSendToChat(content) }
                                sending = false
                                result.onSuccess { onSent() }
                                    .onFailure { err ->
                                        error = err.message?.takeIf { it.isNotBlank() }
                                            ?: "发送失败，请稍后重试"
                                    }
                            }
                        },
                    )
                }
            }
        }
    }
}
