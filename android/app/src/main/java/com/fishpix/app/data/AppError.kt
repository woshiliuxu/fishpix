package com.fishpix.app.data

import kotlinx.serialization.SerializationException
import org.json.JSONException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 结构化的错误模型。
 *
 * 之前全应用只有 `error: String?`，把「网络断了」「令牌过期」「服务端限流」「业务拒绝」
 * 全压成一个中文字符串，结果是：不能决定要不要自动重试、不能做 429 退避、
 * 也不能在 401 时统一跳登录页，只能每个 ViewModel 自己 `catch` 一下。
 *
 * 约定：**UI 只读 [userMessage]**（中文、可展示），**逻辑只看 [retryable] 与具体类型**。
 */
sealed interface AppError {
    /** 同一请求原样重发是否有意义。 */
    val retryable: Boolean

    /** 连不上、DNS 失败、连接被重置。 */
    data class Network(val detail: String) : AppError {
        override val retryable: Boolean = true
    }

    /** 连接或读取超时。 */
    data class Timeout(val detail: String) : AppError {
        override val retryable: Boolean = true
    }

    /** 登录态失效（服务端 401）：需要重新登录，重试无意义。 */
    data class Auth(val detail: String) : AppError {
        override val retryable: Boolean = false
    }

    /** 无权访问（403 / forbidden）：多数是对方没公开这部分内容。 */
    data class Forbidden(val detail: String) : AppError {
        override val retryable: Boolean = false
    }

    /** 被限流（too_many_attempts / 429）。[retryAfterSeconds] 为 null 表示服务端没给时间。 */
    data class RateLimited(val retryAfterSeconds: Long? = null) : AppError {
        override val retryable: Boolean = true
    }

    /** 其他 HTTP 错误；5xx 视为可重试，4xx 不重试。 */
    data class Http(val httpCode: Int, val apiCode: String, val message: String) : AppError {
        override val retryable: Boolean get() = httpCode >= 500 || httpCode == 408
    }

    /** 业务码拒绝（人机验证、需二次确认、幂等键冲突等），原样重发无意义。 */
    data class Business(val apiCode: String, val message: String) : AppError {
        override val retryable: Boolean = false
    }

    /** 响应结构解析失败：通常是服务端改了契约，重试没用。 */
    data class Parse(val detail: String) : AppError {
        override val retryable: Boolean = false
    }

    data class Unknown(val detail: String) : AppError {
        override val retryable: Boolean = false
    }
}

/**
 * 把任意异常归类。
 *
 * 与旧的 `readableError()` 相比只有一处行为修正：服务端对登录接口的限流返回的是
 * `HTTP 401 + too_many_attempts`，旧顺序先判 401，于是提示成「登录状态已失效」，
 * 用户会以为密码错了。这里先判限流，提示「请求过于频繁」。
 */
fun Throwable.toAppError(): AppError = when (this) {
    is ApiException -> when {
        // 限流必须排在 401 之前：服务端对登录接口的限流也是 HTTP 401 + too_many_attempts，
        // 按旧顺序会先命中「登录失效」，提示完全误导（用户以为密码错了，其实是 IP 被限）。
        apiCode == "too_many_attempts" || httpCode == 429 -> AppError.RateLimited(null)
        httpCode == 401 -> AppError.Auth(apiCode)
        httpCode == 403 || apiCode == "forbidden" -> AppError.Forbidden(apiCode)
        apiCode == "captcha_required" ||
            apiCode == "confirmation_required" ||
            apiCode == "idempotency_conflict" -> AppError.Business(apiCode, message.orEmpty())
        httpCode >= 500 -> AppError.Http(httpCode, apiCode, message.orEmpty())
        else -> AppError.Http(httpCode, apiCode, message.orEmpty())
    }
    is SocketTimeoutException -> AppError.Timeout(message ?: "连接超时")
    is UnknownHostException -> AppError.Network(message ?: "无法解析服务器地址")
    is SerializationException -> AppError.Parse(message ?: "响应格式无法解析")
    is JSONException -> AppError.Parse(message ?: "响应格式无法解析")
    is IOException -> AppError.Network(message ?: "网络连接失败")
    else -> AppError.Unknown(message ?: "未知错误")
}

/**
 * 面向用户的中文文案。
 *
 * 逐条对齐改造前 `readableError()` 的输出，保证这次重构不改变任何界面上看到的字。
 */
fun AppError.userMessage(): String = when (this) {
    is AppError.Auth -> "登录状态已失效，请重新登录"
    is AppError.Forbidden -> "对方没有公开这部分内容"
    is AppError.RateLimited ->
        "服务端判定当前网络请求过于频繁，请稍后重试，或切换到移动数据后再试"
    is AppError.Business -> when (apiCode) {
        "captcha_required" -> "需要完成人机验证后重试"
        "confirmation_required" -> "服务端要求再次确认，请点击重新发送"
        "idempotency_conflict" -> "同一请求键对应了不同内容，请清空输入后重试"
        else -> message.ifBlank { "请求失败" }
    }
    is AppError.Http -> message.ifBlank { "请求失败（$httpCode）" }
    is AppError.Network -> detail.ifBlank { "网络连接失败" }
    is AppError.Timeout -> detail.ifBlank { "网络连接超时" }
    is AppError.Parse -> "返回内容无法解析，请稍后重试或反馈问题"
    is AppError.Unknown -> detail.ifBlank { "网络连接失败" }
}
