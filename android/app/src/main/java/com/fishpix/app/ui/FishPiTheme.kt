package com.fishpix.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.fishpix.app.data.RenderQuality
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme

/** 显式下发深色标志，避免靠 MaterialTheme.colorScheme.background 反猜。 */
val LocalFishPiDark = staticCompositionLocalOf { false }

/** 当前渲染档位，供头像等非玻璃组件决定「要不要播动图」。 */
val LocalFishPiQuality = staticCompositionLocalOf { RenderQuality.Standard }

/**
 * 全局字体：**跟随系统**。
 *
 * 之前内嵌了 MiSans 三档字重（子集化后仍有 4.2MB，把 release 从 6.6MB 顶到 10.8MB）。
 * 但目标用户大多用小米 / HyperOS，系统默认字体本来就是 MiSans，内嵌等于重复付一份体积。
 * 所以这里不指定字体族，用 `FontFamily.Default`（= 系统 sans-serif）：
 * 小米上是 MiSans，其它机型上是各自厂商的默认黑体，都比塞一个 4MB 字体划算。
 *
 * 如果以后要做「字体不跟随系统」的选项，把 MiSans 的 otf 放进 `res/font/` 再在这里给
 * `FontFamily(Font(R.font.misans_regular, ...))` 即可。
 */
val FishPiFontFamily = FontFamily.Default

/** 把 M3 的 15 档字号全部指向 [FishPiFontFamily]，其余字号 / 行高保持 Glasmio 的苹果语义值。 */
private fun Typography.withFishPiFont(): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = FishPiFontFamily),
    displayMedium = displayMedium.copy(fontFamily = FishPiFontFamily),
    displaySmall = displaySmall.copy(fontFamily = FishPiFontFamily),
    headlineLarge = headlineLarge.copy(fontFamily = FishPiFontFamily),
    headlineMedium = headlineMedium.copy(fontFamily = FishPiFontFamily),
    headlineSmall = headlineSmall.copy(fontFamily = FishPiFontFamily),
    titleLarge = titleLarge.copy(fontFamily = FishPiFontFamily),
    titleMedium = titleMedium.copy(fontFamily = FishPiFontFamily),
    titleSmall = titleSmall.copy(fontFamily = FishPiFontFamily),
    bodyLarge = bodyLarge.copy(fontFamily = FishPiFontFamily),
    bodyMedium = bodyMedium.copy(fontFamily = FishPiFontFamily),
    bodySmall = bodySmall.copy(fontFamily = FishPiFontFamily),
    labelLarge = labelLarge.copy(fontFamily = FishPiFontFamily),
    labelMedium = labelMedium.copy(fontFamily = FishPiFontFamily),
    labelSmall = labelSmall.copy(fontFamily = FishPiFontFamily),
)

/**
 * 暗色基底（2026-12-06 定，方案 A「微信同款」）。
 *
 * 之前直接用 Glasmio 默认：暗色 `groupedBackground` 是**纯黑 #000000** —— 这是苹果 HIG 的正规值
 * （WWDC19 原话 "Pure Black in Dark Mode"，提亮层才是 #1C1C1E）。但本 App 是大面积列表 + 长文阅读，
 * 纯黑有三个问题：
 * 1. 纯黑与正文白字对比度是最大值，长时间阅读反而更累眼（Material Design 明确要求「不要用 100% 纯黑」）；
 * 2. 卡片是 `#1C1C1E + 54% alpha`，压在纯黑上**等效只有 #0F0F10**，层级几乎看不出来，整屏糊成一块死黑；
 * 3. 参照物是微信 —— 微信深色聊天背景就是 #191919，观感柔和得多，而目标用户手机上的微信正是这个底色。
 *
 * 所以暗色改为：#191919 底 + #232323 卡片/列表块 + 10% 白分隔线。
 * **浅色 #F2F2F7 那一套完全不动**；玻璃材质仍由 Glasmio 从 backdrop 采样，不受影响。
 */
private val DarkBase = Color(0xFF191919)
private val DarkCard = Color(0xFF232323)
private val DarkSeparator = Color(0x1AFFFFFF)

/**
 * 品牌配色（2026-12-05 第三轮定稿）：
 *
 * 背景 / 卡片 / 分隔线 / 玻璃材质**全部用 Glasmio 默认**（浅 #F2F2F7），只调暗色基底（见上）。
 * 此前把 background/surface 硬覆盖成 #EDEDED / #FFFFFF，
 * 等于把库自带的整套 iOS 27 材质体系（卡片材质、分隔线、玻璃色）全废掉，
 * 页面因此发灰发闷、白卡片与白底糊在一起。
 *
 * #F0D35E（取自 fishpi.png 底色）只作辅助色：选中 / 强调等小面积，深色模式提亮，
 * 绝不大面积铺色。
 */
object FishPiColors {
    /** 辅助色：选中 / 强调 */
    val Accent = Color(0xFFF0D35E)
    val AccentDark = Color(0xFFFFE27A)

