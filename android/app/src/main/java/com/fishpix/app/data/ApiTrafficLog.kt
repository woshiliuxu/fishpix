package com.fishpix.app.data

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * 把每个 API 响应打到 logcat（tag=`FishPiX.API`），方便对照「接口到底给了 MD 还是 HTML」。
 *
 * 正文过长时截断；文章详情额外抽出 content / contentHtml 前缀，方便一眼看出格式。
 */
object ApiTrafficLog {
    private const val TAG = "FishPiX.API"
    private const val BODY_LIMIT = 6_000
    private const val FIELD_LIMIT = 2_400

    val interceptor = Interceptor { chain ->
        val request = chain.request()
        val started = System.currentTimeMillis()
        val response = chain.proceed(request)
        val tookMs = System.currentTimeMillis() - started
        val raw = response.body?.string().orEmpty()
        val media = response.body?.contentType()
        logResponse(
            method = request.method,
            url = request.url.toString(),
            code = response.code,
            tookMs = tookMs,
            body = raw,
        )
        response.newBuilder()
            .body(raw.toResponseBody(media))
            .build()
    }

    private fun logResponse(
        method: String,
        url: String,
        code: Int,
        tookMs: Long,
        body: String,
    ) {
        Log.d(TAG, "$method $code ${tookMs}ms $url")
        if (body.isEmpty()) {
            Log.d(TAG, "  (empty body)")
            return
        }
        val path = url.substringAfter("/api/v3", missingDelimiterValue = url)
        if (path.contains("/articles/") && !path.contains("/comments")) {
            logArticleFields(body)
        }
        val clipped = if (body.length <= BODY_LIMIT) body else body.take(BODY_LIMIT) + "…(+${body.length - BODY_LIMIT})"
        // 分行打，避免 logcat 单行被截。
        clipped.chunked(900).forEachIndexed { index, chunk ->
            Log.d(TAG, if (index == 0) "  body: $chunk" else "  … $chunk")
        }
    }

    private fun logArticleFields(body: String) {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return
        val data = root.optJSONObject("data") ?: root
        val format = data.optString("contentFormat").ifBlank { "(none)" }
        val content = data.optString("content")
        val html = data.optString("contentHtml")
        Log.d(TAG, "  article.contentFormat=$format")
        Log.d(TAG, "  article.content[${content.length}]=${preview(content)}")
        Log.d(TAG, "  article.contentHtml[${html.length}]=${preview(html)}")
        // 顺手扫几个 <a>，看链接文案到底是标题还是 URL。
        val anchors = Regex(
            """<a\b[^>]*?\bhref\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE,
        ).findAll(html).take(6).toList()
        if (anchors.isNotEmpty()) {
            anchors.forEachIndexed { i, m ->
                val href = m.groupValues[1]
                val inner = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim().take(80)
                Log.d(TAG, "  article.a[$i] href=$href text=$inner")
            }
        } else {
            val mdLinks = Regex("""\[([^\]]*)]\(([^)\s]+)\)""").findAll(content).take(6).toList()
            mdLinks.forEachIndexed { i, m ->
                Log.d(TAG, "  article.md[$i] label=${m.groupValues[1].take(80)} url=${m.groupValues[2]}")
            }
        }
        // 列表类响应也记一条条数，避免误以为没 data。
        val list = data.optJSONArray("list")
        if (list is JSONArray) {
            Log.d(TAG, "  data.list.size=${list.length()}")
        }
    }

    private fun preview(text: String): String {
        if (text.isEmpty()) return "(empty)"
        val oneLine = text.replace('\n', '↵').replace('\r', ' ')
        return if (oneLine.length <= FIELD_LIMIT) oneLine
        else oneLine.take(FIELD_LIMIT) + "…(+${oneLine.length - FIELD_LIMIT})"
    }
}
