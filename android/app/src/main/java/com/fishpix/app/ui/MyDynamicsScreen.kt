package com.fishpix.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fishpix.app.state.ProfileUiState
import com.fishpix.app.state.UserSection

/**
 * 「我的动态」：每个入口自己的整页列表。
 *
 * 之前五个入口都复用 [UserProfileScreen]，点进去先看到自己的资料卡 + 五个分区 tab，
 * 还得左右滑或再点一次才到想看的那个分区。现在一个入口一个页面：
 * 顶栏标题就是分区名，页面里只有该分区的列表，没有 tab、没有重复的资料卡。
 *
 * 数据仍然走 `ProfileViewModel.loadMySection()`，五个分区的缓存互不影响。
 */
@Composable
fun MyDynamicsScreen(
    state: ProfileUiState,
    section: UserSection,
    contentPadding: PaddingValues,
    onOpenArticle: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val loading = state.myLoadingSection == section
    val error = state.myError
    val rowsCount = when (section) {
        UserSection.Articles -> state.myArticles.size
        UserSection.Breezemoons -> state.myBreezemoons.size
        UserSection.Comments -> state.myComments.size
        UserSection.Followers -> state.myFollowers.size
        UserSection.Following -> state.myFollowing.size
    }
    val listState = rememberLazyListState()
    val nearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearBottom, section, state.myLoadingMore, state.myHasMore(section), rowsCount) {
        if (nearBottom && state.myHasMore(section) && !state.myLoadingMore &&
            !loading && rowsCount > 0
        ) {
            onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item { Spacer(Modifier.height(8.dp)) }

        when (section) {
            UserSection.Articles -> sectionItems(
                loading = loading,
                error = error,
                emptyTitle = "还没有写过文章",
                emptyDescription = "发布过的文章会出现在这里",
                onRetry = onRetry,
                rows = state.myArticles,
                key = { it.id },
            ) { article ->
                CompactArticleRow(article, onClick = { onOpenArticle(article.id) })
            }

            UserSection.Breezemoons -> sectionItems(
                loading = loading,
                error = error,
                emptyTitle = "还没有发过清风明月",
                emptyDescription = "发过的清风明月会出现在这里",
                onRetry = onRetry,
                rows = state.myBreezemoons,
                key = { it.id },
            ) { moon -> BreezemoonRow(moon, onOpenUser = onOpenUser) }

            UserSection.Comments -> sectionItems(
                loading = loading,
                error = error,
                emptyTitle = "还没有发过评论",
                emptyDescription = "对文章的评论会出现在这里",
                onRetry = onRetry,
                rows = state.myComments,
                key = { it.id },
            ) { comment ->
                CommentRow(comment, onOpenArticle = { onOpenArticle(comment.articleId) })
            }

            UserSection.Followers -> sectionItems(
                loading = loading,
                error = error,
                emptyTitle = "还没有粉丝",
                emptyDescription = "关注你的人会出现在这里",
                onRetry = onRetry,
                rows = state.myFollowers,
                key = { it.id },
            ) { user -> UserBriefRow(user, onClick = { onOpenUser(user.userName) }) }

            UserSection.Following -> sectionItems(
                loading = loading,
                error = error,
                emptyTitle = "还没有关注任何人",
                emptyDescription = "关注的人会出现在这里",
                onRetry = onRetry,
                rows = state.myFollowing,
                key = { it.id },
            ) { user -> UserBriefRow(user, onClick = { onOpenUser(user.userName) }) }
        }

        if (rowsCount > 0) {
            item(key = "my-section-footer") {
                SectionListFooter(
                    loadingMore = state.myLoadingMore,
                    hasMore = state.myHasMore(section),
                )
            }
        } else {
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
