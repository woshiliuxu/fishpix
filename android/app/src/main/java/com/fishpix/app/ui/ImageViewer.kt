package com.fishpix.app.ui

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fishpix.app.data.FishpiApi
import io.github.neoruaa.glasmio.icons.SfIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** 全屏看图入口：多图时带下标，单图就 `urls` 长度为 1。 */
data class ImageViewerRequest(
    val urls: List<String>,
    val index: Int = 0,
) {
    val safeUrls: List<String>
        get() = urls.map { absoluteUrl(it) }.filter { it.startsWith("https://", ignoreCase = true) }

    val safeIndex: Int
        get() {
            val list = safeUrls
            if (list.isEmpty()) return 0
            return index.coerceIn(0, list.lastIndex)
        }

    companion object {
        fun single(url: String) = ImageViewerRequest(listOf(url), 0)
    }
}

/**
 * 全屏看图：黑底、左右滑多图、双指缩放、保存到相册、点空白关闭。
 * 用 Dialog 盖过顶栏玻璃和底栏，聊天室 / 私信 / 文章共用。
 */
@Composable
fun FishPiImageViewer(
    request: ImageViewerRequest,
    onDismiss: () -> Unit,
) {
    val urls = request.safeUrls
    if (urls.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = request.safeIndex,
        pageCount = { urls.size },
    )
    var pageZoomed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // 翻页后重置缩放态，避免上一页放大锁死翻页。
    LaunchedEffect(pagerState.currentPage) { pageZoomed = false }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                // 放大后禁止翻页，避免和拖动抢手势。
                userScrollEnabled = urls.size > 1 && !pageZoomed,
            ) { page ->
                ZoomableViewerImage(
                    url = urls[page],
                    onZoomedChange = { zoomed ->
                        if (page == pagerState.currentPage) pageZoomed = zoomed
                    },
                    onTapDismiss = onDismiss,
                )
            }

            if (urls.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${urls.size}",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable(enabled = !saving) {
                        if (saving) return@clickable
                        val url = urls.getOrNull(pagerState.currentPage) ?: return@clickable
                        saving = true
                        scope.launch {
                            val result = saveImageToGallery(context, url)
                            saving = false
                            val message = result.fold(
                                onSuccess = { "已保存到相册" },
                                onFailure = { it.message?.takeIf { m -> m.isNotBlank() } ?: "保存失败" },
                            )
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                SfIcon(
                    systemName = "square.and.arrow.down",
                    contentDescription = "保存到相册",
                    tint = Color.White,
                    size = 22.dp,
                )
            }
        }
    }
}

@Composable
fun FishPiImageViewer(url: String, onDismiss: () -> Unit) {
    FishPiImageViewer(request = ImageViewerRequest.single(url), onDismiss = onDismiss)
}

@Composable
private fun ZoomableViewerImage(
    url: String,
    onZoomedChange: (Boolean) -> Unit,
    onTapDismiss: () -> Unit,
) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 点按关闭 / 放大后点按复位。不要用 clickable：会和 Pager 抢拖动手势。
            .pointerInput(url) {
                detectTapGestures(
                    onTap = {
                        if (scale <= 1.01f) onTapDismiss()
                        else {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomedChange(false)
                        }
                    },
                )
            }
            // 未放大时单指左右滑必须留给 HorizontalPager；
            // detectTransformGestures 会把单指 pan 也吃掉，看起来就像「有 4/11 但滑不动」。
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        val zoomed = scale > 1.01f
                        // 双指捏合，或已放大后的拖/捏，才消费事件。
                        if (pressed >= 2 || zoomed) {
                            val next = (scale * event.calculateZoom()).coerceIn(1f, 4f)
                            val pan = event.calculatePan()
                            scale = next
                            offset = if (next > 1f) offset + pan else Offset.Zero
                            onZoomedChange(next > 1.01f)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}

private val galleryHttp by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}

/**
 * 下载远程图并写入系统相册 `Pictures/FishPiX`。
 * minSdk 33，走 MediaStore，不需要申请存储权限。
 */
suspend fun saveImageToGallery(context: Context, url: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val abs = absoluteUrl(url)
        val httpUrl = abs.toHttpUrlOrNull()
            ?: encodeHttpUrl(abs)
            ?: error("图片地址无效")
        val request = Request.Builder()
            .url(httpUrl)
            .header("User-Agent", FishpiApi.BROWSER_UA)
            .header("Referer", FishpiApi.REFERER)
            .build()
        galleryHttp.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("下载失败（${response.code}）")
            val body = response.body ?: error("下载失败")
            val mime = response.header("Content-Type")
                ?.substringBefore(';')
                ?.trim()
                ?.takeIf { it.startsWith("image/") }
                ?: guessImageMime(httpUrl.encodedPath)
            val ext = mime.substringAfter('/', "jpg").ifBlank { "jpg" }
            val resolver = context.applicationContext.contentResolver
            val values = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "fishpix_${System.currentTimeMillis()}.$ext",
                )
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/FishPiX",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法写入相册")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    body.byteStream().use { input -> input.copyTo(out) }
                } ?: error("无法写入相册")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Unit
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
        }
    }
}

/** 把路径里的中文 / emoji 编成 OkHttp 能吃的 HttpUrl。 */
private fun encodeHttpUrl(raw: String): okhttp3.HttpUrl? {
    val uri = android.net.Uri.parse(raw)
    val scheme = uri.scheme ?: return null
    val host = uri.host ?: return null
    val builder = okhttp3.HttpUrl.Builder()
        .scheme(scheme)
        .host(host)
    if (uri.port != -1) builder.port(uri.port)
    uri.pathSegments.forEach { segment ->
        builder.addPathSegment(segment)
    }
    val query = uri.encodedQuery
    if (!query.isNullOrEmpty()) {
        builder.encodedQuery(query)
    }
    return builder.build()
}

private fun guessImageMime(path: String): String = when {
    path.endsWith(".png", true) -> "image/png"
    path.endsWith(".gif", true) -> "image/gif"
    path.endsWith(".webp", true) -> "image/webp"
    path.endsWith(".jpeg", true) || path.endsWith(".jpg", true) -> "image/jpeg"
    else -> "image/jpeg"
}

/** 从已清洗的 Markdown 里抽出全部图片地址，供文章 / 评论组图预览。 */
fun markdownImageUrls(markdown: String): List<String> {
    if (markdown.isBlank()) return emptyList()
    return MarkdownImageRegex.findAll(markdown)
        .map { absoluteUrl(it.groupValues[2]) }
        .filter { it.startsWith("https://", ignoreCase = true) }
        .distinct()
        .toList()
}

private val MarkdownImageRegex = Regex("""!\[([^\]]*)]\(([^)\s]+)\)""")
