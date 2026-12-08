package com.fishpix.app.ui

/**
 * 个人页 / 他人主页「评论」分区预览。
 * 接口给的是 Markdown / HTML，列表里不能直接露出链接原文；
 * 只留可读文字，图片 / 表情包收成占位，表情短码展开成字符。
 */
internal fun formatCommentListPreview(content: String, contentHtml: String = ""): String {
    val preferred = content.trim().ifBlank { contentHtml.trim() }
    if (preferred.isEmpty()) return ""

    if (looksLikeStickerPreview(preferred) || looksLikeStickerPreview(contentHtml)) {
        return "[表情包]"
    }
    if (looksLikeImagePreview(preferred) || looksLikeImagePreview(contentHtml)) {
        return "[图片]"
    }

    var preview = normalizeRichText(preferred)
    val hadImage = Regex("""!\[[^\]]*]\([^)]+\)""").containsMatchIn(preview)
    preview = preview.replace(Regex("""!\[[^\]]*]\([^)]+\)"""), " ")
    preview = preview.replace(Regex("""\[([^\]]*)]\([^)]+\)""")) { match ->
        val label = match.groupValues[1].trim()
        if (label.isBlank() || looksLikePlainUrl(label)) "" else label
    }
    preview = preview.replace(Regex("""https?://\S+"""), " ")
    preview = preview.replace(Regex("""\s+"""), " ").trim()
    preview = com.fishpix.app.data.EmojiShortcodes.render(preview)
    if (preview.isNotEmpty()) return preview
    return when {
        hadImage -> "[图片]"
        else -> ""
    }
}

private fun looksLikePlainUrl(label: String): Boolean {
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

/**
 * 私信列表最新一条预览文案。
 * 对齐 UniApp `message-list.vue` 的 `formatPreview`，并按产品要求：
 * 图片 / 表情包不露链接，显示 [图片] / [表情包]。
 */
internal fun formatConversationPreview(raw: String): String {
    var preview = raw.trim()
    if (preview.isEmpty()) return ""

    // 红包 / 音乐 / 天气：和 UniApp 一样认 JSON msgType。
    if (preview.contains("\"msgType\"")) {
        runCatching {
            val obj = org.json.JSONObject(preview)
            when (obj.optString("msgType")) {
                "redPacket" -> return "[红包] ${obj.optString("msg").ifBlank { "恭喜发财，大吉大利" }}"
                "music" -> return "[音乐] ${obj.optString("title").ifBlank { "分享了一首歌" }}"
                "weather" -> {
                    val t = listOf(obj.optString("t"), obj.optString("st"))
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    return "[天气] $t".trim()
                }
            }
        }
    }

    val sticker = looksLikeStickerPreview(preview)
    val image = looksLikeImagePreview(preview)
    if (sticker) return "[表情包]"
    if (image) return "[图片]"

    if (preview.contains("<blockquote>", ignoreCase = true)) {
        preview = preview.replace(Regex("""<blockquote>[\s\S]*?</blockquote>""", RegexOption.IGNORE_CASE), "")
    }
    if (preview.contains('<') && preview.contains('>')) {
        preview = preview.replace(Regex("""<[^>]+>"""), "")
    }

    // Markdown 图 / 链：只留可读文字；纯图已在上面拦掉。
    preview = preview.replace(Regex("""!\[[^\]]*]\([^)]+\)"""), "")
    preview = preview.replace(Regex("""\[([^\]]*)]\([^)]+\)"""), "$1")
    preview = preview.replace(Regex("""https?://\S+"""), "")
    preview = preview.replace(Regex("""\s+"""), " ").trim()
    if (preview.isEmpty()) {
        return if (sticker) "[表情包]" else if (image) "[图片]" else ""
    }
    return if (preview.length > 40) preview.take(40) + "…" else preview
}

private fun looksLikeStickerPreview(text: String): Boolean {
    val t = text.trim()
    if (t.contains(":huaji:") || t.contains(":trollface:") || t.contains(":doge:")) return true
    // 私信发图表情常用 `![名字](url)`，alt 里带「表情」或空 alt + 表情 CDN。
    val mdImage = Regex("""!\[([^\]]*)]\(([^)]+)\)""")
    val matches = mdImage.findAll(t).toList()
    if (matches.isEmpty()) return false
    val withoutImages = t.replace(mdImage, "").replace(Regex("""<[^>]+>"""), "").trim()
    if (withoutImages.isNotEmpty()) return false
    return matches.any { m ->
        val alt = m.groupValues[1]
        val url = m.groupValues[2]
        alt.contains("表情") ||
            alt.equals("sticker", ignoreCase = true) ||
            url.contains("emoji", ignoreCase = true) ||
            url.contains("emotion", ignoreCase = true) ||
            url.contains("sticker", ignoreCase = true) ||
            url.contains("/e/", ignoreCase = true)
    }
}

private fun looksLikeImagePreview(text: String): Boolean {
    val t = text.trim()
    if (t.contains("<img", ignoreCase = true) && t.contains("src=", ignoreCase = true)) return true
    if (Regex("""^<p>\s*<img[^>]+>\s*</p>$""", RegexOption.IGNORE_CASE).matches(t)) return true
    val mdImage = Regex("""!\[[^\]]*]\([^)]+\)""")
    if (mdImage.containsMatchIn(t)) {
        val rest = t.replace(mdImage, "").replace(Regex("""<[^>]+>"""), "").trim()
        if (rest.isEmpty()) return true
    }
    // 裸图链（SMD / 直链）整段几乎就是 URL。
    val urlOnly = Regex(
        """^(?:https?://\S+\.(?:png|jpe?g|gif|webp|bmp)(?:\?\S*)?)$""",
        RegexOption.IGNORE_CASE,
    )
    if (urlOnly.matches(t)) return true
    if (t.startsWith("http") &&
        Regex("""\.(png|jpe?g|gif|webp|bmp)(\?|$|")""", RegexOption.IGNORE_CASE).containsMatchIn(t) &&
        t.length < 260 &&
        !t.contains(' ')
    ) {
        return true
    }
    return false
}
