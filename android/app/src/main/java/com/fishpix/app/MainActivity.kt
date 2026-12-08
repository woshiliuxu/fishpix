package com.fishpix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.fishpix.app.ui.FishPiApp
import com.fishpix.app.ui.FpsMeter
import com.fishpix.app.ui.FpsOverlay

class MainActivity : ComponentActivity() {

    private val fpsMeter = FpsMeter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        // Coil 拉 /me/medals/image 等需 Bearer 的资源时走同一份会话令牌。
        (application as FishPiApplication).accessTokenProvider = {
            container.session.tokenOrNull()
        }
        // 帧率面板只在 debug 包出现，release 不注册监听（零开销）。
        val showFps = BuildConfig.DEBUG
        if (showFps) fpsMeter.attach(window)
        setContent {
            Box(modifier = Modifier.fillMaxSize()) {
                FishPiApp(container = container)
                if (showFps) FpsOverlay(meter = fpsMeter)
            }
        }
    }

    override fun onDestroy() {
        if (BuildConfig.DEBUG) fpsMeter.detach(window)
        super.onDestroy()
    }
}
