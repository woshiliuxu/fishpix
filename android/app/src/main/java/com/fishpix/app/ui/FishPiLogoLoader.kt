package com.fishpix.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fishpix.app.R

/**
 * 摸鱼派官方 logo 动画：鱼从上方落下，猫从鱼背上弹出来，旁边划两道抓痕。
 *
 * 素材来自官网 `/js/lib/logo.js`（Lottie，25fps / 75 帧 / 800×800 画布）。
 * 拆开之后只有三个位图层（fish / cat / claw）+ 位置、缩放、旋转关键帧，
 * 所以这里不引 lottie 依赖，直接按关键帧复刻：包体只多 46KB，还能任意缩放。
 *
 * 坐标体系固定 480（原始 800 画布 × 0.6），位图按同一比例切好，
 * 绘制时整体缩放一次，因此换显示尺寸不会走样。
 *
 * 播放方式：首轮完整播一遍（鱼落地 → 猫弹出 → 晃两下），
 * 之后只在 44–75 帧之间**原速往返**：这一段三层都在画面里，折返点是同一个姿态，
 * 所以既没有硬跳（原来 75 → 27 会闪掉抓痕），也没有加速倒带感。
 */
@Composable
fun FishPiLogoLoader(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val fish = ImageBitmap.imageResource(R.drawable.logo_fish)
    val cat = ImageBitmap.imageResource(R.drawable.logo_cat)
    val claw = ImageBitmap.imageResource(R.drawable.logo_claw)

    val frame = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        frame.snapTo(0f)
        frame.animateTo(LAST_FRAME, tween(INTRO_MS, easing = LinearEasing))
        // 之后只在 44–75 帧之间往返，按原速来回（不加速倒退）。
        // 44 帧三层都已在画面里（抓痕 33 帧就出现），所以不会出现「消失一下」的那种抽动。
        while (true) {
            frame.animateTo(LOOP_START, tween(BLEND_MS, easing = LinearEasing))
            frame.animateTo(LAST_FRAME, tween(TAIL_MS, easing = LinearEasing))
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / CANVAS
        scale(unit, pivot = Offset.Zero) {
            val f = frame.value
            if (f >= FISH_SHOW) {
                drawLayer(
                    image = fish,
                    center = positionAt(FISH_POS, f),
                    scale = SCALE_FISH / 100f,
                    rotation = scalarAt(FISH_ROT, f),
                )
            }
            if (f >= CAT_SHOW) {
                drawLayer(
                    image = cat,
                    center = positionAt(CAT_POS, f),
                    scale = scalarAt(CAT_SCALE, f) / 100f,
                    rotation = scalarAt(CAT_ROT, f),
                )
            }
            if (f >= CLAW_SHOW) {
                drawLayer(
                    image = claw,
                    center = positionAt(CLAW_POS, f),
                    scale = scalarAt(CLAW_SCALE, f) / 100f,
                    rotation = scalarAt(CLAW_ROT, f),
                )
            }
        }
    }
}

/** 画布边长（原始 Lottie 800 × 0.6）。 */
private const val CANVAS = 480f
private const val LAST_FRAME = 75f
/** 循环起点：抓痕已经在画面里（ip=33）的最早一段晃动。 */
private const val LOOP_START = 44f
private const val INTRO_MS = 3000
/** 44→75 是 31 帧，按 25fps 原速 = 1240ms；回程同速，像猫在鱼身上来回蹭。 */
private const val TAIL_MS = 1240
private const val BLEND_MS = 1240
/** 各层出现的首帧（Lottie 的 ip）；op 都大于 75，播到末帧时三层都在。 */
private const val FISH_SHOW = 0f
private const val CAT_SHOW = 20f
private const val CLAW_SHOW = 33f

/**
 * 一个位置关键帧：t 是帧号，(x, y) 是图层锚点（图中心）在 480 画布上的位置，
 * (ox, oy) / (ix, iy) 是这条曲线出/入方向的贝塞尔切向（Lottie 的 to / ti），
 * 少了它们，鱼落下来就变成匀速，失去原来的加速感。
 */
private class Kf(
    val t: Float,
    val x: Float,
    val y: Float,
    val ox: Float,
    val oy: Float,
    val ix: Float,
    val iy: Float,
)

/** 单值关键帧（缩放百分比 / 旋转角度）。 */
private class Sk(val t: Float, val v: Float)