    /** 徽标底色：辅助色的低透明度淡底，只在小面积用 */
    val AccentSoft = Color(0x42F0D35E)
    /** 淡黄 / 浅色底上的强调文字（白天用，对比度约 6:1） */
    val AccentInk = Color(0xFF7A5B00)
    /** 品牌黄实心块上的文字与图标：深棕墨色，对比度约 8.8:1（不要再用 AccentInk 压黄底） */
    val OnAccent = Color(0xFF3D2F00)
    /** 正文 / 评论 / 私信里的链接：独立蓝色，不再复用品牌黄（白底 5.3:1） */
    val LinkLight = Color(0xFF1667D9)
    val LinkDark = Color(0xFF7CB7FF)
    val GoodSoft = Color(0x2634C759)
    val GoodInk = Color(0xFF1B7A34)
    val DangerSoft = Color(0x1FFF3B30)
    val DangerInk = Color(0xFFC0281F)
    val NeutralSoft = Color(0xFFEFEFF2)
    val NeutralSoftDark = Color(0xFF2C2C2E)

    /** 自己发出的气泡：中性黑白，不用辅助色大面积铺色 */
    val OwnBubble = Color(0xFF1C1C1E)
    val OwnBubbleDark = Color(0xFFF2F2F2)
    val OwnBubbleText = Color(0xFFFFFFFF)
    val OwnBubbleTextDark = Color(0xFF111111)

    /** 收到的气泡：显式给色，避免 Glasmio 默认 systemGray5 与分组背景糊在一起 */
    val IncomingBubble = Color(0xFFFFFFFF)
    val IncomingBubbleDark = Color(0xFF2C2C2E)
    val IncomingBubbleText = Color(0xFF111111)
    val IncomingBubbleTextDark = Color(0xFFF2F2F2)

    /** 红包卡：红金渐变，接口 card.redPacket 的默认皮肤 */
    val RedPacketTop = Color(0xFFE8503A)
    val RedPacketBottom = Color(0xFFC9301F)
    // 已领完：变淡降饱和但仍能压住文字的暖红，和还能领的鲜红一眼区分
    val RedPacketDoneTop = Color(0xFFE28374)
    val RedPacketDoneBottom = Color(0xFFC25849)
    /** 已领完封面的文字 / 图标：深枣红，浅底上清晰（白字在浅粉上对比不足） */
    val RedPacketDoneInk = Color(0xFF2E100C)
}

/** 淡底上的强调文字：白天深金墨、暗夜亮黄，保证两种主题都压得住底色。 */
fun fishPiAccentInk(dark: Boolean): Color =
    if (dark) FishPiColors.AccentDark else FishPiColors.AccentInk

/** 链接颜色：白天蓝墨、暗夜亮蓝。 */
fun fishPiLinkColor(dark: Boolean): Color =
    if (dark) FishPiColors.LinkDark else FishPiColors.LinkLight

@Composable
fun FishPiTheme(
    isDark: Boolean,
    quality: RenderQuality = RenderQuality.Standard,
    content: @Composable () -> Unit,
) {
    val accent = if (isDark) FishPiColors.AccentDark else FishPiColors.Accent
    // 只传强调色 + 暗色基底；浅色的 background / surface / 分隔线一律走 Glasmio 默认材质。
    val scheme = remember(isDark, accent) {
        val base = glasmioColorScheme(isDark, accent)
        if (!isDark) base else base.copy(background = DarkBase, surface = DarkCard)
    }
    // GlassColors 才是 Glasmio 组件的真实取色源（列表行 container / 卡片 elevatedBackground /
    // 页面底 groupedBackground 全从这里读），所以基底必须在这一层覆写，改 MaterialTheme 没用。
    val glassColors = remember(isDark, accent) {
        val base = defaultGlassColors(isDark, accent)
        if (!isDark) base else base.copy(
            groupedBackground = DarkBase,
            elevatedBackground = DarkCard,
            // 默认是 #1C1C1E + 54% alpha，叠在深灰底上会发脏；直接给实色，列表块才立得住。
            container = DarkCard,
            separator = DarkSeparator,
        )
    }
    // 性能档位：直接交给 Glasmio 自己的 GlassAppearance，不自己造降级逻辑。
    // reduceTransparency 会让库跳过 backdrop 采样与折射（材质最贵的两项），
    // 表面退化成可读的不透明色 —— 这正是官方给弱机准备的开关。
    val appearance = remember(quality) {
        when (quality) {
            RenderQuality.Smooth -> GlassAppearance(reduceTransparency = true, glassDiffusion = 0.5f)
            RenderQuality.Standard -> GlassAppearance()
            RenderQuality.Rich -> GlassAppearance(glassDiffusion = 0.85f)
        }
    }
    CompositionLocalProvider(
        LocalFishPiDark provides isDark,
        LocalFishPiQuality provides quality,
    ) {
        GlasmioTheme(
            isDark = isDark,
            colorScheme = scheme,
            colors = glassColors,
            appearance = appearance,
        ) {
            // 再包一层只为换字体：MaterialTheme 只覆盖显式传入的参数，
            // 颜色 / 形状仍是 Glasmio 那一套，不会被这里重置。
            MaterialTheme(typography = MaterialTheme.typography.withFishPiFont()) {
                content()
            }
        }
    }
}

/** backdrop 采样色 = 库默认分组背景，玻璃控件才不会采到自身。 */
@Composable
fun fishPiBackdropColor(): Color = GlasmioTheme.colors.groupedBackground
