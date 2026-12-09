package com.fishpix.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** 前台下载服务 → UI：失败时再弹出说明卡；进度主要走系统通知。 */
sealed interface UpdateDownloadEvent {
    data class Progress(val percent: Int) : UpdateDownloadEvent
    data class Ready(val path: String) : UpdateDownloadEvent
    data class Failed(val message: String) : UpdateDownloadEvent
    data class NeedInstallPermission(val path: String) : UpdateDownloadEvent
}

object UpdateDownloadBus {
    private val _events = MutableSharedFlow<UpdateDownloadEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<UpdateDownloadEvent> = _events.asSharedFlow()

    fun emit(event: UpdateDownloadEvent) {
        _events.tryEmit(event)
    }
}
