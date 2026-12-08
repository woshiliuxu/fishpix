package com.fishpix.app.data

import java.util.concurrent.ConcurrentHashMap

/**
 * 文章正文里的裸 `https://fishpi.cn/article/{id}` 没有标题文案
 *（API 的 content / contentHtml 如此；网页端才把锚文本换成真实标题）。
 * 打开详情后按需拉标题，把占位「查看文章」换成真实标题。
 */
object ArticleLinkTitles {
    private val cache = ConcurrentHashMap<String, String>()

    private val idInUrl = Regex(
        pattern = """(?:https?://(?:new\.)?fishpi\.cn)?/article/(\d+)""",
        option = RegexOption.IGNORE_CASE,
    )

    /** 裸站内文章 URL（不在 `](` 后面，避免打到已有 Markdown 链）。 */
    private val bareArticleUrl = Regex(
        pattern = """(?<!]\()https?://(?:new\.)?fishpi\.cn/article/(\d+)[^\s\]\)<>\"']*""",
        option = RegexOption.IGNORE_CASE,
    )

    private val mdLink = Regex("""\[([^]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")

    fun cached(id: String): String? = cache[id]?.takeIf { it.isNotBlank() }

    fun put(id: String, title: String) {
        val t = EmojiShortcodes.displayTitle(title)
        if (id.isNotBlank() && t.isNotBlank()) cache[id] = t
    }

    fun extractIds(vararg texts: String): List<String> {
        val out = LinkedHashSet<String>()
        texts.forEach { text ->
            if (text.isBlank()) return@forEach
            idInUrl.findAll(text).forEach { out += it.groupValues[1] }
        }
        return out.toList()
    }

    /**
     * 把正文里的裸文章 URL / 弱链文案换成 `[真实标题](url)`。
     * [titles]：articleId → title。
     */
    fun applyTitles(text: String, titles: Map<String, String>): String {
        if (text.isBlank() || titles.isEmpty()) return text
        var out = bareArticleUrl.replace(text) { m ->
            val id = m.groupValues[1]
            val title = titles[id]?.trim().orEmpty()
            if (title.isEmpty()) return@replace m.value
            val url = m.value.trimEnd('.', ',', ';', ')', ']', '}')
            "[$title]($url)"
        }
        out = mdLink.replace(out) { m ->
            val label = m.groupValues[1].trim()
            val rawUrl = m.groupValues[2].trim()
            val id = idInUrl.find(rawUrl)?.groupValues?.get(1).orEmpty()
            val title = titles[id]?.trim().orEmpty()
            if (title.isEmpty() || !isWeakLabel(label)) return@replace m.value
            "[$title]($rawUrl)"
        }
        return out
    }

    private fun isWeakLabel(label: String): Boolean {
        val t = label.trim()
        if (t.isEmpty()) return true
        if (t == "查看文章" || t == "打开链接") return true
        return t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true) ||
            t.startsWith("//") ||
            t.startsWith("fishpi.cn", ignoreCase = true) ||
            t.startsWith("new.fishpi.cn", ignoreCase = true) ||
            t.startsWith("/article/")
    }
}
