package com.fishpix.app.ui

/**
 * 接口返回的富文本清洗。
 *
 * 聊天室消息和文章正文里都混着服务端直接吐出来的 HTML：
 * 聊天里常见 `<div id="IceNet-1796411980093"></div>` 这种空锚点，
 * 文章里常见 `<img src="...">`、`<iframe src="...">`、`<a href="...">`。
 * Markdown 渲染器不认裸 HTML，会把标签原样当文字显示，所以统一在这里
 * 转成 Markdown 能吃的形态：
 *  - `<img>` → `![](url)`，`<a>` → `[text](url)`，`<iframe>` → 一个可点的链接；
 *  - 其余标签剥掉，`<br>` / 块级结束标签还原成换行；
 *  - HTML 实体解码（放在剥标签之后，避免 `&lt;div&gt;` 被当成真标签删掉）；
 *  - 相对路径补成绝对地址（`/upload/x.png` → `https://fishpi.cn/upload/x.png`）。
 *
 * 围栏代码块会被原样保护，不然示例代码里的 `<div>` 会被误删。
 */

private const val SITE_ORIGIN = "https://fishpi.cn"

private val FencedCode = Regex("```[\\s\\S]*?```")
private val BrTag = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val BlockEndTag = Regex(
    """</\s*(p|div|li|tr|h[1-6]|blockquote|section|article|table|ul|ol)\s*>""",
    RegexOption.IGNORE_CASE,
)
private val ImgTag = Regex(
    """<img\b([^>]*?)\bsrc\s*=\s*(?:["']([^"']+)["']|([^\s>]+))([^>]*)>""",
    RegexOption.IGNORE_CASE,
)
private val ImgAltAttr = Regex("""\balt\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
private val AnchorTag = Regex(
    """<a\b([^>]*?)\bhref\s*=\s*["']([^"']+)["']([^>]*)>([\s\S]*?)</a>""",
    RegexOption.IGNORE_CASE,
)
private val AnchorTitleAttr = Regex("""\btitle\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
private val ArticlePath = Regex("""(?:https?://[^/]+)?/article/([^/?#"'\s]+)""", RegexOption.IGNORE_CASE)
private val EmbedTag = Regex(
    """<(iframe|video|audio|embed)\b[^>]*?\bsrc\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</\1>""",
    RegexOption.IGNORE_CASE,
)
private val SelfClosingEmbed = Regex(
    """<(iframe|video|audio|embed)\b[^>]*?\bsrc\s*=\s*["']([^"']+)["'][^>]*/>""",
    RegexOption.IGNORE_CASE,
)
/** 只匹配真正的标签：`<` 后面必须紧跟字母或 `/`，避免吃掉正文里的 `a < b`。 */
private val AnyTag = Regex("""</?[a-zA-Z][^>]*>""")
private val MarkdownLink = Regex("""(!?\[[^\]]*])\(\s*([^)\s]+)\s*\)""")
private val NumericEntity = Regex("""&#(x?)([0-9a-fA-F]+);""")

private val NamedEntities = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
    "hellip" to "…",
    "mdash" to "—",
    "ndash" to "–",
    "ldquo" to "“",
    "rdquo" to "”",
    "lsquo" to "‘",
    "rsquo" to "’",
    "copy" to "©",
    "reg" to "®",
    "trade" to "™",
    "middot" to "·",
)

private fun escapeMdLabel(label: String): String =
    label.replace("[", "\\[").replace("]", "\\]")

private fun looksLikeUrlLabel(label: String): Boolean {
    val t = label.trim()
    if (t.isEmpty()) return true
    return t.startsWith("http://", ignoreCase = true) ||
        t.startsWith("https://", ignoreCase = true) ||
        t.startsWith("//") ||
        t.startsWith("fishpi.cn", ignoreCase = true) ||
        t.startsWith("new.fishpi.cn", ignoreCase = true) ||
        t.startsWith("/article/") ||
        t.startsWith("/member/")
}

/** 相对路径补成绝对地址；已经是绝对地址的原样返回。`http://` 升 `https://`（清单关了明文流量）。 */
fun absoluteUrl(url: String): String {
    val trimmed = url.trim()
        .replace("&amp;", "&")
        .replace("&#38;", "&")
    return when {
        trimmed.isEmpty() -> trimmed
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("/") -> SITE_ORIGIN + trimmed
        trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
        else -> trimmed
    }
}

/**
 * 文章正文专用清洗：在 [normalizeRichText] 之前把视频嵌入挑出来。
 *
 * - B 站 iframe（`player.bilibili.com/player.html?...`）与 `<video src="...mp4">`
 *   变成一行 [VIDEO_MARKER_PREFIX] 标记，交给文章排版渲染成视频卡片；
 * - 其它 iframe/audio/embed 照旧降级成可点链接。
 * 围栏代码块先挖出来保护，代码示例里的 `<iframe>` 不会被误转。
 */
