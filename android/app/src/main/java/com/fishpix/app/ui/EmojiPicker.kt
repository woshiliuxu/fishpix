package com.fishpix.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fishpix.app.data.EmojiItem
import com.fishpix.app.data.EmojiShortcodes
import com.fishpix.app.state.EmojiUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonLayout
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import kotlinx.coroutines.launch

/**
 * 表情选择器。
 *
 * 两类表情走两条不同的链路：
 *  - **系统表情**：`GET /me/settings/emotion-options` 给的是**短码别名**（`smile` / `clock3` / `+1`…），
 *    面板上用 [EmojiShortcodes] 把别名画成表情，点一下往输入框追加 `:别名:`，由服务端解析。
 *  - **图片表情**：`GET /me/settings/emoji-groups` 拿分组，再逐组读 `/emojis`，
 *    点一下追加 `![名称](图片地址)`——聊天正文是 Markdown，服务端会渲染成图片。
 *
 * 「图片表情」对齐 UniApp：首格 `+` 从相册添加；长按出垃圾桶确认删除。
 *
 * **内嵌面板，不是弹窗**：和 [ChatActionsPanel] 一样，它坐在输入栏下方，展开时把输入栏顶起来，
 * 和输入法的行为一致。所以没有标题、没有关闭按钮——点输入框就回打字状态。
 */
@Composable
fun EmojiPickerPanel(
    state: EmojiUiState,
    backdrop: io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop,
    onPickText: (String) -> Unit,
    /** 图片表情：已经是线上地址，直接进附件条（和相册图片一样先缩略图、发送时拼进正文）。 */
    onPickImage: (name: String, url: String) -> Unit,
    onLoadGroup: (String) -> Unit,
    onRetry: () -> Unit,
    onAddFromUri: suspend (Uri) -> String,
    onDelete: suspend (EmojiItem) -> String,
    onFlash: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        backdrop = backdrop,
        shape = RoundedCornerShape(22.dp),
    ) {
        EmojiPagerContent(
            state = state,
            onPickText = onPickText,
            onPickImage = onPickImage,
            onLoadGroup = onLoadGroup,
            onRetry = onRetry,
            onAddFromUri = onAddFromUri,
            onDelete = onDelete,
            onFlash = onFlash,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** 私信输入栏用的表情面板。主壳输入栏在玻璃层里用 [EmojiPickerPanel]；直接铺两个分页。 */
@Composable
fun EmojiPickerBody(
    state: EmojiUiState,
    onPickText: (String) -> Unit,
    onPickImage: (name: String, url: String) -> Unit,
    onLoadGroup: (String) -> Unit,
    onRetry: () -> Unit,
    onAddFromUri: suspend (Uri) -> String,
    onDelete: suspend (EmojiItem) -> String,
    onFlash: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    EmojiPagerContent(
        state = state,
        onPickText = onPickText,
        onPickImage = onPickImage,
        onLoadGroup = onLoadGroup,
        onRetry = onRetry,
        onAddFromUri = onAddFromUri,
        onDelete = onDelete,
        onFlash = onFlash,
        modifier = modifier,
    )
}

/**
 * 两页左右滑：系统表情 / 图片表情。顶部图标只是指示 + 点击切换，滑动时分页与图标双向同步。
 */
@Composable
private fun EmojiPagerContent(
    state: EmojiUiState,
    onPickText: (String) -> Unit,
    onPickImage: (name: String, url: String) -> Unit,
    onLoadGroup: (String) -> Unit,
    onRetry: () -> Unit,
    onAddFromUri: suspend (Uri) -> String,
    onDelete: suspend (EmojiItem) -> String,
    onFlash: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = EmojiTab.System.ordinal) { EmojiTab.entries.size }

    // 图片表情要逐组拉；系统表情在 load() 里已经一起拿回来了。
    LaunchedEffect(state.myGroups) {
        state.myGroups.forEach { group ->
            if (state.itemsByGroup[group.id] == null) onLoadGroup(group.id)
        }
    }

    Column(modifier = modifier) {
        EmojiTabRow(
            selected = pagerState.currentPage,
            onSelected = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            key = { it },
        ) { page ->
            when (EmojiTab.entries.getOrNull(page)) {
                EmojiTab.System -> SystemEmojiGrid(
                    state = state,
                    onRetry = onRetry,
                    onPick = { alias -> onPickText(":$alias:") },
                    modifier = Modifier.fillMaxSize(),
                )
                EmojiTab.Mine -> MyEmojiGrid(
                    state = state,
                    onRetry = onRetry,
                    // 不要再往输入框插 `![](url)`：输入框是纯文本，只会显示那串 Markdown 源码。
                    onPick = { item -> onPickImage(item.name, item.url) },
                    onAddFromUri = onAddFromUri,
                    onDelete = onDelete,
                    onFlash = onFlash,
                    modifier = Modifier.fillMaxSize(),
                )
                null -> Unit
            }
        }
    }
}

private enum class EmojiTab(val symbol: String, val activeSymbol: String, val label: String) {
    System("face.smiling", "face.smiling", "系统表情"),
    Mine("heart", "heart.fill", "用户表情"),
}

/** 两个图标 tab。除了这一行，面板里不再有任何头部；点击切换，滑动分页时高亮自动跟随。 */
@Composable
private fun EmojiTabRow(selected: Int, onSelected: (Int) -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EmojiTab.entries.forEach { entry ->
            val active = entry.ordinal == selected
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (active) FishPiColors.AccentSoft else colors.systemGray5.copy(alpha = 0.6f)
                    )
                    .clickable { onSelected(entry.ordinal) },
                contentAlignment = Alignment.Center,
            ) {
                SfIcon(
                    systemName = if (active) entry.activeSymbol else entry.symbol,
                    contentDescription = entry.label,
                    size = 20.dp,
                    tint = if (active) colors.content else colors.secondaryContent,
                )
            }
        }
    }
}

