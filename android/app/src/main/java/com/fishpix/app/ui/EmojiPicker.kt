package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/**
 * 表情选择器。
 *
 * 两类表情走两条不同的链路：
 *  - **系统表情**：`GET /me/settings/emotion-options` 给的是**短码别名**（`smile` / `clock3` / `+1`…），
 *    面板上用 [EmojiShortcodes] 把别名画成表情，点一下往输入框追加 `:别名:`，由服务端解析。
 *  - **图片表情**：`GET /me/settings/emoji-groups` 拿分组，再逐组读 `/emojis`，
 *    点一下追加 `![名称](图片地址)`——聊天正文是 Markdown，服务端会渲染成图片。
 *
 * 两个 tab 都在，但**页内不再有分组**：服务端把系统表情拆成好几组、图片表情也有分组，
 * 每组一行标题（「第 1 组」「全部」）纯粹是噪音，占掉一行表情的位置。这里把所有组并成一张网格。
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
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableStateOf(EmojiTab.System) }

    // 图片表情要逐组拉；系统表情在 load() 里已经一起拿回来了。
    LaunchedEffect(state.myGroups) {
        state.myGroups.forEach { onLoadGroup(it.id) }
    }

    GlassSurface(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        backdrop = backdrop,
        shape = RoundedCornerShape(22.dp),
    ) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
            // 只剩这一行：系统表情 / 图片表情。再往下一行就是表情本身。
            EmojiTabRow(selected = tab, onSelected = { tab = it })
            when (tab) {
                EmojiTab.System -> SystemEmojiGrid(
                    state = state,
                    onRetry = onRetry,
                    onPick = { alias -> onPickText(":$alias:") },
                    modifier = Modifier.weight(1f),
                )
                EmojiTab.Mine -> MyEmojiGrid(
                    state = state,
                    onRetry = onRetry,
                    // 不要再往输入框插 `![](url)`：输入框是纯文本，只会显示那串 Markdown 源码。
                    onPick = { item -> onPickImage(item.name, item.url) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private enum class EmojiTab(val label: String) {
    System("系统表情"),
    Mine("图片表情"),
}

/**
 * 私信输入栏用的表情面板。主壳输入栏在玻璃层里用 [EmojiPickerPanel]；
 * 私信详情在内容层，没有玻璃 backdrop，所以这里只铺同样的两个 tab。
 */
@Composable
fun EmojiPickerBody(
    state: EmojiUiState,
    onPickText: (String) -> Unit,
    onPickImage: (name: String, url: String) -> Unit,
    onLoadGroup: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableStateOf(EmojiTab.System) }
    Column(modifier = modifier) {
        EmojiTabRow(selected = tab, onSelected = { tab = it })
        when (tab) {
            EmojiTab.System -> SystemEmojiGrid(
                state = state,
                onRetry = onRetry,
                onPick = { alias -> onPickText(":$alias:") },
                modifier = Modifier.weight(1f),
            )
            EmojiTab.Mine -> {
                LaunchedEffect(state.myGroups) {
                    state.myGroups.forEach { group ->
                        if (state.itemsByGroup[group.id] == null) onLoadGroup(group.id)
                    }
                }
                MyEmojiGrid(
                    state = state,
                    onRetry = onRetry,
                    onPick = { item -> onPickImage(item.name.ifBlank { "表情" }, item.url) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 两个 tab 的切换。除了这一行，面板里不再有任何头部。 */
@Composable
private fun EmojiTabRow(selected: EmojiTab, onSelected: (EmojiTab) -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EmojiTab.entries.forEach { entry ->
            val active = entry == selected
            Text(
                text = entry.label,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) colors.content else colors.secondaryContent,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (active) FishPiColors.AccentSoft else colors.systemGray5.copy(alpha = 0.6f)
                    )
                    .clickable { onSelected(entry) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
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

/** 图片表情：所有分组合并平铺，不列分组、不做「全部」。 */
@Composable
private fun MyEmojiGrid(
    state: EmojiUiState,
    onRetry: () -> Unit,
    onPick: (EmojiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = state.myGroups.flatMap { group -> state.itemsByGroup[group.id].orEmpty() }
    val loading = state.loading || state.loadingGroupId != null
    when {
        items.isNotEmpty() -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items, key = { it.id }) { item ->
                AsyncImage(
                    model = item.url,
                    contentDescription = item.name.ifBlank { null },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(item) },
                )
            }
        }
        loading -> LoadingPanel(message = "正在读取表情…")
        state.error != null -> ErrorPanel(
            message = state.error.orEmpty(),
            actionText = "重试",
            onAction = onRetry,
        )
        else -> EmptyPanel(
            title = "还没有图片表情",
            description = "在网页端添加图片表情后，这里会同步显示",
        )
    }
}
