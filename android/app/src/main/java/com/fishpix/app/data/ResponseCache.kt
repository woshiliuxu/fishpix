package com.fishpix.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/**
 * 磁盘 HTTP 缓存。
 *
 * 为什么不是 Room：Room 需要 KSP 注解处理器，而 AGP 9 把 Kotlin 编译内置进了 AGP，
 * KSP 与内置 Kotlin 的组合还没有稳定支持。这里的表结构是「URL → 原始响应体」，
 * 只有一张表、四条 SQL，不需要 ORM，也就不值得为它冒构建链断掉的风险。
 * 将来 KSP 在 AGP9 下稳定了，再迁到 Room 也不影响上层（Repository 接口不变）。
 *
 * 为什么缓存**原始 JSON** 而不是解析后的数据类：三个好处——
 * ① 不用给 41 个 model 加 `@Serializable`；
 * ② 服务端加字段时缓存自动兼容；
 * ③ 同一份缓存既能让「离线可读」，也能给将来的「结构化写入」当原料。
 *
 * 存的是**按用户**的数据（通知、私信、个人资料），所以退出登录必须 `clear()`，
 * 否则换账号会串数据。
 */
class ResponseCache(context: Context) {

    private val helper = object : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE http_cache(
                    key TEXT PRIMARY KEY,
                    body TEXT NOT NULL,
                    stored_at INTEGER NOT NULL,
                    accessed_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_http_cache_access ON http_cache(accessed_at)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // 缓存只是加速层，结构变了直接丢弃，不做迁移。
            db.execSQL("DROP TABLE IF EXISTS http_cache")
            onCreate(db)
        }
    }

    /** 读一条。命中时顺手更新访问时间，供 LRU 淘汰用。 */
    fun read(key: String): CachedResponse? {
        return runCatching {
            helper.readableDatabase.query(
                "http_cache",
                arrayOf("body", "stored_at"),
                "key = ?",
                arrayOf(key),
                null,
                null,
                null,
            ).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val body = cursor.getString(0)
                val storedAt = cursor.getLong(1)
                ContentValues().apply {
                    put("accessed_at", System.currentTimeMillis())
                }.let { values ->
                    helper.writableDatabase.update("http_cache", values, "key = ?", arrayOf(key))
                }
                CachedResponse(body, storedAt)
            }
        }.onFailure { Log.w(TAG, "读缓存失败：${it.javaClass.simpleName}") }.getOrNull()
    }

    /** 写一条（同 URL 覆盖）。超过容量上限时按访问时间淘汰最旧的。 */
    fun write(key: String, body: String) {
        if (body.length > MAX_BODY_CHARS) return
        val now = System.currentTimeMillis()
        runCatching {
            val values = ContentValues().apply {
                put("key", key)
                put("body", body)
                put("stored_at", now)
                put("accessed_at", now)
            }
            helper.writableDatabase.insertWithOnConflict(
                "http_cache", null, values, SQLiteDatabase.CONFLICT_REPLACE,
            )
            trim()
        }.onFailure { Log.w(TAG, "写缓存失败：${it.javaClass.simpleName}") }
    }

    /** 只留最近访问的 [MAX_ROWS] 条。一次查一次删，不要每条都扫。 */
    private fun trim() {
        helper.writableDatabase.execSQL(
            """
            DELETE FROM http_cache WHERE key NOT IN (
                SELECT key FROM http_cache ORDER BY accessed_at DESC LIMIT $MAX_ROWS
            )
            """.trimIndent()
        )
    }

    /** 删除一条缓存（例如互动状态变化后作废文章详情）。 */
    fun remove(key: String) {
        runCatching {
            helper.writableDatabase.delete("http_cache", "key = ?", arrayOf(key))
        }.onFailure { Log.w(TAG, "删缓存失败：${it.javaClass.simpleName}") }
    }

    /** 退出登录 / 会话失效时调用：里面全是私有数据。 */
    fun clear() {
        runCatching {
            helper.writableDatabase.delete("http_cache", null, null)
        }.onFailure { Log.w(TAG, "清缓存失败：${it.javaClass.simpleName}") }
    }

    private companion object {
        const val TAG = "FishPiX-Cache"
        const val DB_NAME = "fishpix-cache.db"
        const val DB_VERSION = 1
        const val MAX_ROWS = 400
        /** 单条上限约 2MB：文章详情带长正文也就一两百 KB，再大就不值得进缓存。 */
        const val MAX_BODY_CHARS = 2_000_000
    }
}

