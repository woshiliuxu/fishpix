package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5

/**
 * 轻量 Markdown 渲染器。
 *
 * 为什么不用 `multiplatform-markdown-renderer`：那个库（0.46.0）只要挂上去，
 * 即使内容只有两个字，也会让界面**每帧都重绘**（实测：静置 4 秒 74 帧、100% 超时、
 * GPU 单帧 11ms）。关掉它自带的 `animateContentSize` 和 `extendedSpans` 都没用，
 * 换固定字符串也一样。聊天室因此长期停在 ~19fps，滑动必然掉帧。
 *
 * 这里只做我们真正需要的子集，输出普通 [Text]（AnnotatedString），不带任何动画：
 * - 块级：段落 / 标题 / 引用 / 有序·无序列表 / 围栏代码块 / 图片 / 分隔线 / 表格
 * - 行内：**粗体** *斜体* ~~删除线~~ `行内代码` [链接](url) 以及裸 http(s) 链接
 *
 * 表格不强求对齐排版，按「单元格以竖线连接」的可读文本降级——聊天与摸鱼派正文里
 * 表格极少，为它引一套表格布局不划算。
 */

// ───────────────────────────── 块级解析 ─────────────────────────────

internal sealed interface MiniBlock {
    data class Paragraph(val text: String) : MiniBlock
    data class Heading(val level: Int, val text: String) : MiniBlock
    data class Quote(val lines: List<String>) : MiniBlock
    data class Bullets(val items: List<String>) : MiniBlock
    data class Numbers(val items: List<String>) : MiniBlock
    data class Code(val code: String) : MiniBlock
    data class Picture(val url: String, val alt: String) : MiniBlock
    data object Rule : MiniBlock
    data class Table(val rows: List<List<String>>) : MiniBlock
}

private val HeadingMark = Regex("""^(#{1,6})\s+(.*)$""")
private val RuleMark = Regex("""^([-*_])\1{2,}\s*$""")
private val BulletMark = Regex("""^[-*+]\s+""")
private val NumberMark = Regex("""^\d{1,3}[.)]\s+""")
private val ImageOnly = Regex("""^!\[([^\]]*)]\(([^)\s]+)\)$""")
private val TableDivider = Regex("""^\|?[\s:|-]+\|[\s:|-]*$""")
/**
 * 聊天室引用头（网页 / UniApp 共用格式）：
 * `##### 引用 @昵称 [↩](https://fishpi.cn/cr#chatroom… "跳转至原消息")`
 * 嵌套在 `>` 里时若原样留下，气泡会露出一串井号。
 */
private val ChatQuoteHeader = Regex(
    """^(?:#{1,6}\s+)?引用\s+@(.+?)(?:\s+\[↩].*)?\s*$""",
)

/** 把引用头收成「引用 @昵称」，去掉 `#####` 和跳转链。 */
internal fun tidyChatQuoteLine(raw: String): String {
    val trimmed = raw.trim()
    val match = ChatQuoteHeader.find(trimmed) ?: return raw
    return "引用 @${match.groupValues[1].trim()}"
}

/**
 * 引用 / @ 协议写的是登录 userName，气泡旁显示的是昵称。
 * 渲染前按对照表替换；对不上的保持原样。发送仍写 userName。
 */
internal fun resolveChatQuoteDisplayNames(
    source: String,
    nameByUser: Map<String, String>,
): String {
    if (nameByUser.isEmpty()) return source
    var result = source
    if (result.contains("引用 @")) {
        result = Regex("""引用\s+@([^\s\[\]\n]+)""").replace(result) { match ->
            val userName = match.groupValues[1]
            val label = nameByUser[userName.lowercase()].orEmpty().ifBlank { userName }
            "引用 @$label"
        }
    }
    if (result.contains('@')) {
        // 只替换对照表里有的登录名，避免把普通单词 / 邮箱误当成 @。
        result = Regex("""(?<![A-Za-z0-9_])@([A-Za-z0-9_-]{1,64})""").replace(result) { match ->
            val userName = match.groupValues[1]
            val label = nameByUser[userName.lowercase()] ?: return@replace match.value
            if (label.isBlank() || label.equals(userName, ignoreCase = true)) match.value
            else "@$label"
        }
    }
    return result
}