fun normalizeArticleRichText(raw: String): String {
    if (raw.isEmpty()) return raw
    val codeBlocks = mutableListOf<String>()
    var text = FencedCode.replace(raw) { match ->
        val token = "\u0000CODE${codeBlocks.size}\u0000"
        codeBlocks += match.value
        token
    }
    fun rewriteEmbed(match: MatchResult): String {
        val tag = match.groupValues[1].lowercase()
        val rawUrl = match.groupValues[2].trim()
        val url = rawUrl.replace("&amp;", "&").replace("&#38;", "&")
        return when {
            parseBilibiliVideo(url) != null -> "\n\n$VIDEO_MARKER_PREFIX$url\n\n"
            tag == "video" && isDirectVideoUrl(url) -> "\n\n$VIDEO_MARKER_PREFIX$url\n\n"
            else -> "\n\n[嵌入内容](${absoluteUrl(rawUrl)})\n\n"
        }
    }
    text = EmbedTag.replace(text, ::rewriteEmbed)
    text = SelfClosingEmbed.replace(text, ::rewriteEmbed)
    var result = normalizeRichText(text)
    if (codeBlocks.isNotEmpty()) {
        result = Regex("\u0000CODE(\\d+)\u0000").replace(result) { match ->
            codeBlocks.getOrNull(match.groupValues[1].toInt()) ?: match.value
        }
    }
    return result
}

/**
 * 把混着 HTML 的富文本规整成 Markdown 友好的纯文本 + Markdown 图片/链接。
 * 对本来就是纯文本的内容是幂等的。
 */
fun normalizeRichText(raw: String): String {
    if (raw.isEmpty()) return raw

    // 1) 先把围栏代码块挖出来，替换成占位符，处理完再塞回去。
    val codeBlocks = mutableListOf<String>()
    var text = FencedCode.replace(raw) { match ->
        val token = "\u0000CODE${codeBlocks.size}\u0000"
        codeBlocks += match.value
        token
    }

    // 2) 换行类标签
    text = BrTag.replace(text, "\n")
    text = BlockEndTag.replace(text, "\n\n")

    // 3) 嵌入内容（iframe/video/audio）渲染不了，降级成一个可点的链接
    text = EmbedTag.replace(text) { match ->
        "\n\n[嵌入内容](${absoluteUrl(match.groupValues[2])})\n\n"
    }
    text = SelfClosingEmbed.replace(text) { match ->
        "\n\n[嵌入内容](${absoluteUrl(match.groupValues[2])})\n\n"
    }

    // 4) 图片 / 链接转成 Markdown（引号 / 无引号 src 都吃）
    text = ImgTag.replace(text) { match ->
        val attrs = match.groupValues[1] + match.groupValues[4]
        val src = match.groupValues[2].ifBlank { match.groupValues[3] }
        val alt = ImgAltAttr.find(attrs)?.groupValues?.get(1).orEmpty().trim()
        "![${escapeMdLabel(alt)}](${absoluteUrl(src)})"
    }
    text = AnchorTag.replace(text) { match ->
        val attrs = match.groupValues[1] + match.groupValues[3]
        val target = absoluteUrl(match.groupValues[2])
        val inner = match.groupValues[4]
        val titleAttr = AnchorTitleAttr.find(attrs)?.groupValues?.get(1).orEmpty().trim()
        val imgAlt = ImgAltAttr.findAll(inner).map { it.groupValues[1].trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        // 先抽图片再剥标签：嵌套 <img> 时正文可能只剩空白。
        val stripped = AnyTag.replace(inner, "").trim()
        val label = when {
            stripped.isNotBlank() && !looksLikeUrlLabel(stripped) -> stripped
            titleAttr.isNotBlank() -> titleAttr
            imgAlt.isNotBlank() -> imgAlt
            ArticlePath.containsMatchIn(target) -> "查看文章"
            else -> stripped.ifBlank { "打开链接" }
        }
        "[${escapeMdLabel(label)}]($target)"
    }

    // 5) 剥掉剩余标签
    text = AnyTag.replace(text, "")

    // 6) 实体解码（必须在剥标签之后）
    text = decodeEntities(text)

    // 7) Markdown 链接里的相对地址补绝对
    text = MarkdownLink.replace(text) { match ->
        "${match.groupValues[1]}(${absoluteUrl(match.groupValues[2])})"
    }

    // 8) 整理空白
    text = text.replace("\r\n", "\n").replace('\r', '\n')
    text = Regex("\n{3,}").replace(text, "\n\n")
    text = Regex("[ \t]+\n").replace(text, "\n")
    text = text.trim()

    // 9) 还原代码块
    if (codeBlocks.isNotEmpty()) {
        text = Regex("\u0000CODE(\\d+)\u0000").replace(text) { match ->
            codeBlocks[match.groupValues[1].toInt()]
        }
    }
    return text
}

private fun decodeEntities(input: String): String {
    var text = NumericEntity.replace(input) { match ->
        val hex = match.groupValues[1].isNotEmpty()
        val code = match.groupValues[2].toIntOrNull(if (hex) 16 else 10)
        if (code == null || code < 0 || code > 0x10FFFF) {
            match.value
        } else {
            String(Character.toChars(code))
        }
    }
    if (text.indexOf('&') >= 0) {
        val builder = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '&') {
                val end = text.indexOf(';', i + 1)
                if (end in (i + 2)..(i + 12)) {
                    val name = text.substring(i + 1, end)
                    val mapped = NamedEntities[name] ?: NamedEntities[name.lowercase()]
                    if (mapped != null) {
                        builder.append(mapped)
                        i = end + 1
                        continue
                    }
                }
            }
            builder.append(c)
            i++
        }
        text = builder.toString()
    }
    return text
}