private fun DrawScope.drawLayer(
    image: ImageBitmap,
    center: Offset,
    scale: Float,
    rotation: Float,
) {
    withTransform({
        translate(center.x, center.y)
        rotate(rotation, pivot = Offset.Zero)
        scale(scale, scale, pivot = Offset.Zero)
        // 位图的锚点就是图中心，所以先把它挪到原点。
        translate(-image.width / 2f, -image.height / 2f)
    }) {
        drawImage(image)
    }
}

/** Lottie 的时间缓动（0.167 / 0.833）用 smoothstep 近似，肉眼等价。 */
private fun eased(u: Float): Float = u * u * (3f - 2f * u)

private fun positionAt(keys: List<Kf>, frame: Float): Offset {
    if (keys.isEmpty()) return Offset.Zero
    if (frame <= keys.first().t) return Offset(keys.first().x, keys.first().y)
    if (frame >= keys.last().t) return Offset(keys.last().x, keys.last().y)
    for (i in 0 until keys.lastIndex) {
        val a = keys[i]
        val b = keys[i + 1]
        if (frame < a.t || frame > b.t) continue
        val u = eased(((frame - a.t) / (b.t - a.t)).coerceIn(0f, 1f))
        val v = 1f - u
        val x0 = a.x
        val y0 = a.y
        val x1 = a.x + a.ox
        val y1 = a.y + a.oy
        val x2 = b.x + b.ix
        val y2 = b.y + b.iy
        val x3 = b.x
        val y3 = b.y
        return Offset(
            v * v * v * x0 + 3f * v * v * u * x1 + 3f * v * u * u * x2 + u * u * u * x3,
            v * v * v * y0 + 3f * v * v * u * y1 + 3f * v * u * u * y2 + u * u * u * y3,
        )
    }
    return Offset(keys.last().x, keys.last().y)
}

private fun scalarAt(keys: List<Sk>, frame: Float): Float {
    if (keys.isEmpty()) return 0f
    if (frame <= keys.first().t) return keys.first().v
    if (frame >= keys.last().t) return keys.last().v
    for (i in 0 until keys.lastIndex) {
        val a = keys[i]
        val b = keys[i + 1]
        if (frame < a.t || frame > b.t) continue
        val u = eased(((frame - a.t) / (b.t - a.t)).coerceIn(0f, 1f))
        return a.v + (b.v - a.v) * u
    }
    return keys.last().v
}

// ── 关键帧数据（由 logo.js 按 0.6 换算生成，勿手改）─────────────────────────

private val FISH_POS = listOf(
    Kf(0f, 241.2f, 718.8f, -0.6f, -98.2f, 0.2f, 79.8f),
    Kf(12f, 237.6f, 129.6f, -0.2f, -79.8f, -0.4f, -18.4f),
    Kf(26f, 240f, 240f, 0f, 0f, 0f, 0f),
)
private const val SCALE_FISH = 80f
private val FISH_ROT = listOf(Sk(0f, 0f), Sk(12f, -23f), Sk(28f, 0f))

private val CAT_POS = listOf(
    Kf(20f, 234f, 136.2f, 0f, 0f, 1.2f, -3f),
    Kf(26f, 234f, 159.6f, -0.27f, 0.67f, 0.54f, -1.36f),
    Kf(44f, 286.75f, 191.53f, -0.98f, 2.44f, 15.04f, 4.51f),
    Kf(57f, 160.34f, 182.69f, -14.19f, -4.25f, 0.45f, -1.13f),
    Kf(69f, 226.8f, 177.6f, 0f, 0f, 0f, 0f),
)
private val CAT_SCALE = listOf(Sk(20f, 6.5f), Sk(26f, 65.5f))
private val CAT_ROT = listOf(Sk(20f, 0f), Sk(26f, 9f), Sk(44f, 9.2f), Sk(57f, -13.04f), Sk(69f, 4f))

private val CLAW_POS = listOf(
    Kf(33f, 346.8f, 136.8f, 6.2f, 3.6f, 16.6f, 2f),
    Kf(37f, 384f, 158.4f, -7.09f, -0.85f, 25.79f, 6.41f),
    Kf(44f, 380.84f, 159.34f, -34.61f, -8.6f, 7.22f, 2.06f),
    Kf(57f, 247.2f, 124.8f, -12.6f, -3.6f, -11f, -0.9f),
    Kf(68f, 313.2f, 130.2f, 0f, 0f, 0f, 0f),
)
private val CLAW_SCALE = listOf(Sk(33f, 33f), Sk(37f, 56f), Sk(44f, 44f), Sk(57f, 32.04f), Sk(68f, 57f))
private val CLAW_ROT = listOf(Sk(33f, -8f), Sk(37f, 8.17f), Sk(44f, -25.34f), Sk(57f, -44f), Sk(68f, -21f))
