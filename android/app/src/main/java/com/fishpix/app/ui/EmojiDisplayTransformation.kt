package com.fishpix.app.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.fishpix.app.data.EmojiShortcodes

/**
 * 输入框里的表情「虚拟显示」：文本仍然是 `:smile:`，屏幕上画成 😄。
 *
 * 为什么不用「直接插字符」：摸鱼派的短码是服务端与网页端共用的正文格式，发出去必须是 `:别名:`。
 * 如果点表情就往输入框塞 😄，发出去的也变成字符，网页端看到的就不是同一个表情了。
 * VisualTransformation 只在**显示层**替换，`value` 原样不动，两全。
 *
 * 代价是必须自己实现偏移映射：光标、选区、删除都按「显示长度」算，
 * 一个 `:smile:`（7 个字符）显示成 1 个字符，前后位置都得对上，否则光标会跳。
 * 映射规则：落在被替换区间内部（含两端）的光标一律吸到表情**后面**——
 * 那正是用户按删除键想删掉整个表情的地方。
 */
object EmojiDisplayTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val spans = EmojiShortcodes.scan(raw)
        if (spans.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        // 显示起点：每一段表情在「变换后字符串」里的起始下标。
        val displayStarts = IntArray(spans.size)
        val builder = StringBuilder(raw.length)
        var cursor = 0
        spans.forEachIndexed { index, span ->
            builder.append(raw, cursor, span.start)
            displayStarts[index] = builder.length
            builder.append(span.glyph)
            cursor = span.end
        }
        builder.append(raw, cursor, raw.length)

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var delta = 0
                spans.forEachIndexed { index, span ->
                    when {
                        offset <= span.start -> return offset + delta
                        offset < span.end -> return displayStarts[index] + span.glyph.length
                        offset == span.end -> return displayStarts[index] + span.glyph.length
                        else -> delta += span.glyph.length - (span.end - span.start)
                    }
                }
                return offset + delta
            }

            override fun transformedToOriginal(offset: Int): Int {
                var delta = 0
                spans.forEachIndexed { index, span ->
                    val start = displayStarts[index]
                    val end = start + span.glyph.length
                    when {
                        offset <= start -> return offset - delta
                        offset < end -> return span.end
                        else -> delta += span.glyph.length - (span.end - span.start)
                    }
                }
                return offset - delta
            }
        }
        return TransformedText(AnnotatedString(builder.toString()), mapping)
    }
}
