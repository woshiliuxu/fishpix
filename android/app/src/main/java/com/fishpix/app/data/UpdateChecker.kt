package com.fishpix.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * GitHub Releases 更新检查（P0-11）。
 *
 * 不做应用内下载与静默安装，也不申请 REQUEST_INSTALL_PACKAGES：
 * 检查到新版本后把 Release 网页地址交给 UI，用 CustomTabs / 浏览器打开，让用户手动下载。
 *
 * 限频：启动检查 24 小时一次，把「上次检查时间」记在 SharedPreferences；
 * 关于页里的手动检查不受限频限制。
 */
class UpdateChecker(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val prefs = context.getSharedPreferences("fishpix_update", Context.MODE_PRIVATE)

    /** 距上次启动检查是否已过 24 小时。 */
    fun shouldCheckOnStartup(): Boolean {
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= CheckIntervalMs
    }

    /**
     * 请求 GitHub Releases API。
     *
     * [repo] 形如 `owner/repo`。请求公开仓库无需 token；未认证有 60 次/小时的速率限制，
     * 24 小时限频足够。返回 null 表示无网 / 限流 / 无 Release，UI 静默处理不报错。
     */
    suspend fun checkLatest(repo: String): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FishPiX-Android")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = JSONObject(response.body?.string().orEmpty())
                val tag = root.optString("tag_name")
                if (tag.isBlank()) return@use null
                UpdateInfo(
                    versionName = tag,
                    releaseNotes = root.optString("body").orEmpty(),
                    htmlUrl = root.optString("html_url").ifBlank {
                        "https://github.com/$repo/releases/latest"
                    },
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 记录「刚做过一次启动检查」，驱动 24 小时限频。 */
    fun markChecked() {
        prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    /** 本地记录的「已忽略的版本」：用户点过「稍后」就不再重复弹，直到更新版本出现。 */
    fun skippedVersion(): String = prefs.getString(KEY_SKIPPED, "").orEmpty()

    fun setSkippedVersion(version: String) {
        prefs.edit().putString(KEY_SKIPPED, version).apply()
    }

    private companion object {
        const val KEY_LAST_CHECK = "last_check_at"
        const val KEY_SKIPPED = "skipped_version"
        const val CheckIntervalMs = 24 * 60 * 60 * 1000L
    }
}
