package com.fishpix.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.widget.ImageView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.load
import coil.request.ImageRequest
import com.fishpix.app.FishPiApplication
import com.fishpix.app.data.FishpiApi
import com.fishpix.app.data.Medal
import com.fishpix.app.state.RefreshFeedback
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * 带刷新反馈的顶栏刷新按钮：点击后图标持续旋转、禁止重复触发；
 * 刷新结束由 RefreshFeedback 弹「已刷新 / 刷新失败：原因」轻提示。
 */
@Composable
fun RefreshIconButton(
    key: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val running by RefreshFeedback.running.collectAsState()
    val active = key in running
    GlasmioIconButton(
        onClick = { if (!active) onClick() },
        modifier = modifier,
    ) {
        if (active) {
            val transition = rememberInfiniteTransition(label = "refresh")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 760, easing = LinearEasing),
                ),
                label = "refresh_angle",
            )
            SfIcon(
                systemName = "arrow.clockwise",
                contentDescription = contentDescription,
                size = 18.dp,
                modifier = Modifier.rotate(angle),
            )
        } else {
            SfIcon(
                systemName = "arrow.clockwise",
                contentDescription = contentDescription,
                size = 18.dp,
            )
        }
    }
}

/**
 * 未读数量。宽高用同一个直径，单数字是正圆；两位数字只横向变宽。
 * 关掉字体内边距，否则字模上下空白不等，圆会被拉成竖椭圆。
 */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val label = count.coerceAtMost(99).toString()
    val diameter = 18.dp
    Box(
        modifier = modifier
            .height(diameter)
            .widthIn(min = diameter)
            .clip(CircleShape)
            .background(FishPiColors.DangerInk),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = if (label.length > 1) 5.dp else 0.dp),
            style = TextStyle(
                fontSize = 11.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/**
 * 圆形头像。底色用 GlassColors 的中性灰（systemGray5），
 * 不再用 M3 的 secondaryContainer（带紫调，和黑白灰主题打架）。
 */
@Composable
fun Avatar(
    url: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val colors = GlasmioTheme.colors
    val shape = CircleShape
    val background = colors.systemGray5
    val foreground = colors.secondaryContent
    if (url.isBlank()) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.firstOrNull()?.toString() ?: "?",
                style = MaterialTheme.typography.labelMedium,
                color = foreground,
            )
        }
    } else {
        // 头像交给真实 ImageView 承载，而不是 Compose 的 AsyncImage。
        //
        // 动态头像（GIF / 动态 WebP）是 AnimatedImageDrawable，它每帧 invalidate 走的是
        // AndroidComposeView，会把整个 Compose 窗口一起重绘（实测聊天室静止掉到 20fps、
        // 100% 帧超预算）。放进 ImageView 后它有自己的 RenderNode，每帧只重绘头像那一小块，
        // 其余内容一帧都不用画 —— 动图留着，帧率也回来了。
        AvatarImage(
            url = url,
            name = name,
            size = size,
            background = background,
            // 动态头像是这个客户端的一部分，任何档位都播：档位只管材质强度，
            // 不砍功能。弱机靠「流畅」档跳过玻璃采样来省下预算，而不是牺牲动图。
            animate = true,
            modifier = modifier,
        )
    }
}

@Composable
private fun AvatarImage(
    url: String,
    name: String,
    size: Dp,
    background: Color,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val loader = remember(context, animate) {
        if (animate) {
            context.imageLoader
        } else {
            (context.applicationContext as? FishPiApplication)?.stillImageLoader
                ?: context.imageLoader
        }
    }
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(background.toArgb())
            }
        },
        update = { view ->
            view.contentDescription = "$name 的头像"
            // 重组很频繁（滚动、状态更新），同一个 URL 不重复发请求。
            if (view.tag != url) {
                view.tag = url
                view.load(url, loader) { crossfade(true) }
            }
        },
        modifier = modifier
            .size(size)
            .clip(CircleShape),
    )
}

