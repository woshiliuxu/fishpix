package com.fishpix.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/** 一张准备好上传的图片。 */
data class PreparedImage(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    /** 动图（GIF）不压缩，原样上传，否则它会变成一张静态图。 */
    val animated: Boolean = false,
)

/**
 * 上传前的图片处理：解码 → 缩放到长边 2048 → 压成 JPEG / PNG。
 *
 * 必须在 IO 线程跑（方法本身是 suspend + `withContext(IO)`），
 * 一张 4000×3000 的照片解码 + 缩放要几十毫秒，放主线程必掉帧。
 *
 * 两条特例：
 * - **GIF 原样上传**。聊天室一半的图是表情包动图，重新编码会把动画压没。
 * - **带透明通道的图存 PNG**。照片转 JPEG 没问题，但透明表情包 / 截图边框转 JPEG
 *   会变成黑底，这是肉眼一眼能看出来的错误。
 */
class ImagePipeline(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun prepare(uri: Uri): PreparedImage = withContext(Dispatchers.IO) {
        val header = readHeader(uri, 6)
        val isGif = header != null &&
            (header.copyOfRange(0, minOf(3, header.size)).decodeToString() == "GIF")

        if (isGif) {
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw UploadException("读不到这张图片")
            if (bytes.size > MaxUploadBytes) {
                throw UploadException("动图超过 20MB，换一张小一点的吧")
            }
            return@withContext PreparedImage(
                bytes = bytes,
                fileName = fileName("gif"),
                mimeType = "image/gif",
                width = 0,
                height = 0,
                animated = true,
            )
        }

        val bitmap = decodeScaled(uri)
            ?: throw UploadException("这张图片打不开，可能格式不支持")
        val hasAlpha = bitmap.hasAlpha()
        val format = if (hasAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val mime = if (hasAlpha) "image/png" else "image/jpeg"
        val extension = if (hasAlpha) "png" else "jpg"

        var quality = 88
        var bytes = compress(bitmap, format, quality)
        // 极端情况（超长截图等）：先降质量，还超就再缩一半。
        if (bytes.size > MaxUploadBytes && format == Bitmap.CompressFormat.JPEG) {
            quality = 70
            bytes = compress(bitmap, format, quality)
        }
        if (bytes.size > MaxUploadBytes) {
            val half = Bitmap.createScaledBitmap(
                bitmap,
                max(1, bitmap.width / 2),
                max(1, bitmap.height / 2),
                true,
            )
            bytes = compress(half, format, quality)
        }
        if (bytes.size > MaxUploadBytes) {
            throw UploadException("这张图片压到最小还是超过 20MB，换一张吧")
        }
        Log.i(TAG, "准备上传：${bitmap.width}x${bitmap.height} → ${bytes.size / 1024}KB ($mime)")

        PreparedImage(
            bytes = bytes,
            fileName = fileName(extension),
            mimeType = mime,
            width = bitmap.width,
            height = bitmap.height,
        )
    }

    /**
     * 解码并按长边缩放。
     *
     * 用 [ImageDecoder] 的 `setTargetSize` 在**解码阶段**就缩小，而不是先解出全尺寸再 scale：
     * 一张 8000×6000 的原图解出来就是 190MB，低端机直接 OOM。
     * ImageDecoder 同时会自动按 EXIF 方向旋转，不需要再单独读 ExifInterface。
     */
    private fun decodeScaled(uri: Uri): Bitmap? = runCatching {
        val source = ImageDecoder.createSource(resolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // 默认是 HARDWARE 位图，压缩前必须先读回内存，这里直接用软件位图更稳。
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val longest = max(width, height)
            if (longest > MaxEdge) {
                val scale = MaxEdge.toFloat() / longest
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }
    }.onFailure { Log.w(TAG, "解码失败：${it.javaClass.simpleName} ${it.message}") }.getOrNull()

    private fun compress(bitmap: Bitmap, format: Bitmap.CompressFormat, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(format, quality, out)
        return out.toByteArray()
    }

    private fun readHeader(uri: Uri, count: Int): ByteArray? = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(count)
            val read = input.read(buffer)
            if (read <= 0) null else buffer.copyOfRange(0, read)
        }
    }.getOrNull()

    private fun fileName(extension: String): String =
        "fishpix_${System.currentTimeMillis()}_${Random.nextInt(1000)}.$extension"

    private companion object {
        const val TAG = "FishPiX-Image"
        /** 服务端限制 20MB。 */
        const val MaxUploadBytes = 20 * 1024 * 1024
        /** 长边上限：2048 足够在手机上放大看，再大只是白花流量和服务端空间。 */
        const val MaxEdge = 2048
    }
}

/** 图片处理阶段可以直接展示给用户的失败原因。 */
class UploadException(override val message: String) : Exception(message)
