package com.fishpix.app.data

import kotlinx.serialization.json.Json
import org.json.JSONObject

/**
 * 全应用统一的 JSON 解码入口。
 *
 * 背景：`FishpiApi` 里现有 80 多处手写 `JSONObject` + `optString/optInt` 解析，
 * 每个字段都要自己判空、自己给默认值，服务端加字段没有成本，客户端改模型却要动很多处。
 * 新接口一律走 `kotlinx.serialization`：声明一个 `@Serializable` 的 DTO，用这里的
 * [decodeJson] 一行解出来；老接口按模块逐步迁移，不要求一次改完。
 *
 * 三个选项都是刻意的：
 *  - [Json.ignoreUnknownKeys]：服务端持续加字段，客户端不能因为多了个字段就整页崩；
 *  - [Json.isLenient]：摸鱼派偶尔把数字给成字符串（`count: "3"`）；
 *  - 不给 `coerceInputValues`：null 值仍然按模型的可空性处理，避免悄悄吞掉服务端错误。
 */
object AppJson {
    val decoder: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
}

/** 从字符串解出 DTO。解析失败会抛 [kotlinx.serialization.SerializationException]，由上层转成 `AppError.Parse`。 */
inline fun <reified T> decodeJson(text: String): T = AppJson.decoder.decodeFromString(text)

/** 过渡用：把已经拿到的 `JSONObject` 直接反序列化成 DTO。 */
inline fun <reified T> JSONObject.decodeJson(): T = decodeJson(toString())
