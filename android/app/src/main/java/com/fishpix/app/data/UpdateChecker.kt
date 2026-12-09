package com.fishpix.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * GitHub Releases 更新检查 + APK 下载。
 *
 * 优先应用内下载安装包；失败再让 UI 打开 [UpdateInfo.htmlUrl]。
 * 启动每次都会查；关于页也可手动再查。
 */
class UpdateChecker(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(2, TimeUnit.MINUTES)
        .followRedirects(true)
        .followSslRedirects(true)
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
     * [repo] 形如 `owner/repo`。公开仓库无需 token。
     * 返回 null 表示无网 / 限流 / 无 Release。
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
                    apkUrl = pickApkUrl(root),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 下载 APK 到 cache/updates/。
     * [onProgress] 回调 0..100；未知总长度时按已写入量粗略上报（不超过 95，完成时 100）。
     */
    suspend fun downloadApk(
        url: String,
        onProgress: (Int) -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.isNotBlank()) { "下载地址为空" }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { runCatching { it.delete() } }
            val dest = File(dir, "fishpix-update.apk")
            val partial = File(dir, "fishpix-update.apk.part")
            if (partial.exists()) partial.delete()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "FishPiX-Android")
                .header("Accept", "application/octet-stream,*/*")
                .get()
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("下载失败 HTTP ${response.code}")
                }
                val body = response.body ?: error("下载响应为空")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var readTotal = 0L
                        var lastPct = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            readTotal += n
                            val pct = when {
                                total > 0L -> ((readTotal * 100) / total).toInt().coerceIn(0, 99)
                                else -> (readTotal / (256 * 1024)).toInt().coerceIn(0, 95)
                            }
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!partial.renameTo(dest)) {
                partial.copyTo(dest, overwrite = true)
                partial.delete()
            }
            if (!dest.isFile || dest.length() < 100_000L) {
                dest.delete()
                error("安装包不完整")
            }
            onProgress(100)
            dest
        }
    }

    /**
     * 调起系统安装器。未授权「安装未知应用」时返回 false，由 UI 去开设置或回落 GitHub。
     */
    fun installApk(file: File): Boolean {
        if (!file.isFile) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /** 打开「允许安装未知应用」设置页。 */
    fun openUnknownSourcesSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun markChecked() {
        prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    fun skippedVersion(): String = prefs.getString(KEY_SKIPPED, "").orEmpty()

    fun setSkippedVersion(version: String) {
        prefs.edit().putString(KEY_SKIPPED, version).apply()
    }

    /** 最近一次下到 cache/updates 的安装包；通知点安装时用。 */
    fun cachedApkPath(): File? {
        val file = File(context.cacheDir, "updates/fishpix-update.apk")
        return file.takeIf { it.isFile && it.length() >= 100_000L }
    }

    /** 启动前台服务：状态栏显示进度，下完点通知安装。 */
    fun startBackgroundDownload(apkUrl: String, versionName: String) {
        UpdateDownloadService.start(context, apkUrl, versionName)
    }

    private fun pickApkUrl(root: JSONObject): String? {
        val assets = root.optJSONArray("assets") ?: return null
        var fallback: String? = null
        for (i in 0 until assets.length()) {
            val item = assets.optJSONObject(i) ?: continue
            val name = item.optString("name").orEmpty()
            val url = item.optString("browser_download_url").orEmpty()
            if (url.isBlank()) continue
            if (!name.endsWith(".apk", ignoreCase = true) &&
                item.optString("content_type") != "application/vnd.android.package-archive"
            ) {
                continue
            }
            // 优先正式包名；CI 默认也可能是 app-release.apk
            if (name.contains("release", ignoreCase = true) ||
                name.startsWith("FishPiX", ignoreCase = true)
            ) {
                return url
            }
            if (fallback == null) fallback = url
        }
        return fallback
    }

    private companion object {
        const val KEY_LAST_CHECK = "last_check_at"
        const val KEY_SKIPPED = "skipped_version"
        const val CheckIntervalMs = 24 * 60 * 60 * 1000L
    }
}