/**
 * 勋章 SVG + 长按介绍小窗。
 *
 * - [userName] 为空：走 `/me/medals/image`（含隐藏勋章，需登录）
 * - [userName] 有值：走公开 `/users/{userName}/medals/image`
 * - 没有 `medal.id` 时退回文字 Badge，避免空请求
 * - 长按弹一个轻量小窗（贴在勋章旁边），展示名称、类型、说明与有效期
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MedalImage(
    medal: Medal,
    modifier: Modifier = Modifier,
    userName: String? = null,
    height: Dp = 28.dp,
    size: String = "mini",
) {
    if (medal.id.isBlank()) {
        Badge(
            text = medal.name,
            tone = if (medal.displayed) BadgeTone.Accent else BadgeTone.Neutral,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val haptic = rememberFishPiHaptic()
    var showInfo by remember(medal.id) { mutableStateOf(false) }
    var anchor by remember(medal.id) { mutableStateOf<IntRect?>(null) }
    val url = remember(medal.id, userName, size) {
        if (userName.isNullOrBlank()) {
            FishpiApi.medalImageUrlMe(medal.id, size)
        } else {
            FishpiApi.medalImageUrlUser(userName, medal.id, size)
        }
    }
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = modifier
            .height(height)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    haptic(true)
                    showInfo = true
                },
            )
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInWindow()
                anchor = IntRect(
                    left = rect.left.roundToInt(),
                    top = rect.top.roundToInt(),
                    right = rect.right.roundToInt(),
                    bottom = rect.bottom.roundToInt(),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = request,
            contentDescription = medal.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .height(height)
                .widthIn(min = height, max = height * 3.6f),
        )
    }
    if (showInfo) {
        val rect = anchor
        if (rect != null) {
            MedalInfoPopup(
                medal = medal,
                anchor = rect,
                userName = userName,
                onDismiss = { showInfo = false },
            )
        }
    }
}

/** 勋章长按介绍：小窗贴近被按的勋章，不挡屏、不打断浏览。 */
@Composable
private fun MedalInfoPopup(
    medal: Medal,
    anchor: IntRect,
    userName: String?,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val density = LocalDensity.current
    val margin = with(density) { 10.dp.roundToPx() }
    val gap = with(density) { 8.dp.roundToPx() }
    val provider = remember(anchor, margin, gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val a = if (anchor.width > 0) anchor else anchorBounds
                var x = a.left + a.width / 2 - popupContentSize.width / 2
                x = x.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
                var y = a.bottom + gap
                if (y + popupContentSize.height > windowSize.height - margin) {
                    y = (a.top - gap - popupContentSize.height).coerceAtLeast(margin)
                }
                return IntOffset(x, y)
            }
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 252.dp)
                .shadow(14.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(colors.elevatedBackground)
                .border(0.5.dp, colors.separator, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MedalInfoIcon(medal = medal, userName = userName)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = medal.name,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (medal.type.isNotBlank()) {
                        Text(
                            text = medal.type,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            color = colors.tertiaryContent,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            val desc = medal.description.trim()
            if (desc.isNotBlank()) {
                Text(
                    text = desc,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            val expiry = when {
                medal.expiresAt <= 0L -> "永久有效"
                else -> "有效期至 " + SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    .format(Date(medal.expiresAt))
            }
            Text(
                text = expiry,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun MedalInfoIcon(medal: Medal, userName: String?) {
    val context = LocalContext.current
    // 接口 size 只接受 full / mini，传 medium 会 422，图片拿不到 → 气泡左边空白。
    val url = remember(medal.id, userName) {
        if (userName.isNullOrBlank()) FishpiApi.medalImageUrlMe(medal.id, "mini")
        else FishpiApi.medalImageUrlUser(userName, medal.id, "mini")
    }
    AsyncImage(
        model = remember(url, context) {
            ImageRequest.Builder(context).data(url).crossfade(true).build()
        },
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.height(36.dp).widthIn(min = 36.dp, max = 96.dp),
    )
}

/** 统一触觉反馈：轻反馈（CLOCK_TICK）与确认反馈（CONFIRM）。跟随系统触觉开关。 */
@Composable
internal fun rememberFishPiHaptic(): (Boolean) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { strong ->
            runCatching {
                view.performHapticFeedback(
                    if (strong) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK,
                )
            }
        }
    }
}

/**
 * 互动按钮统一按压反馈：按下轻微缩小回弹 + 点击震动，[active] 从 false 变 true 时图标弹一下。
 * 自绘 chip / 图标按钮 / 胶囊动作都用它，点击行为写在内部，避免「看着像按钮点不动」。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FeedbackPressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    strongHaptic: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    active: Boolean = false,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = rememberFishPiHaptic()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "fishpi_press",
    )
    val pulse = remember { Animatable(1f) }
    var lastActive by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        if (active && !lastActive) {
            pulse.snapTo(1.34f)
            pulse.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 380f),
            )
        }
        lastActive = active
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScale * pulse.value
                scaleX = s
                scaleY = s
            }
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = source,
                        indication = null,
                        enabled = enabled,
                        onClick = {
                            haptic(strongHaptic)
                            onClick()
                        },
                        onLongClick = {
                            haptic(true)
                            onLongClick()
                        },
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        enabled = enabled,
                        onClick = {
                            haptic(strongHaptic)
                            onClick()
                        },
                    )
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/** 翻页列表到底提示：和「正在加载…」区分开，别让人以为还没刷出来。 */
const val ListEndHintText = "摸到底了，下面真没有了"

@Composable
fun ListEndHint(
    modifier: Modifier = Modifier,
) {
    Text(
        text = ListEndHintText,
        style = MaterialTheme.typography.labelSmall,
        color = GlasmioTheme.colors.tertiaryContent,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
fun LoadingPanel(
    message: String = "正在加载…",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // 全站加载态统一用摸鱼派官方 logo 动画（鱼落地 → 猫弹出 → 晃两下）。
        FishPiLogoLoader(size = 64.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

/**
 * 居中空状态（demo 的做法）：圆形图标 + 标题 + 副标题。
 * 不再用一整张分组卡片装一行灰字。
 */
@Composable
fun EmptyPanel(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    systemName: String = "tray",
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    CenteredState(
        systemName = systemName,
        title = title,
        description = description,
        modifier = modifier,
        actionText = actionText,
        onAction = onAction,
    )
}

/** 错误态同样是居中状态，图标换成警示三角。 */
@Composable
fun ErrorPanel(
    message: String,
    modifier: Modifier = Modifier,
    actionText: String = "重试",
    onAction: (() -> Unit)? = null,
) {
    CenteredState(
        systemName = "exclamationmark.triangle",
        title = "暂时无法完成",
        description = message,
        modifier = modifier,
        actionText = if (onAction != null) actionText else null,
        onAction = onAction,
    )
}

@Composable
private fun CenteredState(
    systemName: String,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.elevatedBackground)
                .border(0.5.dp, colors.separator, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SfIcon(
                systemName = systemName,
                contentDescription = null,
                size = 26.dp,
                tint = colors.tertiaryContent,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.content,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryContent,
            textAlign = TextAlign.Center,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            // 不用 GlasmioButton：它是 GlassSurface，属于玻璃控件，
            // 放进 backdrop 的 sampledContent 会让玻璃递归采样自己（真机实测 RenderThread 栈溢出崩溃）。
            PlainPillButton(text = actionText, onClick = onAction)
        }
    }
}

/** 非玻璃的胶囊按钮，用于采样层内部。 */
@Composable
fun PlainPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    val disabledBackground = if (LocalFishPiDark.current) {
        FishPiColors.NeutralSoftDark
    } else {
        FishPiColors.NeutralSoft
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (enabled) FishPiColors.OnAccent else colors.tertiaryContent,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) FishPiColors.Accent else disabledBackground)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}

/**
 * 非玻璃分段控件。
 *
 * GlasmioSegmentedControl 内部是 GlassSurface，只能放在 backdrop 的 overlayContent。
 * 分类筛选要跟着列表一起滚（在采样层里），所以这里用纯 Row + 背景实现，不碰玻璃。
 */
@Composable
fun <T> PlainSegmentedControl(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    var dragAccum by remember { mutableFloatStateOf(0f) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(colors.systemGray5.copy(alpha = 0.55f))
            .pointerInput(items, selected) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dx -> dragAccum += dx },
                    onDragEnd = {
                        val index = items.indexOfFirst { it.first == selected }
                        if (index < 0) return@detectHorizontalDragGestures
                        val threshold = 36f
                        when {
                            dragAccum <= -threshold && index < items.lastIndex ->
                                onSelected(items[index + 1].first)
                            dragAccum >= threshold && index > 0 ->
                                onSelected(items[index - 1].first)
                        }
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                )
            }
            .padding(3.dp),
    ) {
        items.forEach { (key, label) ->
            val isSelected = key == selected
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) colors.content else colors.secondaryContent,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) colors.elevatedBackground else Color.Transparent)
                    .clickable { onSelected(key) }
                    .padding(vertical = 7.dp),
            )
        }
    }
}

