package com.fishpix.app.data

import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 统一解码入口的测试。
 *
 * 重点只有一条：**服务端加字段不能把客户端搞崩**。摸鱼派接口一直在加字段，
 * 手写 `JSONObject` 时代这靠人肉保证，现在靠 `ignoreUnknownKeys` 配置兜底。
 */
class AppJsonTest {

    @Serializable
    data class Demo(
        val id: String,
        val count: Int = 0,
        val nick: String? = null,
    )

    @Test
    fun `未知字段被忽略`() {
        val json = """{"id":"a1","count":2,"extra":{"nested":1},"brandNew":[1,2,3]}"""
        val demo = decodeJson<Demo>(json)
        assertEquals("a1", demo.id)
        assertEquals(2, demo.count)
    }

    @Test
    fun `缺失字段使用默认值`() {
        val demo = decodeJson<Demo>("""{"id":"a2"}""")
        assertEquals(0, demo.count)
        assertNull(demo.nick)
    }

    // 注：`JSONObject.decodeJson()` 这个过渡重载没有单测。
    // JVM 单测跑在 mockable android.jar 上，org.json 全是 "not mocked" 的空壳，
    // 一调用就抛 RuntimeException，测不出真实行为。它本身只是 toString()，
    // 等有 androidTest（真机/模拟器）时再补一个用例。

    @Test
    fun `多余空白与转义不影响解析`() {
        val json = """
            {
              "id": "a4",
              "nick": "带\"引号\"的昵称"
            }
        """.trimIndent()
        assertEquals("带\"引号\"的昵称", decodeJson<Demo>(json).nick)
    }
}
