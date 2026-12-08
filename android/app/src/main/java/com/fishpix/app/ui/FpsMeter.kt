package com.fishpix.app.ui

import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 一帧的实测耗时，单位毫秒。 */
data class FrameSample(
    val totalMs: Float,
    val uiMs: Float,
    val gpuMs: Float,
    val budgetMs: Float,
)

/**
 * 面板要展示的统计结果。
 *
 * [fps] 是「最近一秒里真实渲染了多少帧」，静止时没有帧，用 [idle] 标记，
 * 免得把「没在画」误读成「卡到 0 帧」。
 */
data class FpsSnapshot(
    val fps: Int = 0,
    val maxMs: Float = 0f,
    val avgMs: Float = 0f,
    val uiMs: Float = 0f,
    val gpuMs: Float = 0f,
    val overBudgetPct: Int = 0,
    val idle: Boolean = true,
    /** 数据是「刚操作完留下的最后一次统计」，不是实时值。 */
    val stale: Boolean = false,
    val refreshHz: Float = 60f,
)

/**
 * 直接读系统 [FrameMetrics]，不自己请求帧。
 *
 * 常见的 FPS 工具做法是每帧 post 一个 Choreographer 回调再数帧数——那等于自己
 * 持续向系统要帧，静止时也会显示 120fps，既假又让设备一直亮着画。
 * FrameMetrics 是系统本来就在统计的那份数据（和 `dumpsys gfxinfo` 同源），
 * 只有真的渲染了帧才会回调，因此静止时自然归零。
 *
 * 回调走独立 HandlerThread，不占主线程。
 */
class FpsMeter {

    private val _state = MutableStateFlow(FpsSnapshot())
    val state: StateFlow<FpsSnapshot> = _state

    private var budgetMs = 1000f / 60f
    private var refreshHz = 60f

    private val thread = HandlerThread("fps-meter").apply { start() }
    private val handler = Handler(thread.looper)

    /** 最近一秒内的帧样本，按时间排队。 */
    private val samples = ArrayDeque<Pair<Long, FrameSample>>()
    private var lastFrameAt = 0L
    private var lastPublishAt = 0L

    val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if (total <= 0) return@OnFrameMetricsAvailableListener
        // 预算取面板刷新率算出来的单帧时间（120Hz 屏 8.3ms，60Hz 屏 16.6ms）。
        val budget = budgetMs
        val now = System.nanoTime()
        lastFrameAt = now
        samples.addLast(
            now to FrameSample(
                totalMs = total / 1_000_000f,
                uiMs = metrics.getMetric(FrameMetrics.DRAW_DURATION) / 1_000_000f,
                gpuMs = metrics.getMetric(FrameMetrics.GPU_DURATION) / 1_000_000f,
                budgetMs = budget,
            )
        )
        while (samples.isNotEmpty() && now - samples.first().first > 1_000_000_000L) {
            samples.removeFirst()
        }
        // 每 200ms 才推一次状态：面板重组本身也会画帧，不能太频繁。
        if (now - lastPublishAt >= 200_000_000L) {
            lastPublishAt = now
            publish(now)
        }
    }

    private fun publish(now: Long) {
        if (samples.isEmpty()) return
        var max = 0f
        var sum = 0f
        var ui = 0f
        var gpu = 0f
        var over = 0
        for ((_, s) in samples) {
            if (s.totalMs > max) max = s.totalMs
            sum += s.totalMs
            ui += s.uiMs
            gpu += s.gpuMs
            if (s.totalMs > s.budgetMs) over++
        }
        val n = samples.size
        // fps 要用时间跨度算，不能直接数样本：滑动的 0.6 秒里 72 帧 = 120fps，
        // 但「72 帧」本身不是帧率。
        val span = ((samples.last().first - samples.first().first) / 1_000_000_000.0)
            .coerceAtLeast(0.25)
        _state.value = FpsSnapshot(
            fps = (n / span).toInt(),
            maxMs = max,
            avgMs = sum / n,
            uiMs = ui / n,
            gpuMs = gpu / n,
            overBudgetPct = over * 100 / n,
            idle = false,
            stale = now - lastFrameAt > 400_000_000L,
            refreshHz = refreshHz,
        )
    }

    fun attach(window: Window) {
        window.let {
            refreshHz = it.decorView.display?.refreshRate ?: 60f
            budgetMs = 1000f / refreshHz
            it.addOnFrameMetricsAvailableListener(listener, handler)
            _state.value = FpsSnapshot(refreshHz = refreshHz)
        }
    }

    fun detach(window: Window) {
        runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
        thread.quitSafely()
    }
}