/**
 * 固定在顶栏玻璃带里的分类栏（文章四类 / 通知五类）。
 *
 * 用纯 Row + 文字 + 指示线实现，不用 GlasmioSegmentedControl：
 *  - 它是玻璃控件，只能待在 overlay，而这里正好在 overlay；
 *  - 但它是等宽胶囊，五个分类会挤，指示线样式更适合「可滑动页面」的固定栏。
 * 页面本身用 HorizontalPager 左右滑，这里只负责点选与高亮。
 */
@Composable
fun <T> PinnedTabRow(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (key, label) ->
            val isSelected = key == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelected(key) },
                    )
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.content else colors.secondaryContent,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSelected) colors.content else Color.Transparent),
                )
            }
        }
    }
}

/** 顶栏右侧的连接状态圆点：绿=在线，琥珀=连接中，红=断开/失效，灰=未连接。 */
@Composable
fun StatusDot(
    connection: com.fishpix.app.state.ChatConnection,
    modifier: Modifier = Modifier,
    size: Dp = 9.dp,
) {
    val color = when (connection) {
        com.fishpix.app.state.ChatConnection.Connected -> Color(0xFF34C759)
        com.fishpix.app.state.ChatConnection.Connecting -> Color(0xFFFFB020)
        com.fishpix.app.state.ChatConnection.Disconnected,
        com.fishpix.app.state.ChatConnection.Limited,
        com.fishpix.app.state.ChatConnection.Expired,
        com.fishpix.app.state.ChatConnection.Error,
        -> Color(0xFFFF3B30)
        com.fishpix.app.state.ChatConnection.Idle -> Color(0xFF8E8E93)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * 非玻璃输入框：自绘胶囊/圆角底，没有 GlasmioTextField 那条分组分隔线。
 * 登录页与聊天输入栏都用它——GlasmioTextField 固定 52dp 高且带 separator，
 * 放进聊天输入栏会在输入框上方留一条横线。
 */
@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
    /** 弹层打开时立刻拉焦点并弹键盘，省掉再点一次。 */
    autoFocus: Boolean = false,
    /** autoFocus 的延迟毫秒数；给 sheet 展开动画留时间，避免动画中途弹键盘导致二次测量、跳动。 */
    autoFocusDelayMs: Long = 80,
    /** 获得焦点时回调（私信/聊天室用来收起表情面板）。 */
    onFocus: (() -> Unit)? = null,
    /**
     * 递增时重新要焦点并弹出键盘。发送按钮会抢走焦点，发完要拉回来。
     * 只认「本次组合生命周期内的递增」；切 tab 回来时旧 token 不会再抢一次焦点。
     */
    refocusToken: Int = 0,
) {
    val colors = GlasmioTheme.colors
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        color = colors.content,
    )
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // String 版 BasicTextField 在外部改文案后再 requestFocus，光标常停在开头；
    // 用 TextFieldValue 管选区：外部插入（@ / 表情）时把光标放到末尾。
    var fieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    if (fieldValue.text != value) {
        fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
    }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            // sheet 动画还没落稳就 requestFocus 经常吃不到，稍等一帧再弹。
            delay(autoFocusDelayMs)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    // 记住进入组合时的 token：只有之后又涨了才抢焦点（避免切页回来自动弹键盘）。
    var lastRefocusToken by remember { mutableIntStateOf(refocusToken) }
    val currentValue by rememberUpdatedState(value)
    LaunchedEffect(refocusToken) {
        if (refocusToken == lastRefocusToken) return@LaunchedEffect
        lastRefocusToken = refocusToken
        if (refocusToken == 0) return@LaunchedEffect
        // 发送钮点完可能先抢焦点 / 重组；多试几次，避免键盘收掉后回不来。
        repeat(4) { attempt ->
            delay(if (attempt == 0) 16L else 48L)
            val text = currentValue
            fieldValue = TextFieldValue(text = text, selection = TextRange(text.length))
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = fieldValue,
            onValueChange = {
                fieldValue = it
                onValueChange(it.text)
            },
            enabled = enabled,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else minLines.coerceAtLeast(1),
            maxLines = maxLines,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.content),
            // 之前这个参数收进来了却没往下传，等于摆设（表情虚拟显示要靠它）。
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused) onFocus?.invoke() },
            decorationBox = { inner ->
                Box(
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (fieldValue.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(color = colors.tertiaryContent),
                            maxLines = if (singleLine) 1 else minLines.coerceAtLeast(1),
                        )
                    }
                    inner()
                }
            },
        )
        trailing?.invoke()
    }
}

