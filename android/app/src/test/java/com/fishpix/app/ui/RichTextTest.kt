package com.fishpix.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 富文本清洗的回归测试。
 *
 * 这是全项目最容易出错、又最没法靠肉眼验证的纯函数：接口吐回来的裸 HTML 形态千奇百怪，
 * 改一个正则就可能把代码块里的 `<div>` 吃掉了。这里把线上遇到过的真实形态固化成用例。
 */
class RichTextTest {

    @Test
    fun `空串与纯文本保持原样`() {
        assertEquals("", normalizeRichText(""))
        assertEquals("今天摸什么鱼？", normalizeRichText("今天摸什么鱼？"))
    }

    @Test
    fun `聊天里的空锚点被剥掉`() {
        assertEquals("大家好", normalizeRichText("""<div id="IceNet-1796411980093"></div>大家好"""))
    }

    @Test
    fun `br 与块级结束标签转换成换行`() {
        assertEquals("第一行\n第二行", normalizeRichText("第一行<br>第二行"))
        assertEquals("段落一\n\n段落二", normalizeRichText("<p>段落一</p><p>段落二</p>"))
    }

    @Test
    fun `img 转成 markdown 图片并补绝对地址`() {
        assertEquals(
            "![](https://fishpi.cn/upload/a.png)",
            normalizeRichText("""<img src="/upload/a.png">"""),
        )
        assertEquals(
            "![](https://file.fishpi.cn/x.gif)",
            normalizeRichText("""<img src="https://file.fishpi.cn/x.gif" />"""),
        )
    }

    @Test
    fun `a 标签转成 markdown 链接`() {
        assertEquals(
            "[点我](https://fishpi.cn/article/1)",
            normalizeRichText("""<a href="https://fishpi.cn/article/1">点我</a>"""),
        )
        // 链接文字里嵌套了标签，剥掉后仍保留文字。
        assertEquals(
            "[加粗](https://x.test)",
            normalizeRichText("""<a href="https://x.test"><b>加粗</b></a>"""),
        )
        // 空链 / 裸 URL 文案：优先 title，再退到「查看文章」，不把 URL 当标题。
        assertEquals(
            "[冬日小记](https://fishpi.cn/article/1)",
            normalizeRichText("""<a href="https://fishpi.cn/article/1" title="冬日小记"></a>"""),
        )
        assertEquals(
            "[查看文章](https://fishpi.cn/article/1)",
            normalizeRichText("""<a href="https://fishpi.cn/article/1">https://fishpi.cn/article/1</a>"""),
        )
    }

    @Test
    fun `iframe 降级成可点的链接`() {
        assertTrue(
            normalizeRichText("""<iframe src="https://player.test/v/1"></iframe>""")
                .contains("[嵌入内容](https://player.test/v/1)"),
        )
    }

    @Test
    fun `HTML 实体在剥标签之后才解码`() {
        // 如果先解码，`&lt;div&gt;` 会变成真标签被删掉，用户就丢了这段文字。
        assertEquals("<div> 是标签", normalizeRichText("&lt;div&gt; 是标签"))
        assertEquals("A & B", normalizeRichText("A &amp; B"))
        assertEquals("版权 © 2026", normalizeRichText("版权 &copy; 2026"))
    }

    @Test
    fun `围栏代码块里的标签被保护`() {
        val input = "```\n<div class=\"x\">hi</div>\n```"
        assertEquals(input, normalizeRichText(input))
    }

    @Test
    fun `正文里的比较符号不被当成标签`() {
        assertEquals("如果 a < b 就返回", normalizeRichText("如果 a < b 就返回"))
    }

    @Test
    fun `markdown 相对链接补成绝对`() {
        assertEquals(
            "[文章](https://fishpi.cn/article/1)",
            normalizeRichText("[文章](/article/1)"),
        )
        assertEquals(
            "![](https://fishpi.cn/upload/b.png)",
            normalizeRichText("![](/upload/b.png)"),
        )
    }

    @Test
    fun `连续空行收敛为两个换行`() {
        assertEquals("甲\n\n乙", normalizeRichText("甲<br><br><br><br>乙"))
    }

    @Test
    fun `绝对地址函数`() {
        assertEquals("https://fishpi.cn/upload/a.png", absoluteUrl("/upload/a.png"))
        assertEquals("https://cdn.test/a.png", absoluteUrl("https://cdn.test/a.png"))
        assertEquals("https://cdn.test/a.png", absoluteUrl("//cdn.test/a.png"))
        assertEquals("", absoluteUrl("  "))
    }
}
