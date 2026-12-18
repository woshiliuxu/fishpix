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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.ArticleSummary
import com.fishpix.app.state.ArticleType
import com.fishpix.app.state.ArticleUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 文章列表 —— 社交信息流卡片（对齐 1.x uni-app 帖子列表，材质走 Glasmio）。
 *
 * 1.x 结构：作者头像+昵称+时间 → 标题 → 摘要 → 底栏（标签左、浏览/评论右）。
 * 置顶是卡片右上角色带，不是正文里一排徽标。v3 列表没有缩略图和点赞数，这两项不画。
 *
 * 分类栏不在这里：它固定在顶栏玻璃带里（见 FishPiApp）。
 */
@Composable
fun ArticleScreen(
    state: ArticleUiState,
    contentPadding: PaddingValues,
    topBarInset: Dp,
    onTypeSelected: (ArticleType) -> Unit,
    onArticleClick: (String) -> Unit,
    onRetry: (ArticleType) -> Unit,
    onOpenUser: (String) -> Unit = {},
    /** 列表滚到底自动翻下一页（无感，不打断阅读）。 */
    onLoadMore: (ArticleType) -> Unit = {},
    /** 再点文章 Tab：当前分类列表滚回顶部（刷新由外层 force load）。 */
    scrollToTopToken: Int = 0,
    modifier: Modifier = Modifier,
) {
    // 详情不再塞进 Articles tab 的 HorizontalPager 里：
    // ① 嵌套在 userScrollEnabled=false 的 Pager 中导致正文滑不动；
    // ② 从「我的」/个人页进详情必须切到 Articles tab，列表被销毁重建（滚动位置丢失）。
    // 现在详情由 FishPiApp 作为全局叠层渲染，任何入口进详情都不切 tab、返回原页。
    val types = remember { ArticleType.entries }
    val pagerState = rememberPagerState(
        initialPage = types.indexOf(state.type).coerceAtLeast(0),
        pageCount = { types.size },
    )
    LaunchedEffect(state.type) {
        val target = types.indexOf(state.type)
        if (pagerState.currentPage != target) pagerState.animateScrollToPage(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            onTypeSelected(types[page])
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize(),
        beyondViewportPageCount = 0,
    ) { page ->
        val type = types[page]
        val articles = state.visibleArticlesOf(type)
        // 每页一个滚动状态；滚到倒数第 3 条就静默拉下一页，用户看不到「下一页」这种按钮。
        val listState = rememberLazyListState()
        val nearBottom by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                last >= info.totalItemsCount - 3
            }
        }
        LaunchedEffect(nearBottom, type, state.loadingMore(type), state.hasMore(type), state.query) {
            if (nearBottom && state.query.isBlank() &&
                state.hasMore(type) && !state.loadingMore(type) && articles.isNotEmpty()
            ) {
                onLoadMore(type)
            }
        }
        LaunchedEffect(scrollToTopToken) {
            if (scrollToTopToken == 0) return@LaunchedEffect
            if (type != state.type) return@LaunchedEffect
            if (articles.isEmpty()) return@LaunchedEffect
            listState.animateScrollToItem(0)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading(type) && articles.isEmpty() -> LoadingPanel(
                    message = "正在读取文章列表…",
                    modifier = Modifier.fillMaxSize(),
                )
                state.errorOf(type) != null && articles.isEmpty() -> ErrorPanel(
                    message = state.errorOf(type).orEmpty(),
                    onAction = { onRetry(type) },
                    modifier = Modifier.fillMaxSize(),
                )
                articles.isEmpty() -> EmptyPanel(
                    title = if (state.query.isBlank()) "这里还没有文章" else "没有匹配的文章",
                    description = if (state.query.isBlank()) {
                        "切换分类或重新加载，查看社区最新内容"
                    } else {
                        "清空搜索词或换一个关键词"
                    },
                    actionText = "重新加载",
                    onAction = { onRetry(type) },
                    modifier = Modifier.fillMaxSize(),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    state = listState,
                ) {
                    items(articles, key = { it.id }) { article ->
                        ArticleFeedItem(
                            article = article,
                            onClick = { onArticleClick(article.id) },
                            onOpenUser = onOpenUser,
                            opening = state.openingArticleId == article.id,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    item(key = "footer") {
                        FooterRow(
                            loading = state.loadingMore(type),
                            hasMore = state.hasMore(type),
                            count = articles.size,
                        )
                    }
                }
            }
            // 发帖浮动钮画在玻璃层（ShellGlassOverlay），采样层不能放 Glass 控件。
        }
    }
}

