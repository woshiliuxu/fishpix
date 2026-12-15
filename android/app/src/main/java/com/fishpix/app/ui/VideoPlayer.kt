package com.fishpix.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.fishpix.app.R
import io.github.neoruaa.glasmio.icons.SfIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** 正文清洗后，视频块用这一行标记，形态和图片 Markdown 一样是独立块。 */
internal const val VIDEO_MARKER_PREFIX = "@@FISHpiX_VIDEO@@"

private const val VIDEO_LOG_TAG = "FishPiX-Video"

private const val BILIBILI_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/120.0.0.0 Mobile Safari/537.36"

/** B 站视频标识：`bvid` 用于拉标题/封面/播放地址，也用于「在 B 站打开」。 */
internal data class BilibiliVideo(
    val bvid: String,
    val aid: String? = null,
    val cid: String? = null,
    val page: Int = 1,
)

/** 全屏播放请求：B 站视频解析官方 MP4 直链，普通视频直接用原始 URL。 */
internal data class VideoPlayRequest(
    val rawUrl: String,
    val bilibili: BilibiliVideo? = null,
)

/** 点击正文里的「B站链接」时让对应视频卡片在原位开始播放。 */
internal data class InlineVideoTrigger(
    val bvid: String?,
    val url: String,
    val nonce: Int,
)

/**
 * 识别 B 站播放器 / 视频页链接。
 *
 * - `player.bilibili.com/player.html?...bvid=...`：文章里 iframe 的原地址；
 * - `www.bilibili.com/video/BV...`：正文里的「B站链接」或评论里的视频页。
 */
internal fun parseBilibiliVideo(raw: String): BilibiliVideo? {
    val url = raw.trim().replace("&amp;", "&").replace("&#38;", "&")
    if (!url.startsWith("http://", ignoreCase = true) &&
        !url.startsWith("https://", ignoreCase = true)
    ) {
        return null
    }
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host != "bilibili.com" &&
        host != "player.bilibili.com" &&
        !host.endsWith(".bilibili.com")
    ) {
        return null
    }
    val queryBv = uri.getQueryParameter("bvid")
        ?.trim()
        ?.takeIf { it.startsWith("BV", ignoreCase = true) }
    val pathBv = Regex("""/video/(BV[0-9A-Za-z]+)""", RegexOption.IGNORE_CASE)
        .find(uri.path.orEmpty())
        ?.groupValues
        ?.getOrNull(1)
        ?.takeIf { it.startsWith("BV", ignoreCase = true) }
    val rawBv = queryBv ?: pathBv ?: return null
    val bvid = "BV" + rawBv.substring(2)
    val aid = uri.getQueryParameter("aid")?.trim()?.takeIf { it.isNotBlank() }
    val cid = uri.getQueryParameter("cid")?.trim()?.takeIf { it.isNotBlank() }
    val page = (uri.getQueryParameter("p") ?: uri.getQueryParameter("page"))
        ?.toIntOrNull()
        ?.takeIf { it > 0 }
        ?: 1
    return BilibiliVideo(bvid = bvid, aid = aid, cid = cid, page = page)
}

/** `<video src="...mp4">` 这类直链视频，用 Media3 直接播放。 */
internal fun isDirectVideoUrl(raw: String): Boolean {
    val path = runCatching { Uri.parse(raw.trim()).path }.getOrNull()?.lowercase().orEmpty()
    val clean = path.substringBefore(';')
    return listOf(".mp4", ".webm", ".mov", ".m3u8", ".mkv").any { clean.endsWith(it) }
}

private data class BilibiliInfo(
    val title: String,
    val cover: String,
    val pages: Map<Int, String>,
    val defaultCid: String?,
) {
    fun cidFor(page: Int): String? = pages[page] ?: defaultCid
}

/**
 * 通过 B 站公开接口拿标题 / 封面 / cid / 720p MP4 地址。
 * Media3 负责播放（官方 PlayerView 控件），这里只负责把播放地址取回来。
 */
private object BilibiliVideoStore {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
    private val cache = ConcurrentHashMap<String, BilibiliInfo>()

    fun cached(bvid: String): BilibiliInfo? = cache[bvid]