/** 系统表情：所有组拍平，不画「第 N 组」标题。 */
@Composable
private fun SystemEmojiGrid(
    state: EmojiUiState,
    onRetry: () -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val aliases = state.systemGroups.flatten()
    when {
        aliases.isNotEmpty() -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 52.dp),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(aliases, key = { "s-$it" }) { alias ->
                val glyph = EmojiShortcodes.glyphOf(alias)
                val imageUrl = if (glyph == null) EmojiShortcodes.imageUrlOf(alias) else null
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(alias) },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        glyph != null -> Text(text = glyph, fontSize = 26.sp)
                        imageUrl != null -> AsyncImage(
                            model = imageUrl,
                            contentDescription = alias,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(32.dp),
                        )
                        else -> Text(
                            text = ":$alias:",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = colors.secondaryContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        state.loading -> LoadingPanel(message = "正在读取表情…")
        state.error != null -> ErrorPanel(
            message = state.error.orEmpty(),
            actionText = "重试",
            onAction = onRetry,
        )
        else -> EmptyPanel(
            title = "没有可用的系统表情",
            description = "服务端没有返回表情目录",
        )
    }
}

/**
 * 图片表情网格。对齐 UniApp：
 *  - 首格 `+` 从相册添加；
 *  - 长按某张出现垃圾桶，点垃圾桶二次确认后删除；
 *  - 列表最新在前。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MyEmojiGrid(
    state: EmojiUiState,
    onRetry: () -> Unit,
    onPick: (EmojiItem) -> Unit,
    onAddFromUri: suspend (Uri) -> String,
    onDelete: suspend (EmojiItem) -> String,
    onFlash: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<EmojiItem?>(null) }
    var deleteArmedId by remember { mutableStateOf<String?>(null) }

    val items = remember(state.myGroups, state.itemsByGroup) {
        val allGroup = state.myGroups.firstOrNull { it.type == 1 }
        val raw = if (allGroup != null) {
            state.itemsByGroup[allGroup.id].orEmpty()
        } else {
            state.myGroups
                .flatMap { group -> state.itemsByGroup[group.id].orEmpty() }
                .distinctBy { it.emojiId.ifBlank { it.url.ifBlank { it.id } } }
        }
        raw.asReversed()
    }
    val loading = state.loading || state.loadingGroupId != null
    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        onFlash("正在添加表情…")
        scope.launch {
            onFlash(
                runCatching { onAddFromUri(uri) }
                    .getOrElse { err -> err.message?.takeIf { it.isNotBlank() } ?: "添加表情失败" },
            )
        }
    }

    pendingDelete?.let { target ->
        GlasmioAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = "删除表情",
            message = "确定要删除这个表情吗？",
            visible = true,
            buttonLayout = GlasmioAlertButtonLayout.SideBySide,
            buttons = listOf(
                GlasmioAlertButtonSpec(
                    "取消",
                    {
                        pendingDelete = null
                        deleteArmedId = null
                    },
                    role = GlasmioAlertButtonRole.Cancel,
                ),
                GlasmioAlertButtonSpec(
                    "删除",
                    {
                        val item = target
                        pendingDelete = null
                        deleteArmedId = null
                        onFlash("正在删除…")
                        scope.launch {
                            onFlash(
                                runCatching { onDelete(item) }
                                    .getOrElse { err ->
                                        err.message?.takeIf { it.isNotBlank() } ?: "删除失败"
                                    },
                            )
                        }
                    },
                    role = GlasmioAlertButtonRole.Destructive,
                ),
            ),
        )
    }

    when {
        // 有图，或正在管（上传/删），或已加载完：始终画网格，空列表也留 `+`。
        items.isNotEmpty() || state.loaded || state.managing -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "add") {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5.copy(alpha = 0.7f))
                        .clickable(enabled = !state.managing) {
                            pickLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    SfIcon(
                        systemName = "plus.square",
                        contentDescription = "添加表情",
                        size = 28.dp,
                        tint = if (state.managing) colors.tertiaryContent else colors.secondaryContent,
                    )
                }
            }
            items(items, key = { it.id }) { item ->
                val armed = deleteArmedId == item.id
                Box(
                    modifier = Modifier.size(58.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = item.url,
                        contentDescription = item.name.ifBlank { null },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (armed) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                } else {
                                    colors.systemGray5.copy(alpha = 0.35f)
                                },
                            )
                            .combinedClickable(
                                onClick = {
                                    if (armed) {
                                        deleteArmedId = null
                                    } else {
                                        onPick(item)
                                    }
                                },
                                onLongClick = {
                                    if (!state.managing) deleteArmedId = item.id
                                },
                            ),
                    )
                    if (armed) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(22.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.error)
                                .clickable { pendingDelete = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            SfIcon(
                                systemName = "trash",
                                contentDescription = "删除",
                                size = 12.dp,
                                tint = androidx.compose.ui.graphics.Color.White,
                            )
                        }
                    }
                }
            }
        }
        loading -> LoadingPanel(message = "正在读取表情…", modifier = modifier)
        state.error != null -> ErrorPanel(
            message = state.error.orEmpty(),
            actionText = "重试",
            onAction = onRetry,
            modifier = modifier,
        )
        else -> EmptyPanel(
            title = "还没有图片表情",
            description = "点上方「图片表情」里的 + 即可添加",
            modifier = modifier,
        )
    }
}
