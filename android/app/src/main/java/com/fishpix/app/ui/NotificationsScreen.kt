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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 通知列表。字段来自 GET /api/v3/me/notifications：
 * category / title / hasRead / createdAt / description / actor / article / contentAvailable。
 * 读取不会自动标记已读，所以未读用小圆点，点开时再调 markRead。
 *
 * 五个分类栏固定在顶栏玻璃带里（见 FishPiApp），这里只负责五个分类页的左右滑动。
 */
@Composable
fun NotificationsScreen(
    state: NotificationUiState,
    contentPadding: PaddingValues,
    onCategorySelected: (NotificationCategory) -> Unit,
    onItemClick: (NotificationItem) -> Unit,
    onRetry: (NotificationCategory) -> Unit,
    onLogin: () -> Unit,
    /** P1：批量标记全部通知已读。 */
    onMarkAllRead: () -> Unit = {},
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
                title = "还没有通知",
                description = "有人回复你的文章或关注你时，会出现在这里",
                systemName = "bell",
                modifier = Modifier.fillMaxSize(),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                // 「全部已读」挪到顶栏右上角，列表里不再重复放入口。
                items(items, key = { it.id }) { item ->
                    NotificationRow(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item {
                    Text(
                        text = "共 ${state.totalOf(category)} 条 · ${state.unreadCount} 条未读",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlasmioTheme.colors.tertiaryContent,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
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
    "sys-ann" -> "bell"
    else -> "bell"
}