    suspend fun info(bvid: String): BilibiliInfo? = withContext(Dispatchers.IO) {
        cache[bvid]?.let { return@withContext it }
        runCatching {
            val request = Request.Builder()
                .url("https://api.bilibili.com/x/web-interface/view?bvid=$bvid")
                .header("User-Agent", BILIBILI_UA)
                .header("Referer", "https://www.bilibili.com/")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val json = JSONObject(response.body?.string().orEmpty())
                if (json.optInt("code") != 0) return@runCatching null
                val data = json.optJSONObject("data") ?: return@runCatching null
                val title = data.optString("title").trim()
                val cover = data.optString("pic").trim()
                    .replaceFirst("http://", "https://")
                val pages = mutableMapOf<Int, String>()
                data.optJSONArray("pages")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val pg = arr.optJSONObject(i) ?: continue
                        val pageNo = pg.optInt("page")
                        val cid = pg.optLong("cid")
                        if (pageNo > 0 && cid > 0) pages[pageNo] = cid.toString()
                    }
                }
                val defaultCid = data.optLong("cid").takeIf { it > 0 }?.toString()
                if (defaultCid == null && pages.isEmpty()) return@runCatching null
                BilibiliInfo(title, cover, pages, defaultCid).also { cache[bvid] = it }
            }
        }.getOrNull()
    }

    /** 官方 html5 播放地址：720p 单文件 MP4（带 Referer/UA 可正常播放）。 */
    suspend fun playUrl(bvid: String, cid: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.bilibili.com/x/player/playurl" +
                "?bvid=$bvid&cid=$cid&qn=64&fnval=1&platform=html5&high_quality=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", BILIBILI_UA)
                .header("Referer", "https://www.bilibili.com/")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val json = JSONObject(response.body?.string().orEmpty())
                if (json.optInt("code") != 0) return@runCatching null
                val data = json.optJSONObject("data") ?: return@runCatching null
                val durl = data.optJSONArray("durl") ?: return@runCatching null
                val first = durl.optJSONObject(0) ?: return@runCatching null
                first.optString("url").trim()
                    .takeIf { it.startsWith("http") }
                    ?.replaceFirst("http://", "https://")
            }
        }.getOrNull()
    }
}

private suspend fun resolveVideoUrl(bili: BilibiliVideo): String? {
    val info = BilibiliVideoStore.info(bili.bvid)
    val cid = bili.cid?.takeIf { it.isNotBlank() } ?: info?.cidFor(bili.page) ?: return null
    return BilibiliVideoStore.playUrl(bili.bvid, cid)
}

// ───────────────────────────── 气泡 / 通用小件 ─────────────────────────────
//
// 气泡规则（写进 AGENTS.md）：不能只设 fontSize 让 Text 继承主题行高（20~24sp），
// 否则小字在行框里偏下，上方留白明显比下方多。气泡统一用「固定高度 + 垂直居中 +
// lineHeight = fontSize + includeFontPadding=false」，保证上下留白严格相等。

private fun videoTextStyle(
    fontSize: TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = fontSize,
): TextStyle = TextStyle(
    color = color,
    fontSize = fontSize,
    lineHeight = lineHeight,
    fontWeight = fontWeight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
private fun VideoPill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = Color(0x99000000),
    onClick: (() -> Unit)? = null,
    height: Dp = 22.dp,
    horizontalPadding: Dp = 8.dp,
    fontSize: TextUnit = 11.sp,
    fontWeight: FontWeight = FontWeight.Medium,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = videoTextStyle(fontSize, Color.White, fontWeight),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun VideoRoundPill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = Color(0x99000000),
    onClick: () -> Unit,
    height: Dp = 28.dp,
    horizontalPadding: Dp = 10.dp,
    fontSize: TextUnit = 12.sp,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = videoTextStyle(fontSize, Color.White, FontWeight.Medium),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun OverlayCloseButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 40.dp,
    iconSize: Dp = 17.dp,
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        SfIcon(
            systemName = "xmark",
            contentDescription = contentDescription,
            size = iconSize,
            tint = Color.White,
        )
    }
}

// ───────────────────────────── Media3 播放器 ─────────────────────────────

/**
 * 创建并管理 ExoPlayer：切到别的地址 / 关闭时自动释放；播放失败回调 onError。
 * 用 Media3 官方 PlayerView（见 res/layout/fishpix_player_view.xml，TextureView 渲染）。
 */
