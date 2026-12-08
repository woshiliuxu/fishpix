package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

private val HudBg = Color(0xD91C1C1E)
private val HudGreen = Color(0xFF4ADE80)
private val HudYellow = Color(0xFFF0D35E)
private val HudRed = Color(0xFFFF6B6B)

/**
 * 帧率面板（仅调试可见）。
 *
 * 只在真的有帧渲染时才有数据，所以静止时显示 `idle` 而不是 `0 fps`——
 * 静止不画帧是正常的，画了才不正常。
 * 点一下收起成小圆点，再点一下展开。
 */
@Composable
fun FpsOverlay(meter: FpsMeter, modifier: Modifier = Modifier) {
    val snap by meter.state.collectAsState()
    var expanded by rememberSaveable { mutableStateOf(true) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        val pillShape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                .padding(top = 108.dp, end = 12.dp)
                .then(if (expanded) Modifier.background(HudBg, pillShape) else Modifier)
                .clickable { expanded = !expanded },
        ) {
            if (!expanded) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(HudBg, CircleShape),
                )
            } else {
                val tone = when {
                    snap.idle -> Color(0xFF8E8E93)
                    snap.stale -> Color(0xFFB8B8BE)
                    snap.overBudgetPct <= 10 -> HudGreen
                    snap.overBudgetPct <= 40 -> HudYellow
                    else -> HudRed
                }
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    StatRow(
                        main = "${snap.refreshHz.roundToInt()}Hz",
                        value = if (snap.idle) "idle" else "${snap.fps} fps",
                        tone = tone,
                    )
                    MonoLine("max ${snap.maxMs.roundToInt()}ms  over ${snap.overBudgetPct}%", HudYellow)
                    MonoLine("ui ${snap.uiMs.one()}  gpu ${snap.gpuMs.one()}", Color(0xFFB8B8BE))
                }
            }
        }
    }
}

@Composable
private fun StatRow(main: String, value: String, tone: Color) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = main,
            color = Color(0xFF8E8E93),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "  $value",
            color = tone,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun MonoLine(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        lineHeight = 13.sp,
    )
}

private fun Float.roundToInt(): Int = kotlin.math.round(this).toInt()

private fun Float.one(): String {
    val v = (this * 10).toInt() / 10f
    return v.toString()
}
