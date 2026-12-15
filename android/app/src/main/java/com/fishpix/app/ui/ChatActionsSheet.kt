package com.fishpix.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioIconButton

/**
 * 输入框右侧「+」展开的功能面板。
 *
 * **不是弹窗**：它内嵌在输入栏下方（见 `FishPiApp` 底部那一列），所以展开时输入栏被顶上去，
 * 和弹出输入法的效果一致。`GlasmioBottomSheet` 做不到这件事——它是独立的 Dialog 窗口，
 * 永远盖在主窗口之上，只能挡住输入栏，无法把它推上去。
 *
 * 所以这里也没有标题、没有关闭按钮：标题只会给人「这是一个独立页面」的错觉，
 * 关闭按钮是多余的——点输入框就回到打字状态，面板自己收起来。
 *
 * 只放**真的能用**的入口。音乐卡片 / 天气卡片 / 思过崖 / 在线用户已移除：
 * 前三个还没接入或本就不做（路线图 P2），在线用户在左上角「聊天室 (N)」胶囊上有入口。
 */
@Composable
fun ChatActionsPanel(
    backdrop: io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop,
    onPickImages: () -> Unit,
    onTakePhoto: () -> Unit,
    onEditTopic: () -> Unit,
    /** P0-3 发红包（真入口）。私信是底部 tab、清风明月在聊天室顶栏，这里只剩红包。 */
    onSendRedPacket: () -> Unit = {},
    /** 管理输入框口令候选（鸽 行行好吧 这类）。 */
    onManagePhrases: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        backdrop = backdrop,
        shape = RoundedCornerShape(22.dp),
    ) {
        // 内容从顶部开始排：后面还会继续加功能（红包详情、聊天设置、思过崖…），
        // 居中会让每加一项整块往下挪，顶部对齐才是稳定的。
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionTile("图片", "photo", Modifier.weight(1f), onClick = onPickImages)
                ActionTile("拍照", "camera", Modifier.weight(1f), onClick = onTakePhoto)
                ActionTile("发红包", "gift", Modifier.weight(1f), onClick = onSendRedPacket)
                ActionTile("修改话题", "text.bubble", Modifier.weight(1f), onClick = onEditTopic)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionTile("候选词", "list.bullet", Modifier.weight(1f), onClick = onManagePhrases)
                Spacer(Modifier.weight(3f))
            }
        }
    }
}

@Composable
private fun ActionTile(
    label: String,
    icon: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = modifier
            // 正方形：一排四个时宽度就是 (屏宽-边距)/4，正方形把这格撑满，
            // 面板高度和键盘对齐后不会显得空。
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.systemGray5.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SfIcon(
            systemName = icon,
            contentDescription = null,
            size = 24.dp,
            tint = colors.content,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.5.sp,
            color = colors.content,
        )
    }
}

/**
 * 修改聊天室话题：单行输入 + 提交。
 *
 * 接口是 `PUT /chat/topic`，每次**成功**修改扣 16 积分，所以这里不放自动重试，
 * 提交期间按钮置灰，失败原因直接显示在输入框下面。
 */
@Composable
fun TopicEditSheet(
    current: String,
    saving: Boolean,
    error: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    // 只在进入弹窗时取一次当前话题：弹窗开着期间外部刷新不能把用户正在改的草稿冲掉。
    var draft by remember { mutableStateOf(current) }
    val tooLong = draft.length > 64
    fun submit() {
        if (saving) return
        onSubmit(draft.trim())
    }

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "修改话题",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // sheet 自带「修改话题」标题，这里只放说明，不再重复写一遍标题。
            Text(
                text = "设定聊天室顶部的话题，每次成功修改消耗 16 积分。",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                color = colors.secondaryContent,
            )
            Spacer(Modifier.height(14.dp))
            // 弹窗里不用 GlasmioTextField——它是列表行风格（底下一条分隔线、无底色），
            // 在 sheet 背景上融成一片「只剩一根线」。用 PlainTextField + 圆角填充底。
            PlainTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "今天摸什么鱼？",
                singleLine = true,
                autoFocus = true,
                // 等 sheet 展开动画落稳再要焦点弹键盘，否则和展开动画互相触发重测量，整张弹窗会跳。
                autoFocusDelayMs = 380L,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailing = {
                    Text(
                        text = "${draft.length}/64",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = if (tooLong) MaterialTheme.colorScheme.error else colors.tertiaryContent,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.systemGray5)
                    // 内边距必须在 background 之后：背景铺满整块，文字才不贴边。
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
            // 固定预留一行错误提示位：出现/消失不改变弹窗高度，避免 fitContent 二次测量导致按钮整体跳动。
            val hint = error ?: if (tooLong) "话题最多 64 个字符" else null
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth().height(18.dp)) {
                if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 次级胶囊：与 PlainPillButton 同高（padding 一致），灰色底、不抢视觉。
                Text(
                    text = "取消",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 14.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.systemGray5)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
                Spacer(Modifier.size(8.dp))
                PlainPillButton(
                    text = if (saving) "提交中…" else "保存",
                    onClick = ::submit,
                    enabled = !saving && draft.isNotBlank() && !tooLong,
                )
            }
        }
    }
}

/**
 * 管理输入框口令候选：本地增删，打字时按前缀联想。
 */
@Composable
fun ChatPhraseManagerSheet(
    phrases: List<String>,
    onAdd: (String) -> String?,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val fail = onAdd(draft)
        if (fail != null) {
            error = fail
            return
        }
        draft = ""
        error = null
    }

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "候选词",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = "输入时按前缀联想，点选整段填入。例如保存「鸽 行行好吧」后，打「鸽」就会出现。",
                fontSize = 12.sp,
                color = colors.secondaryContent,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlainTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        if (error != null) error = null
                    },
                    placeholder = "新候选词",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
                Text(
                    text = "添加",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.content,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.systemGray5)
                        .clickable(onClick = ::submit)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error.orEmpty(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (phrases.isEmpty()) {
                Text(
                    text = "还没有候选词，先加一条吧。",
                    fontSize = 13.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(phrases, key = { it }) { phrase ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.systemGray5.copy(alpha = 0.55f))
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = phrase,
                                fontSize = 14.sp,
                                color = colors.content,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                            )
                            GlasmioIconButton(
                                onClick = { onRemove(phrase) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                SfIcon(
                                    systemName = "trash",
                                    contentDescription = "删除",
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