@Composable
private fun rememberVideoPlayer(
    sourceUrl: String?,
    bilibili: Boolean,
    restartKey: Any?,
    onError: () -> Unit,
): ExoPlayer? {
    val context = LocalContext.current
    val errorState = rememberUpdatedState(onError)
    val lifecycleOwner = LocalLifecycleOwner.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(sourceUrl, restartKey) {
        val url = sourceUrl
        if (url == null) {
            player = null
            onDispose { }
        } else {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(BILIBILI_UA)
                .setAllowCrossProtocolRedirects(true)
                .apply {
                    if (bilibili) {
                        setDefaultRequestProperties(
                            mapOf(
                                "Referer" to "https://www.bilibili.com/",
                                "User-Agent" to BILIBILI_UA,
                            ),
                        )
                    }
                }
            val exo = ExoPlayer.Builder(context).build().apply {
                setMediaSource(
                    ProgressiveMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(MediaItem.fromUri(url)),
                )
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        Log.w(VIDEO_LOG_TAG, "player error code=${error.errorCodeName}", error)
                        errorState.value()
                    }
                })
                prepare()
                playWhenReady = true
            }
            player = exo
            onDispose {
                if (player === exo) player = null
                exo.release()
            }
        }
    }

    // 切后台暂停，回前台续播。
    DisposableEffect(lifecycleOwner, player) {
        val exo = player
        if (exo == null) {
            onDispose { }
        } else {
            var resumeOnForeground = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        if (exo.isPlaying) {
                            resumeOnForeground = true
                            exo.pause()
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        if (resumeOnForeground) {
                            resumeOnForeground = false
                            exo.play()
                        }
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }
    return player
}

/** 官方 PlayerView：自带播放/暂停、进度条、时间、缓冲指示。 */
@Composable
private fun PlayerSurface(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx)
                .inflate(R.layout.fishpix_player_view, null) as PlayerView).apply {
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) {
                view.player = player
                view.showController()
            }
        },
        onRelease = { view -> view.player = null },
    )
}

// ───────────────────────────── 文章内视频卡片 ─────────────────────────────

/**
 * 文章正文里的视频卡片：封面 + 标题，点击后在卡片原位播放；右上角「放大」进全屏，
 * 「关闭」回到封面。
 */
