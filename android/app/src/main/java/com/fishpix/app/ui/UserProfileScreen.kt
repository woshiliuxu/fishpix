package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fishpix.app.data.ArticleSummary
import com.fishpix.app.data.BagItem
import com.fishpix.app.data.Breezemoon
import com.fishpix.app.data.ColumnSummary
import com.fishpix.app.data.Draft
import com.fishpix.app.data.EmojiShortcodes
import com.fishpix.app.data.MeProfile
import com.fishpix.app.data.Medal
import com.fishpix.app.data.PointRecord
import com.fishpix.app.data.TagBrief
import com.fishpix.app.data.UserBrief
import com.fishpix.app.data.UserComment
import com.fishpix.app.state.MineSection
import com.fishpix.app.state.MyContentUiState
import com.fishpix.app.state.UserProfileUiState
import com.fishpix.app.state.UserSection
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 通用用户个人页 —— 点别人的头像 / 昵称进来看到的那一页。
 *
 * 数据全部来自公开接口，按对方的隐私设置开放：
 *  - `GET /users/{userName}`：头像、昵称、编号、角色、简介、城市、积分、累计在线、cardBg、在线状态
 *  - `GET /users/{userName}/medals`：公开展示的勋章
 *  - `GET /users/{userName}/articles|breezemoons|comments|followers|following/users`：五个分区
 *
 * 分区列表按需加载：切到哪个 tab 才请求哪个。
 */
