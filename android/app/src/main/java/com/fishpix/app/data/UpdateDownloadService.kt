package com.fishpix.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 更新包后台下载：用前台服务把进度钉在状态栏。
 *
 * - 下载中：进度通知（不可滑掉）
 * - 完成：「安装包已下载完成」，点通知 / 「安装」调起系统安装器
 * - 失败：通知提示，并经 [UpdateDownloadBus] 让应用内说明卡重新出现
 */
class UpdateDownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private val checker by lazy { UpdateChecker(applicationContext) }
    private val notifications by lazy {
        getSystemService(NotificationManager::class.java)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_INSTALL -> {
                installFromDisk()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                val version = intent.getStringExtra(EXTRA_VERSION).orEmpty()
                    .ifBlank { "新版本" }
                if (url.isBlank()) {
                    failAndStop("没有直接下载地址，请到发布页获取")
                    return START_NOT_STICKY
                }
                startDownload(url, version)
            }
            else -> stopSelf(startId)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun startDownload(url: String, version: String) {
        if (downloadJob?.isActive == true) return
        val progress = buildProgressNotification(version, 0)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            progress,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
        downloadJob = scope.launch {
            var lastPosted = -1
            val result = checker.downloadApk(url) { pct ->
                if (pct == lastPosted) return@downloadApk
                lastPosted = pct
                notifications.notify(
                    NOTIFICATION_ID,
                    buildProgressNotification(version, pct),
                )
                UpdateDownloadBus.emit(UpdateDownloadEvent.Progress(pct))
            }
            result.fold(
                onSuccess = { file ->
                    prefs().edit().putString(KEY_APK_PATH, file.absolutePath).apply()
                    // 卸掉「正在下载」前台态，保留可点的完成通知。
                    ServiceCompat.stopForeground(this@UpdateDownloadService, ServiceCompat.STOP_FOREGROUND_DETACH)
                    notifications.notify(
                        NOTIFICATION_ID,
                        buildReadyNotification(version),
                    )
                    UpdateDownloadBus.emit(UpdateDownloadEvent.Ready(file.absolutePath))
                    stopSelf()
                },
                onFailure = { err ->
                    val message = err.message?.takeIf { it.isNotBlank() } ?: "下载失败"
                    failAndStop(message)
                },
            )
        }
    }

    private fun installFromDisk() {
        val path = prefs().getString(KEY_APK_PATH, null)
            ?: checker.cachedApkPath()?.absolutePath
        val file = path?.let(::File)
        if (file == null || !file.isFile) {
            notifications.notify(
                NOTIFICATION_ID,
                buildMessageNotification(
                    title = "FishPiX 更新",
                    text = "安装包丢失，请重新下载",
                    ongoing = false,
                ),
            )
            UpdateDownloadBus.emit(UpdateDownloadEvent.Failed("安装包丢失，请重新下载"))
            stopSelf()
            return
        }
        if (checker.installApk(file)) {
            notifications.cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        // 缺「安装未知应用」权限：通知继续挂着，并让应用内说明卡补一句引导。
        notifications.notify(
            NOTIFICATION_ID,
            buildNeedPermissionNotification(),
        )
        UpdateDownloadBus.emit(UpdateDownloadEvent.NeedInstallPermission(file.absolutePath))
        stopSelf()
    }

    private fun failAndStop(message: String) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        notifications.notify(
            NOTIFICATION_ID,
            buildMessageNotification(
                title = "FishPiX 更新失败",
                text = message,
                ongoing = false,
            ),
        )
        UpdateDownloadBus.emit(UpdateDownloadEvent.Failed(message))
        stopSelf()
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "应用更新",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "显示更新包下载进度与安装提醒"
            setShowBadge(false)
        }
        notifications.createNotificationChannel(channel)
    }

    private fun buildProgressNotification(version: String, percent: Int): Notification {
        val label = version.removePrefix("v")
        return baseBuilder()
            .setContentTitle("正在下载 FishPiX $label")
            .setContentText("$percent%")
            .setProgress(100, percent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun buildReadyNotification(version: String): Notification {
        val label = version.removePrefix("v")
        val install = installPendingIntent()
        return baseBuilder()
            .setContentTitle("FishPiX $label")
            .setContentText("安装包已下载完成")
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(false)
            .setContentIntent(install)
            .addAction(0, "安装", install)
            .build()
    }

    private fun buildNeedPermissionNotification(): Notification {
        val settings = PendingIntent.getActivity(
            this,
            REQ_SETTINGS,
            Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:$packageName"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            pendingFlags(),
        )
        val install = installPendingIntent()
        return baseBuilder()
            .setContentTitle("需要允许安装未知应用")
            .setContentText("打开设置允许后，再点这里安装")
            .setOngoing(false)
            .setAutoCancel(false)
            .setContentIntent(install)
            .addAction(0, "打开设置", settings)
            .addAction(0, "安装", install)
            .build()
    }

    private fun buildMessageNotification(
        title: String,
        text: String,
        ongoing: Boolean,
    ): Notification = baseBuilder()
        .setContentTitle(title)
        .setContentText(text)
        .setOngoing(ongoing)
        .setAutoCancel(!ongoing)
        .build()

    private fun baseBuilder(): NotificationCompat.Builder =
        NotificationCompat.Builder(this, CHANNEL_ID)
            // 状态栏小图标必须是白底剪影；用系统下载图标最稳。
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun installPendingIntent(): PendingIntent {
        val intent = Intent(this, UpdateDownloadService::class.java).setAction(ACTION_INSTALL)
        return PendingIntent.getService(this, REQ_INSTALL, intent, pendingFlags())
    }

    private fun pendingFlags(): Int =
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun prefs() =
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    companion object {
        const val ACTION_START = "com.fishpix.app.action.UPDATE_START"
        const val ACTION_INSTALL = "com.fishpix.app.action.UPDATE_INSTALL"
        const val EXTRA_URL = "apk_url"
        const val EXTRA_VERSION = "version"

        private const val CHANNEL_ID = "fishpix_updates"
        private const val NOTIFICATION_ID = 41001
        private const val PREFS = "fishpix_update_download"
        private const val KEY_APK_PATH = "apk_path"
        private const val REQ_INSTALL = 41
        private const val REQ_SETTINGS = 42

        fun start(context: Context, apkUrl: String, versionName: String) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URL, apkUrl)
                putExtra(EXTRA_VERSION, versionName)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
