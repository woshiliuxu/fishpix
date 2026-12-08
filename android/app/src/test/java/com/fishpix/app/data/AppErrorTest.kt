package com.fishpix.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * 错误分类与文案的回归测试。
 *
 * 这次重构把 `readableError()` 搬进了 `AppError`，最容易出的事故是「文案悄悄变了」
 * 或「401 被当成可重试」。这里把两条都钉住。
 */
class AppErrorTest {

    @Test
    fun `401 归类为登录失效且不可重试`() {
        val error = ApiException("unauthorized", 401, "请先登录").toAppError()
        assertTrue(error is AppError.Auth)
        assertFalse(error.retryable)
        assertEquals("登录状态已失效，请重新登录", error.userMessage())
    }

    @Test
    fun `403 归类为无权访问`() {
        val error = ApiException("forbidden", 403, "forbidden").toAppError()
        assertTrue(error is AppError.Forbidden)
        assertEquals("对方没有公开这部分内容", error.userMessage())
    }

    @Test
    fun `登录限流归类为限流且可重试`() {
        val error = ApiException("too_many_attempts", 401, "尝试次数过多").toAppError()
        assertTrue(error is AppError.RateLimited)
        assertTrue(error.retryable)
        assertTrue(error.userMessage().contains("过于频繁"))
    }

    @Test
    fun `5xx 可重试 4xx 不可重试`() {
        assertTrue(ApiException("server_error", 500, "炸了").toAppError().retryable)
        assertFalse(ApiException("not_found", 404, "没有").toAppError().retryable)
    }

    @Test
    fun `业务码保留原文案`() {
        assertEquals(
            "需要完成人机验证后重试",
            ApiException("captcha_required", 400, "").toAppError().userMessage(),
        )
        assertEquals(
            "同一请求键对应了不同内容，请清空输入后重试",
            ApiException("idempotency_conflict", 409, "").toAppError().userMessage(),
        )
    }

    @Test
    fun `网络异常可重试`() {
        val error = IOException("连接被重置").toAppError()
        assertTrue(error is AppError.Network)
        assertTrue(error.retryable)
    }

    @Test
    fun `超时单独归类`() {
        val error = SocketTimeoutException("timeout").toAppError()
        assertTrue(error is AppError.Timeout)
        assertTrue(error.retryable)
    }

    @Test
    fun `未知异常不丢原始信息`() {
        val error = IllegalStateException("解析炸了").toAppError()
        assertTrue(error is AppError.Unknown)
        assertFalse(error.retryable)
        assertEquals("解析炸了", error.userMessage())
    }

    @Test
    fun `空消息有兜底文案`() {
        assertEquals("请求失败（418）", ApiException("teapot", 418, "").toAppError().userMessage())
        assertEquals("网络连接失败", IOException("").toAppError().userMessage())
    }
}
