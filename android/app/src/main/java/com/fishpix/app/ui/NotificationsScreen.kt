package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.data.NotificationItem
import com.fishpix.app.state.NotificationCategory
import com.fishpix.app.state.NotificationUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 通知列表。字段来自 GET /api/v3/me/notifications：
 * category / title / hasRead / createdAt / description / actor / article / contentAvailable。
 * 读取不会自动标记已读，所以未读用小圆点，点开时再调 markRead。
 *
 * 分类栏固定在顶栏玻璃带里（见 FishPiApp），这里只负责分类页左右滑动与翻页。
 */
@Composable
fun NotificationsScreen(
    state: NotificationUiState,
    contentPadding: PaddingValues,
    onCategorySelected: (NotificationCategory) -> Unit,
    /** 有跳转目标的通知：点开直接去对应内容。 */
    onItemClick: (NotificationItem) -> Unit,
    /** 打开即标记已读（列表与详情弹层共用一次，避免重复扣未读数）。 */
    onMarkRead: (NotificationItem) -> Unit,
    onRetry: (NotificationCategory) -> Unit,
    onLogin: () -> Unit,
    onLoadMore: (NotificationCategory) -> Unit = {},
    /** P1：批量标记全部通知已读。 */
    onMarkAllRead: () -> Unit = {},
    /** 系统通知详情里点链接 / 打开相关页面。 */
    onOpenLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.requiresLogin) {
        EmptyPanel(
            title = "登录后查看通知",
            description = "回复、提及、关注与积分变动都会出现在这里",
            modifier = modifier.fillMaxSize(),
            systemName = "bell",
            actionText = "去登录",
            onAction = onLogin,
        )
        return
    }

    val categories = remember { NotificationCategory.entries }
    // 系统通知 / 没有跳转目标的通知：点开看完整内容，不截断。
    var detailItem by remember { mutableStateOf<NotificationItem?>(null) }
    val pagerState = rememberPagerState(
        initialPage = categories.indexOf(state.category).coerceAtLeast(0),
        pageCount = { categories.size },
    )
    LaunchedEffect(state.category) {
        val target = categories.indexOf(state.category)
        if (pagerState.currentPage != target) pagerState.animateScrollToPage(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            onCategorySelected(categories[page])
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize(),
        beyondViewportPageCount = 0,
    ) { page ->
        val category = categories[page]
        val items = state.itemsOf(category)
        val listState = rememberLazyListState()
        val nearBottom by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                last >= info.totalItemsCount - 3
            }
        }
        LaunchedEffect(
            nearBottom,
            category,
            state.loadingMore(category),
            state.hasMore(category),
            items.size,
        ) {
            if (nearBottom && state.hasMore(category) && !state.loadingMore(category) &&
                !state.loading(category) && items.isNotEmpty()
            ) {
                onLoadMore(category)
            }
        }
        when {
            state.loading(category) && items.isEmpty() -> LoadingPanel(
                message = "正在读取通知…",
                modifier = Modifier.fillMaxSize(),
            )
            state.errorOf(category) != null && items.isEmpty() -> ErrorPanel(
                message = state.errorOf(category).orEmpty(),
                onAction = { onRetry(category) },
                modifier = Modifier.fillMaxSize(),
            )
            items.isEmpty() -> EmptyPanel(
                title = emptyTitle(category),
                description = emptyDescription(category),
                systemName = "bell",
                modifier = Modifier.fillMaxSize(),
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                // 「全部已读」挪到顶栏右上角，列表里不再重复放入口。
                items(items, key = { it.id }) { item ->
                    NotificationRow(
                        item = item,
                        onClick = {
                            onMarkRead(item)
                            if (shouldOpenDetail(item)) {
                                detailItem = item
                            } else {
                                onItemClick(item)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item(key = "notification-footer-$category") {
                    SectionListFooter(
                        loadingMore = state.loadingMore(category),
                        hasMore = state.hasMore(category),
                    )
                }
            }
        }
    }

    detailItem?.let { item ->
        NotificationDetailSheet(
            item = item,
            onDismiss = { detailItem = null },
            onOpenLink = onOpenLink,
        )
    }
}

/** 系统公告与没有跳转目标的通知：单击看详情，而不是点下去没反应。 */
private fun shouldOpenDetail(item: NotificationItem): Boolean {
    val systemLike = item.category.startsWith("sys") || item.category == "broadcast"
    if (systemLike) return true
    val hasArticle = item.articleId.isNotBlank()
    val hasUser = item.category == "following" && item.actorUserName.isNotBlank()
    val hasUrl = item.url.isNotBlank()
    return !hasArticle && !hasUser && !hasUrl
}

/**
 * 通知详情：标题 + 完整正文（支持滚动）+ 可选跳转。
 * 列表里说明最多两行，系统公告这类长文必须能点开看全，不然不知道通知了什么。
 */
@Composable
private fun NotificationDetailSheet(
    item: NotificationItem,
    onDismiss: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val rich = remember(item.id, item.description, item.descriptionHtml) {
        val html = item.descriptionHtml
        if (html.isNotBlank()) normalizeRichText(html) else item.description
    }
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "通知详情",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 14.dp),
        ) {
            Text(
                text = item.title.ifBlank { "通知" },
                fontSize = 17.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 5.dp),
            ) {
                if (item.category.startsWith("sys") || item.category == "broadcast") {
                    Text(
                        text = "系统通知",
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = fishPiAccentInk(LocalFishPiDark.current),
                    )
                    Text(
                        text = " · ",
                        fontSize = 12.sp,
                        color = colors.tertiaryContent,
                    )
                }
                Text(
                    text = formatRelativeTime(item.createdAt),
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    color = colors.tertiaryContent,
                )
            }
            if (rich.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MiniMarkdown(
                        text = rich,
                        bodyStyle = TextStyle(fontSize = 14.5.sp, lineHeight = 22.sp),
                        color = colors.content,
                        showImages = true,
                        imageMaxHeight = 300.dp,
                        imageMaxWidth = 260.dp,
                        onOpenLink = onOpenLink,
                    )
                }
            }
            if (!item.contentAvailable) {
                Text(
                    text = "相关内容已不可查看",
                    fontSize = 12.5.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (item.url.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                PlainPillButton(
                    text = "查看详情",
                    onClick = {
                        onDismiss()
                        onOpenLink(item.url)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 11.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.elevatedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (item.actorAvatarUrl.isNotBlank() || item.actorName.isNotBlank()) {
            Avatar(
                url = item.actorAvatarUrl,
                name = item.actorName.ifBlank { "?" },
                size = 36.dp,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.systemGray5),
                contentAlignment = Alignment.Center,
            ) {
                SfIcon(
                    systemName = categoryIcon(item.category),
                    contentDescription = null,
                    size = 18.dp,
                    tint = colors.tertiaryContent,
                )
            }
        }
        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title.ifBlank { "通知" },
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = if (item.hasRead) FontWeight.Medium else FontWeight.SemiBold,
                color = colors.content,
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = colors.secondaryContent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (item.articleTitle.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 5.dp),
                ) {
                    SfIcon(
                        systemName = "doc.text",
                        contentDescription = null,
                        size = 13.dp,
                        tint = colors.tertiaryContent,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = item.articleTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.5.sp,
                        color = colors.tertiaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!item.contentAvailable) {
                Text(
                    text = "相关内容已不可查看",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
            Text(
                text = formatRelativeTime(item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(top = 5.dp),
            )
        }

        if (!item.hasRead) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(FishPiColors.Accent),
            )
        }
    }
}

private fun categoryIcon(category: String): String = when (category) {
    "commented", "reply" -> "bubble.left"
    "at" -> "at"
    "following" -> "person.badge.plus"
    "point" -> "creditcard"
    "broadcast" -> "megaphone"
    "sys-announce", "sys-ann" -> "bell"
    else -> "bell"
}

private fun emptyTitle(category: NotificationCategory): String = when (category) {
    NotificationCategory.Commented -> "还没有评论通知"
    NotificationCategory.Reply -> "还没有回复通知"
    NotificationCategory.At -> "还没有人提及你"
    NotificationCategory.Following -> "还没有关注通知"
    NotificationCategory.All -> "还没有通知"
}

private fun emptyDescription(category: NotificationCategory): String = when (category) {
    NotificationCategory.Commented -> "别人评论你的帖子时会出现在这里"
    NotificationCategory.Reply -> "别人回复你的评论时会出现在这里"
    NotificationCategory.At -> "聊天室或文章里有人 @ 你时会出现在这里"
    NotificationCategory.Following -> "有人关注你时会出现在这里"
    NotificationCategory.All -> "有人评论、回复或关注你时，会出现在这里"
}