/** 列表底部：加载中 / 到底了。不再显示「第 N 页」这种调试信息。 */
@Composable
private fun FooterRow(loading: Boolean, hasMore: Boolean, count: Int) {
    val colors = GlasmioTheme.colors
    when {
        loading -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.5.dp,
                    color = colors.tertiaryContent,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在加载…",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.tertiaryContent,
                )
            }
        }
        !hasMore && count > 0 -> ListEndHint()
        else -> Spacer(Modifier.height(16.dp))
    }
}

/**
 * 单篇帖子卡。结构对齐 1.x：
 * 作者行 → 标题 → 摘要 → 底栏（标签 / 浏览 / 评论）；置顶是右上角色带。
 */
@Composable
private fun ArticleFeedItem(
    article: ArticleSummary,
    onClick: () -> Unit,
    onOpenUser: (String) -> Unit = {},
    /** 正文正在取、详情页还没打开：整卡略微变淡，点下去有即时反馈。 */
    opening: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val pinned = article.stick.active
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .alpha(if (opening) 0.55f else 1f)
            .clip(shape)
            .background(colors.elevatedBackground)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = article.authorUserName.isNotBlank()) {
                        onOpenUser(article.authorUserName)
                    },
            ) {
                Avatar(
                    url = article.authorAvatarUrl,
                    name = article.authorName,
                    size = 36.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = article.authorName.ifBlank { "匿名用户" },
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (article.perfect) {
                            Spacer(Modifier.width(6.dp))
                            Badge(text = "优选", tone = BadgeTone.Good)
                        }
                        if (article.anonymous) {
                            Spacer(Modifier.width(6.dp))
                            Badge(text = "匿名")
                        }
                    }
                    Text(
                        text = formatRelativeTime(article.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.sp,
                        color = colors.tertiaryContent,
                    )
                }
                if (pinned) {
                    // 给右上角色带让出位置，避免昵称顶到色带底下。
                    Spacer(Modifier.width(52.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = com.fishpix.app.data.EmojiShortcodes.displayTitle(
                    article.title.ifBlank { "无标题文章" },
                ),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp,
                letterSpacing = (-0.2).sp,
                color = colors.content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (article.preview.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = article.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = colors.secondaryContent,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    article.tagList.take(2).forEach { TagChip(it, accent = true) }
                }
                FeedStat("eye", formatCount(article.viewCount))
                Spacer(Modifier.width(12.dp))
                FeedStat("bubble.left", formatCount(article.commentCount))
            }
        }

        if (pinned) {
            val dark = LocalFishPiDark.current
            Text(
                text = if (article.stick.permanent) "长期置顶" else "置顶",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (dark) FishPiColors.AccentDark else FishPiColors.AccentInk,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(
                        FishPiColors.AccentSoft,
                        RoundedCornerShape(bottomStart = 12.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun FeedStat(systemName: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SfIcon(
            systemName = systemName,
            contentDescription = null,
            size = 14.dp,
            tint = GlasmioTheme.colors.tertiaryContent,
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = GlasmioTheme.colors.tertiaryContent,
            maxLines = 1,
        )
    }
}

// 文章详情已独立到 ArticleDetailScreen.kt（全局叠层，不再嵌在本文件的 Pager 里）。
