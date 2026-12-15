package com.fishpix.app.state

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 刷新反馈中心：各页面刷新按钮统一用来报告「正在刷新 / 成功 / 失败」。
 *
 * 以前点刷新只是后台重新拉数据：列表已有内容时不会显示 loading，失败也可能被缓存兜底吞掉，
 * 用户看到的画面完全没变，分不清到底刷没刷。现在：
 *  - [begin] 让对应按钮图标持续旋转并禁止重复点击；
 *  - [finish] 至少转够 [MIN_SPIN_MS]（避免快网一闪而过），然后发一条轻提示
 *    「已刷新」或「刷新失败：原因」。
 */
object RefreshFeedback {
    const val KEY_ARTICLES = "articles"
    const val KEY_CHAT = "chat"
    const val KEY_CONVERSATIONS = "conversations"
    const val KEY_NOTIFICATIONS = "notifications"
    const val KEY_PROFILE = "profile"
    const val KEY_MY_SECTION = "my_section"
    const val KEY_MY_CONTENT = "my_content"
    const val KEY_USER = "user"
    const val KEY_BREEZEMOON = "breezemoon"

    private const val MIN_SPIN_MS = 420L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _running = MutableStateFlow<Set<String>>(emptySet())
    val running: StateFlow<Set<String>> = _running.asStateFlow()

    private val _hints = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val hints: SharedFlow<String> = _hints.asSharedFlow()

    private val startedAt = ConcurrentHashMap<String, Long>()

    /** 开始刷新；同一个 key 正在刷新时返回 false，调用方直接忽略本次点击。 */
    fun begin(key: String): Boolean {
        if (key in _running.value) return false
        startedAt[key] = System.currentTimeMillis()
        _running.update { it + key }
        return true
    }

    /** 刷新结束：至少转子显示满 [MIN_SPIN_MS]，再解除旋转并提示结果。 */
    fun finish(key: String, success: Boolean, error: String? = null) {
        val start = startedAt.remove(key) ?: System.currentTimeMillis()
        val wait = (MIN_SPIN_MS - (System.currentTimeMillis() - start)).coerceAtLeast(0L)
        scope.launch {
            if (wait > 0L) delay(wait)
            _running.update { it - key }
            val message = if (success) {
                "已刷新"
            } else {
                val reason = error?.trim()?.takeIf { it.isNotEmpty() }?.take(48) ?: "网络异常"
                "刷新失败：$reason"
            }
            _hints.tryEmit(message)
        }
    }

    /** 中途被登录态变化等取消：只解除旋转，不弹结果。 */
    fun cancel(key: String) {
        startedAt.remove(key)
        _running.update { it - key }
    }
}