fun formatChatTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}

/**
 * 相对时间：刚刚 / N 分钟前 / N 小时前 / 昨天 / N 天前；
 * 更早则给日历日期——同年 `MM-dd`，跨年 `yyyy-MM-dd`（几年前的帖不能只露月日）。
 */
fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    return when {
        diff < minute -> "刚刚"
        diff < hour -> "${diff / minute} 分钟前"
        diff < day -> "${diff / hour} 小时前"
        diff < 2 * day -> "昨天"
        diff < 7 * day -> "${diff / day} 天前"
        else -> {
            val locale = Locale.getDefault()
            val sameYear = Calendar.getInstance(locale).let { cal ->
                val thisYear = cal.get(Calendar.YEAR)
                cal.timeInMillis = timestamp
                cal.get(Calendar.YEAR) == thisYear
            }
            val pattern = if (sameYear) "MM-dd" else "yyyy-MM-dd"
            SimpleDateFormat(pattern, locale).format(Date(timestamp))
        }
    }
}

/** 浏览数：1000 以上折成 1.2k，避免元信息行被撑长。 */
fun formatCount(count: Int): String = when {
    count < 1000 -> count.toString()
    count < 10_000 -> "%.1fk".format(count / 1000.0)
    else -> "${count / 1000}k"
}

