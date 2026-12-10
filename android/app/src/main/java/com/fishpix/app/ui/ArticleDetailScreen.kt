package com.fishpix.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.ArticleDetail
import com.fishpix.app.data.Comment
import com.fishpix.app.state.ArticleUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon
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
    topBarInset: Dp,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onTitleVisible: (Boolean) -> Unit,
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
    /** 正文 / 评论里的链接：站内文章·用户，或外链确认。 */
    onOpenLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var imageViewer by remember { mutableStateOf<ImageViewerRequest?>(null) }
    val openImages: (List<String>, Int) -> Unit = { urls, index ->
        imageViewer = ImageViewerRequest(urls, index)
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
    val density = LocalDensity.current
    // 标题底边在屏幕坐标系里的 y；滚到顶栏下方 (< topBarInset) 就让顶栏接管标题。
    var titleBottomInRoot by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val insetPx = with(density) { topBarInset.toPx() }

    // 换文章时回到顶部（从「我的」进和从列表进共用同一个详情叠层）。
    LaunchedEffect(state.selectedArticleId) {
        onTitleVisible(false)
        onCapsuleVisible(true)
        listState.scrollToItem(0)
    }
    LaunchedEffect(titleBottomInRoot, insetPx) {
        onTitleVisible(titleBottomInRoot < insetPx)
    }
    // 上滑（读更多）藏胶囊，下滑再出来；到顶强制显示。
    LaunchedEffect(listState, state.selectedArticleId) {
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            if (index == 0 && offset < 24) {
                onCapsuleVisible(true)
            } else {
                val delta = (index - lastIndex) * 10_000 + (offset - lastOffset)
                when {
                    delta > 12 -> onCapsuleVisible(false)
                    delta < -12 -> onCapsuleVisible(true)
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
                        onTitlePositioned = { y -> titleBottomInRoot = y },
                    )
                }
                item {
                    ArticleDetailBody(
                        detail = detail,
                        rewarding = state.rewarding,
                        onRewardRequest = onRewardRequest,
                        onOpenImage = openImages,
                        onOpenLink = onOpenLink,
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
                            onOpenLink = onOpenLink,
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
                        onOpenLink = onOpenLink,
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
    }
}

/** 头部：大标题 → 作者行（头像+时间 / 阅读统计）→ 标签。对齐 1.x 详情，不用设置页那种 ListRow。 */
@Composable
private fun ArticleDetailHeader(
    detail: ArticleDetail,
    heat: Int?,
    onOpenUser: (String) -> Unit,
    onTitlePositioned: (Float) -> Unit,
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
            modifier = Modifier.onGloballyPositioned { coordinates ->
                onTitlePositioned(coordinates.positionInRoot().y + coordinates.size.height)
            },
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
) {
    val colors = GlasmioTheme.colors
    val isThought = detail.contentFormat.equals("thought", ignoreCase = true)
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 16.sp,
        lineHeight = 28.sp,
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
                MiniMarkdown(
                    text = markdown,
                    bodyStyle = bodyStyle,
                    color = colors.content,
                    modifier = Modifier.fillMaxWidth(),
                    blockSpacing = 14.dp,
                    headingScale = 1.28f,
                    showImages = true,
                    imageMaxHeight = 520.dp,
                    onImageClick = { url -> openMarkdownImages(markdown, url, onOpenImage) },
                    onOpenLink = onOpenLink,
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
 * UniApp `reward-section`：
 * - 已打赏 / 作者：展示正文 + 「已解锁」脚注
 * - 未打赏：锁图标 + 积分 +「打赏可见」按钮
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(FishPiColors.AccentSoft.copy(alpha = 0.55f))
            .padding(14.dp),
    ) {
        if (unlocked) {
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
            Text(
                text = "已解锁打赏内容",
                fontSize = 12.sp,
                color = FishPiColors.AccentInk,
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(20.dp))
                    .background(FishPiColors.Accent.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.elevatedBackground.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SfIcon(
                    systemName = "lock",
                    contentDescription = null,
                    size = 28.dp,
                    tint = FishPiColors.Accent,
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
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${detail.rewardPoint} 积分",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FishPiColors.AccentInk,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(FishPiColors.Accent)
                        .clickable(enabled = !rewarding, onClick = onRewardRequest)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (rewarding) "处理中…" else "打赏可见",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = FishPiColors.AccentInk,
                    )
                }
            }
        }
    }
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
    val preferred = when {
        mdRaw.isNotBlank() && looksLikeMarkdownWithLinks(mdRaw) -> mdRaw
        htmlRaw.isNotBlank() -> htmlRaw
        else -> mdRaw
    }
    val secondary = when {
        preferred === mdRaw -> htmlRaw
        else -> mdRaw
    }
    var text = normalizeRichText(preferred)
    if (secondary.isNotBlank() && secondary != preferred) {
        text = enrichArticleLinkLabels(text, normalizeRichText(secondary))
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
                    color = if (item.selected) FishPiColors.AccentInk else colors.secondaryContent,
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
                color = if (LocalFishPiDark.current) FishPiColors.AccentDark else FishPiColors.AccentInk,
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
                        color = if (item.selected) FishPiColors.AccentInk else colors.secondaryContent,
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
    val tint = if (active) FishPiColors.Accent else colors.tertiaryContent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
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
                    color = if (LocalFishPiDark.current) FishPiColors.AccentDark else FishPiColors.AccentInk,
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