internal fun parseMiniBlocks(source: String): List<MiniBlock> {
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val out = mutableListOf<MiniBlock>()
    val paragraph = StringBuilder()
    var i = 0

    fun flushParagraph() {
        val text = paragraph.toString().trim()
        paragraph.setLength(0)
        if (text.isNotEmpty()) out += MiniBlock.Paragraph(text)
    }

    while (i < lines.size) {
        val trimmed = lines[i].trimStart()
        when {
            trimmed.startsWith("```") -> {
                flushParagraph()
                val buffer = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    buffer.append(lines[i]).append('\n')
                    i++
                }
                if (i < lines.size) i++
                out += MiniBlock.Code(buffer.toString().trimEnd('\n'))
            }

            trimmed.isEmpty() -> {
                flushParagraph()
                i++
            }

            trimmed.startsWith(">") -> {
                flushParagraph()
                val quoted = mutableListOf<String>()
                while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                    // 多重引用：把连续的 `>` 剥干净，只留正文，避免 `>>` 在气泡里堆竖线。
                    var body = lines[i].trimStart()
                    while (body.startsWith(">")) {
                        body = body.removePrefix(">").trimStart()
                    }
                    // 嵌套引用头也会带 #####，这里一并收干净。
                    quoted += tidyChatQuoteLine(body)
                    i++
                }
                val kept = quoted.dropLastWhile { it.isBlank() }.filter { it.isNotBlank() }
                if (kept.isNotEmpty()) out += MiniBlock.Quote(kept)
            }

            HeadingMark.matches(trimmed) -> {
                flushParagraph()
                val match = HeadingMark.find(trimmed)!!
                val level = match.groupValues[1].length
                val headingText = match.groupValues[2].trim()
                // 聊天室引用头：`##### 引用 @昵称 [↩](...)` → 收成一行引用元信息。
                if (level >= 5 && ChatQuoteHeader.matches(headingText)) {
                    out += MiniBlock.Quote(listOf(tidyChatQuoteLine(headingText)))
                } else {
                    out += MiniBlock.Heading(level, headingText)
                }
                i++
            }

            RuleMark.matches(trimmed) -> {
                flushParagraph()
                out += MiniBlock.Rule
                i++
            }

            ImageOnly.matches(trimmed) -> {
                flushParagraph()
                val match = ImageOnly.find(trimmed)!!
                out += MiniBlock.Picture(miniAbsoluteUrl(match.groupValues[2]), match.groupValues[1])
                i++
            }

            trimmed.startsWith("|") && i + 1 < lines.size &&
                TableDivider.matches(lines[i + 1].trim()) -> {
                flushParagraph()
                val rows = mutableListOf(splitTableRow(trimmed))
                i += 2
                while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                    rows += splitTableRow(lines[i].trim())
                    i++
                }
                out += MiniBlock.Table(rows)
            }

            BulletMark.containsMatchIn(trimmed) -> {
                flushParagraph()
                val items = mutableListOf<String>()
                while (i < lines.size && BulletMark.containsMatchIn(lines[i].trimStart())) {
                    items += lines[i].trimStart().replaceFirst(BulletMark, "").trim()
                    i++
                }
                out += MiniBlock.Bullets(items)
            }

            NumberMark.containsMatchIn(trimmed) -> {
                flushParagraph()
                val items = mutableListOf<String>()
                while (i < lines.size && NumberMark.containsMatchIn(lines[i].trimStart())) {
                    items += lines[i].trimStart().replaceFirst(NumberMark, "").trim()
                    i++
                }
                out += MiniBlock.Numbers(items)
            }

            else -> {
                paragraph.append(lines[i]).append('\n')
                i++
            }
        }
    }
    flushParagraph()
    return out.flatMap { block ->
        if (block is MiniBlock.Paragraph) splitInlineImages(block.text) else listOf(block)
    }
}

/** 段内的 `![](url)` 拆成图片块。contentHtml 转过来的图经常跟文字在同一段。 */
private val InlineImage = Regex("""!\[([^\]]*)]\(([^)\s]+)\)""")