@Composable
internal fun VideoCard(
    url: String,
    modifier: Modifier = Modifier,
    inlineTrigger: InlineVideoTrigger? = null,
) {
    val context = LocalContext.current
    val bili = remember(url) { parseBilibiliVideo(url) }
    val bvid = bili?.bvid
    val isBili = bili != null
    var meta by remember(bvid) { mutableStateOf(bvid?.let { BilibiliVideoStore.cached(it) }) }
    LaunchedEffect(bvid) {
        if (bvid != null && meta == null) {
            meta = BilibiliVideoStore.info(bvid)
        }
    }

    var started by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var attempt by remember(url) { mutableStateOf(0) }
    var sourceUrl by remember(url) { mutableStateOf<String?>(null) }
    var fullscreen by remember(url) { mutableStateOf(false) }
    val bringIntoView = remember { BringIntoViewRequester() }

    // 拿起播放地址：B 站先解析官方 MP4 直链，普通视频直接用 url。
    LaunchedEffect(started, attempt) {
        if (!started) {
            sourceUrl = null
            return@LaunchedEffect
        }
        failed = false
        sourceUrl = null
        val resolved = if (bili != null) resolveVideoUrl(bili) else url.takeIf { it.isNotBlank() }
        if (resolved == null) {
            failed = true
        } else {
            sourceUrl = resolved
        }
    }
    val player = rememberVideoPlayer(
        sourceUrl = sourceUrl,
        bilibili = isBili,
        restartKey = attempt,
        onError = { failed = true },
    )

    // 正文里的「B站链接」：滚到这张卡片并在原位开始播放。
    LaunchedEffect(inlineTrigger) {
        val trigger = inlineTrigger ?: return@LaunchedEffect
        val hit = (!trigger.bvid.isNullOrBlank() && trigger.bvid.equals(bvid, ignoreCase = true)) ||
            trigger.url == url
        if (hit) {
            started = true
            failed = false
            attempt += 1
            runCatching { bringIntoView.bringIntoView() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .bringIntoViewRequester(bringIntoView)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF16171B)),
    ) {
        when {
            !started -> {
                VideoCoverContent(
                    meta = meta,
                    isBili = isBili,
                    modifier = Modifier.matchParentSize(),
                    onClick = {
                        failed = false
                        started = true
                        attempt += 1
                    },
                )
            }

            failed -> {
                VideoCoverContent(
                    meta = meta,
                    isBili = isBili,
                    modifier = Modifier.matchParentSize(),
                    onClick = null,
                )
                VideoFailedOverlay(
                    bvid = bvid,
                    modifier = Modifier.matchParentSize(),
                    onRetry = {
                        failed = false
                        attempt += 1
                    },
                    onOpenBilibili = { bvid?.let { context.openInBilibili(it) } },
                )
            }

            player != null -> {
                if (fullscreen) {
                    // 全屏浮层快照；原位不再挂同一个播放器画面，避免争夺视频输出。
                    VideoCoverContent(
                        meta = meta,
                        isBili = isBili,
                        modifier = Modifier.matchParentSize(),
                        onClick = null,
                    )
                } else {
                    PlayerSurface(player = player, modifier = Modifier.matchParentSize())
                }
                VideoPill(
                    text = if (isBili) "B站视频" else "视频",
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    background = if (isBili) Color(0xE6FB7299) else Color(0xCC3A3A3E),
                )
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VideoRoundPill(
                        text = "放大",
                        onClick = { fullscreen = true },
                    )
                    OverlayCloseButton(
                        contentDescription = "关闭视频",
                        onClick = {
                            started = false
                            failed = false
                            fullscreen = false
                            sourceUrl = null
                        },
                        buttonSize = 28.dp,
                        iconSize = 12.dp,
                    )
                }
            }

            else -> {
                // 正在解析播放地址
                VideoCoverContent(
                    meta = meta,
                    isBili = isBili,
                    modifier = Modifier.matchParentSize(),
                    onClick = null,
                )
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(34.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                )
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OverlayCloseButton(
                        contentDescription = "关闭视频",
                        onClick = {
                            started = false
                            failed = false
                            sourceUrl = null
                        },
                        buttonSize = 28.dp,
                        iconSize = 12.dp,
                    )
                }
            }
        }
    }

    if (fullscreen && player != null) {
        FullscreenPlayerDialog(
            player = player,
            bilibili = bili,
            onDismiss = { fullscreen = false },
        )
    }
}

