package com.fishpix.app.data

import java.net.URI

/**
 * 摸鱼派站内 / 站外链接分流。
 *
 * 站内能识别的（文章、用户、清风明月）交给 App 内跳转；
 * 其余同域页面用浏览器打开但不弹「外站」警告；
 * 真正的外链才需要安全确认。
 */
sealed interface FishPiLinkTarget {
    data class Article(val articleId: String) : FishPiLinkTarget
    data class Member(val userName: String) : FishPiLinkTarget
    /** 清风明月：聊天室里的入口链到本页。 */
    data object Breezemoon : FishPiLinkTarget
    /** 本站但 App 暂未接的页面（活动、协议等），浏览器打开即可。 */
    data class SiteBrowser(val url: String) : FishPiLinkTarget
    data class External(val url: String) : FishPiLinkTarget
}

object FishPiLinks {
    private val FishPiHosts = setOf(
        "fishpi.cn",
        "www.fishpi.cn",
        "new.fishpi.cn",
        "www.new.fishpi.cn",
    )

    fun resolve(raw: String): FishPiLinkTarget {
        val absolute = absoluteUrl(raw)
        val uri = runCatching { URI(absolute) }.getOrNull()
            ?: return FishPiLinkTarget.External(absolute)
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return resolvePath(uri.path.orEmpty(), absolute)
        }
        if (host !in FishPiHosts) {
            return FishPiLinkTarget.External(absolute)
        }
        return resolvePath(uri.path.orEmpty(), absolute)
    }

    private fun resolvePath(path: String, absolute: String): FishPiLinkTarget {
        val clean = path.trim('/').trim()
        val segments = clean.split('/').filter { it.isNotBlank() }
        when (segments.firstOrNull()?.lowercase()) {
            "article" -> {
                val id = segments.getOrNull(1).orEmpty()
                if (id.isNotBlank()) return FishPiLinkTarget.Article(id)
            }
            "member" -> {
                val name = segments.getOrNull(1).orEmpty()
                if (name.isNotBlank()) return FishPiLinkTarget.Member(name)
            }
            "breezemoon", "breezemoons" -> return FishPiLinkTarget.Breezemoon
        }
        // 首页 / 空路径：本站，浏览器打开即可（new.fishpi.cn 也在白名单）。
        return FishPiLinkTarget.SiteBrowser(absolute)
    }

    fun absoluteUrl(raw: String): String {
        val t = raw.trim()
        if (t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true)
        ) {
            return t
        }
        if (t.startsWith("//")) return "https:$t"
        if (t.startsWith("/")) return "https://fishpi.cn$t"
        return "https://fishpi.cn/$t"
    }

    /** 链接文案是不是「看起来像网址」——文章链应优先显示标题而不是裸 URL。 */
    fun looksLikeUrl(label: String): Boolean {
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
}
