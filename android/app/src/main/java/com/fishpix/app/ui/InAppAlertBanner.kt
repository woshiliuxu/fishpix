package com.fishpix.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.state.AlertKind
import com.fishpix.app.state.InAppAlert
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import kotlinx.coroutines.delay

/** 横幅自动收起的时长。够看清标题和两行正文，又不至于挡住正在看的内容。 */
private const val AUTO_DISMISS_MS = 3_500L

/**
 * 应用内提示横幅。
 *
 * 位置在顶栏玻璃带**下沿**，从那里滑下来一张玻璃卡片——不从屏幕最顶端盖住顶栏，
 * 因为顶栏本身已经是整条玻璃带，两层玻璃叠在一起会很脏。
 *
 * ⚠️ 必须由 `GlasmioBackdropHost` 的 `overlayContent` 调用。
 * 放进 `sampledContent` 会让采样层录到自己，真机上直接 SIGSEGV。
 */
@Composable
fun InAppAlertBanner(
    alert: InAppAlert?,
    topOffset: Dp,
    backdrop: LayerBackdrop,
    onClick: (InAppAlert) -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // `alert` 变 null 时还要播退出动画，所以内容单独留一份快照。
    var shown by remember { mutableStateOf<InAppAlert?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(alert?.id) {
        val incoming = alert
        if (incoming == null) {
            visible = false
            return@LaunchedEffect
        }
        shown = incoming
        visible = true
        delay(AUTO_DISMISS_MS)
        visible = false
        // 交给中心清掉当前这条；它会在清之前比对 id，避免误关后到的新提示。
        onDismiss(incoming.id)
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(animationSpec = tween(260)) { -it } + fadeIn(tween(200)),
        exit = slideOutVertically(animationSpec = tween(220)) { -it } + fadeOut(tween(160)),
        modifier = modifier.padding(top = topOffset, start = 12.dp, end = 12.dp),
    ) {
        val data = shown
        if (data != null) {
            GlassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onClick(data) },
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        SfIcon(
                            systemName = data.kind.symbolName(),
                            contentDescription = null,
                            size = 18.dp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GlasmioTheme.colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (data.body.isNotBlank()) {
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = data.body,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 13.sp,
                                color = GlasmioTheme.colors.secondaryContent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 图标名走 `SfIcon(String)` 字符串重载，不必进 `SfSymbol` 枚举。
 *
 * `at` 与 `envelope` 不在原先的符号清单里，已写进 `gradle.properties` 的
 * `glasmio.sfcompose.keep`；其余都复用已有符号，避免把 assets 撑大。
 */
private fun AlertKind.symbolName(): String = when (this) {
    AlertKind.Mention -> "at"
    AlertKind.Reply -> "arrowshape.turn.up.left"
    AlertKind.Comment -> "bubble.left"
    AlertKind.Point -> "gift.fill"
    AlertKind.Follow -> "person.crop.circle"
    AlertKind.System -> "bell"
    AlertKind.Message -> "envelope"
}

/**
 * 版本提示：页内居中玻璃卡片，**不是**系统 Dialog / BottomSheet。
 *
 * 李跳跳靠无障碍扫文案：默认关键字含「跳过」；社区规则里大量
 * `id=发现新版本` → 点「稍后 / 取消 / 下次再说」。所以这里刻意避开这些词，
 * 也不走独立弹窗窗口，降低被当成广告关掉的概率。
 *
 * 外层必须 `fillMaxSize` 再 `Center`：以前只 `fillMaxWidth`，在 overlay 里
 * 默认贴顶，看起来像「更新条」而不是居中卡片。
 */
@Composable
fun UpdateAvailableCard(
    versionLabel: String,
    releaseNotes: String,
    backdrop: LayerBackdrop,
    downloading: Boolean,
    downloadProgress: Int,
    downloadFailed: Boolean,
    needInstallPermission: Boolean,
    statusHint: String?,
    onDownload: () -> Unit,
    onOpenGithub: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** @deprecated 居中后不再使用；保留参数避免调用方一次性改崩。 */
    bottomOffset: Dp = 0.dp,
) {
    val notes = remember(releaseNotes) { formatUpdateReleaseNotes(releaseNotes) }
    val bodyText = when {
        downloading -> "正在下载安装包… $downloadProgress%"
        needInstallPermission -> "请先允许安装未知应用，然后再点一次安装。"
        downloadFailed -> statusHint?.ifBlank { null }
            ?: "下载失败，可改从 GitHub 发布页获取。"
        notes.isNotBlank() -> notes
        else -> "可直接下载；进度在状态栏，下完后点通知安装。"
    }
    val notesScrollable = !downloading && !needInstallPermission && !downloadFailed && notes.isNotBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // 遮罩只负责压暗，点空白处关掉卡片（下载已改后台，不挡操作）。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(onClick = onDismiss),
        )
        GlassSurface(
            backdrop = backdrop,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(22.dp))
                // 吃掉卡片上的点击，避免穿透到后面的遮罩把弹层关掉。
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "FishPiX $versionLabel 已就绪",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlasmioTheme.colors.content,
                )
                Spacer(Modifier.size(10.dp))
                if (notesScrollable) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = GlasmioTheme.colors.secondaryContent,
                        )
                    }
                } else {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = GlasmioTheme.colors.secondaryContent,
                    )
                }
                Spacer(Modifier.size(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "继续摸鱼",
                        fontSize = 14.sp,
                        color = GlasmioTheme.colors.secondaryContent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    when {
                        needInstallPermission -> {
                            Text(
                                text = "打开设置",
                                fontSize = 14.sp,
                                color = GlasmioTheme.colors.secondaryContent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenInstallPermission)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "继续安装",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = GlasmioTheme.colors.content,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onRetryInstall)
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                        downloadFailed -> {
                            Text(
                                text = "去 GitHub",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = GlasmioTheme.colors.content,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenGithub)
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                        else -> {
                            Text(
                                text = if (downloading) "下载中 $downloadProgress%" else "立即下载",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = GlasmioTheme.colors.content,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(enabled = !downloading, onClick = onDownload)
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 去掉 Release 标题行，保留条目；方便卡片里直接读。 */
private fun formatUpdateReleaseNotes(raw: String): String {
    val cleaned = raw
        .replace(Regex("""^#+\s*本版更新\s*\r?\n*""", RegexOption.MULTILINE), "")
        .replace(Regex("""^#+\s*.+\r?\n*""", RegexOption.MULTILINE), "")
        .trim()
    return cleaned
}