private fun splitInlineImages(text: String): List<MiniBlock> {
    if (!text.contains("![")) return listOf(MiniBlock.Paragraph(text))
    val blocks = mutableListOf<MiniBlock>()
    var cursor = 0
    InlineImage.findAll(text).forEach { match ->
        val before = text.substring(cursor, match.range.first).trim()
        if (before.isNotEmpty()) blocks += MiniBlock.Paragraph(before)
        blocks += MiniBlock.Picture(miniAbsoluteUrl(match.groupValues[2]), match.groupValues[1])
        cursor = match.range.last + 1
    }
    val rest = text.substring(cursor).trim()
    if (rest.isNotEmpty()) blocks += MiniBlock.Paragraph(rest)
    return blocks.ifEmpty { listOf(MiniBlock.Paragraph(text)) }
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

/** 相对地址补全成绝对地址（正文里的图片/链接常写成 `/uploads/...`）。 */
internal fun miniAbsoluteUrl(url: String): String {
    val raw = url.trim()
        .replace("&amp;", "&")
        .replace("&#38;", "&")
    return when {
        raw.isEmpty() -> raw
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/") -> "https://fishpi.cn$raw"
        raw.startsWith("http://") -> "https://" + raw.removePrefix("http://")
        raw.startsWith("https://") -> raw
        else -> "https://fishpi.cn/$raw"
    }
}

// ───────────────────────────── 行内解析 ─────────────────────────────

private sealed interface Inline {
    data class Plain(val text: String) : Inline
    data class Styled(val children: List<Inline>, val style: SpanStyle) : Inline
    data class Code(val text: String) : Inline
    data class Link(val children: List<Inline>, val url: String) : Inline
}

/** 解析行内标记；只在需要的地方递归，不做完整 CommonMark。 */
private fun parseInline(text: String): List<Inline> {
    val nodes = mutableListOf<Inline>()
    val plain = StringBuilder()
    var i = 0

    fun flush() {
        if (plain.isNotEmpty()) {
            nodes += Inline.Plain(plain.toString())
            plain.setLength(0)
        }
    }

    while (i < text.length) {
        val c = text[i]
        when {
            // 转义：\* 之类原样输出
            c == '\\' && i + 1 < text.length -> {
                plain.append(text[i + 1])
                i += 2
            }

            c == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    flush()
                    nodes += Inline.Code(text.substring(i + 1, end))
                    i = end + 1
                } else {
                    plain.append(c); i++
                }
            }

            text.startsWith("**", i) || text.startsWith("__", i) -> {
                val mark = text.substring(i, i + 2)
                val end = text.indexOf(mark, i + 2)
                if (end > i + 2) {
                    flush()
                    nodes += Inline.Styled(
                        parseInline(text.substring(i + 2, end)),
                        SpanStyle(fontWeight = FontWeight.SemiBold),
                    )
                    i = end + 2
                } else {
                    plain.append(mark); i += 2
                }
            }

            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    flush()
                    nodes += Inline.Styled(
                        parseInline(text.substring(i + 2, end)),
                        SpanStyle(textDecoration = TextDecoration.LineThrough),
                    )
                    i = end + 2
                } else {
                    plain.append("~~"); i += 2
                }
            }

            c == '*' || c == '_' -> {
                // 单个 * / _ 才是斜体；后面紧跟空白说明只是普通符号（如「*注」）。
                val end = text.indexOf(c, i + 1)
                val valid = end > i + 1 && !text[i + 1].isWhitespace()
                if (valid) {
                    flush()
                    nodes += Inline.Styled(
                        parseInline(text.substring(i + 1, end)),
                        SpanStyle(fontStyle = FontStyle.Italic),
                    )
                    i = end + 1
                } else {
                    plain.append(c); i++
                }
            }

            c == '[' -> {
                val close = text.indexOf(']', i + 1)
                if (close > i && text.startsWith("(", close + 1)) {
                    val end = text.indexOf(')', close + 2)
                    if (end > 0) {
                        flush()
                        val rawTarget = text.substring(close + 2, end).trim()
                        // 兼容 `[文](url "title")`：标题只作文案兜底，不拼进 URL。
                        val urlPart = rawTarget.substringBefore(' ').ifBlank { rawTarget }
                        val mdTitle = Regex("""^[^"']+\s+["']([^"']+)["']\s*$""")
                            .find(rawTarget)?.groupValues?.get(1).orEmpty()
                        val children = parseInline(text.substring(i + 1, close))
                        val labelEmpty = children.isEmpty() ||
                            children.all { it is Inline.Plain && it.text.isBlank() }
                        val linkChildren = when {
                            !labelEmpty -> children
                            mdTitle.isNotBlank() -> listOf(Inline.Plain(mdTitle))
                            urlPart.contains("/article/") -> listOf(Inline.Plain("查看文章"))
                            else -> listOf(Inline.Plain("打开链接"))
                        }
                        nodes += Inline.Link(linkChildren, miniAbsoluteUrl(urlPart.trim()))
                        i = end + 1
                    } else {
                        plain.append(c); i++
                    }
                } else {
                    plain.append(c); i++
                }
            }

            text.startsWith("http://", i) || text.startsWith("https://", i) -> {
                var end = i
                while (end < text.length && !text[end].isWhitespace() && text[end] !in "，。；：！？、）】》»") {
                    end++
                }
                val url = text.substring(i, end).trimEnd('.', ',', ';', ')', ']', '}')
                flush()
                val label = when {
                    url.contains("/article/") -> "查看文章"
                    url.contains("/member/") -> "查看用户"
                    url.contains("breezemoon") -> "清风明月"
                    else -> url
                }
                nodes += Inline.Link(listOf(Inline.Plain(label)), url)
                i = i + url.length
            }

            else -> {
                plain.append(c)
                i++
            }
        }
    }
    flush()
    return nodes
}