/** 累计在线分钟 → 小时（保留一位，够读即可）。 */
fun formatOnlineMinutes(minutes: Int): String {
    if (minutes <= 0) return "0 分钟"
    val hours = minutes / 60.0
    return if (hours < 1) "$minutes 分钟" else "%.1f 小时".format(hours)
}

/**
 * 小徽标：置顶 / 优选 / 匿名 / 勋章都用它。
 * [tone] 决定底色与文字色，不传则用中性灰。
 */
@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Neutral,
    leading: (@Composable () -> Unit)? = null,
) {
    val dark = LocalFishPiDark.current
    val (background, foreground) = when (tone) {
        // 暗色里深棕 / 深绿字会糊进底里；改用提亮墨色，作者 / 优质才看得清。
        BadgeTone.Accent -> FishPiColors.AccentSoft to if (dark) {
            FishPiColors.AccentDark
        } else {
            FishPiColors.AccentInk
        }
        BadgeTone.Good -> FishPiColors.GoodSoft to if (dark) {
            Color(0xFF6CDE8A)
        } else {
            FishPiColors.GoodInk
        }
        BadgeTone.Danger -> FishPiColors.DangerSoft to if (dark) {
            Color(0xFFFF8A80)
        } else {
            FishPiColors.DangerInk
        }
        BadgeTone.Neutral -> {
            val soft = if (dark) FishPiColors.NeutralSoftDark else FishPiColors.NeutralSoft
            soft to GlasmioTheme.colors.secondaryContent
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        leading?.invoke()
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

enum class BadgeTone { Neutral, Accent, Good, Danger }

/**
 * 标签 chip。默认灰底、不抢标题权重；[accent] 走品牌强调色淡底
 * （对齐 1.x 帖子列表里的橙色标签，色值换成 FishPi 黄）。
 */
@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val dark = LocalFishPiDark.current
    val background = when {
        accent -> FishPiColors.AccentSoft
        dark -> FishPiColors.NeutralSoftDark
        else -> FishPiColors.NeutralSoft
    }
    val foreground = when {
        accent && dark -> FishPiColors.AccentDark
        accent -> FishPiColors.AccentInk
        else -> GlasmioTheme.colors.secondaryContent
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}