/** 缓存命中结果。`storedAt` 留给界面显示「缓存于 x 分钟前」这类提示。 */
data class CachedResponse(val body: String, val storedAt: Long)

/** 带 `X-FishPi-Cache: only` 的请求只读缓存，不读缓存就没有网络回退。 */
object CacheMode {
    const val HEADER = "X-FishPi-Cache"
    const val ONLY = "only"
    const val STALE = "stale"
}

/**
 * 响应缓存拦截器。
 *
 * 三种行为：
 * - 普通 GET：照常请求，成功就把响应体存下来；**网络失败时退回落盘的那份**（离线可读）。
 * - `only`：命中就直接返回缓存；未命中返回空壳 JSON（**不联网**）。
 *   调用方应「先 only 再普通 GET」两趟请求，才能做到「有缓存先看，没有就等网」。
 * - `stale`：命中就返回缓存，无论多旧；未命中照常请求。
 *
 * 只处理 GET：写接口的响应不具备可复用性，缓存它反而会骗人。
 * 实时票据、在线用户、上传票据这些「一次性 / 每次都要新鲜的」直接跳过。
 */
fun cacheInterceptor(cache: ResponseCache): Interceptor = Interceptor { chain ->
    val request = chain.request()
    val path = request.url.encodedPath
    if (request.method != "GET" || !shouldCache(path)) return@Interceptor chain.proceed(request)

    val mode = request.header(CacheMode.HEADER)
    val key = request.url.toString()

    if (mode == CacheMode.ONLY || mode == CacheMode.STALE) {
        val hit = cache.read(key)
        if (hit != null) return@Interceptor hit.toResponse(request)
        // `only` 的语义是「不要联网」：没命中就回一个空壳，让调用方拿到空列表，
        // 而不是悄悄发起一次网络请求（那样「先缓存后网络」的两次调用会重复打点）。
        if (mode == CacheMode.ONLY) return@Interceptor emptyResponse(request)
    }

    try {
        val response = chain.proceed(request)
        val body = if (response.code == 200) {
            runCatching { response.peekBody(PEEK_LIMIT).string() }.getOrNull()
        } else {
            null
        }
        if (!body.isNullOrEmpty()) cache.write(key, body)
        response
    } catch (error: IOException) {
        // 断网 / 超时：有缓存就用缓存顶上，让界面还能看见上次的内容。
        val hit = cache.read(key)
        if (hit != null) {
            Log.i("FishPiX-Cache", "网络失败，使用缓存：$path")
            hit.toResponse(request)
        } else {
            throw error
        }
    }
}

private const val PEEK_LIMIT = 4L * 1024 * 1024

private fun shouldCache(path: String): Boolean = when {
    path.contains("/realtime") -> false
    path.contains("/ticket") -> false
    path.contains("/online") -> false
    path.contains("/auth") -> false
    else -> true
}

private fun CachedResponse.toResponse(request: okhttp3.Request): Response = Response.Builder()
    .request(request)
    .protocol(Protocol.HTTP_1_1)
    .code(200)
    .message("OK (cache)")
    .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
    .build()

/** 缓存未命中时的空壳响应：`data` 为空对象，各解析器都会得到空列表。 */
private fun emptyResponse(request: okhttp3.Request): Response = Response.Builder()
    .request(request)
    .protocol(Protocol.HTTP_1_1)
    .code(200)
    .message("OK (cache miss)")
    .body(EMPTY_PAYLOAD.toResponseBody("application/json; charset=utf-8".toMediaType()))
    .build()

private const val EMPTY_PAYLOAD = """{"code":0,"data":{}}"""