/** 把行内节点摊平到 [AnnotatedString]；链接用 [LinkAnnotation.Clickable]，交给 m3 Text 处理点击。 */
private fun buildInlineString(
    nodes: List<Inline>,
    linkColor: Color,
    codeStyle: SpanStyle,
    onOpenLink: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    fun emit(items: List<Inline>) {
        for (item in items) {
            when (item) {
                is Inline.Plain -> append(item.text)
                is Inline.Code -> withStyle(codeStyle) { append(item.text) }
                is Inline.Styled -> withStyle(item.style) { emit(item.children) }
                is Inline.Link -> withLink(
                    LinkAnnotation.Clickable(
                        tag = item.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        ),
                        linkInteractionListener = LinkInteractionListener { link ->
                            val url = (link as? LinkAnnotation.Clickable)?.tag ?: item.url
                            onOpenLink(url)
                        },
                    )
                ) {
                    emit(item.children)
                }
            }
        }
    }
    emit(nodes)
}

// ───────────────────────────── 渲染 ─────────────────────────────

/**
 * 一个渲染片段：正文合并成尽可能少的 [AnnotatedString]，只有图片需要独立节点。
 *
 * 为什么要合并：实测发现，同一条消息用「多个 Text 节点」渲染时，界面静止也会
 * 每帧重绘（4 秒 43 帧、100% 超时）；合并成**一个** Text 后完全归零。
 * 这是 LazyColumn item 里多节点 + 玻璃采样层组合出来的老问题，
 * 对我们来说结论很实际：一个气泡 = 一个 Text 最省。
 */
private sealed interface MiniPart {
    data class TextPart(val text: AnnotatedString) : MiniPart
    data class ImagePart(val url: String, val alt: String) : MiniPart
}