@Composable
fun UserProfileScreen(
    state: UserProfileUiState,
    contentPadding: PaddingValues,
    onSectionSelected: (UserSection) -> Unit,
    onOpenArticle: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    /**
     * 他人主页是否预留右下角操作区高度。
     * 关注 / 发消息按钮在玻璃层用 GlasmioButton 画，这里只让列表别被挡住。
     */
    reserveSocialActions: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val profile = state.profile
    if (profile == null) {
        when {
            state.loadingProfile -> LoadingPanel(
                message = "正在读取用户资料…",
                modifier = modifier.fillMaxSize(),
            )
            state.profileError != null -> ErrorPanel(
                message = state.profileError.orEmpty(),
                onAction = onRetry,
                modifier = modifier.fillMaxSize(),
            )
            else -> EmptyPanel(
                title = "找不到这个用户",
                description = "对方可能已注销，或资料不公开",
                modifier = modifier.fillMaxSize(),
                systemName = "person.crop.circle.badge.questionmark",
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val sectionCount = when (state.section) {
        UserSection.Articles -> state.articles.size
        UserSection.Breezemoons -> state.breezemoons.size
        UserSection.Comments -> state.comments.size
        UserSection.Followers -> state.followers.size
        UserSection.Following -> state.following.size
    }
    val nearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearBottom, state.section, state.loadingMore, state.sectionHasMore, sectionCount) {
        if (nearBottom && state.sectionHasMore && !state.loadingMore &&
            !state.loadingSection && sectionCount > 0
        ) {
            onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + if (reserveSocialActions) 120.dp else 0.dp,
        ),
    ) {
        item { UserHero(profile) }
        item { UserStats(profile, state.medals) }
        if (state.medals.isNotEmpty()) {
            item { UserMedals(state.medals, profile.userName) }
        }
        item {
            PlainSegmentedControl(
                items = UserSection.entries.map { it to it.label },
                selected = state.section,
                onSelected = onSectionSelected,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        when (state.section) {
            UserSection.Articles -> sectionItems(
                loading = state.loadingSection,
                error = state.sectionError,
                emptyTitle = "还没有公开的文章",
                emptyDescription = "对方发表的文章会出现在这里",
                onRetry = onRetry,
                rows = state.articles,
                key = { it.id },
            ) { article ->
                CompactArticleRow(article, onClick = { onOpenArticle(article.id) })
            }
            UserSection.Breezemoons -> sectionItems(
                loading = state.loadingSection,
                error = state.sectionError,
                emptyTitle = "还没有清风明月",
                emptyDescription = "对方的清风明月会出现在这里",
                onRetry = onRetry,
                rows = state.breezemoons,
                key = { it.id },
            ) { moon -> BreezemoonRow(moon, onOpenUser = onOpenUser) }
            UserSection.Comments -> sectionItems(
                loading = state.loadingSection,
                error = state.sectionError,
                emptyTitle = "还没有公开的评论",
                emptyDescription = "对方署名的评论会出现在这里",
                onRetry = onRetry,
                rows = state.comments,
                key = { it.id },
            ) { comment ->
                CommentRow(comment, onOpenArticle = { onOpenArticle(comment.articleId) })
            }
            UserSection.Followers -> sectionItems(
                loading = state.loadingSection,
                error = state.sectionError,
                emptyTitle = "还没有粉丝",
                emptyDescription = "关注他的人会出现在这里",
                onRetry = onRetry,
                rows = state.followers,
                key = { it.id },
            ) { user -> UserBriefRow(user, onClick = { onOpenUser(user.userName) }) }
            UserSection.Following -> sectionItems(
                loading = state.loadingSection,
                error = state.sectionError,
                emptyTitle = "还没有关注任何人",
                emptyDescription = "他关注的人会出现在这里",
                onRetry = onRetry,
                rows = state.following,
                key = { it.id },
            ) { user -> UserBriefRow(user, onClick = { onOpenUser(user.userName) }) }
        }

        if (sectionCount > 0) {
            item(key = "section-footer") {
                SectionListFooter(loadingMore = state.loadingMore, hasMore = state.sectionHasMore)
            }
        } else {
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
internal fun SectionListFooter(
    loadingMore: Boolean,
    hasMore: Boolean,
) {
    val colors = GlasmioTheme.colors
    when {
        loadingMore -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
        !hasMore -> ListEndHint()
        else -> Spacer(Modifier.height(24.dp))
    }
}

/**
 * 分区列表的统一外壳：加载 / 出错 / 空态 / 列表四选一。
 * 写在 LazyListScope 里，所以加载态和空态也是列表项（能跟着上面一起滚）。
 */
internal fun <T> androidx.compose.foundation.lazy.LazyListScope.sectionItems(
    loading: Boolean,
    error: String?,
    emptyTitle: String,
    emptyDescription: String,
    onRetry: () -> Unit,
    rows: List<T>,
    key: (T) -> Any,
    row: @Composable (T) -> Unit,
) {
    when {
        loading && rows.isEmpty() -> item {
            LoadingPanel(message = "正在读取…")
        }
        error != null && rows.isEmpty() -> item {
            ErrorPanel(message = error, onAction = onRetry)
        }
        rows.isEmpty() -> item {
            EmptyPanel(title = emptyTitle, description = emptyDescription)
        }
        else -> items(rows, key = key) { row(it) }
    }
}

/** 封面 + 头像压边 + 昵称/在线 + 用户名编号 + 角色 + 简介 + 城市/在线时长/个人网址。 */
@Composable
private fun UserHero(profile: MeProfile) {
    val colors = GlasmioTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(colors.elevatedBackground),
    ) {
        if (profile.cardBg.isNotBlank()) {
            AsyncImage(
                model = profile.cardBg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(colors.systemGray5),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(colors.systemGray5),
            )
        }

        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Avatar(
                url = profile.userAvatarUrl,
                name = profile.displayName,
                size = 76.dp,
                modifier = Modifier
                    .offset(y = (-38).dp)
                    .clip(CircleShape)
                    .background(colors.elevatedBackground)
                    .padding(4.dp),
            )
            Spacer(Modifier.height((-30).dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = colors.content,
                )
                Spacer(Modifier.width(8.dp))
                // 在线状态：公开资料接口的 userOnlineFlag
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (profile.online) Color(0xFF34C759) else colors.tertiaryContent
                        ),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (profile.online) "在线" else "离线",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                )
            }

            Text(
                text = listOf(
                    "@${profile.userName}".takeIf { profile.userName.isNotBlank() },
                    "No.${profile.userNo}".takeIf { profile.userNo.isNotBlank() },
                ).filterNotNull().joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                fontSize = 13.5.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(top = 2.dp),
            )

            if (profile.userRole.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 9.dp),
                ) {
                    Badge(text = profile.userRole)
                }
            }

            if (profile.userIntro.isNotBlank()) {
                Text(
                    text = profile.userIntro,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(top = 11.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
            ) {
                if (profile.userCity.isNotBlank()) {
                    HeroMeta("location", profile.userCity)
                }
                HeroMeta("clock", "累计在线 ${formatOnlineMinutes(profile.onlineMinute)}")
                if (profile.userUrl.isNotBlank()) {
                    HeroMeta("link", profile.userUrl)
                }
            }
        }
    }
}

@Composable
private fun HeroMeta(systemName: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SfIcon(
            systemName = systemName,
            contentDescription = null,
            size = 13.dp,
            tint = GlasmioTheme.colors.tertiaryContent,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.5.sp,
            color = GlasmioTheme.colors.tertiaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UserStats(profile: MeProfile, medals: List<Medal>) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.elevatedBackground)
            .padding(vertical = 15.dp),
    ) {
        UserStatCell(formatCount(profile.userPoint), "积分", Modifier.weight(1f))
        UserStatCell(formatOnlineMinutes(profile.onlineMinute), "累计在线", Modifier.weight(1f))
        UserStatCell("${medals.size}", "勋章", Modifier.weight(1f))
    }
}

@Composable
private fun UserStatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = GlasmioTheme.colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = GlasmioTheme.colors.tertiaryContent,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun UserMedals(medals: List<Medal>, userName: String) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "勋章",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.5.sp,
            color = colors.tertiaryContent,
        )
        Spacer(Modifier.height(9.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            medals.forEach { medal ->
                MedalImage(medal = medal, userName = userName, height = 30.dp)
            }
        }
    }
}

