package com.fishpix.app.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 内存快照：`GET /membership/styles`。
 *
 * 服务端 `Cache-Control: no-store`，不能进磁盘缓存；按 [maxAgeMs]（0～30000）做进程内 TTL，
 * 带 `version` 轮询，未变化时不重传 list。登出必须 [clear]。
 */
class MembershipStylesStore(private val api: FishpiApi) {
    private val mutex = Mutex()
    private var version: String? = null
    private var expiresAtMs: Long = 0L
    private var backoffUntilMs: Long = 0L
    private var failStreak: Int = 0

    private val _styles = MutableStateFlow<Map<String, MembershipNicknameStyle>>(emptyMap())
    val styles: StateFlow<Map<String, MembershipNicknameStyle>> = _styles.asStateFlow()

    fun styleFor(userId: String): MembershipNicknameStyle? =
        userId.takeIf { it.isNotBlank() }?.let { _styles.value[it] }

    suspend fun refresh(force: Boolean = false): Boolean = mutex.withLock {
        val now = System.currentTimeMillis()
        if (!force && now < expiresAtMs) return true
        if (!force && now < backoffUntilMs) return false
        return try {
            val snap = api.getMembershipStyles(version)
            if (!snap.unchanged) {
                _styles.value = snap.byUserId
                version = snap.version
            } else if (version == null) {
                // 无本地版本却说 unchanged —— 不当成成功，下次全量拉。
                return false
            }
            version = snap.version
            expiresAtMs = now + snap.maxAgeMs.coerceIn(0, 30_000)
            failStreak = 0
            backoffUntilMs = 0L
            true
        } catch (_: Exception) {
            // 保留旧快照；退避 30s × 2^n，上限 5 分钟。
            val delay = (30_000L * (1 shl failStreak.coerceAtMost(4))).coerceAtMost(300_000L)
            failStreak += 1
            backoffUntilMs = now + delay
            expiresAtMs = 0L
            false
        }
    }

    fun clear() {
        version = null
        expiresAtMs = 0L
        backoffUntilMs = 0L
        failStreak = 0
        _styles.value = emptyMap()
    }
}

data class MembershipStylesSnapshot(
    val version: String,
    val unchanged: Boolean,
    val maxAgeMs: Int,
    val byUserId: Map<String, MembershipNicknameStyle> = emptyMap(),
)