/** 把块序列编译成「文本片段 / 图片片段」的平铺列表。 */
private fun buildMiniParts(
    blocks: List<MiniBlock>,
    bodyStyle: TextStyle,
    bodyColor: Color,
    linkColor: Color,
    codeStyle: SpanStyle,
    headingScale: Float,
    onOpenLink: (String) -> Unit,
): List<MiniPart> {
    val parts = mutableListOf<MiniPart>()
    var builder = AnnotatedString.Builder()
    var pendingParagraphs = 0

    fun flush() {
        if (builder.length > 0) {
            parts += MiniPart.TextPart(builder.toAnnotatedString())
            builder = AnnotatedString.Builder()
        }
        pendingParagraphs = 0
    }

    /** 段落之间留一个空行；第一段前面不留。 */
    fun separator() {
        if (pendingParagraphs > 0 && builder.isNotEmpty()) builder.append('\n')
        pendingParagraphs++
    }

    fun appendInline(source: String) {
        val nodes = parseInline(source)
        appendInlineNodes(builder, nodes, linkColor, codeStyle, onOpenLink)
    }

    blocks.forEachIndexed { index, block ->
        when (block) {
            is MiniBlock.Paragraph -> {
                separator()
                appendInline(block.text)
            }

            is MiniBlock.Heading -> {
                separator()
                val level = block.level.coerceIn(1, 6)
                val scale = when (level) {
                    1 -> headingScale * 1.28f
                    2 -> headingScale * 1.14f
                    3 -> headingScale
                    4 -> headingScale * 0.92f
                    else -> headingScale * 0.86f
                }
                val start = builder.length
                appendInline(block.text)
                builder.addStyle(
                    SpanStyle(
                        fontSize = bodyStyle.fontSize * scale,
                        fontWeight = FontWeight.Bold,
                    ),
                    start,
                    builder.length,
                )
            }

            is MiniBlock.Quote -> {
                separator()
                val muted = SpanStyle(color = bodyColor.copy(alpha = 0.72f))
                val metaStyle = SpanStyle(
                    color = bodyColor.copy(alpha = 0.62f),
                    fontWeight = FontWeight.Medium,
                )
                block.lines.forEachIndexed { lineIndex, line ->
                    if (lineIndex > 0) builder.append('\n')
                    val start = builder.length
                    val isMeta = lineIndex == 0 && line.startsWith("引用 @")
                    if (isMeta) {
                        builder.append("⌜ ")
                        appendInline(line)
                        builder.addStyle(metaStyle, start, builder.length)
                    } else {
                        builder.append("│ ")
                        appendInline(line)
                        builder.addStyle(muted, start, builder.length)
                    }
                }
            }

            is MiniBlock.Bullets -> {
                separator()
                block.items.forEachIndexed { itemIndex, item ->
                    if (itemIndex > 0) builder.append('\n')
                    val start = builder.length
                    builder.append("• ")
                    appendInline(item)
                    builder.addStyle(
                        ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 14.sp)),
                        start,
                        builder.length,
                    )
                }
            }

            is MiniBlock.Numbers -> {
                separator()
                block.items.forEachIndexed { itemIndex, item ->
                    if (itemIndex > 0) builder.append('\n')
                    val start = builder.length
                    builder.append("${itemIndex + 1}. ")
                    appendInline(item)
                    builder.addStyle(
                        ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 14.sp)),
                        start,
                        builder.length,
                    )
                }
            }

            is MiniBlock.Code -> {
                separator()
                val start = builder.length
                builder.append(block.code)
                builder.addStyle(
                    codeStyle.copy(
                        fontSize = (bodyStyle.fontSize.value * 0.92f).sp,
                    ),
                    start,
                    builder.length,
                )
            }

            MiniBlock.Rule -> {
                separator()
                val start = builder.length
                builder.append("————————")
                builder.addStyle(SpanStyle(color = bodyColor.copy(alpha = 0.35f)), start, builder.length)
            }

            is MiniBlock.Table -> {
                separator()
                block.rows.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0) builder.append('\n')
                    val start = builder.length
                    builder.append(row.joinToString("   "))
                    builder.addStyle(
                        SpanStyle(fontSize = bodyStyle.fontSize * 0.94f),
                        start,
                        builder.length,
                    )
                }
            }

            is MiniBlock.Picture -> {
                flush()
                parts += MiniPart.ImagePart(block.url, block.alt)
            }
        }
    }
    flush()
    return parts
}

private fun AnnotatedString.Builder.isNotEmpty(): Boolean = length > 0

/** 行内节点摊平；链接用 [LinkAnnotation.Clickable] 交给 Text 处理点击。 */
private fun appendInlineNodes(
    builder: AnnotatedString.Builder,
    nodes: List<Inline>,
    linkColor: Color,
    codeStyle: SpanStyle,
    onOpenLink: (String) -> Unit,
) {
    for (item in nodes) {
        when (item) {
            is Inline.Plain -> builder.append(item.text)
            is Inline.Code -> builder.withStyle(codeStyle) { append(item.text) }
            is Inline.Styled -> builder.withStyle(item.style) {
                appendInlineNodes(builder, item.children, linkColor, codeStyle, onOpenLink)
            }
            is Inline.Link -> builder.withLink(
                LinkAnnotation.Clickable(
                    tag = item.url,
                    styles = TextLinkStyles(
                        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    ),
                    linkInteractionListener = LinkInteractionListener { link ->
                        val url = (link as? LinkAnnotation.Clickable)?.tag ?: item.url
                        onOpenLink(url)
                    },
                )
            ) {
                appendInlineNodes(builder, item.children, linkColor, codeStyle, onOpenLink)
            }
        }
    }
}

