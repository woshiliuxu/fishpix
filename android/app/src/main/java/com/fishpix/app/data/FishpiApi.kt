package com.fishpix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Collections
import java.util.UUID
import java.util.concurrent.TimeUnit

class ApiException(
    val apiCode: String,
    val httpCode: Int,
    override val message: String,
) : Exception(message)

class FishpiApi(
    private val tokenProvider: () -> String?,
    private val cookieProvider: () -> Map<String, String>,
    private val cookieConsumer: (Map<String, String>) -> Unit,
    private val onTokenRefreshed: (String, Long) -> Unit,
    private val onSessionExpired: () -> Unit,
    /** 响应缓存；传 null 等于整层禁用（单测里不需要磁盘）。 */
    private val cache: ResponseCache? = null,
) {
    /**
     * 登录 Cookie 落盘，冷启动后仍在。/auth/refresh 靠服务端下发的登录 Cookie
     * 换新 accessToken，Cookie 只在内存里的话跨进程必然失效。
     */
    private val cookieStore = Collections.synchronizedMap(
        cookieProvider().toMutableMap()
    )
    /**
     * 主动退出后必须关掉续期：磁盘 Cookie 清了，但 OkHttp 内存 CookieJar
     * 还留着的话，任意 401 都会拿旧 Cookie 刷出新 token，看起来像「退不出去」。
     */
    @Volatile
    private var allowTokenRefresh: Boolean = !tokenProvider().isNullOrBlank()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val path = url.encodedPath
            // 登录接口本身要收下 Cookie；其它响应在已退出时一律丢弃。
            val isLogin = path.endsWith("/auth/login")
            if (!allowTokenRefresh && !isLogin) return
            cookies.forEach { cookieStore[it.name] = it.value }
            cookieConsumer(cookieStore.toMap())
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            cookieStore.entries.toList().mapNotNull { (name, value) ->
                runCatching {
                    Cookie.Builder()
                        .name(name)
                        .value(value)
                        .domain(url.host)
                        .build()
                }.getOrNull()
            }
    }

    /** 登录成功后允许 Cookie / 续期。 */
    fun enableSession() {
        allowTokenRefresh = true
    }

    /** 退出登录：清内存 Cookie，并禁止再静默续期。 */
    fun clearSessionArtifacts() {
        allowTokenRefresh = false
        cookieStore.clear()
        cookieConsumer(emptyMap())
    }

    /** 仅清内存 Cookie（多账号切换用），不动磁盘上的会话材料。 */
    fun wipeMemoryCookies() {
        allowTokenRefresh = false
        cookieStore.clear()
    }

    /**
     * 多账号切换：把目标账号的 Cookie 灌回内存 Jar，并重新允许续期。
     * 调用方须已把同一份 Cookie 写进 Session；这里不再反向 cookieConsumer，避免覆盖。
     */
    fun restoreSessionCookies(cookies: Map<String, String>) {
        cookieStore.clear()
        cookieStore.putAll(cookies)
        allowTokenRefresh = true
    }

    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .cookieJar(cookieJar)
        .build()

    private val authLock = Any()

    /**
     * 401 时用登录 Cookie 静默续期一次；失败即判定会话失效，回登录页。
     * 文档明确「重复使用刷新前的 Cookie 会使本次登录失效」，所以并发 401 必须加锁，
     * 且若别的请求已经换到新 token，直接复用，绝不重复调用 refresh。
     */
    private val authenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            if (!allowTokenRefresh) return null
            val request = response.request
            val path = request.url.encodedPath
            if (path.endsWith("/auth/login") || path.endsWith("/auth/refresh")) return null
            // 已用新令牌重试过仍 401，不再循环。
            if (request.header(RETRY_HEADER) != null) {
                clearSessionArtifacts()
                onSessionExpired()
                return null
            }
            val failedToken = request.header("Authorization")
                ?.removePrefix("Bearer ")
                ?.trim()
            val newToken: String? = synchronized(authLock) {
                if (!allowTokenRefresh) return@synchronized null
                val current = tokenProvider()
                when {
                    // 并发场景：别的请求已刷新成功，沿用新 token，避免重复 refresh。
                    !current.isNullOrBlank() && current != failedToken -> current
                    else -> refreshToken()
                }
            }
            if (newToken.isNullOrBlank()) {
                clearSessionArtifacts()
                onSessionExpired()
                return null
            }
            return request.newBuilder()
                .header("Authorization", "Bearer $newToken")
                .header(RETRY_HEADER, "1")
                .build()
        }
    }

    private val client = refreshClient.newBuilder()
        .authenticator(authenticator)
        // 缓存拦截器在 Authenticator 之前跑：命中缓存时直接返回，连鉴权都不需要。
        .apply { cache?.let { addInterceptor(cacheInterceptor(it)) } }
        // 开发期看接口到底回了什么（尤其文章 content / contentHtml）。
        .addInterceptor(ApiTrafficLog.interceptor)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val emptyBody = "{}".toRequestBody(jsonMediaType)

    /** 进程内稳定的设备提示，文档要求可选 UUID v4。 */
    private val deviceId: String = UUID.randomUUID().toString()

    /**
     * 同步刷新：OkHttp Authenticator 运行在调度线程，不能走 suspend 的 execute()。
     * 用不带 Authenticator 的 refreshClient，避免递归；CookieJar 共享，自动带上登录 Cookie。
     */
    private fun refreshToken(): String? {
        if (!allowTokenRefresh) return null
        val request = Request.Builder()
            .url("$BASE_URL/auth/refresh")
            .header("User-Agent", BROWSER_UA)
            .header("Origin", ORIGIN)
            .header("Referer", REFERER)
            .post(emptyBody)
            .build()
        return try {
            refreshClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                if (!allowTokenRefresh) return null
                val raw = response.body?.string().orEmpty()
                val root = try {
                    JSONObject(raw)
                } catch (_: Exception) {
                    return null
                }
                val rawCode = if (root.has("code")) root.get("code").toString() else "0"
                if (rawCode != "0" && rawCode != "null") return null
                val data = root.optJSONObject("data") ?: return null
                val token = data.optString("accessToken")
                if (token.isBlank()) return null
                onTokenRefreshed(token, data.optLong("expiresIn"))
                token
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val BASE_URL = "https://fishpi.cn/api/v3"

        /**
         * 发消息时带的客户端标记。格式是「品牌/版本」，品牌必须在服务端认识的白名单里，
         * 否则网页端不显示图标（前端映射表：Web / Mobile / PC / iOS / macOS / **Android** / …）。
         * 早前用 `Web/FishPiX` 会被画成一条鱼，冒充网页端；这里如实报 Android。
         */
        /**
         * 发消息时带给服务端的 client 字段。
         * 格式：`Android/FishPiX {versionName}`（一个斜杠；后半段名与版本用空格分开，不带 v）。
         */
        @Volatile
        var CLIENT_TAG: String = "Android/FishPiX"

        /** 识别本客户端发出的消息（忽略版本后缀；兼容旧的 FishPiXv… / FishPiX/…）。 */
        fun isOwnClient(client: String): Boolean =
            client.startsWith("Android/FishPiX", ignoreCase = true)
        const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 13; M2012K11AC) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        const val ORIGIN = "https://new.fishpi.cn"
        const val REFERER = "https://new.fishpi.cn/"
        private const val RETRY_HEADER = "X-FishPi-Token-Retried"

        /**
         * 本人勋章 SVG。含隐藏勋章，必须带 Bearer。
         * [size]：`full` 带名称文字，`mini` 只有图案。
         */
        fun medalImageUrlMe(medalId: String, size: String = "mini"): String {
            val id = java.net.URLEncoder.encode(medalId, "UTF-8")
            return "$BASE_URL/me/medals/image?medalId=$id&size=$size"
        }

        /**
         * 用户公开展示的勋章 SVG。游客可读；查看本人隐藏勋章请走 [medalImageUrlMe]。
         */
        fun medalImageUrlUser(userName: String, medalId: String, size: String = "mini"): String {
            val user = java.net.URLEncoder.encode(userName, "UTF-8").replace("+", "%20")
            val id = java.net.URLEncoder.encode(medalId, "UTF-8")
            return "$BASE_URL/users/$user/medals/image?medalId=$id&size=$size"
        }
    }

    private fun Request.Builder.withAuth(): Request.Builder = apply {
        tokenProvider()?.takeIf { it.isNotBlank() }?.let {
            header("Authorization", "Bearer $it")
        }
    }

    /**
     * 用户名进 URL 路径前要转义：用户名允许 `-` `_` 与字母数字，
     * 但接口文档只保证「最多 64 字符」，保守起见走 URLEncoder 再把 `+` 还原成空格。
     */
    private fun encodePath(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private suspend fun execute(request: Request): JSONObject = withContext(Dispatchers.IO) {
        val response = client.newCall(request).execute()
        val raw = response.body?.string().orEmpty()
        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val rawCode = if (root.has("code")) root.get("code").toString() else "0"
        val apiCode = if (rawCode == "null") "0" else rawCode
        val message = root.optString("msg").ifBlank { response.message }
        if (!response.isSuccessful || apiCode != "0") {
            throw ApiException(apiCode, response.code, message)
        }
        root
    }

    private fun JSONObject.id(key: String): String = opt(key)?.toString().orEmpty()

    /**
     * 私信时间有两种：毫秒时间戳，或 `yyyy-MM-dd HH:mm:ss` 字符串。
     * `optLong` 碰到字符串会得到 0，列表右侧时间就会整列消失。
     */
    private fun parseFlexibleTime(json: JSONObject, key: String): Long {
        if (!json.has(key) || json.isNull(key)) return 0L
        val raw = json.opt(key)
        if (raw is Number) {
            val value = raw.toLong()
            return if (value > 0L) value else 0L
        }
        val text = raw?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return 0L
        text.toLongOrNull()?.let { if (it > 0L) return it }
        val patterns = arrayOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm:ss")
        for (pattern in patterns) {
            val parsed = runCatching {
                java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).parse(text)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    /** 公开作者资料：昵称优先，昵称为空退回用户名；userName 用来跳个人页。 */
    private data class AuthorInfo(
        val name: String,
        val userName: String,
        val avatarUrl: String,
        val id: String,
    )

    private fun JSONObject.author(): AuthorInfo {
        val json = optJSONObject("author")
        val nickname = json?.optString("userNickname").orEmpty()
            .ifBlank { optString("breezemoonAuthorName") }
            .ifBlank { optString("userNickname") }
        val username = json?.optString("userName").orEmpty()
            .ifBlank { optString("breezemoonAuthorName") }
            .ifBlank { optString("userName") }
        val avatar = json?.optString("userAvatarURL").orEmpty()
            .ifBlank { optString("breezemoonAuthorThumbnailURL48") }
            .ifBlank { optString("breezemoonAuthorThumbnailURL") }
            .ifBlank { optString("userAvatarURL") }
        return AuthorInfo(
            name = nickname.takeIf { it.isNotBlank() }
                ?: username.takeIf { it.isNotBlank() }
                ?: "匿名用户",
            userName = username,
            avatarUrl = avatar,
            id = json?.id("id").orEmpty(),
        )
    }

    private fun parseBreezemoon(json: JSONObject): Breezemoon {
        val author = json.author()
        return Breezemoon(
            id = json.id("id").ifBlank { json.id("oId") },
            content = json.optString("content").ifBlank { json.optString("breezemoonContent") },
            contentHtml = json.optString("contentHtml"),
            createdAt = json.optLong("createdAt").takeIf { it > 0 }
                ?: json.optLong("breezemoonCreated"),
            updatedAt = json.optLong("updatedAt"),
            authorName = author.name,
            authorUserName = author.userName.ifBlank { author.name },
            authorAvatarUrl = author.avatarUrl,
            city = json.optString("city").ifBlank { json.optString("breezemoonCity") },
        )
    }

    private fun parseStick(json: JSONObject?): ArticleStick {
        if (json == null) return ArticleStick()
        return ArticleStick(
            active = json.optBoolean("active"),
            permanent = json.optBoolean("permanent"),
            // 未置顶为 0，永久置顶为 null；optLong 对 null 会回落到 0，所以单独判空。
            expiresAt = if (json.isNull("expiresAt")) null else json.optLong("expiresAt"),
        )
    }

    private fun parseArticleSummary(json: JSONObject): ArticleSummary {
        val author = json.author()
        return ArticleSummary(
            id = json.id("id"),
            title = json.optString("title"),
            preview = json.optString("preview"),
            tags = json.optString("tags"),
            authorName = author.name,
            authorAvatarUrl = author.avatarUrl,
            authorUserName = author.userName,
            createdAt = json.optLong("createdAt"),
            commentCount = json.optInt("commentCount"),
            viewCount = json.optInt("viewCount"),
            permalink = json.optString("permalink"),
            type = json.optInt("type"),
            perfect = json.optBoolean("perfect"),
            anonymous = json.optBoolean("anonymous"),
            stick = parseStick(json.optJSONObject("stick")),
            // 收藏 / 订阅列表才带这个字段；普通列表里没有，按 true 处理。
            available = json.optBoolean("available", true),
        )
    }

    private fun parseArticleDetail(json: JSONObject): ArticleDetail = ArticleDetail(
        summary = parseArticleSummary(json),
        content = json.optString("content"),
        contentHtml = json.optString("contentHtml"),
        contentFormat = json.optString("contentFormat").ifBlank { "markdown" },
        interactions = json.optJSONObject("interactions")?.let(::parseArticleInteractions),
        rewardPoint = json.optInt("rewardPoint"),
        rewarded = json.optBoolean("rewarded"),
        rewardContent = json.optString("rewardContent"),
        rewardContentHtml = json.optString("rewardContentHtml"),
        rewardedCnt = json.optInt("rewardedCnt"),
    )

    private fun parseArticleInteractions(json: JSONObject): ArticleInteractions {
        val vote = json.optJSONObject("vote")?.let { node ->
            if (node.isNull("vote")) "" else node.optString("vote")
        }.orEmpty()
        val thanks = json.optJSONObject("thanks")
        return ArticleInteractions(
            vote = vote,
            thanked = thanks?.optBoolean("thanked") == true,
            subscribed = json.optJSONObject("subscription")?.optBoolean("following") == true,
            collected = json.optJSONObject("collection")?.optBoolean("following") == true,
            reactions = parseReactions(json.optJSONObject("reactions"), unavailable = false),
        )
    }

    private fun parsePagination(json: JSONObject?): Pagination? {
        if (json == null) return null
        return Pagination(
            page = json.optInt("p"),
            size = json.optInt("size"),
            total = json.optInt("total"),
            pageCount = json.optInt("pageCount"),
        )
    }

    private fun parseMedals(json: JSONArray?): List<Medal> {
        if (json == null) return emptyList()
        return (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name")
            if (name.isBlank()) return@mapNotNull null
            Medal(
                id = item.id("id"),
                name = name,
                type = item.optString("type"),
                description = item.optString("description"),
                displayed = item.optBoolean("displayed", true),
                expiresAt = item.optLong("expiresAt"),
            )
        }
    }

    private fun parseReactions(json: JSONObject?, unavailable: Boolean): ReactionState {
        if (json == null) return ReactionState(unavailable = unavailable)
        val summary = json.optJSONArray("summary")
        val items = if (summary == null) emptyList() else {
            (0 until summary.length()).mapNotNull { index ->
                val item = summary.optJSONObject(index) ?: return@mapNotNull null
                ReactionItem(
                    value = item.optString("value"),
                    emoji = item.optString("emoji").ifBlank { item.optString("value") },
                    count = item.optInt("count"),
                    selected = item.optBoolean("selected"),
                )
            }
        }
        return ReactionState(
            currentUserReaction = json.optString("currentUserReaction"),
            summary = items,
            unavailable = unavailable,
        )
    }

    /**
     * 卡片解析。
     *
     * 文档里 `card` 是**扁平**结构：
     * 红包 `{"type":"random","message":"一起摸鱼","money":256,"count":10,"got":2}`，
     * 音乐 `{"title":"…","source":"…","coverURL":"…","from":"netease"}`，
     * 天气 `{"date":"…","weatherCode":"…","max":"…","min":"…","t":"…","st":"…"}`。
     *
     * 之前按 `card.redPacket` / `card.music` / `card.weather` 去取子对象，永远拿到 null，
     * 所有卡片消息都退化成空卡片、在气泡里显示「［非文本消息］」。
     * 现在按消息 `type` 分派读扁平字段，同时兼容旧的嵌套写法。
     */
    /**
 * 卡片里的地址补全：`//host/x` → https，`/x` → 站点绝对地址，`http://` → https。
 *
 * 最后一条很关键：音乐卡的封面和音频地址常用 `http://p1.music.126.net/…`、
 * `http://music.163.com/song/media/outer/url?id=…`，而清单里 `usesCleartextTraffic=false`，
 * 明文请求会被系统直接拒掉——封面加载失败、歌也放不出来，就是这么来的。
 */
private fun resolveCardUrl(raw: String): String {
    val url = raw.trim()
    return when {
        url.isEmpty() -> ""
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> "https://fishpi.cn$url"
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> url
    }
}

private fun parseChatCard(messageType: String, json: JSONObject?): ChatCard {
        if (json == null || json.length() == 0) return ChatCard()
        return when (messageType) {
            "redPacket" -> {
                val rp = json.optJSONObject("redPacket") ?: json
                ChatCard(
                    kind = "redPacket",
                    rpType = rp.optString("type").ifBlank { "random" },
                    rpMessage = rp.optString("message"),
                    rpMoney = rp.optInt("money"),
                    rpCount = rp.optInt("count"),
                    rpGot = rp.optInt("got"),
                    rpSkinId = rp.optString("redPacketSkinId"),
                )
            }
            "music" -> {
                val mu = json.optJSONObject("music") ?: json
                // 封面可能是 //xxx 或 /xxx 这种相对地址，交给 Coil 之前先补成绝对地址，
                // 否则异步加载器会当成非法 URL 直接失败，卡片上只剩一个音符占位。
                val cover = resolveCardUrl(mu.optString("coverURL"))
                ChatCard(
                    kind = "music",
                    musicTitle = mu.optString("title"),
                    musicCoverUrl = cover,
                    musicFrom = mu.optString("from"),
                    musicSource = mu.optString("source"),
                )
            }
            "weather" -> {
                val w = json.optJSONObject("weather") ?: json
                ChatCard(
                    kind = "weather",
                    weatherDate = w.optString("date"),
                    weatherCode = w.optString("weatherCode"),
                    weatherMax = w.optString("max"),
                    weatherMin = w.optString("min"),
                    weatherTemp = w.optString("t"),
                    weatherFeel = w.optString("st"),
                )
            }
            // 消息 type 缺失时退一步，按 card 里的子对象推断。
            else -> when {
                json.optJSONObject("redPacket") != null -> parseChatCard("redPacket", json)
                json.optJSONObject("music") != null -> parseChatCard("music", json)
                json.optJSONObject("weather") != null -> parseChatCard("weather", json)
                else -> ChatCard()
            }
        }
    }

    private fun parseChatMessage(json: JSONObject): ChatMessage {
        val author = json.author()
        val pet = json.optJSONObject("petStatus")
        val messageType = json.optString("type").ifBlank { "text" }
        return ChatMessage(
            id = json.id("id"),
            type = messageType,
            content = json.optString("content"),
            contentHtml = json.optString("contentHtml"),
            authorId = author.id,
            authorName = author.name,
            authorAvatarUrl = author.avatarUrl,
            authorUserName = author.userName,
            createdAt = json.optLong("createdAt"),
            client = json.optString("client"),
            medals = parseMedals(json.optJSONArray("medals")),
            tail = json.optJSONObject("tail")?.optString("text").orEmpty(),
            reactions = parseReactions(
                json.optJSONObject("reactions"),
                json.optBoolean("reactionsUnavailable"),
            ),
            card = parseChatCard(messageType, json.optJSONObject("card")),
            petName = pet?.optString("name").orEmpty(),
            petState = pet?.optString("state").orEmpty(),
            appearance = parseMessageAppearance(json.optJSONObject("appearance")),
        )
    }

    private fun parseMessageAppearance(json: JSONObject?): ChatMessageAppearance {
        if (json == null) return ChatMessageAppearance()
        val styleJson = json.optJSONObject("bubbleStyle")
        return ChatMessageAppearance(
            bubbleId = json.optString("bubbleId").ifBlank { "classic" },
            frameId = json.optString("frameId").ifBlank { "none" },
            version = json.optInt("version", 1),
            bubbleRevision = json.optString("bubbleRevision"),
            bubbleStyle = styleJson?.let(::parseBubbleStyle),
        )
    }

    private fun parseBubbleStyle(json: JSONObject): ChatBubbleStyle = ChatBubbleStyle(
        light = parseBubblePalette(json.optJSONObject("light")),
        dark = parseBubblePalette(json.optJSONObject("dark")),
        radius = json.optInt("radius", 16),
        borderWidth = json.optInt("borderWidth", 0),
        shadow = json.optBoolean("shadow"),
        motif = json.optString("motif"),
        image = json.optString("image"),
        shape = json.optString("shape"),
    )

    private fun parseBubblePalette(json: JSONObject?): ChatBubblePalette {
        if (json == null) return ChatBubblePalette()
        return ChatBubblePalette(
            background = json.optString("background"),
            ownBackground = json.optString("ownBackground"),
            border = json.optString("border"),
            ink = json.optString("ink"),
            text = json.optString("text"),
        )
    }

    private fun parseChatAppearance(json: JSONObject?): ChatAppearance {
        if (json == null) return ChatAppearance()
        return ChatAppearance(
            bubbleId = json.optString("bubbleId").ifBlank { "classic" },
            frameId = json.optString("frameId").ifBlank { "none" },
            redPacketSkinId = json.optString("redPacketSkinId").ifBlank { "classic" },
            version = json.optInt("version", 1),
        )
    }

    private fun parseMe(json: JSONObject): MeProfile = MeProfile(
        id = json.id("id"),
        userName = json.optString("userName"),
        userNickname = json.optString("userNickname"),
        userAvatarUrl = json.optString("userAvatarURL"),
        userIntro = json.optString("userIntro"),
        userUrl = json.optString("userURL"),
        userPoint = json.optInt("userPoint"),
        userRole = json.optString("userRole"),
        userNo = json.id("userNo"),
        userCity = json.optString("userCity"),
        onlineMinute = json.optInt("onlineMinute"),
        isAdmin = json.optBoolean("isAdmin"),
        userLatestLoginTime = json.optLong("userLatestLoginTime"),
        // 只有公开资料接口给这个字段，/me 没有；optBoolean 缺省 false。
        online = json.optBoolean("userOnlineFlag"),
    )

    private fun parseNotification(json: JSONObject): NotificationItem {
        val comment = json.optJSONObject("comment")
        // 评论 / 回复通知常常没有顶层 actor，作者挂在 comment.author 上。
        val actor = json.optJSONObject("actor")
            ?: comment?.optJSONObject("author")
        val article = json.optJSONObject("article")
        return NotificationItem(
            id = json.id("id"),
            category = json.optString("category"),
            title = json.optString("title"),
            description = json.optString("description"),
            descriptionHtml = json.optString("descriptionHtml"),
            hasRead = json.optBoolean("hasRead"),
            createdAt = json.optLong("createdAt"),
            url = json.optString("url"),
            contentAvailable = json.optBoolean("contentAvailable", true),
            actorName = actor?.optString("userNickname")?.takeIf { it.isNotBlank() }
                ?: actor?.optString("userName").orEmpty(),
            actorUserName = actor?.optString("userName").orEmpty(),
            actorAvatarUrl = actor?.optString("userAvatarURL").orEmpty(),
            articleId = article?.id("id").orEmpty()
                .ifBlank { comment?.id("articleId").orEmpty() },
            articleTitle = article?.optString("title").orEmpty(),
        )
    }

    private fun parseOnlineUser(json: JSONObject): OnlineUser = OnlineUser(
        id = json.id("id"),
        userName = json.optString("userName"),
        avatarUrl = json.optString("userAvatarURL"),
    )

    fun md5Lower(input: String): String {
        val bytes = MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun login(nameOrEmail: String, password: String, mfaCode: String): AuthToken {
        val body = JSONObject()
            .put("nameOrEmail", nameOrEmail)
            .put("userPassword", md5Lower(password))
            .put("deviceId", deviceId)
        if (mfaCode.isNotBlank()) body.put("mfaCode", mfaCode)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/auth/login")
                .header("User-Agent", BROWSER_UA)
                .header("Origin", ORIGIN)
                .header("Referer", REFERER)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "登录响应缺少 data")
        val accessToken = data.optString("accessToken")
        if (accessToken.isBlank()) {
            throw ApiException("invalid_response", 200, "登录响应缺少 accessToken")
        }
        return AuthToken(
            accessToken = accessToken,
            tokenType = data.optString("tokenType").ifBlank { "Bearer" },
            expiresIn = data.optLong("expiresIn"),
            refreshExpiresIn = data.optLong("refreshExpiresIn"),
            scope = data.optString("scope"),
        )
    }

    /**
     * POST https://fishpi.cn/api/getKey —— 1.x 私聊通道认的 Key。
     * UniApp 登录拿的就是这个；`chat-channel` 的 `apiKey` 参数必须用它，Bearer 用不了。
     */
    suspend fun getLegacyApiKey(nameOrEmail: String, password: String, mfaCode: String): String =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("nameOrEmail", nameOrEmail)
                .put("userPassword", md5Lower(password))
            if (mfaCode.isNotBlank()) body.put("mfaCode", mfaCode)
            val request = Request.Builder()
                .url("https://fishpi.cn/api/getKey")
                .header("User-Agent", BROWSER_UA)
                .header("Origin", ORIGIN)
                .header("Referer", REFERER)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val root = runCatching { JSONObject(text) }.getOrNull()
                    ?: throw ApiException("invalid_response", res.code, "getKey 响应不是 JSON")
                if (root.optInt("code", -1) != 0) {
                    throw ApiException(
                        root.optString("msg").ifBlank { "getKey_failed" },
                        res.code,
                        root.optString("msg").ifBlank { "获取私聊密钥失败" },
                    )
                }
                val key = root.optString("Key").ifBlank { root.optString("key") }
                if (key.isBlank()) {
                    throw ApiException("invalid_response", res.code, "getKey 响应缺少 Key")
                }
                key
            }
        }

    suspend fun getArticles(
        page: Int = 1,
        size: Int = 20,
        sort: String = "latest",
        type: String = "recent",
        cacheMode: String? = null,
    ): ArticlePage {
        val builder = Request.Builder()
            .url("$BASE_URL/articles?p=$page&size=$size&sort=$sort&type=$type")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val articles = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseArticleSummary)
        }
        return ArticlePage(articles, parsePagination(data.optJSONObject("pagination")))
    }

    suspend fun getArticleDetail(articleId: String, cacheMode: String? = null): ArticleDetail {
        val builder = Request.Builder()
            .url("$BASE_URL/articles/$articleId?includeInteractions=true")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "文章详情响应缺少 data")
        return parseArticleDetail(data)
    }

    suspend fun getChatMessages(
        size: Int = 20,
        before: String? = null,
        after: String? = null,
        cacheMode: String? = null,
    ): ChatMessagePage {
        var url = "$BASE_URL/chat/messages?size=$size"
        if (!before.isNullOrBlank()) url += "&before=$before"
        if (!after.isNullOrBlank()) url += "&after=$after"
        val builder = Request.Builder().url(url).withAuth().get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val messages = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseChatMessage)
        }
        return ChatMessagePage(
            messages = messages,
            // 不传游标时 hasMore 指的是「还有更早的消息」，正好是下拉加载要的方向。
            hasMore = data.optBoolean("hasMore"),
            nextBefore = data.optString("nextBefore"),
        )
    }

    /** GET /api/v3/me/settings/emotion-options —— 系统表情别名目录。 */
    suspend fun getEmotionOptions(): EmotionOptions {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/settings/emotion-options")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val groups = data.optJSONArray("groups")?.let { outer ->
            (0 until outer.length()).mapNotNull { i ->
                val inner = outer.optJSONArray(i) ?: return@mapNotNull null
                (0 until inner.length()).mapNotNull { j ->
                    inner.optString(j).takeIf { it.isNotBlank() }
                }
            }.filter { it.isNotEmpty() }
        }.orEmpty()
        val defaults = data.optJSONArray("defaults")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { it.isNotBlank() } }
        }.orEmpty()
        return EmotionOptions(groups = groups, defaults = defaults)
    }

    /** GET /api/v3/me/settings/emoji-groups —— 本人图片表情分组。 */
    suspend fun getEmojiGroups(page: Int = 1, size: Int = 50): EmojiGroupPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/settings/emoji-groups?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val groups = (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            EmojiGroup(
                id = item.id("id"),
                name = item.optString("name"),
                sort = item.optInt("sort"),
                type = item.optInt("type"),
            )
        }
        return EmojiGroupPage(groups, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/settings/emoji-groups/{groupId}/emojis —— 分组内的图片表情。 */
    suspend fun getGroupEmojis(
        groupId: String,
        page: Int = 1,
        size: Int = 50,
    ): EmojiItemPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/settings/emoji-groups/$groupId/emojis?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            EmojiItem(
                id = item.id("id"),
                emojiId = item.id("emojiId"),
                name = item.optString("name"),
                sort = item.optInt("sort"),
                url = item.optString("url"),
                groupId = groupId,
            ).takeIf { it.url.isNotBlank() }
        }
        return EmojiItemPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /**
     * POST /api/v3/me/settings/emojis —— 按 HTTPS 地址登记到本人「全部」表情分组。
     * 对齐网页端 CollectChatEmoji / `Im("", url, …)`：聊天室长按图片「加入表情包」。
     */
    suspend fun addEmojiByUrl(
        url: String,
        name: String = "",
        sort: Int = 0,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): EmojiItem {
        val body = JSONObject()
            .put("url", url)
            .put("name", name)
            .put("sort", sort)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/settings/emojis")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return EmojiItem(
            id = data.id("id"),
            emojiId = data.id("emojiId"),
            name = data.optString("name"),
            sort = data.optInt("sort"),
            url = data.optString("url").ifBlank { url },
            groupId = data.id("groupId"),
        )
    }

    /**
     * DELETE /api/v3/me/settings/emoji-groups/{groupId}/emojis/{itemId}
     * 从本人分组移出；从「全部」组移出会同步其它组。
     */
    suspend fun removeGroupEmoji(
        groupId: String,
        itemId: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ) {
        execute(
            Request.Builder()
                .url("$BASE_URL/me/settings/emoji-groups/$groupId/emojis/$itemId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
    }

    suspend fun sendChatMessage(
        content: String,
        idempotencyKey: String,
    ): String? {
        val body = JSONObject()
            .put("content", content)
            .put("client", CLIENT_TAG) // 如 Android/FishPiX 3.0.7
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/messages")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return root.optJSONObject("data")?.optString("id")?.takeIf { it.isNotBlank() }
    }

    suspend fun getOnlineUsers(page: Int = 1, size: Int = 20): OnlineUsersResult {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/online-users?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val users = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseOnlineUser)
        }
        // 文档里在线人数在 data.pagination.total；兼容部分部署直接放在 data.total。
        val total = data.optJSONObject("pagination")?.optInt("total")
            ?.takeIf { it > 0 }
            ?: data.optInt("total")
        return OnlineUsersResult(
            users = users,
            total = total,
            hasMore = data.optBoolean("hasMore"),
            nodesSampledAt = data.optLong("nodesSampledAt"),
            nodesComplete = data.optBoolean("nodesComplete"),
        )
    }

    /**
     * 通用实时票据。
     *
     * 五个频道（chat / notifications / messages / article / breezemoons）的票据接口
     * 返回结构完全一致，只有路径与 `channel` 默认值不同，故收成一个方法。
     * 服务端不接受自定义频道，`channel` 以响应里的值为准，缺失时才用兜底值。
     */
    private suspend fun realtimeTicket(path: String, fallbackChannel: String): RealtimeTicket {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL$path")
                .withAuth()
                .post(emptyBody)
                .build()
        )
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "实时票据响应缺少 data")
        return RealtimeTicket(
            ticket = data.optString("ticket"),
            expiresIn = data.optLong("expiresIn"),
            path = data.optString("path").ifBlank { "/api/v3/realtime" },
            channel = data.optString("channel").ifBlank { fallbackChannel },
        )
    }

    suspend fun getChatRealtimeTicket(): RealtimeTicket =
        realtimeTicket("/chat/realtime-ticket", "chat")

    /** 通知频道：帧为 `notifications.changed`，`data` 恒为 `{}`。 */
    suspend fun getNotificationsRealtimeTicket(): RealtimeTicket =
        realtimeTicket("/realtime/tickets", "notifications")

    /** 私信频道：帧为 `messages.changed`，`data` 恒为 `{}`。 */
    suspend fun getMessagesRealtimeTicket(): RealtimeTicket =
        realtimeTicket("/me/messages/realtime-ticket", "messages")

    /**
     * POST /api/v3/uploads/tickets —— 短期文件上传票据。
     *
     * 票据 180 秒有效，取出后要立刻往 `uploadUrl` 传文件，不要提前取一堆放着。
     * 注意这是**权限点**：老登录令牌可能没有 `uploads.write`（服务端会回 403），
     * 这不是网络错误，重试无用，得重新登录换令牌。
     */
    suspend fun getUploadTicket(): UploadTicket {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/uploads/tickets")
                .withAuth()
                .post(emptyBody)
                .build()
        )
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "上传票据响应缺少 data")
        val url = data.optString("uploadURL")
        if (url.isBlank()) throw ApiException("invalid_response", 200, "上传票据缺少 uploadURL")
        return UploadTicket(
            ticket = data.optString("ticket"),
            tokenType = data.optString("tokenType").ifBlank { "Bearer" },
            uploadUrl = url,
            fieldName = data.optString("fieldName").ifBlank { "file" },
            expiresIn = data.optLong("expiresIn"),
        )
    }

    suspend fun getChatTopic(): String {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/topic")
                .withAuth()
                .get()
                .build()
        )
        return root.optJSONObject("data")?.optString("text").orEmpty()
    }

    /**
     * PUT /api/v3/chat/topic —— 修改聊天室话题。
     *
     * 每次成功修改消耗 16 积分；超长 / 无有效内容 422，余额不足 409（insufficient_points）。
     * 返回保存后的纯文本（服务端会按话题字符规则过滤并去首尾空白）。
     */
    suspend fun setChatTopic(text: String, idempotencyKey: String): String {
        val body = JSONObject().put("text", text)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/topic")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return root.optJSONObject("data")?.optString("text").orEmpty()
    }

    /** GET /api/v3/chat/bubbles —— 免费 + VIP 气泡目录。 */
    suspend fun getChatBubbles(): List<ChatBubbleCatalogItem> {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/bubbles")
                .withAuth()
                .get()
                .build()
        )
        val list = root.optJSONObject("data")?.optJSONArray("list") ?: JSONArray()
        return (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) return@mapNotNull null
            ChatBubbleCatalogItem(
                id = id,
                name = item.optString("name").ifBlank { id },
                access = item.optString("access"),
                style = item.optJSONObject("style")?.let(::parseBubbleStyle) ?: ChatBubbleStyle(),
                bubbleRevision = item.optString("bubbleRevision"),
            )
        }
    }

    /** GET /api/v3/me/chat-appearance */
    suspend fun getChatAppearance(): ChatAppearance {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/chat-appearance")
                .withAuth()
                .get()
                .build()
        )
        return parseChatAppearance(root.optJSONObject("data"))
    }

    /**
     * PUT /api/v3/me/chat-appearance —— `bubbleId`+`frameId` 成对，或单独 `redPacketSkinId`。
     */
    suspend fun putChatAppearance(
        bubbleId: String? = null,
        frameId: String? = null,
        redPacketSkinId: String? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): ChatAppearance {
        val body = JSONObject()
        if (bubbleId != null) body.put("bubbleId", bubbleId)
        if (frameId != null) body.put("frameId", frameId)
        if (redPacketSkinId != null) body.put("redPacketSkinId", redPacketSkinId)
        if (body.length() == 0) {
            throw ApiException("invalid_request", 422, "至少提交一项外观选择")
        }
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/chat-appearance")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return parseChatAppearance(root.optJSONObject("data"))
    }

    /**
     * GET /api/v3/appearance-shop
     * [includeVipWeekly] / [includeRedPacketSkins] 对应查询参数值为 `1`。
     */
    suspend fun getAppearanceShop(
        includeVipWeekly: Boolean = true,
        includeRedPacketSkins: Boolean = false,
    ): List<AppearanceShopItem> {
        val url = buildString {
            append("$BASE_URL/appearance-shop?")
            if (includeVipWeekly) append("includeVipWeekly=1&")
            if (includeRedPacketSkins) append("includeRedPacketSkins=1&")
        }.trimEnd('&', '?')
        val root = execute(
            Request.Builder()
                .url(url)
                .withAuth()
                .get()
                .build()
        )
        val list = root.optJSONObject("data")?.optJSONArray("list") ?: JSONArray()
        return (0 until list.length()).mapNotNull { index ->
            val item = list.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) return@mapNotNull null
            AppearanceShopItem(
                id = id,
                kind = item.optString("kind"),
                styleId = item.optString("styleId"),
                name = item.optString("name").ifBlank { id },
                version = item.optInt("version", 1),
                price7 = item.optInt("price7"),
                price30 = item.optInt("price30"),
                enabled = item.optBoolean("enabled", true),
                revision = item.optString("revision"),
                vipIncluded = item.optBoolean("vipIncluded"),
                style = (item.optJSONObject("bubbleStyle") ?: item.optJSONObject("style"))
                    ?.let(::parseBubbleStyle),
            )
        }
    }

    /** POST /api/v3/me/appearance-purchases */
    suspend fun purchaseAppearance(
        productId: String,
        days: Int,
        revision: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): Long {
        val body = JSONObject()
            .put("productId", productId)
            .put("days", days)
            .put("revision", revision)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/appearance-purchases")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return root.optJSONObject("data")?.optLong("expiresAt") ?: 0L
    }

    /** GET /api/v3/me —— 当前登录用户基础资料。 */
    suspend fun getMe(cacheMode: String? = null): MeProfile {
        val builder = Request.Builder()
            .url("$BASE_URL/me")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "用户资料响应缺少 data")
        return parseMe(data)
    }

    /**
     * GET /api/v3/users/{userName} —— 公开资料，额外带 cardBg（个性卡片背景）与 userOnlineFlag。
     * 资料按隐私范围读取，收回公开权限后无权读者返回 403。
     */
    suspend fun getPublicUser(userName: String): MeProfile {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/users/${encodePath(userName)}")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data")
            ?: throw ApiException("invalid_response", 200, "公开资料响应缺少 data")
        return parseMe(data).copy(
            cardBg = data.optString("cardBg"),
        )
    }

    // ───────────────────────── 用户主页的各个列表 ─────────────────────────

    private suspend fun articleList(url: String): ArticlePage {
        val root = execute(Request.Builder().url(url).withAuth().get().build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val articles = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseArticleSummary)
        }
        return ArticlePage(articles, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/users/{userName}/articles */
    suspend fun getUserArticles(userName: String, page: Int = 1, size: Int = 20): ArticlePage =
        articleList("$BASE_URL/users/${encodePath(userName)}/articles?p=$page&size=$size")

    /** GET /api/v3/users/{userName}/watching/articles —— 订阅的文章。 */
    suspend fun getUserWatchingArticles(userName: String, page: Int = 1, size: Int = 20): ArticlePage =
        articleList("$BASE_URL/users/${encodePath(userName)}/watching/articles?p=$page&size=$size")

    /** GET /api/v3/users/{userName}/following/articles —— 收藏的文章。 */
    suspend fun getUserCollectedArticles(userName: String, page: Int = 1, size: Int = 20): ArticlePage =
        articleList("$BASE_URL/users/${encodePath(userName)}/following/articles?p=$page&size=$size")

    /** GET /api/v3/users/{userName}/breezemoons —— 清风明月。 */
    suspend fun getUserBreezemoons(userName: String, page: Int = 1, size: Int = 20): BreezemoonPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/users/${encodePath(userName)}/breezemoons?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseBreezemoon)
        }
        return BreezemoonPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/users/{userName}/comments —— 公开署名的评论与段评。 */
    suspend fun getUserComments(userName: String, page: Int = 1, size: Int = 20): UserCommentPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/users/${encodePath(userName)}/comments?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            val author = json.author()
            UserComment(
                id = json.id("id"),
                articleId = json.id("articleId"),
                parentId = json.id("parentId"),
                type = json.optInt("type"),
                content = json.optString("content"),
                contentHtml = json.optString("contentHtml"),
                contentVisible = json.optBoolean("contentVisible", true),
                createdAt = json.optLong("createdAt"),
                anonymous = json.optBoolean("anonymous"),
                articleTitle = json.optJSONObject("article")?.optString("title").orEmpty(),
                authorName = author.name,
                authorAvatarUrl = author.avatarUrl,
            )
        }
        return UserCommentPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/users/{userName}/medals —— 公开展示的有效勋章。 */
    suspend fun getUserMedals(userName: String, page: Int = 1, size: Int = 20): MedalPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/users/${encodePath(userName)}/medals?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return MedalPage(
            medals = parseMedals(data.optJSONArray("list")),
            pagination = parsePagination(data.optJSONObject("pagination")),
        )
    }

    private fun parseUserBrief(json: JSONObject): UserBrief = UserBrief(
        id = json.id("id"),
        userName = json.optString("userName"),
        userNickname = json.optString("userNickname"),
        avatarUrl = json.optString("userAvatarURL"),
    )

    private suspend fun userBriefList(url: String): UserBriefPage {
        val root = execute(Request.Builder().url(url).withAuth().get().build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val users = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseUserBrief)
        }
        return UserBriefPage(users, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/users/{userName}/followers */
    suspend fun getUserFollowers(userName: String, page: Int = 1, size: Int = 20): UserBriefPage =
        userBriefList("$BASE_URL/users/${encodePath(userName)}/followers?p=$page&size=$size")

    /** GET /api/v3/users/{userName}/following/users */
    suspend fun getUserFollowing(userName: String, page: Int = 1, size: Int = 20): UserBriefPage =
        userBriefList("$BASE_URL/users/${encodePath(userName)}/following/users?p=$page&size=$size")

    // ───────────────────────── 我的内容（/me 系列） ─────────────────────────

    /** GET /api/v3/me/collections —— 收藏的文章。 */
    suspend fun getMyCollections(page: Int = 1, size: Int = 20): ArticlePage =
        articleList("$BASE_URL/me/collections?p=$page&size=$size")

    /** GET /api/v3/me/subscriptions —— 订阅的文章。 */
    suspend fun getMySubscriptions(page: Int = 1, size: Int = 20): ArticlePage =
        articleList("$BASE_URL/me/subscriptions?p=$page&size=$size")

    /** GET /api/v3/me/subscriptions/{targetId} */
    suspend fun getSubscriptionState(targetId: String): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/subscriptions/$targetId")
                .withAuth()
                .get()
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** PUT /api/v3/me/subscriptions/{targetId} */
    suspend fun putSubscription(targetId: String, idempotencyKey: String = UUID.randomUUID().toString()): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/subscriptions/$targetId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(emptyBody)
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** DELETE /api/v3/me/subscriptions/{targetId} */
    suspend fun deleteSubscription(targetId: String, idempotencyKey: String = UUID.randomUUID().toString()): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/subscriptions/$targetId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete(emptyBody)
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** GET /api/v3/me/collections/{targetId} */
    suspend fun getCollectionState(targetId: String): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/collections/$targetId")
                .withAuth()
                .get()
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** PUT /api/v3/me/collections/{targetId} */
    suspend fun putCollection(targetId: String, idempotencyKey: String = UUID.randomUUID().toString()): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/collections/$targetId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(emptyBody)
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** DELETE /api/v3/me/collections/{targetId} */
    suspend fun deleteCollection(targetId: String, idempotencyKey: String = UUID.randomUUID().toString()): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/collections/$targetId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete(emptyBody)
                .build()
        )
        return root.optJSONObject("data")?.optBoolean("following") == true
    }

    /** GET /api/v3/me/drafts */
    suspend fun getMyDrafts(page: Int = 1, size: Int = 20): DraftPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/drafts?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            Draft(
                id = json.id("id"),
                title = json.optString("title"),
                summary = json.optString("summary"),
                tags = json.optString("tags"),
                type = json.optInt("type"),
                columnId = json.optString("columnId"),
                columnTitle = json.optString("columnTitle"),
                chapterNo = json.optInt("chapterNo"),
                createdAt = json.optLong("createdAt"),
                updatedAt = json.optLong("updatedAt"),
            )
        }
        return DraftPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/drafts/{draftId} —— 草稿详情（正文与全部选项）。 */
    suspend fun getDraftDetail(draftId: String): DraftDetail {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/drafts/$draftId")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return DraftDetail(
            id = data.id("id").ifBlank { draftId },
            title = data.optString("title"),
            content = data.optString("content"),
            thoughtContent = data.optString("thoughtContent"),
            tags = data.optString("tags"),
            type = data.optInt("type"),
            columnId = data.optString("columnId"),
            columnTitle = data.optString("columnTitle"),
            chapterNo = data.optInt("chapterNo"),
            rewardContent = data.optString("rewardContent"),
            rewardPoint = data.optInt("rewardPoint"),
            qnaOfferPoint = data.optInt("qnaOfferPoint"),
            commentable = if (data.has("commentable")) data.optBoolean("commentable", true) else true,
            anonymous = data.optBoolean("anonymous"),
            notifyFollowers = data.optBoolean("notifyFollowers"),
            showInList = if (data.has("showInList")) data.optInt("showInList", 1) != 0 else true,
            statement = data.optInt("statement"),
            createdAt = data.optLong("createdAt"),
            updatedAt = data.optLong("updatedAt"),
        )
    }

    /** PUT /api/v3/me/drafts/{draftId} —— 完整替换草稿。 */
    suspend fun updateDraft(
        draftId: String,
        title: String,
        content: String,
        tags: String,
        type: Int,
        columnId: String,
        columnTitle: String,
        chapterNo: Int,
        rewardContent: String,
        rewardPoint: Int,
        commentable: Boolean,
        anonymous: Boolean,
        notifyFollowers: Boolean,
        showInList: Boolean,
        statement: Int,
        idempotencyKey: String,
    ) {
        val body = JSONObject()
            .put("title", title)
            .put("content", content)
            .put("thoughtContent", "")
            .put("tags", tags)
            .put("type", type)
            .put("columnId", columnId)
            .put("columnTitle", columnTitle)
            .put("chapterNo", if (chapterNo > 0) chapterNo.toString() else "")
            .put("rewardContent", rewardContent)
            .put("rewardPoint", rewardPoint)
            .put("qnaOfferPoint", 0)
            .put("commentable", commentable)
            .put("anonymous", anonymous)
            .put("notifyFollowers", notifyFollowers)
            .put("showInList", if (showInList) 1 else 0)
            .put("statement", statement)
        execute(
            Request.Builder()
                .url("$BASE_URL/me/drafts/$draftId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    /** GET /api/v3/me/columns */
    suspend fun getMyColumns(page: Int = 1, size: Int = 20): ColumnPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/columns?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            ColumnSummary(
                id = json.id("id"),
                title = json.optString("title"),
                coverUrl = json.optString("coverURL"),
                order = json.optInt("order"),
                articleCount = json.optInt("articleCount"),
                createdAt = json.optLong("createdAt"),
                updatedAt = json.optLong("updatedAt"),
            )
        }
        return ColumnPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/follows/users */
    suspend fun getMyFollows(page: Int = 1, size: Int = 20): UserBriefPage =
        userBriefList("$BASE_URL/me/follows/users?p=$page&size=$size")

    /** GET /api/v3/me/follows/tags */
    suspend fun getMyFollowTags(page: Int = 1, size: Int = 20): TagBriefPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/follows/tags?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val tags = (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            TagBrief(
                id = json.id("id"),
                title = json.optString("title"),
                uri = json.optString("uri"),
                description = json.optString("description"),
                iconUrl = json.optString("iconURL"),
                articleCount = json.optInt("articleCount"),
                followerCount = json.optInt("followerCount"),
            )
        }
        return TagBriefPage(tags, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/bag —— 背包物品数量。 */
    suspend fun getMyBag(): List<BagItem> {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/bag")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        return (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            BagItem(code = json.optString("code"), count = json.optInt("count"))
        }.filter { it.code.isNotBlank() }
    }

    /** GET /api/v3/me/points —— 积分流水。 */
    suspend fun getMyPoints(page: Int = 1, size: Int = 20): PointPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/points?p=$page&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            val json = list.optJSONObject(index) ?: return@mapNotNull null
            PointRecord(
                time = json.optLong("time"),
                amount = json.optInt("amount"),
                operation = json.optString("operation"),
                balance = json.optInt("balance"),
                type = json.optInt("type"),
                displayType = json.optString("displayType"),
                descriptionHtml = json.optString("descriptionHtml"),
            )
        }
        return PointPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/membership —— 未开通返回 active=false、空 levelCode。 */
    suspend fun getMembership(): Membership {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/membership")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: return Membership()
        val config = data.optJSONObject("config")
        return Membership(
            active = data.optBoolean("active"),
            levelCode = data.optString("levelCode"),
            expiresAt = data.optLong("expiresAt"),
            nicknameBold = config?.optBoolean("bold") ?: false,
            nicknameUnderline = config?.optBoolean("underline") ?: false,
            nicknameColor = config?.optString("color").orEmpty(),
            autoCheckin = config?.optBoolean("autoCheckin") ?: false,
            checkinCard = config?.optInt("checkinCard") ?: 0,
            metal = config?.optBoolean("metal") ?: false,
            jointVip = config?.optBoolean("jointVip") ?: false,
        )
    }

    /**
     * GET /api/v3/membership/styles —— 全量有效会员昵称样式快照。
     * 带 [version] 时若未变化返回 `unchanged=true` 且无 list。
     */
    suspend fun getMembershipStyles(version: String? = null): MembershipStylesSnapshot {
        val url = buildString {
            append("$BASE_URL/membership/styles")
            if (!version.isNullOrBlank()) {
                append("?version=")
                append(java.net.URLEncoder.encode(version, "UTF-8"))
            }
        }
        val root = execute(
            Request.Builder()
                .url(url)
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val unchanged = data.optBoolean("unchanged")
        val snapVersion = data.optString("version")
        val maxAgeMs = data.optInt("maxAgeMs").coerceIn(0, 30_000)
        if (unchanged) {
            return MembershipStylesSnapshot(
                version = snapVersion,
                unchanged = true,
                maxAgeMs = maxAgeMs,
            )
        }
        val list = data.optJSONArray("list") ?: JSONArray()
        val map = LinkedHashMap<String, MembershipNicknameStyle>(list.length())
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val userId = item.optString("userId")
            if (userId.isBlank()) continue
            if (item.isNull("configJson")) {
                // null = 未知，不当成非会员；客户端按无样式渲染即可。
                map[userId] = MembershipNicknameStyle(unknown = true)
                continue
            }
            val raw = item.optString("configJson")
            map[userId] = parseNicknameConfigJson(raw)
        }
        return MembershipStylesSnapshot(
            version = snapVersion,
            unchanged = false,
            maxAgeMs = maxAgeMs,
            byUserId = map,
        )
    }

    /**
     * PUT /api/v3/me/membership/config —— 部分更新本人昵称展示。
     * 至少一项；无有效会员 404。成功后应再拉一次 [getMembership]。
     */
    suspend fun putMembershipConfig(
        bold: Boolean? = null,
        underline: Boolean? = null,
        color: String? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): MembershipNicknameStyle {
        val body = JSONObject()
        if (bold != null) body.put("bold", bold)
        if (underline != null) body.put("underline", underline)
        if (color != null) body.put("color", color)
        if (body.length() == 0) {
            throw ApiException("invalid_request", 422, "至少提交一个昵称样式字段")
        }
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/membership/config")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val config = root.optJSONObject("data")?.optJSONObject("config")
        return MembershipNicknameStyle.fromConfig(
            bold = config?.optBoolean("bold") ?: false,
            underline = config?.optBoolean("underline") ?: false,
            color = config?.optString("color").orEmpty(),
            isVip = true,
        )
    }

    private fun parseNicknameConfigJson(raw: String): MembershipNicknameStyle {
        if (raw.isBlank() || raw == "{}") {
            return MembershipNicknameStyle(isVip = true)
        }
        return try {
            val obj = JSONObject(raw)
            MembershipNicknameStyle.fromConfig(
                bold = obj.optBoolean("bold"),
                underline = obj.optBoolean("underline"),
                color = obj.optString("color"),
                isVip = true,
            )
        } catch (_: Exception) {
            MembershipNicknameStyle(unknown = true)
        }
    }

    /** GET /api/v3/me/checkin —— 只读签到状态，不执行签到。 */
    suspend fun getCheckin(): CheckinStatus {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/checkin")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: return CheckinStatus()
        return CheckinStatus(
            checkedIn = data.optBoolean("checkedIn"),
            liveness = data.optDouble("liveness"),
            threshold = data.optInt("threshold").takeIf { it > 0 } ?: 100,
            streak = data.optInt("streak"),
        )
    }

    /** GET /api/v3/me/medals —— 按显示顺序返回。 */
    suspend fun getMedals(size: Int = 20): MedalPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/medals?p=1&size=$size")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return MedalPage(
            medals = parseMedals(data.optJSONArray("list")),
            pagination = parsePagination(data.optJSONObject("pagination")),
        )
    }

    /**
     * GET /api/v3/me/notifications —— 读取不会自动标记已读。
     * type：all / commented / reply / at / following / point / broadcast / sys-ann。
     */
    suspend fun getNotifications(
        type: String = "all",
        status: String = "all",
        page: Int = 1,
        size: Int = 20,
        cacheMode: String? = null,
    ): NotificationPage {
        val builder = Request.Builder()
            .url("$BASE_URL/me/notifications?type=$type&status=$status&p=$page&size=$size")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseNotification)
        }
        return NotificationPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** GET /api/v3/me/notifications/unread-count */
    suspend fun getNotificationUnreadCount(): Int {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/notifications/unread-count")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: return 0
        // 兼容 data 直接是数字 / data.count / data.unreadCount 三种形态。
        return when {
            data.has("count") -> data.optInt("count")
            data.has("unreadCount") -> data.optInt("unreadCount")
            else -> data.optInt("total")
        }
    }

    /** POST /api/v3/me/notifications/read —— 批量标记已读。 */
    suspend fun markNotificationsRead(ids: List<String>) {
        if (ids.isEmpty()) return
        val body = JSONObject().put("ids", JSONArray(ids))
        execute(
            Request.Builder()
                .url("$BASE_URL/me/notifications/read")
                .withAuth()
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ═════════════════════════ P0-2 聊天撤回 ═════════════════════════

    /** DELETE /api/v3/chat/messages/{messageId} —— 撤回自己的聊天室消息。 */
    suspend fun revokeChatMessage(messageId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/chat/messages/$messageId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
    }

    // ═════════════════════════ P0-3 红包 ═════════════════════════

    /**
     * POST /api/v3/chat/red-packets —— 发红包。
     *
     * 只传当前类型需要的字段。拼手气/普通/心跳带 count，专属带 recipientIds，
     * 心跳和猜拳带 riskAccepted=true。多传空数组或 false 会被 422 拒绝。
     */
    suspend fun createRedPacket(
        type: String,
        money: Int,
        count: Int,
        message: String,
        recipientIds: List<String>,
        gesture: Int?,
        idempotencyKey: String,
    ): String? {
        // 文档：不适用的字段不要传。空数组 / false 会被 422 拒掉，表现为按钮有反应但红包发不出去。
        val body = JSONObject()
            .put("type", type)
            .put("money", money)
        when (type) {
            "random", "average", "heartbeat" -> body.put("count", count)
            "specify" -> body.put("recipientIds", JSONArray(recipientIds))
            "rockPaperScissors" -> if (gesture != null) body.put("gesture", gesture)
        }
        if (type == "heartbeat" || type == "rockPaperScissors") {
            body.put("riskAccepted", true)
        }
        if (message.isNotBlank()) body.put("message", message)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/red-packets")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data") ?: return null
        // 红包 ID 可能以 messageId / id / oId 任一字段返回，防御式取。
        return listOf("messageId", "id", "oId", "redPacketId")
            .firstNotNullOfOrNull { data.optString(it).takeIf { v -> v.isNotBlank() } }
    }

    /** GET /api/v3/chat/red-packets/{id} —— 红包详情（含领取记录）。 */
    suspend fun getRedPacket(id: String): RedPacketDetail {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/red-packets/$id")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        // v3 用 claims；经典/兼容字段可能是 who / got / list。
        val claimsJson = data.optJSONArray("claims")
            ?: data.optJSONArray("who")
            ?: data.optJSONArray("got")
            ?: data.optJSONArray("list")
        val claims = claimsJson?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                parseRedPacketClaim(item)
            }
        }.orEmpty()
        val sender = data.optJSONObject("sender")
        val mine = data.optJSONObject("currentUserClaim")
        val myAmount = when {
            mine != null && !mine.isNull("amount") -> mine.optInt("amount")
            data.has("myClaimAmount") && !data.isNull("myClaimAmount") -> data.optInt("myClaimAmount")
            data.has("myAmount") && !data.isNull("myAmount") -> data.optInt("myAmount")
            else -> null
        }
        val claimedByMe = data.optBoolean("claimed") || mine != null || myAmount != null
        return RedPacketDetail(
            id = data.id("id").ifBlank { id },
            type = data.optString("type").ifBlank { "random" },
            message = data.optString("message").ifBlank { data.optString("msg") },
            money = data.optInt("money"),
            count = data.optInt("count").takeIf { it > 0 }
                ?: data.optInt("totalCount").takeIf { it > 0 } ?: 0,
            got = data.optInt("got").takeIf { it > 0 }
                ?: data.optInt("gotCount").takeIf { it > 0 }
                ?: claims.size,
            averageMoney = data.optInt("averageMoney").takeIf { it > 0 }
                ?: data.optInt("eachMoney").takeIf { it > 0 } ?: 0,
            senderName = sender?.optString("userNickname").orEmpty().ifBlank {
                sender?.optString("userName").orEmpty().ifBlank {
                    data.optString("senderName").ifBlank { data.optString("userName") }
                }
            },
            senderUserName = sender?.optString("userName").orEmpty().ifBlank {
                data.optString("senderUserName").ifBlank { data.optString("userName") }
            },
            claims = claims,
            claimedByMe = claimedByMe,
            myClaimAmount = myAmount,
        )
    }

    private fun parseRedPacketClaim(item: JSONObject): RedPacketClaim {
        val who = item.optJSONObject("user") ?: item.optJSONObject("claimer")
        val amount = when {
            item.has("amount") && !item.isNull("amount") -> item.optInt("amount")
            item.has("userMoney") && !item.isNull("userMoney") -> item.optInt("userMoney")
            item.has("money") && !item.isNull("money") -> item.optInt("money")
            else -> 0
        }
        val outcome = item.optString("outcome").ifBlank {
            item.optString("result").ifBlank { item.optString("gestureResult") }
        }
        return RedPacketClaim(
            userName = who?.optString("userName").orEmpty()
                .ifBlank { item.optString("userName") },
            displayName = who?.optString("userNickname").orEmpty()
                .ifBlank { item.optString("userNickname") }
                .ifBlank { item.optString("userName") },
            avatarUrl = who?.optString("userAvatarURL").orEmpty()
                .ifBlank { item.optString("userAvatarURL") }
                .ifBlank { item.optString("avatar") },
            amount = amount,
            claimedAt = item.optLong("claimedAt").takeIf { it > 0 }
                ?: item.optLong("time").takeIf { it > 0 } ?: 0L,
            gesture = if (item.isNull("gesture") || !item.has("gesture")) null else item.optInt("gesture"),
            result = when (outcome.lowercase()) {
                "win" -> "赢了"
                "lose" -> "输了"
                "tie" -> "平局"
                else -> outcome
            },
        )
    }

    /**
     * POST /api/v3/chat/red-packets/{id}/claims —— 领红包。
     *
     * `riskAccepted` 文档列为必传，一律带 true；猜拳红包另带出拳。
     * 返回本次领到的金额（拿不到就返回 null，UI 展示「已领取」即可）。
     */
    suspend fun claimRedPacket(
        id: String,
        gesture: Int?,
        idempotencyKey: String,
    ): Int? {
        val body = JSONObject().put("riskAccepted", true)
        if (gesture != null) body.put("gesture", gesture)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/red-packets/$id/claims")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data") ?: return null
        return listOf("amount", "money", "got")
            .firstNotNullOfOrNull { data.optInt(it).takeIf { v -> v > 0 } }
    }

    // ═════════════════════════ P0-4 评论 ═════════════════════════

    private fun parseComment(json: JSONObject): Comment {
        val author = json.author()
        // v3 列表评论把赞踩 / 感谢 / 表态统一挂在 `interactions` 下：
        // vote:{id,vote,upCount,downCount}、thanks:{id,thanked,thankCount,thankPoint}、reactions:{...}。
        // 旧版顶层 vote/voteCount/thanksCount/thankedByMe/reactions 只作兜底。
        val interactions = json.optJSONObject("interactions")
        val voteNode = interactions?.optJSONObject("vote")
        val thanksNode = interactions?.optJSONObject("thanks")
        val voteRaw = when {
            voteNode != null -> if (voteNode.isNull("vote")) "" else voteNode.optString("vote")
            else -> json.optString("vote")
        }
        val voteState = when (voteRaw.lowercase()) {
            "up" -> 1
            "down" -> -1
            else -> voteRaw.toIntOrNull() ?: 0
        }
        val voteCount = voteNode?.optInt("upCount")?.takeIf { it > 0 }
            ?: json.optInt("voteCount").takeIf { it > 0 }
            ?: json.optJSONObject("voteSummary")?.optInt("up")?.takeIf { it > 0 }
            ?: 0
        val thanked = thanksNode?.let { it.optBoolean("thanked") } ?: (
            json.optBoolean("thanked") || json.optBoolean("thankedByMe")
            )
        val thanksCount = (if (thanksNode != null && !thanksNode.isNull("thankCount")) {
            thanksNode.optInt("thankCount")
        } else {
            null
        }) ?: json.optInt("thanksCount")
        val reactions = parseReactions(
            interactions?.optJSONObject("reactions") ?: json.optJSONObject("reactions"),
            json.optBoolean("reactionsUnavailable"),
        )
        return Comment(
            id = json.id("id"),
            articleId = json.id("articleId"),
            parentId = json.id("parentId").ifBlank {
                // UniApp / 旧字段：commentOriginalCommentId
                json.id("commentOriginalCommentId")
            }.ifBlank {
                json.optJSONObject("parent")?.id("id").orEmpty()
            },
            content = json.optString("content"),
            contentHtml = json.optString("contentHtml"),
            createdAt = json.optLong("createdAt"),
            authorName = author.name,
            authorUserName = author.userName,
            authorAvatarUrl = author.avatarUrl,
            anonymous = json.optBoolean("anonymous"),
            voteState = voteState,
            voteCount = voteCount,
            thanked = thanked,
            thanksCount = thanksCount,
            reactions = reactions,
        )
    }

    private fun commentList(json: JSONArray?): List<Comment> =
        json?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let(::parseComment)
            }
        }.orEmpty()

    /**
     * GET /api/v3/articles/{articleId}/comments —— 评论列表（第 1 页附带优质评论）。
     * [sort] 默认 `latest`：评论区新的在上面；接口默认 `oldest` 会把最新评论压到最后一页。
     */
    suspend fun getArticleComments(
        articleId: String,
        page: Int = 1,
        size: Int = 20,
        sort: String = "latest",
    ): CommentPage {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/comments?p=$page&size=$size&sort=$sort")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val comments = commentList(data.optJSONArray("comments"))
            .ifEmpty { commentList(data.optJSONArray("list")) }
        val nice = commentList(data.optJSONArray("articleNiceComment"))
            .ifEmpty { commentList(data.optJSONArray("niceComments")) }
        return CommentPage(comments, nice, parsePagination(data.optJSONObject("pagination")))
    }

    /**
     * POST /api/v3/articles/{articleId}/comments —— 发表评论 / 回复。
     * [parentId] 非空即为回复。
     */
    suspend fun postComment(
        articleId: String,
        content: String,
        parentId: String?,
        anonymous: Boolean,
        idempotencyKey: String,
    ): String? {
        val body = JSONObject().put("content", content)
        if (!parentId.isNullOrBlank()) body.put("parentId", parentId)
        if (anonymous) body.put("anonymous", true)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/comments")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data") ?: return null
        return data.id("id").takeIf { it.isNotBlank() }
    }

    /** DELETE /api/v3/comments/{commentId} —— 删除本人评论。 */
    suspend fun deleteComment(commentId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/comments/$commentId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
    }

    /** POST /api/v3/comments/{commentId}/thanks —— 感谢评论（不可撤销，扣 15 积分）。 */
    suspend fun thankComment(commentId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/comments/$commentId/thanks")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(emptyBody)
                .build()
        )
    }

    /** PUT /api/v3/comments/{commentId}/vote —— 评论点赞（vote=up）。 */
    suspend fun voteComment(commentId: String, vote: String, idempotencyKey: String) {
        val body = JSONObject().put("vote", vote)
        execute(
            Request.Builder()
                .url("$BASE_URL/comments/$commentId/vote")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    /** DELETE /api/v3/comments/{commentId}/vote —— 取消评论点赞。 */
    suspend fun unvoteComment(commentId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/comments/$commentId/vote")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
    }

    /** PUT /api/v3/comments/{targetId}/reactions —— 评论表态（同值再提交即取消）。 */
    suspend fun setCommentReaction(targetId: String, value: String, idempotencyKey: String) {
        val body = JSONObject().put("value", value)
        execute(
            Request.Builder()
                .url("$BASE_URL/comments/$targetId/reactions")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ═════════════════════════ P0-5 文章互动 ═════════════════════════

    /** PUT /api/v3/articles/{articleId}/vote —— 点赞文章（vote=up）。 */
    suspend fun voteArticle(articleId: String, vote: String, idempotencyKey: String) {
        val body = JSONObject().put("vote", vote)
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/vote")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        invalidateArticleDetail(articleId)
    }

    /** DELETE /api/v3/articles/{articleId}/vote —— 取消点赞。 */
    suspend fun unvoteArticle(articleId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/vote")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
        invalidateArticleDetail(articleId)
    }

    /** POST /api/v3/articles/{articleId}/thanks —— 感谢作者（扣 15 积分，不可撤销）。 */
    suspend fun thankArticle(articleId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/thanks")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(emptyBody)
                .build()
        )
        invalidateArticleDetail(articleId)
    }

    /** POST /api/v3/articles/{articleId}/reward —— 打赏解锁正文；成功后重拉详情拿 rewardContent。 */
    suspend fun rewardArticle(articleId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/reward")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(emptyBody)
                .build()
        )
    }

    /** PUT /api/v3/articles/{targetId}/reactions —— 文章表态（同值再提交即取消）。 */
    suspend fun setArticleReaction(targetId: String, value: String, idempotencyKey: String) {
        val body = JSONObject().put("value", value)
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$targetId/reactions")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        invalidateArticleDetail(targetId)
    }

    /**
     * 互动状态变了，把文章详情的磁盘缓存作废。
     * 详情缓存里带着 `interactions`（本人赞 / 感谢 / 表态），不清理的话下次点进去
     * 会先读到「还没赞」的旧状态，看着像点赞没生效。
     */
    private fun invalidateArticleDetail(articleId: String) {
        cache?.remove("$BASE_URL/articles/$articleId?includeInteractions=true")
    }

    /**
     * PUT /api/v3/chat/messages/{targetId}/reactions —— 聊天室消息表态。
     * 同账号对同一条消息只保留一个表情；同值再提交即取消（与文章/评论一致）。
     */
    suspend fun setChatMessageReaction(targetId: String, value: String, idempotencyKey: String): ReactionState {
        val body = JSONObject().put("value", value)
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/chat/messages/$targetId/reactions")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return parseReactions(root.optJSONObject("data"), unavailable = false)
    }

    /** GET /api/v3/reactions/emojis —— 可用表态表情目录。 */
    suspend fun getReactionEmojis(): List<ReactionItem> {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/reactions/emojis")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("emojis") ?: data.optJSONArray("list") ?: JSONArray()
        return (0 until list.length()).mapNotNull { i ->
            val item = list.optJSONObject(i) ?: return@mapNotNull null
            ReactionItem(
                value = item.optString("value"),
                emoji = item.optString("emoji").ifBlank { item.optString("value") },
                count = 0,
                selected = false,
            )
        }.filter { it.value.isNotBlank() }
    }

    // ═════════════════════════ P0-6 发帖 ═════════════════════════

    /**
     * POST /api/v3/articles —— 发布文章。
     *
     * type：0 普通、1 讨论、2 同城、5 问答、6 长篇；statement：0 无、1 AI、2 剧透、3 虚构。
     * 返回新文章 id，发布成功后直接进详情页。
     */
    suspend fun postArticle(
        title: String,
        content: String,
        tags: String,
        type: Int,
        anonymous: Boolean,
        notifyFollowers: Boolean,
        showInList: Boolean,
        commentable: Boolean,
        statement: Int,
        goodPost: Boolean,
        idempotencyKey: String,
        rewardPoint: Int = 0,
        rewardContent: String = "",
    ): String {
        val body = JSONObject()
            .put("title", title)
            .put("content", content)
            .put("type", type)
            .put("anonymous", anonymous)
            .put("notifyFollowers", notifyFollowers)
            .put("showInList", if (showInList) 1 else 0)
            .put("commentable", commentable)
            .put("statement", statement)
            .put("goodPost", goodPost)
        if (tags.isNotBlank()) body.put("tags", tags)
        if (rewardPoint > 0) {
            body.put("rewardPoint", rewardPoint)
            body.put("rewardContent", rewardContent)
        }
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/articles")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val id = data.id("id").takeIf { it.isNotBlank() }
            ?: data.optString("articleId").takeIf { it.isNotBlank() }
            ?: throw ApiException("invalid_response", 200, "发布响应缺少文章 ID")
        return id
    }

    /** PUT /api/v3/articles/{articleId} —— 编辑本人文章。 */
    suspend fun editArticle(
        articleId: String,
        title: String,
        content: String,
        tags: String,
        type: Int,
        commentable: Boolean,
        statement: Int,
        idempotencyKey: String,
        rewardPoint: Int = 0,
        rewardContent: String = "",
    ) {
        val body = JSONObject()
            .put("title", title)
            .put("content", content)
            .put("tags", tags)
            .put("type", type)
            .put("commentable", commentable)
            .put("statement", statement)
        if (rewardPoint > 0) {
            body.put("rewardPoint", rewardPoint)
            body.put("rewardContent", rewardContent)
        }
        execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ═════════════════════════ P0-7 关注 ═════════════════════════

    /** PUT /api/v3/me/follows/users/{targetId} —— 关注用户。 */
    suspend fun followUser(userId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/me/follows/users/$userId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .put(emptyBody)
                .build()
        )
    }

    /** DELETE /api/v3/me/follows/users/{targetId} —— 取消关注。 */
    suspend fun unfollowUser(userId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/me/follows/users/$userId")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .delete()
                .build()
        )
    }

    /**
     * GET /api/v3/me/follows/users/{targetId} —— 对该用户的关注状态。
     * 服务端字段不统一，防御式读：data.following / data.watching / data.exists。
     */
    suspend fun getFollowState(userId: String): Boolean {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/follows/users/$userId")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return data.optBoolean("following") || data.optBoolean("watching") || data.optBoolean("exists")
    }

    // ═════════════════════════ P0-8 私信 ═════════════════════════

    private fun parseConversation(json: JSONObject): Conversation {
        val peer = json.optJSONObject("peer") ?: json.optJSONObject("user")
        val last = json.optJSONObject("lastMessage")
        val peerId = json.id("peerId").ifBlank { peer?.id("id").orEmpty() }
        return Conversation(
            peerId = peerId,
            peerUserName = peer?.optString("userName").orEmpty().ifBlank { json.optString("userName") },
            peerName = peer?.optString("userNickname").orEmpty().ifBlank {
                peer?.optString("userName").orEmpty()
            },
            peerAvatarUrl = peer?.optString("userAvatarURL").orEmpty(),
            lastMessagePreview = json.optString("preview").ifBlank {
                last?.optString("preview").orEmpty()
            }.ifBlank {
                last?.optString("content").orEmpty()
            },
            lastMessageAt = parseFlexibleTime(json, "lastMessageAt").takeIf { it > 0 }
                ?: last?.let { node ->
                    parseFlexibleTime(node, "sentAt").takeIf { it > 0 }
                        ?: parseFlexibleTime(node, "time")
                } ?: 0L,
            // UniApp：message.fromId === currentUser.oId。V3 优先 fromMe，再兜底 fromId ≠ peer。
            lastMessageFromMe = when {
                last?.has("fromMe") == true -> last.optBoolean("fromMe")
                json.has("fromMe") -> json.optBoolean("fromMe")
                last != null -> {
                    val fromId = last.id("fromId")
                    fromId.isNotBlank() && peerId.isNotBlank() && fromId != peerId
                }
                else -> false
            },
            unreadCount = json.optInt("unreadCount").takeIf { it > 0 }
                ?: json.optInt("unread").takeIf { it > 0 } ?: 0,
            available = json.optBoolean("available", true),
            peerOnline = when {
                peer?.has("userOnlineFlag") == true -> peer.optBoolean("userOnlineFlag")
                peer?.has("online") == true -> peer.optBoolean("online")
                peer?.has("receiverOnlineFlag") == true -> peer.optBoolean("receiverOnlineFlag")
                json.has("receiverOnlineFlag") -> json.optBoolean("receiverOnlineFlag")
                json.has("userOnlineFlag") -> json.optBoolean("userOnlineFlag")
                else -> null
            },
        )
    }

    /** GET /api/v3/me/conversations —— 私信会话列表。 */
    suspend fun getConversations(
        page: Int = 1,
        size: Int = 30,
        cacheMode: String? = null,
    ): Pair<List<Conversation>, Pagination?> {
        val builder = Request.Builder()
            .url("$BASE_URL/me/conversations?p=$page&size=$size")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: data.optJSONArray("conversations") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { i ->
            list.optJSONObject(i)?.let(::parseConversation)
        }.filter { it.peerId.isNotBlank() }
        return items to parsePagination(data.optJSONObject("pagination"))
    }

    /** GET /api/v3/me/conversations/{peerId} —— 会话信息（peer 资料）。 */
    suspend fun getConversation(peerId: String): Conversation? {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/conversations/$peerId")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: return null
        return parseConversation(data).takeIf { it.peerId.isNotBlank() }
    }

    private fun parsePrivateMessage(json: JSONObject): PrivateMessage = PrivateMessage(
        id = json.id("id"),
        fromMe = json.optBoolean("fromMe"),
        content = json.optString("content"),
        contentHtml = json.optString("contentHtml"),
        sentAt = parseFlexibleTime(json, "sentAt").takeIf { it > 0 }
            ?: parseFlexibleTime(json, "createdAt").takeIf { it > 0 }
            ?: parseFlexibleTime(json, "time"),
        peerId = json.id("fromId").ifBlank { json.id("toId") },
    )

    /**
     * GET /api/v3/me/conversations/{peerId}/messages —— 私信历史。
     * before / after 是互斥游标（毫秒时间戳），与聊天室同思路：拉历史用 before。
     */
    suspend fun getPrivateMessages(
        peerId: String,
        size: Int = 30,
        before: Long? = null,
        after: Long? = null,
        cacheMode: String? = null,
    ): PrivateMessagePage {
        var url = "$BASE_URL/me/conversations/$peerId/messages?size=$size"
        if (before != null) url += "&before=$before"
        if (after != null) url += "&after=$after"
        val builder = Request.Builder().url(url).withAuth().get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: data.optJSONArray("messages") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { i ->
            list.optJSONObject(i)?.let(::parsePrivateMessage)
        }
        return PrivateMessagePage(
            messages = items,
            hasMore = data.optBoolean("hasMore"),
            nextBefore = items.minOfOrNull { it.sentAt }.takeIf { (items.isNotEmpty() && it != 0L) },
        )
    }

    /** POST /api/v3/me/conversations/{peerId}/messages —— 发送私信。 */
    suspend fun sendPrivateMessage(peerId: String, content: String, idempotencyKey: String) {
        val body = JSONObject().put("content", content)
        execute(
            Request.Builder()
                .url("$BASE_URL/me/conversations/$peerId/messages")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    /** POST /api/v3/me/conversations/{peerId}/read —— 标记会话已读。 */
    suspend fun markConversationRead(peerId: String, idempotencyKey: String) {
        execute(
            Request.Builder()
                .url("$BASE_URL/me/conversations/$peerId/read")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(emptyBody)
                .build()
        )
    }

    /** GET /api/v3/me/messages/unread-count —— 私信未读总数。 */
    suspend fun getPrivateUnreadCount(): Int {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/messages/unread-count")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return when {
            data.has("count") -> data.optInt("count")
            data.has("unreadCount") -> data.optInt("unreadCount")
            data.has("total") -> data.optInt("total")
            else -> data.optInt("unread")
        }
    }

    /** POST /api/v3/me/point-transfers —— 积分转账（手续费含在 amount 里，至少 2 积分）。 */
    suspend fun transferPoints(userName: String, amount: Int, memo: String, idempotencyKey: String) {
        val body = JSONObject().put("userName", userName).put("amount", amount)
        if (memo.isNotBlank()) body.put("memo", memo)
        execute(
            Request.Builder()
                .url("$BASE_URL/me/point-transfers")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ═════════════════════════ P0-9 清风明月 ═════════════════════════

    /** GET /api/v3/breezemoons —— 全局清风流。 */
    suspend fun getBreezemoons(
        page: Int = 1,
        size: Int = 20,
        cacheMode: String? = null,
    ): BreezemoonPage {
        val builder = Request.Builder()
            .url("$BASE_URL/breezemoons?p=$page&size=$size")
            .withAuth()
            .get()
        if (cacheMode != null) builder.header(CacheMode.HEADER, cacheMode)
        val root = execute(builder.build())
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = (0 until list.length()).mapNotNull { index ->
            list.optJSONObject(index)?.let(::parseBreezemoon)
        }
        return BreezemoonPage(items, parsePagination(data.optJSONObject("pagination")))
    }

    /** POST /api/v3/breezemoons —— 发布清风明月（1–512 字符，HTML 标签会被服务端移除）。 */
    suspend fun postBreezemoon(content: String, idempotencyKey: String) {
        val body = JSONObject().put("content", content)
        execute(
            Request.Builder()
                .url("$BASE_URL/breezemoons")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ═════════════════════════ P0-10 注册 ═════════════════════════

    /** GET /api/v3/auth/registration-options —— 注册开关与邀请要求。 */
    suspend fun getRegistrationOptions(referral: String): RegistrationOptions {
        var url = "$BASE_URL/auth/registration-options"
        if (referral.isNotBlank()) url += "?referral=${java.net.URLEncoder.encode(referral, "UTF-8")}"
        val root = execute(Request.Builder().url(url).withAuth().get().build())
        val data = root.optJSONObject("data") ?: JSONObject()
        return RegistrationOptions(
            registrationAvailable = data.optBoolean("available", true) ||
                data.optBoolean("registrationAvailable", true),
            invitationRequired = data.optBoolean("invitationRequired") ||
                data.optBoolean("invitecodeRequired"),
        )
    }

    /**
     * POST /api/v3/auth/registration/request —— 申请注册短信。
     *
     * 需要极验 captcha；本端拿不到极验结果，`captcha` 传空字符串，
     * 服务端要求人机验证时会拒绝（422/400），此时引导用户去网页端完成注册。
     */
    suspend fun requestRegistration(
        userName: String,
        phone: String,
        invitecode: String,
        referral: String,
        captcha: String,
    ) {
        val body = JSONObject()
            .put("userName", userName)
            .put("userPhone", phone)
            .put("invitecode", invitecode)
        if (referral.isNotBlank()) body.put("referral", referral)
        if (captcha.isNotBlank()) body.put("captcha", captcha)
        execute(
            Request.Builder()
                .url("$BASE_URL/auth/registration/request")
                .header("User-Agent", BROWSER_UA)
                .header("Origin", ORIGIN)
                .header("Referer", REFERER)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    /** POST /api/v3/auth/registration/complete —— 用短信验证码完成注册。 */
    suspend fun completeRegistration(phone: String, code: String, password: String, referral: String) {
        val body = JSONObject()
            .put("userPhone", phone)
            .put("code", code)
            .put("userPassword", md5Lower(password))
        if (referral.isNotBlank()) body.put("referral", referral)
        execute(
            Request.Builder()
                .url("$BASE_URL/auth/registration/complete")
                .header("User-Agent", BROWSER_UA)
                .header("Origin", ORIGIN)
                .header("Referer", REFERER)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    // ───────────────────────── P1：批量已读 / 签到 / 昨日奖励 / 文章热度 ─────────────────────────

    /** POST /api/v3/me/notifications/read —— 批量标记通知已读；type 传 null 视为 all。返回变更条数。 */
    suspend fun markAllNotificationsRead(type: String? = null): Int {
        val body = JSONObject().put("type", type ?: "all")
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/notifications/read")
                .withAuth()
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return root.optJSONObject("data")?.optInt("changed", 0) ?: 0
    }

    /** GET /api/v3/activity/yesterday-reward 查询昨日活动奖励（注意：路径在 /me 下）。 */
    suspend fun getYesterdayReward(): YesterdayReward {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/activity/yesterday-reward")
                .withAuth()
                .get()
                .build()
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        return YesterdayReward(
            date = data.optInt("date", 0),
            amount = data.optInt("amount", 0),
            claimed = data.optBoolean("claimed", false),
            claimable = data.optBoolean("claimable", false),
        )
    }

    /**
     * POST /api/v3/me/activity/yesterday-reward —— 领取昨日活跃度奖励。
     * 文档要求 Idempotency-Key；可选 expectedDate（查询返回的 date，YYYYMMDD）。
     */
    suspend fun claimYesterdayReward(expectedDate: Int, idempotencyKey: String): Int {
        val body = JSONObject().apply {
            if (expectedDate > 0) put("expectedDate", expectedDate.toString())
        }
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/me/activity/yesterday-reward")
                .withAuth()
                .header("Idempotency-Key", idempotencyKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
        return root.optJSONObject("data")?.optInt("amount", 0) ?: 0
    }

    /**
     * 签到动作（P1）。v3 文档只给了只读状态接口，签到动作用社区沿用多年的
     * v1 老接口 `GET /user/checkedIn`（1.x 客户端同款路径），响应里 data 是提示文案。
     */
    suspend fun doCheckin(): String {
        val root = execute(
            Request.Builder()
                .url("https://fishpi.cn/user/checkedIn")
                .withAuth()
                .get()
                .build()
        )
        return root.optJSONObject("data")?.let {
            it.optString("data", it.optString("msg"))
        } ?: root.optString("msg").ifBlank { "签到成功" }
    }

    /** GET /api/v3/articles/{articleId}/heat —— 文章当前热度。 */
    suspend fun getArticleHeat(articleId: String): Int {
        val root = execute(
            Request.Builder()
                .url("$BASE_URL/articles/$articleId/heat")
                .withAuth()
                .get()
                .build()
        )
        return root.optJSONObject("data")?.optInt("heat", 0) ?: 0
    }
}
