package com.fishpix.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** `POST /api/v3/uploads/tickets` 的返回。 */
data class UploadTicket(
    val ticket: String,
    val tokenType: String,
    val uploadUrl: String,
    val fieldName: String,
    val expiresIn: Long,
)

/**
 * 图片上传。
 *
 * 两条路径，优先 v3、必要时回退 v1：
 *
 * 1. **v3**（`POST /api/v3/uploads/tickets` → multipart 直传 `uploadURL`）是文档里的正规做法，
 *    文件走 `pic.fishpi.cn`，不经过主站。
 * 2. **v1**（`POST https://fishpi.cn/upload`，字段 `file[]` + `formData.apiKey`）是 1.x 用了很久的
 *    老接口，交给 `UploadRepository` 兜底。
 *
 * 为什么要兜底：v3 上传需要 `uploads.write` 权限，而**老登录令牌没有这个权限**（文档原话
 * 「已有登录令牌需重新登录获取 uploads.write」），服务端会回 403；上传服务未启用时回 503。
 * 这两种情况都不是网络故障，重试 v3 永远不会成功，回退 v1 才能让老登录态也发得出图。
 *
 * 只在「确定不是网络问题」时回退：网络异常直接抛给上层重试，避免同一张图被上传两次。
 */
class UploadRepository(
    private val api: FishpiApi,
    private val tokenProvider: () -> String?,
) {
    // 上传走独立 client：图片是几十 KB 到几 MB 的写请求，需要比普通接口宽松的写超时，
    // 也不能共用主 client（它会带 Authenticator 与缓存拦截器，对二进制上传毫无意义）。
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * 上传一张图，返回可公开访问的 URL。
     *
     * @param bytes 已压缩好的图片字节（压缩在主线程之外完成，见 [ImagePipeline]）
     * @param fileName 文件名。**必须和 multipart 里报的名字一致**——v1 的响应
     *   `data.succMap` 用它当 key，名字对不上就取不到 URL。
     */
    suspend fun uploadImage(bytes: ByteArray, fileName: String, mimeType: String): String {
        val mediaType = mimeType.toMediaType()

        // 1. 先试 v3 票据上传。
        try {
            return uploadViaTicket(bytes, fileName, mediaType)
        } catch (error: Exception) {
            // 只有「这条路本身走不通」才回退：网络异常直接抛给上层重试，
            // 否则同一张图可能被传两遍。
            if (!canFallBack(error)) throw error
            Log.w(TAG, "v3 上传不可用（${describe(error)}），回退老接口")
        }

        // 2. 回退 v1 老接口。
        return uploadViaLegacy(bytes, fileName, mediaType)
    }

    /** v3：取票据 → multipart 直传 `pic.fishpi.cn`。 */
    private suspend fun uploadViaTicket(
        bytes: ByteArray,
        fileName: String,
        mediaType: okhttp3.MediaType,
    ): String {
        val ticket = api.getUploadTicket()
        val auth = "${ticket.tokenType.ifBlank { "Bearer" }} ${ticket.ticket}".trim()
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(ticket.fieldName, fileName, bytes.toRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url(ticket.uploadUrl)
            .header("Authorization", auth)
            .header("User-Agent", FishpiApi.BROWSER_UA)
            .post(body)
            .build()
        val (code, raw) = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        }
        if (code !in 200..299) {
            throw ApiException("upload_http_$code", code, "上传失败（HTTP $code）")
        }
        return extractUrl(raw, fileName)
            ?: throw ApiException("upload_no_url", code, "上传成功但响应里没有文件地址")
    }

    /** v1：`POST /upload`，字段 `file[]` + `apiKey`。1.x 长期在用。 */
    private suspend fun uploadViaLegacy(
        bytes: ByteArray,
        fileName: String,
        mediaType: okhttp3.MediaType,
    ): String {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw ApiException("not_logged_in", 401, "请先登录后再上传图片")
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file[]", fileName, bytes.toRequestBody(mediaType))
            .addFormDataPart("apiKey", token)
            .build()
        val request = Request.Builder()
            .url(LEGACY_UPLOAD_URL)
            .header("User-Agent", FishpiApi.BROWSER_UA)
            .header("Origin", FishpiApi.ORIGIN)
            .header("Referer", FishpiApi.REFERER)
            .post(body)
            .build()
        val (code, raw) = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        }
        if (code !in 200..299) {
            throw ApiException("upload_http_$code", code, "上传失败（HTTP $code）")
        }
        return extractUrl(raw, fileName)
            ?: run {
                // 解析不出来时把响应前 400 字符带进日志，用户报问题时能看到服务端到底回了什么。
                Log.w(TAG, "上传响应无法解析：${raw.take(400)}")
                throw ApiException("upload_no_url", code, "上传成功但响应里没有文件地址")
            }
    }

    /** 只有「这条路本身走不通」才回退，网络异常一律上抛。 */
    private fun canFallBack(error: Exception): Boolean = when {
        error is ApiException -> error.httpCode in setOf(403, 404, 503)
            || error.apiCode.startsWith("upload_")
        error is java.io.IOException -> false
        else -> false
    }

    private fun describe(error: Exception): String =
        if (error is ApiException) "${error.apiCode}/${error.httpCode}" else error.javaClass.simpleName

    /**
     * 从上传响应里取文件地址。
     *
     * 不同部署 / 不同版本的返回形态并不统一，所以按可能性从高到低试：
     * `data.succMap`（v1 老格式，key 是文件名）→ `data.url|fileUrl|src` → `data` 本身是字符串
     * → 顶层 `url` → 兜底递归找第一个像图片地址的字符串。
     */
    private fun extractUrl(raw: String, fileName: String): String? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val data = root.opt("data")

        if (data is JSONObject) {
            val succMap = data.optJSONObject("succMap")
            if (succMap != null) {
                // 先精确匹配文件名；取不到就按「值像地址」随便拿第一个——
                // 服务端可能把文件名里的空格 / 括号改写掉，精确匹配会失效。
                absolute(succMap.optString(fileName))?.let { return it }
                succMap.keys().forEach { key ->
                    absolute(succMap.optString(key))?.let { return it }
                }
            }
            for (key in URL_KEYS) {
                absolute(data.optString(key))?.let { return it }
            }
            // 少数部署回 `data.urls: []`
            (data.opt("urls") as? JSONArray)?.let { arr ->
                for (i in 0 until arr.length()) {
                    absolute(arr.optString(i))?.let { return it }
                }
            }
        }
        if (data is String) absolute(data)?.let { return it }
        for (key in URL_KEYS) {
            absolute(root.optString(key))?.let { return it }
        }
        return deepFindUrl(root)
    }

    /** 相对路径补成绝对地址；只认 http(s) 与以 `/` 开头的路径。 */
    private fun absolute(value: String?): String? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        if (text.startsWith("http://") || text.startsWith("https://")) return text
        if (text.startsWith("/")) return "https://fishpi.cn$text"
        return null
    }

    /** 兜底：在响应里递归找第一个像图片地址的字符串（最多三层，避免遍历大对象）。 */
    private fun deepFindUrl(node: Any?, depth: Int = 0): String? {
        if (depth > 3) return null
        when (node) {
            is JSONObject -> {
                node.keys().forEach { key ->
                    deepFindUrl(node.opt(key), depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    deepFindUrl(node.opt(i), depth + 1)?.let { return it }
                }
            }
            is String -> {
                val url = absolute(node) ?: return null
                val looksLikeImage = IMAGE_EXTENSIONS.any { url.contains(it, ignoreCase = true) }
                if (looksLikeImage) return url
            }
        }
        return null
    }

    private companion object {
        const val TAG = "FishPiX-Upload"

        /** 1.x 长期在用、已被验证可用的老上传入口。 */
        const val LEGACY_UPLOAD_URL = "https://fishpi.cn/upload"

        val URL_KEYS = listOf("url", "fileUrl", "src", "uri", "path")
        val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp")
    }
}