/**
 * 渲染一段 Markdown。
 *
 * [bodyStyle] 决定正文尺寸与行高（聊天气泡与文章正文各传各的）；
 * [showImages] 打开后 `![alt](url)` 会画成图片（聊天里图片已单独拆块，保持关闭）。
 */
@Composable
internal fun MiniMarkdown(
    text: String,
    bodyStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    blockSpacing: Dp = 8.dp,
    headingScale: Float = 1.25f,
    showImages: Boolean = false,
    /** 图片最大高度；评论表情建议 ≤120.dp（对齐 UniApp 评论表情约 100px）。 */
    imageMaxHeight: Dp = 520.dp,
    /**
     * 图片最大宽度。评论区传有限值，避免表情 `fillMaxWidth` 撑满屏；
     * 文章正文保持 [Dp.Unspecified] 走通栏。
     */
    imageMaxWidth: Dp = Dp.Unspecified,
    /** 图片最小边，避免极小图点不到。 */
    imageMinSize: Dp = 28.dp,
    onImageClick: ((String) -> Unit)? = null,
    /** 覆盖默认「直接浏览器打开」；文章页用来做站内跳转 / 外链确认。 */
    onOpenLink: ((String) -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val linkColor = colors.accent
    val codeStyle = remember(colors, color) {
        SpanStyle(
            fontFamily = FontFamily.Monospace,
            background = colors.systemGray5,
            color = color,
        )
    }
    val uriHandler = LocalUriHandler.current
    val onOpen: (String) -> Unit = remember(uriHandler, onOpenLink) {
        { url ->
            val abs = miniAbsoluteUrl(url)
            if (onOpenLink != null) onOpenLink(abs)
            else runCatching { uriHandler.openUri(abs) }
        }
    }
    val blocks = remember(text) { parseMiniBlocks(text) }
    // 纯文本消息（没有粗体/链接/列表/引用/代码）直接用 String 渲染：
    // 实测 String 版 Text 完全不产生空闲重绘，AnnotatedString 版会。
    val plainOnly = remember(blocks) {
        blocks.isNotEmpty() && blocks.all { it is MiniBlock.Paragraph } &&
            blocks.none { hasInlineMarkup((it as MiniBlock.Paragraph).text) }
    }
    // 纯文本走纯 String 快路径，白算 parts 没有意义，直接跳过构建。
    val visible = remember(text, bodyStyle, color, linkColor, codeStyle, headingScale, plainOnly) {
        if (plainOnly) {
            emptyList()
        } else {
            val parts = buildMiniParts(blocks, bodyStyle, color, linkColor, codeStyle, headingScale, onOpen)
            if (showImages) parts else parts.filterNot { it is MiniPart.ImagePart }
        }
    }

    if (plainOnly) {
        Text(
            text = blocks.joinToString("\n") { (it as MiniBlock.Paragraph).text },
            style = bodyStyle,
            color = color,
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier) {
        visible.forEachIndexed { index, part ->
            when (part) {
                is MiniPart.TextPart -> Text(
                    text = part.text,
                    style = bodyStyle,
                    color = color,
                    modifier = if (index == visible.lastIndex) Modifier else Modifier.padding(bottom = blockSpacing),
                )
                is MiniPart.ImagePart -> {
                    val cappedWidth = imageMaxWidth != Dp.Unspecified
                    AsyncImage(
                        model = part.url,
                        contentDescription = part.alt.takeIf { it.isNotBlank() },
                        contentScale = if (cappedWidth) ContentScale.Fit else ContentScale.FillWidth,
                        modifier = Modifier
                            .then(
                                if (cappedWidth) {
                                    Modifier
                                        .widthIn(min = imageMinSize, max = imageMaxWidth)
                                        .heightIn(min = imageMinSize, max = imageMaxHeight)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = imageMinSize, max = imageMaxHeight)
                                },
                            )
                            .padding(bottom = if (index == visible.lastIndex) 0.dp else blockSpacing)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.systemGray5)
                            .then(
                                if (onImageClick != null) Modifier.clickable { onImageClick(part.url) }
                                else Modifier
                            ),
                    )
                }
            }
        }
    }
}

/** 是否含行内 Markdown 标记（决定能不能走纯 String 渲染）。 */
private val InlineMarkup = Regex("""\*\*|__|~~|`|\[[^\]]*]\(|https?://""")

private fun hasInlineMarkup(text: String): Boolean = InlineMarkup.containsMatchIn(text)
