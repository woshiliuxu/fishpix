package com.fishpix.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/**
 * 全局 ImageLoader。
 *
 * 默认的 Coil 只带 Bitmap 解码器，遇到 GIF / 动态 WebP 只会取**第一帧**，
 * 所以聊天里的 GIF 表情发出去看着就是一张不会动的静态图。
 * 这里注册 `ImageDecoderDecoder`（API 28+ 的 ImageDecoder，支持 GIF 与动态 WebP），
 * 配合 `coil-gif` 依赖，动图就会真的播起来。
 *
 * 另外注册 `SvgDecoder`：勋章图接口返回 `image/svg+xml`，没有它 AsyncImage 会解码失败。
 * `/me/medals/image` 要 Bearer，所以 OkHttp 拦截器会附带当前 accessToken。
 *
 * Coil 2 的 `AsyncImage` 默认从 `Coil.imageLoader(context)` 取实例，
 * 而它会优先用 Application 实现的 `ImageLoaderFactory`，所以这里不需要别处再注入。
 */
class FishPiApplication : Application(), ImageLoaderFactory {

    /**
     * 由 [MainActivity] 在创建 [AppContainer] 后注入。
     * ImageLoader 创建早于容器，只能用可变回调读最新 token，避免每次从加密盘解密。
     */
    @Volatile
    var accessTokenProvider: (() -> String?)? = null

    override fun onCreate() {
        super.onCreate()
        // 对齐 UniApp getAppClientInfo：`平台/应用名v版本`（网页按第一个 / 切成品牌+版本展示）。
        // 不要写成 Android/FishPiX/3.0.7 —— 第三段会被网页并进版本串，也不符合 API「品牌/版本」。
        com.fishpix.app.data.FishpiApi.CLIENT_TAG =
            "Android/FishPiXv${BuildConfig.VERSION_NAME}"
    }

    private val authClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val token = accessTokenProvider?.invoke()?.takeIf { it.isNotBlank() }
                // 摸鱼派图床（pic/img.fishpi.cn）会校验 Referer / UA，缺了就 403，
                // 文章正文和私信里的图会整片空白。对齐 API 客户端的浏览器头。
                val builder = chain.request().newBuilder()
                    .header("User-Agent", com.fishpix.app.data.FishpiApi.BROWSER_UA)
                    .header("Referer", com.fishpix.app.data.FishpiApi.REFERER)
                if (token != null) {
                    builder.header("Authorization", "Bearer $token")
                }
                chain.proceed(builder.build())
            })
            .build()
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { authClient }
            .components {
                add(ImageDecoderDecoder.Factory())
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .build()

    /**
     * 头像专用：只解第一帧，不播动图。
     *
     * 除了这个实例，全站只有一个 ImageLoader（上面那个，带动图解码）。头像不走它，
     * 因为只要有**一个**用户的头像是 GIF，[AsyncImage] 就会一直以动画帧率请求重绘，
     * 整个窗口每帧重画一遍 —— 实测聊天室静止掉到 20fps、100% 帧超预算，
     * 文章列表（同一个头像）也跟着掉。
     *
     * 没有 `add(ImageDecoderDecoder.Factory())` 就是用默认的 `BitmapFactoryDecoder`，
     * 它解 GIF 只返回第一帧，正是头像要的效果。
     */
    val stillImageLoader: ImageLoader by lazy {
        ImageLoader.Builder(this)
            .okHttpClient { authClient }
            .crossfade(true)
            .build()
    }
}