// ───────────────────────────── 列表行 ─────────────────────────────

/** 个人页里的文章行：比首页信息流紧凑，不带置顶徽标和标签。 */
@Composable
internal fun CompactArticleRow(article: ArticleSummary, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .clickable(enabled = article.available, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Text(
            text = if (article.available) {
                com.fishpix.app.data.EmojiShortcodes.displayTitle(
                    article.title.ifBlank { "无标题文章" },
                )
            } else {
                "内容已删除或无权查看"
            },
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (article.available) colors.content else colors.tertiaryContent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (article.available && article.preview.isNotBlank()) {
            Text(
                text = article.preview,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.secondaryContent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(
                text = formatRelativeTime(article.createdAt),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
            )
            Spacer(Modifier.weight(1f))
            SfIcon(
                systemName = "eye",
                contentDescription = null,
                size = 13.dp,
                tint = colors.tertiaryContent,
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = formatCount(article.viewCount),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
            )
            Spacer(Modifier.width(12.dp))
            SfIcon(
                systemName = "bubble.left",
                contentDescription = null,
                size = 13.dp,
                tint = colors.tertiaryContent,
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = formatCount(article.commentCount),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
            )
        }
    }
}

/**
 * 清风明月一行：头像 + 昵称 + 时间/城市 + 正文。
 * 对齐 UniApp `breezemoon.vue`，不能只剩一句话。
 */
@Composable
internal fun BreezemoonRow(
    moon: Breezemoon,
    onOpenUser: ((String) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val markdown = remember(moon.id, moon.content) {
        renderChatMarkdown(moon.content)
    }
    val name = moon.authorName.ifBlank { moon.authorUserName }.ifBlank { "摸鱼友" }
    val openProfile = {
        val key = moon.authorUserName.ifBlank { moon.authorName }
        if (key.isNotBlank()) onOpenUser?.invoke(key)
    }
    var imageViewer by remember(moon.id) { mutableStateOf<ImageViewerRequest?>(null) }
    val imageUrls = remember(markdown) { markdownImageUrls(markdown) }
    Box(modifier = Modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = onOpenUser != null &&
                        (moon.authorUserName.isNotBlank() || moon.authorName.isNotBlank()),
                    onClick = openProfile,
                ),
        ) {
            Avatar(
                url = moon.authorAvatarUrl,
                name = name,
                size = 40.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    moon.createdAt.takeIf { it > 0 }?.let { formatRelativeTime(it) },
                    moon.city.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.sp,
                        color = colors.tertiaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (markdown.isBlank()) {
            Text(
                text = "（空）",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.tertiaryContent,
            )
        } else {
            MiniMarkdown(
                text = markdown,
                bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = colors.content,
                ),
                color = colors.content,
                modifier = Modifier.fillMaxWidth(),
                blockSpacing = 8.dp,
                headingScale = 1.15f,
                showImages = true,
                imageMinSize = 36.dp,
                imageMaxWidth = 240.dp,
                imageMaxHeight = 260.dp,
                onImageClick = { url ->
                    val abs = absoluteUrl(url)
                    val gallery = imageUrls
                    val urls = gallery.ifEmpty { listOf(abs) }
                    val index = urls.indexOf(abs).let { if (it >= 0) it else 0 }
                    imageViewer = ImageViewerRequest(urls, index)
                },
                onOpenLink = onOpenLink,
            )
        }
    }
    imageViewer?.let { request ->
        FishPiImageViewer(request = request, onDismiss = { imageViewer = null })
    }
    }
}

/** 评论：可读正文预览 + 右侧固定所属文章，点一下进那篇文章。 */
@Composable
internal fun CommentRow(comment: UserComment, onOpenArticle: () -> Unit) {
    val colors = GlasmioTheme.colors
    val preview = remember(comment.id, comment.content, comment.contentHtml, comment.contentVisible) {
        if (!comment.contentVisible) {
            "这条评论不公开"
        } else {
            formatCommentListPreview(comment.content, comment.contentHtml).ifBlank { "（空）" }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .clickable(enabled = comment.articleId.isNotBlank(), onClick = onOpenArticle)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Text(
            text = preview,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            color = if (comment.contentVisible) colors.content else colors.tertiaryContent,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                if (comment.type == 1) {
                    Badge(text = "段评")
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = formatRelativeTime(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (comment.articleTitle.isNotBlank()) {
                Text(
                    text = EmojiShortcodes.displayTitle(comment.articleTitle),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(148.dp),
                )
            }
        }
    }
}

@Composable
internal fun UserBriefRow(user: UserBrief, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .clickable(enabled = user.userName.isNotBlank(), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Avatar(url = user.avatarUrl, name = user.displayName, size = 40.dp)
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "@${user.userName}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SfIcon(
            systemName = "chevron.right",
            contentDescription = null,
            size = 13.dp,
            tint = colors.tertiaryContent,
        )
    }
}

// ───────────────────────────── 我的内容 ─────────────────────────────

/** 「我的内容」八个入口的真实列表页。 */
@Composable
fun MyContentScreen(
    state: MyContentUiState,
    contentPadding: PaddingValues,
    onOpenArticle: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpenDraft: (Draft) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val section = state.section ?: return
    val listState = rememberLazyListState()
    val itemCount = when (section) {
        MineSection.Collections, MineSection.Subscriptions -> state.articles.size
        MineSection.Drafts -> state.drafts.size
        MineSection.Columns -> state.columns.size
        MineSection.Follows -> state.users.size
        MineSection.FollowTags -> state.tags.size
        MineSection.Bag -> state.bag.size
        MineSection.Points -> state.points.size
    }
    val nearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 3
        }
    }
    // 滑到底部自动翻页，不再让用户点「加载更多」；失败后停住，由页脚的重试按钮手动再拉，避免死循环。
    LaunchedEffect(nearBottom, state.section, state.loadingMore, state.hasMore, state.loadingMoreError, itemCount) {
        if (nearBottom && state.hasMore && !state.loadingMore && !state.loading &&
            state.loadingMoreError == null && itemCount > 0
        ) {
            onLoadMore()
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Text(
                text = "共 ${state.total} 项",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                color = GlasmioTheme.colors.tertiaryContent,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
        when {
            state.loading -> item { LoadingPanel(message = "正在读取${section.title}…") }
            state.error != null -> item {
                ErrorPanel(message = state.error.orEmpty(), onAction = onRetry)
            }
            else -> when (section) {
                MineSection.Collections, MineSection.Subscriptions -> {
                    if (state.articles.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有${section.title}",
                                description = "去文章页逛逛吧",
                            )
                        }
                    } else {
                        items(state.articles, key = { it.id }) { article ->
                            CompactArticleRow(article, onClick = { onOpenArticle(article.id) })
                        }
                    }
                }
                MineSection.Drafts -> {
                    if (state.drafts.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有草稿",
                                description = "发帖时保存的草稿会出现在这里",
                            )
                        }
                    } else {
                        items(state.drafts, key = { it.id }) { draft ->
                            DraftRow(draft, onClick = { onOpenDraft(draft) })
                        }
                    }
                }
                MineSection.Columns -> {
                    if (state.columns.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有专栏",
                                description = "创建的专栏会出现在这里",
                            )
                        }
                    } else {
                        items(state.columns, key = { it.id }) { column -> ColumnRow(column) }
                    }
                }
                MineSection.Follows -> {
                    if (state.users.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有关注任何人",
                                description = "在别人的个人页点关注",
                            )
                        }
                    } else {
                        items(state.users, key = { it.id }) { user ->
                            UserBriefRow(user, onClick = { onOpenUser(user.userName) })
                        }
                    }
                }
                MineSection.FollowTags -> {
                    if (state.tags.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有关注标签",
                                description = "在标签页点关注",
                            )
                        }
                    } else {
                        items(state.tags, key = { it.id }) { tag -> TagRow(tag) }
                    }
                }
                MineSection.Bag -> {
                    if (state.bag.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "背包是空的",
                                description = "获得的道具会出现在这里",
                            )
                        }
                    } else {
                        items(state.bag, key = { it.code }) { item -> BagRow(item) }
                    }
                }
                MineSection.Points -> {
                    if (state.points.isEmpty()) {
                        item {
                            EmptyPanel(
                                title = "还没有积分流水",
                                description = "积分变动会记录在这里",
                            )
                        }
                    } else {
                        items(state.points, key = { "${it.time}-${it.type}-${it.amount}" }) { record ->
                            PointRow(record)
                        }
                    }
                }
            }
        }
        // 分页页脚：积分流水等记录每页 20 条，没到底就不停。
        if (!state.loading && state.error == null && section != MineSection.Bag) {
            item(key = "my-content-more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        state.loadingMore -> Text(
                            text = "正在加载更多…",
                            fontSize = 13.sp,
                            color = GlasmioTheme.colors.tertiaryContent,
                        )
                        state.loadingMoreError != null -> Text(
                            text = "加载失败，点此重试",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable(onClick = onLoadMore),
                        )
                        state.hasMore -> Unit
                        state.total > 0 -> Text(
                            text = "已加载全部 ${state.total} 项",
                            fontSize = 12.sp,
                            color = GlasmioTheme.colors.tertiaryContent,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DraftRow(draft: Draft, onClick: () -> Unit = {}) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Text(
            text = draft.title.ifBlank { "无标题草稿" },
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (draft.summary.isNotBlank()) {
            Text(
                text = draft.summary,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.secondaryContent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        Text(
            text = buildString {
                append("更新于 ${formatRelativeTime(draft.updatedAt)}")
                if (draft.columnTitle.isNotBlank()) {
                    append(" · ${draft.columnTitle}")
                    if (draft.chapterNo > 0) append(" 第 ${draft.chapterNo} 章")
                }
            },
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = colors.tertiaryContent,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ColumnRow(column: ColumnSummary) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (column.coverUrl.isNotBlank()) {
            AsyncImage(
                model = column.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.systemGray5),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.systemGray5),
                contentAlignment = Alignment.Center,
            ) {
                SfIcon(
                    systemName = "rectangle.stack",
                    contentDescription = null,
                    size = 20.dp,
                    tint = colors.tertiaryContent,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = column.title.ifBlank { "未命名专栏" },
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${column.articleCount} 篇 · 更新于 ${formatRelativeTime(column.updatedAt)}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun TagRow(tag: TagBrief) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (tag.iconUrl.isNotBlank()) {
            AsyncImage(
                model = tag.iconUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.systemGray5),
            )
            Spacer(Modifier.width(11.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tag.title.ifBlank { "未命名标签" },
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatCount(tag.articleCount)} 篇文章 · ${formatCount(tag.followerCount)} 人关注",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/** 背包物品编码 → 中文名；接口只给 code，没列到的原样显示。 */
/**
 * 背包物品的显示名 + 说明。
 *
 * 接口只给 `code` / `count`，没有中文名。四个道具的名字来自各自的 `use` 接口说明；
 * `sysCheckinRemain` / `patchStart` 是系统状态而非道具，也一并翻译并注明，免得看着像坏数据。
 */
private fun bagItemInfo(code: String): Pair<String, String> = when (code) {
    "checkin1day" -> "单日免签卡" to "消耗后增加 1 天剩余免签天数"
    "checkin2days" -> "两日免签卡" to "消耗后增加 2 天剩余免签天数"
    "nameCard" -> "改名卡" to "可修改一次用户名"
    "patchCheckinCard" -> "补签卡" to "按自然日补签一天，能接回已有连续记录"
    "sysCheckinRemain" -> "剩余免签天数" to "系统记录的免签余额，不是道具"
    "patchStart" -> "补签起始日" to "系统记录的补签区间起点，不是道具"
    else -> code to ""
}

/** `patchStart` 的 count 是 yyyyMMdd 日期而不是数量，照数量显示会看着像坏数据。 */
private fun bagCountLabel(code: String, count: Int): String {
    if (code == "patchStart" && count >= 19000101) {
        val text = count.toString()
        return "${text.substring(0, 4)}-${text.substring(4, 6)}-${text.substring(6, 8)}"
    }
    return "×$count"
}

@Composable
private fun BagRow(item: BagItem) {
    val colors = GlasmioTheme.colors
    val (name, description) = bagItemInfo(item.code)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Text(
            text = bagCountLabel(item.code, item.count),
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.content,
        )
    }
}

@Composable
private fun PointRow(record: PointRecord) {
    val colors = GlasmioTheme.colors
    val positive = record.operation != "-"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.displayType.ifBlank { "积分变动" },
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "余额 ${record.balance} · ${formatRelativeTime(record.time)}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                color = colors.tertiaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Text(
            text = "${if (positive) "+" else "-"}${record.amount}",
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (positive) FishPiColors.GoodInk else FishPiColors.DangerInk,
        )
    }
}

/** 清洗 HTML + 把表情短码渲染成字符，交给 Markdown 组件。 */
private fun renderChatMarkdown(raw: String): String =
    com.fishpix.app.data.EmojiShortcodes.render(normalizeRichText(raw))