@Composable
private fun VideoFailedOverlay(
    bvid: String?,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
    onOpenBilibili: () -> Unit,
) {
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.70f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (bvid != null) "视频加载失败，可在 B 站打开观看" else "视频加载失败",
                style = videoTextStyle(12.5.sp, Color.White.copy(alpha = 0.92f)),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoRoundPill(
                    text = "重试",
                    background = Color(0xCC3A3A3E),
                    onClick = onRetry,
                )
                if (bvid != null) {
                    VideoRoundPill(
                        text = "在 B 站打开",
                        background = Color(0xE6FB7299),
                        onClick = onOpenBilibili,
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoCoverContent(
    meta: BilibiliInfo?,
    isBili: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    Box(
        modifier = modifier
            .background(Color(0xFF16171B))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        val cover = meta?.cover.orEmpty()
        if (cover.isNotBlank()) {
            AsyncImage(
                model = cover,
                contentDescription = meta?.title?.takeIf { it.isNotBlank() } ?: "视频封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.10f),
                            0.55f to Color.Black.copy(alpha = 0.16f),
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.22f, size.height * 0.12f)
                    lineTo(size.width * 0.88f, size.height * 0.50f)
                    lineTo(size.width * 0.22f, size.height * 0.88f)
                    close()
                }
                drawPath(path, color = Color(0xFF16171B))
            }
        }
        VideoPill(
            text = if (isBili) "B站视频" else "视频",
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            background = if (isBili) Color(0xE6FB7299) else Color(0xCC3A3A3E),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            val title = meta?.title?.takeIf { it.isNotBlank() }
                ?: if (isBili) "点击播放 B 站视频" else "点击播放视频"
            Text(
                text = title,
                style = videoTextStyle(
                    fontSize = 13.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ───────────────────────────── 全屏播放器 ─────────────────────────────

@Composable
private fun LockLandscape() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation =
                previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

private val fullscreenDialogProperties = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false,
    dismissOnClickOutside = false,
)

/** 卡片「放大」后的全屏浮层：复用卡片里的同一个播放器，无缝续播。 */
@Composable
private fun FullscreenPlayerDialog(
    player: ExoPlayer,
    bilibili: BilibiliVideo?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    LockLandscape()
    Dialog(onDismissRequest = onDismiss, properties = fullscreenDialogProperties) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            PlayerSurface(player = player, modifier = Modifier.fillMaxSize())
            Box(modifier = Modifier.matchParentSize().systemBarsPadding()) {
                val bvid = bilibili?.bvid
                if (bvid != null) {
                    VideoRoundPill(
                        text = "在 B 站打开",
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                        background = Color(0x99000000),
                        onClick = { context.openInBilibili(bvid) },
                        height = 32.dp,
                        horizontalPadding = 12.dp,
                        fontSize = 12.5.sp,
                    )
                }
                OverlayCloseButton(
                    contentDescription = "关闭视频",
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                )
            }
        }
    }
}

/** 正文 / 评论里没有对应卡片时，点「B站链接」等直接全屏播放。 */
@Composable
internal fun VideoPlayerDialog(
    request: VideoPlayRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val bili = remember(request) { request.bilibili ?: parseBilibiliVideo(request.rawUrl) }
    var attempt by remember(request) { mutableStateOf(0) }
    var sourceUrl by remember(request) { mutableStateOf<String?>(null) }
    var failed by remember(request) { mutableStateOf(false) }

    LaunchedEffect(request, attempt) {
        failed = false
        sourceUrl = null
        val resolved = if (bili != null) {
            resolveVideoUrl(bili)
        } else {
            request.rawUrl.takeIf { it.isNotBlank() }
        }
        if (resolved == null) {
            failed = true
        } else {
            sourceUrl = resolved
        }
    }
    val player = rememberVideoPlayer(
        sourceUrl = sourceUrl,
        bilibili = bili != null,
        restartKey = attempt,
        onError = { failed = true },
    )
    LockLandscape()
    Dialog(onDismissRequest = onDismiss, properties = fullscreenDialogProperties) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            when {
                failed -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "视频加载失败",
                            style = videoTextStyle(15.sp, Color.White, FontWeight.Medium),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (bili != null) "可在 B 站打开观看" else "请检查网络后重试",
                            style = videoTextStyle(12.sp, Color.White.copy(alpha = 0.65f)),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VideoRoundPill(
                                text = "重试",
                                background = Color(0xCC3A3A3E),
                                onClick = {
                                    failed = false
                                    attempt += 1
                                },
                                height = 32.dp,
                                horizontalPadding = 14.dp,
                                fontSize = 12.5.sp,
                            )
                            val bvid = bili?.bvid
                            if (bvid != null) {
                                VideoRoundPill(
                                    text = "在 B 站打开",
                                    background = Color(0xE6FB7299),
                                    onClick = { context.openInBilibili(bvid) },
                                    height = 32.dp,
                                    horizontalPadding = 14.dp,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                }

                player != null -> {
                    PlayerSurface(player = player, modifier = Modifier.fillMaxSize())
                }

                else -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center).size(36.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                    )
                }
            }

            Box(modifier = Modifier.matchParentSize().systemBarsPadding()) {
                val bvid = bili?.bvid
                if (bvid != null) {
                    VideoRoundPill(
                        text = "在 B 站打开",
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                        background = Color(0x99000000),
                        onClick = { context.openInBilibili(bvid) },
                        height = 32.dp,
                        horizontalPadding = 12.dp,
                        fontSize = 12.5.sp,
                    )
                }
                OverlayCloseButton(
                    contentDescription = "关闭视频",
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                )
            }
        }
    }
}

/** 优先拉起 B 站 App，没装或调用失败再交给浏览器。 */
private fun Context.openInBilibili(bvid: String) {
    val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("bilibili://video/$bvid")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val webIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://www.bilibili.com/video/$bvid/"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { startActivity(appIntent) }.isFailure) {
        runCatching { startActivity(webIntent) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
