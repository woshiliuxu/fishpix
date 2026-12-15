package com.fishpix.app.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fishpix.app.AppContainer
import com.fishpix.app.data.ApiException
import com.fishpix.app.data.ArticleDetail
import com.fishpix.app.data.ArticleInteractions
import com.fishpix.app.data.ArticleInteractRepository
import com.fishpix.app.data.ArticleComposerRepository
import com.fishpix.app.data.ArticleLinkTitles
import com.fishpix.app.data.ArticleRepository
import com.fishpix.app.data.ArticleSummary
import com.fishpix.app.data.AuthRepository
import com.fishpix.app.data.BagItem
import com.fishpix.app.data.Breezemoon
import com.fishpix.app.data.BreezemoonMaxLength
import com.fishpix.app.data.BreezemoonRepository
import com.fishpix.app.data.ChatMessage
import com.fishpix.app.data.ChatRealtimeClient
import com.fishpix.app.data.ChatRepository
import com.fishpix.app.data.CheckinStatus
import com.fishpix.app.data.ColumnSummary
import com.fishpix.app.data.Comment
import com.fishpix.app.data.Conversation
import com.fishpix.app.data.ConversationRepository
import com.fishpix.app.data.Draft
import com.fishpix.app.data.DraftDetail
import com.fishpix.app.data.EmojiCacheStore
import com.fishpix.app.data.EmojiGroup
import com.fishpix.app.data.EmojiItem
import com.fishpix.app.data.EmojiRepository
import com.fishpix.app.data.EmotionOptions
import com.fishpix.app.data.FishpiApi
import com.fishpix.app.data.FollowRepository
import com.fishpix.app.data.ImagePipeline
import com.fishpix.app.data.isNewerVersion
import com.fishpix.app.data.LoginOutcome
import com.fishpix.app.data.MeProfile
import com.fishpix.app.data.Membership
import com.fishpix.app.data.PrivateMessage
import com.fishpix.app.data.RealtimeChannel
import com.fishpix.app.data.RegistrationOptions
import com.fishpix.app.data.UploadException
import com.fishpix.app.data.UploadRepository
import com.fishpix.app.data.RealtimeHub
import com.fishpix.app.data.Medal
import com.fishpix.app.data.MyContentRepository
import com.fishpix.app.data.NotificationItem
import com.fishpix.app.data.NotificationRepository
import com.fishpix.app.data.OnlineUser
import com.fishpix.app.data.Pagination
import com.fishpix.app.data.PointRecord
import com.fishpix.app.data.ProfileRepository
import com.fishpix.app.data.ChatSystemEvent
import com.fishpix.app.data.RealtimeEvent
import com.fishpix.app.data.RedPacketDetail
import com.fishpix.app.data.ReactionItem
import com.fishpix.app.data.ReactionState
import com.fishpix.app.data.SessionManager
import com.fishpix.app.data.UpdateChecker
import com.fishpix.app.data.UpdateDownloadBus
import com.fishpix.app.data.UpdateDownloadEvent
import com.fishpix.app.data.UpdateInfo
import com.fishpix.app.data.RenderQuality
import com.fishpix.app.data.SettingsStore
import com.fishpix.app.data.TagBrief
import com.fishpix.app.data.ThemeMode
import com.fishpix.app.data.UserBrief
import com.fishpix.app.data.YesterdayReward
import com.fishpix.app.data.UserComment
import com.fishpix.app.data.UserRepository
import com.fishpix.app.data.PrivateChatSocket
import com.fishpix.app.data.toAppError
import com.fishpix.app.data.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

/**
 * 界面文案入口。
 *
 * 错误分类、是否可重试、是否该跳登录页，都看 `AppError`（data/AppError.kt）；
 * 这里只把 UI 真正要展示的那句话取出来，保持所有页面文案与改造前完全一致。
 */
private fun readableError(error: Exception): String = error.toAppError().userMessage()

private val QuoteImagePattern = Regex("""!\[[^\]]*]\(([^)\s]+)\)""")

private fun quoteImageUrl(raw: String): String {
    val url = raw.trim()
    return when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> "https://fishpi.cn$url"
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> url
    }
}

/**
 * 引用摘要：剥 HTML / 嵌套引用头，文字截到约 30 字，但**保留前 2 张图片的 Markdown**。
 *
 * 以前这里用正则把 `![]()` 整段换成 `[图片]`，发送出去的引用块里图片地址直接丢了，
 * 气泡里就只剩「图片」两个字。现在图片地址原样留在引用块里（不参与字数截断），
 * 渲染层再把它画成缩略图；文字仍然截短，避免多重引用炸开。
 */
private fun sanitizeQuotedContent(raw: String): String {
    var text = raw
        // 嵌套引用头（含 #####）整行丢掉，摘要里不要井号 / 跳转链。
        .replace(Regex("""(?m)^(?:#{1,6}\s+)?引用\s+@.*$"""), "")
        .replace(Regex("""(?m)^>\s?"""), "")
        .replace(Regex("""<[^>]*>"""), "")
        .replace(Regex("""\n{2,}"""), "\n")
        .trim()
    val images = QuoteImagePattern.findAll(text)
        .map { quoteImageUrl(it.groupValues[1]) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(2)
        .map { "![]($it)" }
        .toList()
    text = text.replace(QuoteImagePattern, "")
        .replace(Regex("""[ \t]+"""), " ")
        .replace(Regex("""\n{2,}"""), "\n")
        .trim()
    val summary = if (text.length > 30) text.take(30).trimEnd() + "…" else text
    return (listOfNotNull(summary.takeIf { it.isNotBlank() }) + images)
        .joinToString("\n")
        .ifBlank { "…" }
}

data class AuthUiState(
    val token: String? = null,
    val userName: String = "",
    val accounts: List<com.fishpix.app.data.AccountBrief> = emptyList(),
    val loading: Boolean = false,
    val mfaRequired: Boolean = false,
    val captchaRequired: Boolean = false,
    val error: String? = null,
) {
    val isLoggedIn: Boolean get() = !token.isNullOrBlank()
}

class AuthViewModel(
    private val repository: AuthRepository,
    private val session: SessionManager,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AuthUiState(
            token = session.tokenOrNull(),
            userName = session.userName.value,
            accounts = session.accountsSnapshot(),
        )
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.token.collect { token ->
                _state.update { it.copy(token = token) }
            }
        }
        viewModelScope.launch {
            session.userName.collect { userName ->
                _state.update { it.copy(userName = userName) }
            }
        }
        viewModelScope.launch {
            session.accounts.collect { accounts ->
                _state.update { it.copy(accounts = accounts) }
            }
        }
    }

    fun login(nameOrEmail: String, password: String, mfaCode: String) {
        // 防重入：限流是按出口 IP 累计的，一次点击只发一个请求，绝不自动重试。
        if (_state.value.loading) return
        if (nameOrEmail.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "请输入用户名和密码") }
            return
        }
        _state.update {
            it.copy(
                loading = true,
                error = null,
                captchaRequired = false,
            )
        }
        viewModelScope.launch {
            when (val outcome = repository.login(nameOrEmail.trim(), password, mfaCode.trim())) {
                is LoginOutcome.Success -> _state.update {
                    it.copy(
                        loading = false,
                        mfaRequired = false,
                        captchaRequired = false,
                        error = null,
                    )
                }
                LoginOutcome.MfaRequired -> _state.update {
                    it.copy(
                        loading = false,
                        mfaRequired = true,
                        error = "账号启用了两步验证，请输入验证码",
                    )
                }
                LoginOutcome.CaptchaRequired -> _state.update {
                    it.copy(
                        loading = false,
                        captchaRequired = true,
                        error = "需要完成人机验证后再登录",
                    )
                }
                is LoginOutcome.Failed -> _state.update {
                    it.copy(
                        loading = false,
                        error = if (outcome.apiCode == "too_many_attempts") {
                            "服务端判定当前网络请求过于频繁，请稍后重试，或切换到移动数据后再试"
                        } else {
                            outcome.message.ifBlank { "登录失败" }
                        },
                    )
                }
            }
        }
    }

    fun logout() {
        repository.logout()
        _state.update {
            AuthUiState(
                token = null,
                userName = "",
                accounts = session.accountsSnapshot(),
            )
        }
    }

    /** 去登录页加号；当前账号仍留在本机列表。 */
    fun beginAddAccount() {
        repository.beginAddAccount()
        _state.update {
            it.copy(
                token = null,
                userName = "",
                accounts = session.accountsSnapshot(),
                loading = false,
                error = null,
                mfaRequired = false,
                captchaRequired = false,
            )
        }
    }

    /** 切到已保存账号。成功返回 true（调用方负责关掉设置、刷新壳层）。 */
    fun switchAccount(userName: String): Boolean {
        if (!repository.switchAccount(userName)) {
            _state.update { it.copy(error = "找不到该账号的本地登录态，请重新登录") }
            return false
        }
        _state.update {
            it.copy(
                token = session.tokenOrNull(),
                userName = session.userName.value,
                accounts = session.accountsSnapshot(),
                error = null,
            )
        }
        return true
    }

    fun removeAccount(userName: String) {
        repository.removeAccount(userName)
        _state.update {
            it.copy(
                token = session.tokenOrNull(),
                userName = session.userName.value,
                accounts = session.accountsSnapshot(),
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null, captchaRequired = false) }
    }
}

enum class ArticleType(val key: String, val label: String) {
    Recent("recent", "最新"),
    Perfect("perfect", "优选"),
    Long("long", "长篇"),
    Qna("qna", "问答"),
}

/**
 * 文章列表按分类分页缓存：分类栏固定在顶栏、页面可左右滑动，
 * 每一页都要有自己的一份数据，滑动时不能都显示同一个列表。
 */
data class ArticleUiState(
    val articlesByType: Map<ArticleType, List<ArticleSummary>> = emptyMap(),
    val loadingTypes: Set<ArticleType> = emptySet(),
    val errorByType: Map<ArticleType, String> = emptyMap(),
    val pageByType: Map<ArticleType, Int> = emptyMap(),
    /** 正在往后翻页的分类（底部那行「加载中」用它）。 */
    val loadingMoreTypes: Set<ArticleType> = emptySet(),
    /** 每个分类还有没有下一页；没拉过就当作有。 */
    val hasMoreByType: Map<ArticleType, Boolean> = emptyMap(),
    val detail: ArticleDetail? = null,
    val selectedArticleId: String? = null,
    val loadingDetail: Boolean = false,
    /** 正在取正文、详情页还没打开的文章 id（列表里用它显示「打开中」）。 */
    val openingArticleId: String? = null,
    val detailError: String? = null,
    /** P1：文章热度（打开详情时异步拉，拉不到就不显示）。 */
    val detailHeat: Int? = null,
    /** 打赏请求进行中。 */
    val rewarding: Boolean = false,
    /**
     * 文章内链打开下一篇时压栈的上一篇 id。
     * 返回时先弹栈回到上一篇，栈空才回列表。
     */
    val detailStack: List<String> = emptyList(),
    val type: ArticleType = ArticleType.Recent,
    val query: String = "",
) {
    fun articlesOf(type: ArticleType): List<ArticleSummary> = articlesByType[type].orEmpty()

    fun loading(type: ArticleType): Boolean = loadingTypes.contains(type)

    fun errorOf(type: ArticleType): String? = errorByType[type]

    fun pageOf(type: ArticleType): Int = pageByType[type] ?: 1

    /** 还有没有下一页（滚动到底时据此决定要不要继续拉）。 */
    fun hasMore(type: ArticleType): Boolean = hasMoreByType[type] ?: true

    fun loadingMore(type: ArticleType): Boolean = loadingMoreTypes.contains(type)

    /** 搜索只过滤当前分类这一页，避免跨分类把列表搅乱。 */
    fun visibleArticlesOf(type: ArticleType): List<ArticleSummary> {
        val list = articlesOf(type)
        if (query.isBlank()) return list
        return list.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.preview.contains(query, ignoreCase = true) ||
                it.tags.contains(query, ignoreCase = true)
        }
    }
}

class ArticleViewModel(private val repository: ArticleRepository) : ViewModel() {
    private val _state = MutableStateFlow(ArticleUiState())
    val state: StateFlow<ArticleUiState> = _state.asStateFlow()

    init {
        loadArticles()
    }

    /**
     * [force] 为 false 时，已经有缓存或正在加载的分类不会重复请求——
     * 左右滑动切页会频繁触发，不能每次都打一次接口。
     */
    fun loadArticles(
        type: ArticleType = _state.value.type,
        force: Boolean = false,
        notify: Boolean = false,
    ) {
        val current = _state.value
        if (!force && (current.loading(type) || current.articlesByType.containsKey(type))) {
            if (current.type != type) _state.update { it.copy(type = type) }
            return
        }
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_ARTICLES)) return
        _state.update {
            it.copy(
                type = type,
                loadingTypes = it.loadingTypes + type,
                errorByType = it.errorByType - type,
            )
        }
        viewModelScope.launch {
            // 冷启动先出磁盘缓存，再联网刷新（对齐聊天室 / 通知）。
            runCatching { repository.loadArticles(page = 1, type = type.key, cacheOnly = true) }
                .getOrNull()
                ?.takeIf { it.articles.isNotEmpty() }
                ?.let { cached ->
                    _state.update { state ->
                        if (state.articlesByType[type].isNullOrEmpty()) {
                            state.copy(
                                articlesByType = state.articlesByType + (type to cached.articles),
                                pageByType = state.pageByType + (type to (cached.pagination?.page ?: 1)),
                                hasMoreByType = state.hasMoreByType + (
                                    type to (cached.pagination?.let { p -> p.page < p.pageCount } ?: false)
                                    ),
                            )
                        } else {
                            state
                        }
                    }
                }
            try {
                val page = repository.loadArticles(page = 1, type = type.key)
                _state.update {
                    it.copy(
                        loadingTypes = it.loadingTypes - type,
                        articlesByType = it.articlesByType + (type to page.articles),
                        pageByType = it.pageByType + (type to (page.pagination?.page ?: 1)),
                        hasMoreByType = it.hasMoreByType + (
                            type to (page.pagination?.let { p -> p.page < p.pageCount } ?: false)
                            ),
                        loadingMoreTypes = it.loadingMoreTypes - type,
                    )
                }
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_ARTICLES, true)
            } catch (error: Exception) {
                _state.update {
                    // 有缓存就不整页报错，只保留后台失败（断网仍能看上次列表）。
                    val keepCache = it.articlesByType[type].orEmpty().isNotEmpty()
                    it.copy(
                        loadingTypes = it.loadingTypes - type,
                        errorByType = if (keepCache) it.errorByType - type
                        else it.errorByType + (type to readableError(error)),
                    )
                }
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_ARTICLES, false, readableError(error))
            }
        }
    }

    /**
     * 无感翻页：列表滚到倒数几条就自动拉下一页，追加到已有列表尾部。
     *
     * 没有 ETag / 游标，接口只有页码；边翻边有新帖时旧页会「漂移」，
     * 所以追加时按 id 去重，避免同一条重复出现。
     */
    fun loadMore(type: ArticleType = _state.value.type) {
        val current = _state.value
        if (current.loading(type) || current.loadingMore(type) || !current.hasMore(type)) return
        if (current.query.isNotBlank()) return
        val next = current.pageOf(type) + 1
        _state.update { it.copy(loadingMoreTypes = it.loadingMoreTypes + type) }
        viewModelScope.launch {
            try {
                val page = repository.loadArticles(page = next, type = type.key)
                _state.update { state ->
                    val merged = (state.articlesByType[type].orEmpty() + page.articles)
                        .distinctBy { it.id }
                    state.copy(
                        loadingMoreTypes = state.loadingMoreTypes - type,
                        articlesByType = state.articlesByType + (type to merged),
                        pageByType = state.pageByType + (type to (page.pagination?.page ?: next)),
                        hasMoreByType = state.hasMoreByType + (
                            type to (page.pagination?.let { p -> p.page < p.pageCount } ?: false)
                            ),
                    )
                }
            } catch (error: Exception) {
                // 翻页失败不推错误页（会把已经看的内容整页换掉），只在底部停下等重试。
                _state.update {
                    it.copy(
                        loadingMoreTypes = it.loadingMoreTypes - type,
                        hasMoreByType = it.hasMoreByType + (type to false),
                    )
                }
            }
        }
    }

    fun openArticle(articleId: String) {
        openArticle(articleId, replaceStack = false)
    }

    /**
     * @param replaceStack true 时保留当前 [ArticleUiState.detailStack]（用于返回上一篇）；
     * false 时若当前已有详情则把当前 id 压栈，从列表新开则清空栈。
     */
    private fun openArticle(articleId: String, replaceStack: Boolean) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        val cur = _state.value
        if (id == cur.selectedArticleId && cur.detail != null && cur.openingArticleId == null) return
        if (id == cur.openingArticleId) return

        val pushing = !replaceStack &&
            cur.detail != null &&
            !cur.selectedArticleId.isNullOrBlank() &&
            cur.selectedArticleId != id
        val nextStack = when {
            replaceStack -> cur.detailStack
            pushing -> cur.detailStack + cur.selectedArticleId!!
            else -> emptyList()
        }

        _state.update {
            it.copy(
                openingArticleId = id,
                detailError = null,
                // 文章内链跳转：先留着旧正文，新篇到位再换，避免空白闪一下。
                detail = if (pushing || replaceStack) it.detail else null,
                detailStack = nextStack,
                detailHeat = if (pushing || replaceStack) it.detailHeat else null,
                loadingDetail = !(pushing || replaceStack),
                rewarding = false,
            )
        }
        viewModelScope.launch {
            // 有磁盘缓存就先打开详情，再静默换新正文。
            val cached = runCatching { repository.loadArticleDetail(id, cacheOnly = true) }.getOrNull()
            if (cached != null) {
                _state.update {
                    if (it.openingArticleId != id && it.selectedArticleId != id) it
                    else it.copy(
                        openingArticleId = null,
                        loadingDetail = false,
                        detailError = null,
                        detail = cached,
                        selectedArticleId = id,
                    )
                }
            }
            try {
                val detail = repository.loadArticleDetail(id)
                // 正文拿齐了才把详情页推上来。以前的顺序是「先开页、再转圈、再长出整篇文章」，
                // 中间那一下展开很突兀；现在点完列表项只是略微变淡，正文一到就整页呈现。
                _state.update {
                    if (it.openingArticleId != id && it.selectedArticleId != id) it
                    else it.copy(
                        openingArticleId = null,
                        loadingDetail = false,
                        detailError = null,
                        detail = detail,
                        selectedArticleId = id,
                        detailHeat = null,
                    )
                }
                // P1：热度异步补拉，失败不影响详情页。
                runCatching {
                    val heat = repository.loadArticleHeat(id)
                    _state.update { if (it.selectedArticleId == id) it.copy(detailHeat = heat) else it }
                }
                // 合集帖等正文常是裸 URL；网页端有真实标题，API 没有——后台补标题再改写正文。
                enrichLinkedArticleTitles(id, detail)
            } catch (error: Exception) {
                // 失败也得进去：无缓存时露出错误；有缓存则保留正文（弱网二次打开仍可读）。
                _state.update {
                    if (it.openingArticleId != id && it.selectedArticleId != id) it
                    else it.copy(
                        openingArticleId = null,
                        loadingDetail = false,
                        selectedArticleId = id,
                        detailError = if (it.detail != null) null else readableError(error),
                    )
                }
            }
        }
    }

    /** 把正文里的裸文章链接换成真实标题（失败静默，保留「查看文章」占位）。 */
    private suspend fun enrichLinkedArticleTitles(articleId: String, detail: ArticleDetail) {
        val ids = ArticleLinkTitles.extractIds(
            detail.content,
            detail.contentHtml,
            detail.rewardContent,
            detail.rewardContentHtml,
        ).filter { it != articleId }
        if (ids.isEmpty()) return
        val titles = runCatching { repository.resolveArticleTitles(ids) }.getOrDefault(emptyMap())
        if (titles.isEmpty()) return
        val enriched = detail.copy(
            content = ArticleLinkTitles.applyTitles(detail.content, titles),
            contentHtml = ArticleLinkTitles.applyTitles(detail.contentHtml, titles),
            rewardContent = ArticleLinkTitles.applyTitles(detail.rewardContent, titles),
            rewardContentHtml = ArticleLinkTitles.applyTitles(detail.rewardContentHtml, titles),
        )
        _state.update {
            if (it.selectedArticleId == articleId) it.copy(detail = enriched) else it
        }
    }

    /** 返回：有内链栈就回到上一篇，否则关详情回列表。 */
    fun closeDetail() {
        val stack = _state.value.detailStack
        if (stack.isNotEmpty()) {
            val prev = stack.last()
            _state.update { it.copy(detailStack = stack.dropLast(1)) }
            openArticle(prev, replaceStack = true)
            return
        }
        _state.update {
            it.copy(
                detail = null,
                detailError = null,
                selectedArticleId = null,
                openingArticleId = null,
                loadingDetail = false,
                rewarding = false,
                detailHeat = null,
                detailStack = emptyList(),
            )
        }
    }

    /** 打赏解锁；成功后静默重拉详情拿 rewardContent（对齐 UniApp confirmReward）。 */
    fun rewardArticle() {
        val articleId = _state.value.selectedArticleId ?: return
        if (_state.value.rewarding) return
        _state.update { it.copy(rewarding = true, detailError = null) }
        viewModelScope.launch {
            try {
                repository.rewardArticle(articleId, UUID.randomUUID().toString())
                val detail = repository.loadArticleDetail(articleId)
                _state.update {
                    it.copy(rewarding = false, detail = detail, detailError = null)
                }
                enrichLinkedArticleTitles(articleId, detail)
            } catch (error: Exception) {
                _state.update {
                    it.copy(rewarding = false, detailError = readableError(error))
                }
            }
        }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun clearError() {
        _state.update { it.copy(errorByType = emptyMap()) }
    }
}

/** 实时连接状态：顶栏右侧那个圆点的颜色由它决定。 */
enum class ChatConnection {
    Idle,
    Connecting,
    Connected,
    Disconnected,
    /** 同一账号实时连接数达到上限，认证被服务端拒绝。 */
    Limited,
    Expired,
    Error;

    val label: String
        get() = when (this) {
            Idle -> "未连接"
            Connecting -> "连接中"
            Connected -> "已连接"
            Disconnected -> "重连中"
            Limited -> "连接已满"
            Expired -> "登录已失效"
            Error -> "连接异常"
        }
}

/** 待发送图片的上传状态。 */
enum class AttachmentState {
    /** 正在解码 / 压缩。 */
    Preparing,

    /** 正在上传到服务端。 */
    Uploading,

    /** 拿到 URL，可以随消息一起发出。 */
    Ready,

    /** 上传失败，可点重试或删掉。 */
    Failed,
}

/**
 * 一条待发送的图片。
 *
 * 先本地预览、再后台上传：选完图立刻能看到缩略图，不用等上传完成；
 * 上传失败也留着这张图，用户可以重试，不用重新走一遍相册。
 *
 * 两种来源共用这一条结构：
 * - 相册 / 拍照：本地 [uri]，要走压缩 + 上传；
 * - 图片表情：地址本来就在线上，直接 `state = Ready` + [url]，[uri] 为 null、[sticker] 为 true，
 *   不再上传。这样它们和普通图片一样有缩略图、可删，发送时统一拼成 Markdown。
 */
data class ChatAttachment(
    val id: String,
    val uri: android.net.Uri? = null,
    val state: AttachmentState = AttachmentState.Preparing,
    /** 上传成功后的公开地址；[state] 为 Ready 时才有值。 */
    val url: String? = null,
    val fileName: String = "",
    val error: String? = null,
    /** 来自「图片表情」而不是相册：不需要上传，也不该出现进度圈 / 重试。 */
    val sticker: Boolean = false,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val onlineUsers: List<OnlineUser> = emptyList(),
    val onlineTotal: Int = 0,
    val onlineSampledAt: Long = 0L,
    val onlineComplete: Boolean = true,
    val topic: String = "",
    val connection: ChatConnection = ChatConnection.Idle,
    /** 关于连接状态的专门说明（目前用于同账号连接数已满），连上后自动清掉。 */
    val connectionHint: String? = null,
    val loading: Boolean = false,
    val sending: Boolean = false,
    val input: String = "",
    /**
     * 递增时聊天输入框重新抢焦点并弹键盘。
     * 长按头像 / 菜单 @ 后要对齐 UniApp：插完 `@登录名` 立刻能接着打字。
     */
    val inputFocusToken: Int = 0,
    val error: String? = null,
    val requiresLogin: Boolean = true,
    val pendingIdempotencyKey: String? = null,
    val pendingContent: String = "",
    /** 服务端说还有更早的消息可以翻。 */
    val hasMoreOlder: Boolean = false,
    /** 正在下拉加载更早的一批。 */
    val loadingOlder: Boolean = false,
    val olderError: String? = null,
    /** 聊天室即时公告（红包被领、进出房）。上限 40 条，只用于现场展示。 */
    val systemEvents: List<ChatSystemEvent> = emptyList(),
    /** 「修改话题」正在提交。 */
    val topicSaving: Boolean = false,
    /** 「修改话题」失败原因；成功后清空。 */
    val topicError: String? = null,
    /** 话题成功提交的次数，UI 靠它判断「这次真的改成了」，好自动收起面板。 */
    val topicRevision: Long = 0L,
    /** 待发送的图片。为空就是纯文字消息。 */
    val attachments: List<ChatAttachment> = emptyList(),
    /**
     * 正在引用的聊天室话题。
     *
     * 以前点话题是直接往输入框插 `"> 话题"` 这段 Markdown，输入框里看着像源码、还得手动删。
     * 现在它只是一条可移除的引用条，**发送时才拼成真引用块**。
     */
    val quotedTopic: String? = null,
    /** 长按消息选择的「引用」目标；与话题引用互斥，设置一方清另一方。 */
    val quotedMessage: ChatMessage? = null,
    /**
     * 输入框口令候选（本地可增删）。
     * 打「鸽」之类前缀时浮在输入栏上方供点选。
     */
    val phrases: List<String> = emptyList(),
    /** 撤回请求正在发送的消息 id；防止重复点击。 */
    val revokingMessageId: String? = null,
    /** 正在查看的红包详情；非空时聊天室弹出红包 sheet。 */
    val redPacketDetail: RedPacketDetail? = null,
    val redPacketLoading: Boolean = false,
    /** 自动领取正在进行（点开红包即拆，盒子打开后有个「拆开中」的过渡）。 */
    val redPacketClaiming: Boolean = false,
    /** 领红包得到的金额；null 表示还没领。 */
    val redPacketClaimedAmount: Int? = null,
    /** 发红包 sheet 是否打开。 */
    val redPacketComposerVisible: Boolean = false,
) {
    /** 有没有图片还没处理完（解码中 / 上传中），此时不能发送。 */
    val attachmentsBusy: Boolean
        get() = attachments.any {
            it.state == AttachmentState.Preparing || it.state == AttachmentState.Uploading
        }

    /** 有没有图片上传失败。 */
    val attachmentsFailed: Boolean
        get() = attachments.any { it.state == AttachmentState.Failed }
}

class ChatViewModel(
    private val repository: ChatRepository,
    private val realtime: ChatRealtimeClient,
    private val images: ImagePipeline,
    private val uploads: UploadRepository,
    private val settings: SettingsStore,
    session: SessionManager,
) : ViewModel() {
    /**
     * 首帧就带上真实登录态。
     *
     * 以前默认 `requiresLogin = true`，登录态要等 `start()` 里的协程收到 token 才改回来，
     * 表现为「已登录但一进聊天室先闪一下未登录」。token 是同步从本地读的，
     * 构造时就能拿到值，没有任何理由让它先画错一帧。
     */
    private val initialToken = session.tokenOrNull()
    private val _state = MutableStateFlow(
        ChatUiState(
            requiresLogin = initialToken.isNullOrBlank(),
            // 有 token 时首帧就是「加载中」。
            // 否则 messages 为空 + loading=false 会被 ChatScreen 判成「已经加载完、确实没有消息」，
            // 冷启动第一帧就闪一块居中空状态（带黄色「重新同步」），而 loading=true 要等
            // LaunchedEffect → start() → refreshAll()，那是第一帧画完之后才跑的。
            loading = !initialToken.isNullOrBlank(),
            phrases = settings.loadChatPhrases(),
        )
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var observing = false
    private var started = false

    /** 每张待发图片一个上传协程；删除或重试时先取消旧的，避免同一张图传两遍。 */
    private val attachmentJobs = mutableMapOf<String, Job>()

    /** 应用回到前台：立即探活或跳过退避重连，避免亮屏后状态灯长时间红黄交替。 */
    fun onAppForeground() {
        if (started && !_state.value.requiresLogin) realtime.onAppForeground()
    }

    fun start(session: SessionManager) {
        if (observing) return
        observing = true
        var boundUser = session.userName.value
        viewModelScope.launch {
            session.token.collect { token ->
                val hasToken = !token.isNullOrBlank()
                _state.update { it.copy(requiresLogin = !hasToken) }
                if (hasToken && !started) {
                    started = true
                    boundUser = session.userName.value
                    realtime.start(viewModelScope)
                    refreshAll(replaceMessages = true)
                } else if (!hasToken) {
                    started = false
                    boundUser = ""
                    realtime.stop()
                    _state.update {
                        it.copy(
                            connection = ChatConnection.Idle,
                            connectionHint = null,
                            messages = emptyList(),
                            onlineUsers = emptyList(),
                            onlineTotal = 0,
                            onlineSampledAt = 0L,
                            topic = "",
                            error = null,
                        )
                    }
                }
            }
        }
        // 多账号切换：token 一直非空，靠 userName 变化重连聊天室。
        viewModelScope.launch {
            session.userName.collect { user ->
                if (!started) return@collect
                if (user.isBlank() || user.equals(boundUser, ignoreCase = true)) return@collect
                boundUser = user
                realtime.stop()
                realtime.start(viewModelScope)
                refreshAll(replaceMessages = true)
            }
        }
        viewModelScope.launch {
            realtime.events.collect(::handleRealtimeEvent)
        }
    }

    private fun handleRealtimeEvent(event: RealtimeEvent) {
        when (event) {
            RealtimeEvent.Connecting -> _state.update { it.copy(connection = ChatConnection.Connecting) }
            RealtimeEvent.Connected -> _state.update {
                it.copy(connection = ChatConnection.Connected, connectionHint = null)
            }
            RealtimeEvent.ConnectionLimited -> _state.update {
                it.copy(
                    connection = ChatConnection.Limited,
                    connectionHint = "同一账号的连接数已满（最多 8 个），请关闭其他设备或网页上的摸鱼派，关闭后会自动重连。",
                )
            }
            RealtimeEvent.Disconnected -> _state.update { it.copy(connection = ChatConnection.Disconnected) }
            RealtimeEvent.AuthRequired -> {
                started = false
                realtime.stop()
                _state.update {
                    it.copy(
                        connection = ChatConnection.Expired,
                        connectionHint = null,
                        requiresLogin = true,
                        error = "登录状态已失效，请重新登录",
                    )
                }
            }
            is RealtimeEvent.SyncRequired -> refreshAll()
            RealtimeEvent.TopicChanged -> refreshTopic()
            is RealtimeEvent.Error -> _state.update {
                it.copy(connection = ChatConnection.Error, connectionHint = null, error = event.message)
            }
            is RealtimeEvent.SystemEvent -> appendSystemEvent(event.event)
            is RealtimeEvent.MessageDeleted -> removeMessage(event.messageId)
        }
    }

    /** 对齐 UniApp handleRevokeMessage：按 id 从本地列表删除。 */
    private fun removeMessage(messageId: String) {
        if (messageId.isBlank()) return
        _state.update { state ->
            val next = state.messages.filterNot { it.id == messageId }
            if (next.size == state.messages.size) state else state.copy(messages = next)
        }
    }

    /**
     * 追加一条即时公告。
     *
     * 文档说事件可能合并或重复推送，所以按 `id` 去重；只保留最近 40 条，
     * 它不进历史、断线不补，纯现场展示。
     */
    private fun appendSystemEvent(event: ChatSystemEvent) {
        _state.update { state ->
            if (state.systemEvents.any { it.id == event.id }) return@update state
            state.copy(
                systemEvents = (state.systemEvents + event).takeLast(40),
            )
        }
    }

    fun refreshAll(replaceMessages: Boolean = false, notify: Boolean = false) {
        if (!notify) {
            refreshMessages(replaceMessages)
            refreshOnlineUsers()
            refreshTopic()
            return
        }
        if (_state.value.requiresLogin) return
        if (!RefreshFeedback.begin(RefreshFeedback.KEY_CHAT)) return
        viewModelScope.launch {
            // 三路并行：消息 / 在线用户 / 话题，任一路失败都作为这次刷新的失败原因反馈。
            val messageJob = async { refreshMessagesNow(replaceMessages) }
            val onlineJob = async { refreshOnlineUsersNow() }
            val topicJob = async { refreshTopicNow() }
            val results = listOf(messageJob.await(), onlineJob.await(), topicJob.await())
            val failure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
            RefreshFeedback.finish(
                key = RefreshFeedback.KEY_CHAT,
                success = failure == null,
                error = failure?.let { readableError((it as? Exception) ?: Exception(it.message, it)) },
            )
        }
    }

    /**
     * 拉最新一页消息。
     *
     * `replace = true` 只在「首次进入 / 登录后第一次加载」时用，因为那时列表本来就是空的。
     * 实时帧（新消息 / 编辑 / 删除 / 表态）触发的同步**必须走合并**：
     * 以前这里无条件 `messages = page.messages`，等于把用户已经翻出来的历史整段抹掉，
     * LazyColumn 的 key 全部失效、滚动位置重置到新列表顶部——表现就是
     * 「正在看历史，来了条新消息，画面一下跳到最新那一页（还不是最新那条），
     * 同时还提示有新消息」。合并只动尾部，前面的历史原样留着，滚动位置自然不动。
     */
    private fun refreshMessages(replace: Boolean) {
        viewModelScope.launch { refreshMessagesNow(replace) }
    }

    private suspend fun refreshMessagesNow(replace: Boolean): Result<Unit> {
        if (_state.value.requiresLogin) return Result.success(Unit)
        val hadMessages = _state.value.messages.isNotEmpty()
        if (replace || !hadMessages) _state.update { it.copy(loading = true) }
        // 先画磁盘里的上一版：冷启动 / 弱网时内容立刻可见，网络回来再覆盖。
        // 只在这两种「本来就是空的」情形下读缓存，翻历史时不去碰它。
        if (replace || _state.value.messages.isEmpty()) {
            runCatching { repository.loadMessages(cacheOnly = true) }
                .getOrNull()
                ?.takeIf { it.messages.isNotEmpty() }
                ?.let { cached ->
                    _state.update { state ->
                        if (state.messages.isEmpty()) {
                            state.copy(
                                loading = false,
                                messages = cached.messages,
                                hasMoreOlder = cached.hasMore,
                            )
                        } else {
                            state
                        }
                    }
                }
        }
        return try {
            val page = repository.loadMessages()
            _state.update { state ->
                if (replace || state.messages.isEmpty()) {
                    state.copy(
                        loading = false,
                        messages = page.messages,
                        hasMoreOlder = page.hasMore,
                        olderError = null,
                    )
                } else {
                    state.copy(
                        loading = false,
                        messages = mergeLatest(state.messages, page.messages),
                        // 历史还在列表里，这一页的 hasMore 描述的是「最新一页之前还有没有」，
                        // 不能拿来覆盖「更早的历史还能不能继续拉」。
                        olderError = null,
                    )
                }
            }
            Result.success(Unit)
        } catch (error: Exception) {
            // 后台同步失败时保留用户手上的内容，只在「本来就是空的 / 首次加载」时报错。
            _state.update {
                if (it.messages.isEmpty() || replace) {
                    it.copy(loading = false, error = readableError(error))
                } else {
                    it.copy(loading = false)
                }
            }
            Result.failure(error)
        }
    }

    /**
     * 把最新一页合进现有列表：同 id 用服务端版本覆盖（消息被编辑、表态变了），
     * 新出现的追加到尾部；落在最新窗口内却不在 latest 里的视为已撤回，剔掉。
     * 内容完全一致时直接返回原列表，避免无意义的重排 / 重组。
     */
    private fun mergeLatest(
        existing: List<ChatMessage>,
        latest: List<ChatMessage>,
    ): List<ChatMessage> {
        if (latest.isEmpty()) return existing
        val latestIds = latest.mapTo(HashSet(latest.size)) { it.id }
        val windowStart = latest.minOf { it.createdAt }
        val merged = LinkedHashMap<String, ChatMessage>(existing.size + latest.size)
        existing.forEach { msg ->
            // 最新一页时间窗内却不在服务端结果里 → 撤回 / 删除，不再保留。
            if (msg.createdAt >= windowStart && msg.id !in latestIds) return@forEach
            merged[msg.id] = msg
        }
        latest.forEach { merged[it.id] = it }
        if (merged.size == existing.size && existing.all { merged[it.id] === it }) return existing
        return merged.values.sortedBy { it.createdAt }
    }

    /**
     * 下拉加载更早的一批：用本批最早一条的 ID 当 before 游标，拿到后前插。
     * 已经在加载、或服务端说没有更早的了，就直接返回。
     */
    fun loadOlder() {
        val current = _state.value
        if (current.requiresLogin || current.loadingOlder || !current.hasMoreOlder) return
        val oldest = current.messages.firstOrNull()?.id ?: return
        _state.update { it.copy(loadingOlder = true, olderError = null) }
        viewModelScope.launch {
            try {
                val page = repository.loadMessages(before = oldest)
                _state.update { state ->
                    val known = state.messages.mapTo(HashSet()) { it.id }
                    val older = page.messages.filter { it.id !in known }
                    state.copy(
                        loadingOlder = false,
                        messages = older + state.messages,
                        hasMoreOlder = page.hasMore,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(loadingOlder = false, olderError = readableError(error))
                }
            }
        }
    }

    private fun refreshOnlineUsers() {
        viewModelScope.launch { refreshOnlineUsersNow() }
    }

    private suspend fun refreshOnlineUsersNow(): Result<Unit> {
        if (_state.value.requiresLogin) return Result.success(Unit)
        return try {
            val result = repository.loadOnlineUsers()
            _state.update {
                it.copy(
                    onlineUsers = result.users,
                    onlineTotal = result.total,
                    onlineSampledAt = result.nodesSampledAt,
                    onlineComplete = result.nodesComplete,
                )
            }
            Result.success(Unit)
        } catch (error: Exception) {
            // 在线用户与话题是辅助信息，读取失败不打断聊天室主流程，但要报告给刷新反馈。
            Result.failure(error)
        }
    }

    private fun refreshTopic() {
        viewModelScope.launch { refreshTopicNow() }
    }

    private suspend fun refreshTopicNow(): Result<Unit> {
        if (_state.value.requiresLogin) return Result.success(Unit)
        return try {
            val topic = repository.loadTopic()
            _state.update { it.copy(topic = topic) }
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun setInput(value: String) {
        _state.update { it.copy(input = value) }
    }

    /** 表情面板点一下：在光标位置（这里简化成末尾）追加文本。 */
    fun appendInput(value: String) {
        if (value.isEmpty()) return
        _state.update { it.copy(input = it.input + value) }
    }

    /** 点话题行：引用当前话题（渲染成输入栏上方的一条引用条，不写进输入框）。 */
    fun quoteTopic(topic: String) {
        val value = topic.trim()
        if (value.isEmpty()) return
        // 与消息引用互斥，对齐 ChatUiState 注释。
        _state.update { it.copy(quotedTopic = value, quotedMessage = null) }
    }

    fun clearQuote() {
        _state.update { it.copy(quotedTopic = null, quotedMessage = null) }
    }

    // ── P0-2 长按菜单 ──

    /**
     * 引用一条消息：沿用 1.x 的文本格式（网页端兼容），
     * 输入栏上方只显示摘要，发送时才拼完整引用块。
     * 对齐 UniApp：选完引用立刻聚焦输入框并弹键盘。
     */
    fun quoteMessage(message: ChatMessage) {
        _state.update {
            it.copy(
                quotedMessage = message,
                quotedTopic = null,
                inputFocusToken = it.inputFocusToken + 1,
            )
        }
    }

    /** 长按头像或菜单「@」：把 `@登录名` 插进输入框，并聚焦弹键盘（对齐 UniApp atUser）。 */
    fun atUser(userName: String) {
        if (userName.isBlank()) return
        val current = _state.value.input
        val needsSpace = current.isNotEmpty() && !current.endsWith(' ')
        _state.update {
            it.copy(
                input = current + (if (needsSpace) " " else "") + "@$userName ",
                inputFocusToken = it.inputFocusToken + 1,
            )
        }
    }

    /**
     * 快捷口令（如 `鸽 行行好吧`、`点歌 `）：整段写入输入框并聚焦。
     * 覆盖当前草稿——口令要干净，别和半截字拼在一起。
     */
    fun insertPhrase(phrase: String) {
        val value = phrase.trimEnd()
        if (value.isEmpty()) return
        // 前缀类口令（点歌 / 小冰）保留末尾空格，方便接着打内容。
        val text = if (phrase.endsWith(' ')) "$value " else value
        _state.update {
            it.copy(input = text, inputFocusToken = it.inputFocusToken + 1)
        }
    }

    /** 候选词管理：新增一条；过长 / 重复 / 超上限直接忽略。 */
    fun addPhrase(raw: String): String? {
        val phrase = raw.trim()
        if (phrase.isEmpty()) return "内容不能为空"
        if (phrase.length > MaxPhraseLength) return "最多 $MaxPhraseLength 个字"
        val current = _state.value.phrases
        if (current.any { it.equals(phrase, ignoreCase = false) }) return "已经有这条了"
        if (current.size >= MaxPhraseCount) return "最多保存 $MaxPhraseCount 条"
        val next = current + phrase
        settings.saveChatPhrases(next)
        _state.update { it.copy(phrases = next) }
        return null
    }

    fun removePhrase(phrase: String) {
        val next = _state.value.phrases.filterNot { it == phrase }
        settings.saveChatPhrases(next)
        _state.update { it.copy(phrases = next) }
    }

    /**
     * 复读：把原消息正文原样再发一条（不带引用块、不改输入框）。
     * 红包 / 音乐等卡片没有可复读正文时直接忽略。
     */
    fun repeatMessage(message: ChatMessage) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录") }
            return
        }
        val content = message.content.trim()
        if (content.isBlank() || message.card.kind.isNotBlank() || message.type == "unavailable") return
        send(content, UUID.randomUUID().toString())
    }

    /**
     * 聊天室消息表态。同账号对同一条只保留一个表情；再点同一个即取消。
     * 先乐观更新，成功后用服务端 summary 覆盖；失败回滚。
     */
    fun toggleMessageReaction(messageId: String, value: String) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录") }
            return
        }
        val message = _state.value.messages.firstOrNull { it.id == messageId } ?: return
        val current = message.reactions
        val turningOn = current.currentUserReaction != value
        val optimistic = optimisticReaction(current, value, turningOn)
        updateMessageLocal(messageId) { it.copy(reactions = optimistic) }
        viewModelScope.launch {
            try {
                val server = repository.setMessageReaction(
                    messageId,
                    value,
                    UUID.randomUUID().toString(),
                )
                updateMessageLocal(messageId) { it.copy(reactions = server) }
            } catch (error: Exception) {
                updateMessageLocal(messageId) { it.copy(reactions = current) }
                _state.update { it.copy(error = readableError(error)) }
            }
        }
    }

    private fun updateMessageLocal(messageId: String, transform: (ChatMessage) -> ChatMessage) {
        _state.update { state ->
            state.copy(
                messages = state.messages.map { if (it.id == messageId) transform(it) else it },
            )
        }
    }

    /** 撤回自己的消息（DELETE /chat/messages/{id}）；成功立刻本地删除，WS 再推一次也幂等。 */
    fun revokeMessage(messageId: String) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录") }
            return
        }
        if (_state.value.revokingMessageId != null) return
        _state.update { it.copy(revokingMessageId = messageId, error = null) }
        viewModelScope.launch {
            try {
                repository.revokeMessage(messageId, UUID.randomUUID().toString())
                _state.update { it.copy(revokingMessageId = null) }
                removeMessage(messageId)
            } catch (error: Exception) {
                _state.update {
                    it.copy(revokingMessageId = null, error = readableError(error))
                }
            }
        }
    }

    // ── P0-3 红包 ──

    fun showRedPacketComposer(visible: Boolean) {
        _state.update { it.copy(redPacketComposerVisible = visible) }
    }

    /**
     * 发红包。金额 / 个数校验在 UI 层做第一道，这里做第二道（服务端才是权威）。
     * 发送成功后聊天室会出现红包卡片（服务端推送），本地刷新一次即可看到。
     */
    fun sendRedPacket(
        type: String,
        money: Int,
        count: Int,
        message: String,
        recipientIds: List<String>,
        gesture: Int?,
    ) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录后再发红包") }
            return
        }
        if (type == "rockPaperScissors" && money < 256) {
            _state.update { it.copy(error = "猜拳红包至少 256 积分") }
            return
        }
        if (money < 32) {
            _state.update { it.copy(error = "红包积分至少 32") }
            return
        }
        if (type == "heartbeat" && count < 5) {
            _state.update { it.copy(error = "心跳红包至少 5 个") }
            return
        }
        if (type == "specify" && recipientIds.isEmpty()) {
            _state.update { it.copy(error = "专属红包至少选一个接收人") }
            return
        }
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            try {
                repository.createRedPacket(
                    type = type,
                    money = money,
                    count = count,
                    message = message,
                    recipientIds = recipientIds,
                    gesture = gesture,
                    idempotencyKey = UUID.randomUUID().toString(),
                )
                _state.update {
                    it.copy(sending = false, redPacketComposerVisible = false, error = null)
                }
                refreshMessages(replace = false)
            } catch (error: Exception) {
                _state.update {
                    it.copy(sending = false, error = readableError(error))
                }
            }
        }
    }

    /**
     * 打开红包详情 sheet（点聊天里的红包卡片）。
     *
     * 点开就等于拆开：普通 / 专属 / 心跳红包拉到详情后立刻领，不再让人点第二次「拆红包」。
     * 只有猜拳红包必须由人先出拳，才留一步手势选择。
     */
    fun openRedPacket(redPacketId: String, myUserName: String = "") {
        if (_state.value.redPacketLoading) return
        _state.update {
            it.copy(
                redPacketLoading = true,
                redPacketDetail = null,
                redPacketClaimedAmount = null,
                redPacketClaiming = false,
            )
        }
        viewModelScope.launch {
            val detail = try {
                repository.loadRedPacket(redPacketId)
            } catch (error: Exception) {
                _state.update {
                    it.copy(redPacketLoading = false, redPacketDetail = null, error = readableError(error))
                }
                return@launch
            }
            _state.update { it.copy(redPacketLoading = false, redPacketDetail = detail) }
            val claimed = detail.claimedByMe ||
                detail.myClaimAmount != null ||
                detail.claims.any { claim ->
                    claim.userName.isNotBlank() && claim.userName == myUserName
                }
            val soldOut = detail.count > 0 && detail.got >= detail.count
            val needsGesture = detail.type == "rockPaperScissors" || detail.type == "rps"
            // 已领完 / 猜拳待出拳：都不要自动拆。猜拳被别人领完后也别再弹出手势。
            if (!claimed && !soldOut && !needsGesture) {
                claimRedPacket(redPacketId)
            }
        }
    }

    /** 拆红包（猜拳红包必须带手势）。成功后刷新详情与列表。 */
    fun claimRedPacket(redPacketId: String, gesture: Int? = null) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录后再领红包") }
            return
        }
        if (_state.value.redPacketClaiming) return
        _state.update { it.copy(redPacketClaiming = true) }
        viewModelScope.launch {
            try {
                val amount = repository.claimRedPacket(redPacketId, gesture, UUID.randomUUID().toString())
                _state.update { it.copy(redPacketClaimedAmount = amount ?: 0, redPacketClaiming = false) }
                // 领取后详情里的 got / claims 变了，重新拉一次；红包被领事件也会推刷新。
                runCatching { repository.loadRedPacket(redPacketId) }
                    .getOrNull()
                    ?.let { detail -> _state.update { it.copy(redPacketDetail = detail) } }
            } catch (error: Exception) {
                _state.update {
                    it.copy(redPacketClaiming = false, error = readableError(error))
                }
            }
        }
    }

    fun closeRedPacketDetail() {
        _state.update { it.copy(redPacketDetail = null, redPacketClaimedAmount = null, redPacketClaiming = false) }
    }

    /**
     * 修改聊天室话题（PUT /chat/topic，每次成功消耗 16 积分）。
     *
     * 不做自动重试：重复提交会重复扣分，失败就让人自己再点一次。
     */
    fun updateTopic(text: String) {
        val value = text.trim()
        if (value.isEmpty()) {
            _state.update { it.copy(topicError = "话题不能为空") }
            return
        }
        if (_state.value.requiresLogin) {
            _state.update { it.copy(topicError = "请先登录后再修改话题") }
            return
        }
        if (_state.value.topicSaving) return
        _state.update { it.copy(topicSaving = true, topicError = null) }
        viewModelScope.launch {
            try {
                val saved = repository.setTopic(value, UUID.randomUUID().toString())
                _state.update {
                    it.copy(
                        topicSaving = false,
                        topic = saved.ifBlank { value },
                        topicError = null,
                        topicRevision = it.topicRevision + 1,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(topicSaving = false, topicError = readableError(error))
                }
            }
        }
    }

    fun clearTopicError() {
        _state.update { it.copy(topicError = null) }
    }

    /**
     * 选完图（相册 / 拍照）→ 立刻进列表预览，然后在后台逐张压缩、上传。
     *
     * 上传与发送分离：图片传完之前可以先打字，输入框不会被卡住。
     */
    fun addImages(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录后再发图") }
            return
        }
        val room = MaxAttachments - _state.value.attachments.size
        if (room <= 0) {
            _state.update { it.copy(error = "一次最多发 $MaxAttachments 张图") }
            return
        }
        val added = uris.take(room).map {
            ChatAttachment(id = UUID.randomUUID().toString(), uri = it)
        }
        _state.update { it.copy(attachments = it.attachments + added, error = null) }
        added.forEach(::startUpload)
    }

    fun removeAttachment(id: String) {
        attachmentJobs.remove(id)?.cancel()
        _state.update { state ->
            state.copy(attachments = state.attachments.filterNot { it.id == id })
        }
    }

    /**
     * 图片表情：地址已在线上，直接进附件条。
     *
     * 以前是往输入框插 `![](url)`，但输入框是纯文本，用户只会看到一串 Markdown 源码；
     * 走附件条既能看到缩略图，又能单独删掉，发送时再统一拼正文。
     */
    fun addSticker(name: String, url: String) {
        if (url.isBlank()) return
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录后再发图") }
            return
        }
        if (_state.value.attachments.size >= MaxAttachments) {
            _state.update { it.copy(error = "一次最多发 $MaxAttachments 张图") }
            return
        }
        _state.update {
            it.copy(
                attachments = it.attachments + ChatAttachment(
                    id = UUID.randomUUID().toString(),
                    state = AttachmentState.Ready,
                    url = url,
                    fileName = name,
                    sticker = true,
                ),
                error = null,
            )
        }
    }

    fun retryAttachment(id: String) {
        val attachment = _state.value.attachments.firstOrNull { it.id == id } ?: return
        if (attachment.sticker) return
        if (attachment.state == AttachmentState.Uploading) return
        startUpload(attachment)
    }

    private fun startUpload(attachment: ChatAttachment) {
        // 图片表情没有本地文件，也没有可上传的东西；误调时直接当成功处理。
        if (attachment.sticker || attachment.uri == null) return
        val uri = attachment.uri
        attachmentJobs.remove(attachment.id)?.cancel()
        attachmentJobs[attachment.id] = viewModelScope.launch {
            updateAttachment(attachment.id) {
                it.copy(state = AttachmentState.Preparing, error = null)
            }
            val prepared = try {
                images.prepare(uri)
            } catch (error: Exception) {
                updateAttachment(attachment.id) {
                    it.copy(state = AttachmentState.Failed, error = uploadErrorMessage(error))
                }
                return@launch
            }
            updateAttachment(attachment.id) {
                it.copy(state = AttachmentState.Uploading, fileName = prepared.fileName)
            }
            try {
                val url = uploads.uploadImage(prepared.bytes, prepared.fileName, prepared.mimeType)
                updateAttachment(attachment.id) {
                    it.copy(state = AttachmentState.Ready, url = url, error = null)
                }
            } catch (error: Exception) {
                updateAttachment(attachment.id) {
                    it.copy(state = AttachmentState.Failed, error = uploadErrorMessage(error))
                }
            }
        }
    }

    private fun updateAttachment(id: String, transform: (ChatAttachment) -> ChatAttachment) {
        _state.update { state ->
            state.copy(
                attachments = state.attachments.map { if (it.id == id) transform(it) else it }
            )
        }
    }

    /**
     * 上传失败的文案。
     *
     * 图片处理阶段的错（格式不支持、太大）自带说人话的原因，直接用它；
     * 其余走统一错误映射。403 单独说明，因为它的成因很特殊：
     * 老登录令牌没有 `uploads.write` 权限，重新登录才能拿到，重试没用。
     */
    private fun uploadErrorMessage(error: Exception): String = when {
        error is UploadException -> error.message ?: "这张图片处理失败"
        error is ApiException && error.httpCode == 403 ->
            "当前登录没有上传权限，请退出后重新登录再试"
        error is ApiException && error.httpCode == 503 -> "服务端上传服务暂时不可用，稍后重试"
        else -> readableError(error)
    }

    fun sendMessage() {
        val state = _state.value
        val text = state.input.trim()
        if (state.attachmentsBusy) {
            _state.update { it.copy(error = "图片还在传，等它们传完再发") }
            return
        }
        if (state.attachmentsFailed) {
            _state.update { it.copy(error = "有图片没传成功，重试或删掉那一张") }
            return
        }
        val imageUrls = state.attachments
            .filter { it.state == AttachmentState.Ready }
            .mapNotNull { it.url }
        val quoted = state.quotedTopic?.takeIf { it.isNotBlank() }
        val quotedMsg = state.quotedMessage
        if (text.isBlank() && imageUrls.isEmpty() && quoted == null && quotedMsg == null) return

        // 引用块 + 正文 + 图片：引用语法只有这里才出现，输入框里始终是干净的文字。
        // 消息引用沿用 1.x 的网页端兼容格式（标题行 + 引用块）。
        val content = buildString {
            if (quotedMsg != null) {
                // 协议位必须是登录 userName（网页 / UniApp 同款）；昵称只在本地渲染时替换。
                append("##### 引用 @${quotedMsg.authorUserName.ifBlank { quotedMsg.authorName }} ")
                append("[↩](https://fishpi.cn/cr#chatroom${quotedMsg.id} \"跳转至原消息\")\n\n")
                // 对齐 UniApp prepareQuoteData：剥嵌套引用 / HTML，截短，避免多重引用越套越丑。
                val quoteBody = sanitizeQuotedContent(quotedMsg.content)
                append("> ")
                append(quoteBody.replace("\n", "\n> "))
                append("\n\n")
            } else if (quoted != null) {
                append("> ")
                append(quoted)
                if (text.isNotBlank() || imageUrls.isNotEmpty()) append("\n\n")
            }
            if (text.isNotBlank()) {
                append(text)
            }
            imageUrls.forEach { url ->
                if (isNotEmpty()) append("\n\n")
                append("![]($url)")
            }
        }
        send(content, state.pendingIdempotencyKey ?: UUID.randomUUID().toString())
    }

    /**
     * 从文章分享面板直接向聊天室发一条消息。
     * 不碰聊天输入框 / 引用 / 附件草稿，成功后把新消息刷进列表。
     */
    suspend fun shareArticleToChat(content: String) {
        if (_state.value.requiresLogin) error("请先登录后再分享到聊天室")
        repository.sendMessage(content, UUID.randomUUID().toString())
        refreshMessages(replace = false)
    }

    fun retrySend() {
        val key = _state.value.pendingIdempotencyKey ?: return
        val state = _state.value
        val imageUrls = state.attachments
            .filter { it.state == AttachmentState.Ready }
            .mapNotNull { it.url }
        // 失败重发复用原内容（含已上传的图片地址），不要重新拼一次输入框。
        val content = state.pendingContent.ifBlank {
            buildString {
                if (state.input.isNotBlank()) append(state.input.trim())
                imageUrls.forEach { url ->
                    if (isNotEmpty()) append("\n\n")
                    append("![]($url)")
                }
            }
        }
        if (content.isBlank()) return
        send(content, key)
    }

    private fun send(content: String, idempotencyKey: String) {
        if (_state.value.requiresLogin) {
            _state.update { it.copy(error = "请先登录后再发言") }
            return
        }
        _state.update {
            it.copy(
                sending = true,
                error = null,
                pendingIdempotencyKey = idempotencyKey,
                pendingContent = content,
            )
        }
        viewModelScope.launch {
            try {
                repository.sendMessage(content, idempotencyKey)
                _state.update {
                    it.copy(
                        sending = false,
                        input = "",
                        pendingIdempotencyKey = null,
                        pendingContent = "",
                        // 引用（话题 / 消息）已随消息发出，一并清掉。
                        quotedTopic = null,
                        quotedMessage = null,
                        // 图片已经随消息发出去了，缩略图清掉；没发出去的留在列表里等重试。
                        attachments = emptyList(),
                    )
                }
                attachmentJobs.values.forEach { job -> job.cancel() }
                attachmentJobs.clear()
                // 自己发的消息也走合并：只把新消息接在尾部，历史不动。
                refreshMessages(replace = false)
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        sending = false,
                        error = readableError(error),
                        pendingIdempotencyKey = idempotencyKey,
                        pendingContent = content,
                    )
                }
                if (error is ApiException && error.httpCode == 401) {
                    started = false
                    realtime.stop()
                    _state.update { it.copy(requiresLogin = true, connection = ChatConnection.Expired, connectionHint = null) }
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    /** 关掉「连接数已满」的提示；下次认证再被拒会重新出现。 */
    fun dismissConnectionHint() {
        _state.update { it.copy(connectionHint = null) }
    }

    override fun onCleared() {
        attachmentJobs.values.forEach { it.cancel() }
        attachmentJobs.clear()
        realtime.stop()
        super.onCleared()
    }

    private companion object {
        /** 一次最多几张图：够发一组表情包，又不会把上传排成长队。 */
        const val MaxAttachments = 9
        const val MaxPhraseLength = 64
        const val MaxPhraseCount = 40
    }
}

/**
 * 底部四个大 tab + 两个「伪 tab」整页（从别处进的页面，底部导航高亮回落到来源 tab）。
 *
 * 清风明月 / 通知都不在底部导航里：清风是聊天室右上角的一颗按钮，通知从「我的」进。
 */
enum class AppTab { Chat, Articles, Messages, Profile, Notifications }

/**
 * 通知分类，对应接口 type 参数。
 * all / commented / reply / at / following / point / broadcast / sys-announce。
 *
 * 「评论」= 别人评你的帖；「回复」= 别人回你的评论。两码事，对齐 UniApp。
 * 系统 / 积分仍出现在「全部」里，不单独占顶栏。
 */
enum class NotificationCategory(val key: String, val label: String) {
    All("all", "全部"),
    Commented("commented", "评论"),
    Reply("reply", "回复"),
    At("at", "提及"),
    Following("following", "关注"),
}

/** 通知按分类分页缓存：分类栏固定在顶栏，页面可左右滑动。 */
data class NotificationUiState(
    val itemsByCategory: Map<NotificationCategory, List<NotificationItem>> = emptyMap(),
    val loadingCategories: Set<NotificationCategory> = emptySet(),
    val loadingMoreCategories: Set<NotificationCategory> = emptySet(),
    val errorByCategory: Map<NotificationCategory, String> = emptyMap(),
    val totalByCategory: Map<NotificationCategory, Int> = emptyMap(),
    val pageByCategory: Map<NotificationCategory, Int> = emptyMap(),
    val hasMoreByCategory: Map<NotificationCategory, Boolean> = emptyMap(),
    val category: NotificationCategory = NotificationCategory.All,
    val unreadCount: Int = 0,
    val requiresLogin: Boolean = true,
) {
    fun itemsOf(category: NotificationCategory): List<NotificationItem> =
        itemsByCategory[category].orEmpty()

    fun loading(category: NotificationCategory): Boolean = loadingCategories.contains(category)

    fun loadingMore(category: NotificationCategory): Boolean =
        loadingMoreCategories.contains(category)

    fun errorOf(category: NotificationCategory): String? = errorByCategory[category]

    fun totalOf(category: NotificationCategory): Int =
        totalByCategory[category] ?: itemsOf(category).size

    fun hasMore(category: NotificationCategory): Boolean =
        hasMoreByCategory[category] == true

    fun pageOf(category: NotificationCategory): Int =
        pageByCategory[category] ?: 1
}

class NotificationViewModel(
    private val repository: NotificationRepository,
    private val hub: RealtimeHub,
    session: SessionManager,
) : ViewModel() {
    // 与 ChatViewModel 同理：登录态构造时同步读到，避免首帧闪「未登录」。
    private val _state = MutableStateFlow(
        NotificationUiState(requiresLogin = session.tokenOrNull().isNullOrBlank())
    )
    val state: StateFlow<NotificationUiState> = _state.asStateFlow()

    private var observing = false

    fun start(session: SessionManager) {
        if (observing) return
        observing = true
        viewModelScope.launch {
            session.token.collect { token ->
                val hasToken = !token.isNullOrBlank()
                _state.update { it.copy(requiresLogin = !hasToken) }
                if (hasToken) {
                    load(force = true)
                } else {
                    _state.update {
                        NotificationUiState(requiresLogin = true)
                    }
                }
            }
        }
        // 通知频道只推「变了」，帧里没有内容；收到就重拉当前分类，列表自己会更新。
        // 横幅由 AlertViewModel 负责，这里只管列表与未读数。
        // 首次连上（connected=false）不刷：token 变化时已经拉过一遍，何必再打一次。
        viewModelScope.launch {
            hub.signals.collect { signal ->
                val relevant = signal.channel == RealtimeChannel.Notifications &&
                    (signal.connected || signal.type == "notifications.changed")
                if (relevant && !_state.value.requiresLogin) {
                    load(category = _state.value.category, force = true)
                }
            }
        }
    }

    /** P1：批量已读。type=null 表示全部；成功后重拉当前分类。 */
    fun markAllRead() {
        if (_state.value.requiresLogin) return
        val current = _state.value.category
        // 先把界面上的未读清掉，接口慢也不至于「点了没反应」。
        _state.update { state ->
            state.copy(
                unreadCount = 0,
                itemsByCategory = state.itemsByCategory.mapValues { (_, items) ->
                    items.map { if (it.hasRead) it else it.copy(hasRead = true) }
                },
            )
        }
        viewModelScope.launch {
            runCatching { repository.markAllRead() }
                .onSuccess { load(current, force = true) }
                .onFailure { error ->
                    val message = (error as? Exception)?.let(::readableError)
                        ?: error.message
                        ?: "标记已读失败"
                    _state.update { it.copy(errorByCategory = it.errorByCategory + (current to message)) }
                    load(current, force = true)
                }
        }
    }

    fun load(
        category: NotificationCategory = _state.value.category,
        force: Boolean = false,
        notify: Boolean = false,
    ) {
        val current = _state.value
        if (current.requiresLogin) return
        if (!force && (current.loading(category) || current.itemsByCategory.containsKey(category))) {
            if (current.category != category) _state.update { it.copy(category = category) }
            return
        }
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_NOTIFICATIONS)) return
        _state.update {
            it.copy(
                category = category,
                loadingCategories = it.loadingCategories + category,
                loadingMoreCategories = it.loadingMoreCategories - category,
                errorByCategory = it.errorByCategory - category,
            )
        }
        viewModelScope.launch {
            // 先出缓存：通知页是「看一眼就走」的地方，冷启动不该先看到空白。
            runCatching {
                repository.load(type = category.key, status = "all", page = 1, cacheOnly = true)
            }
                .getOrNull()
                ?.takeIf { it.items.isNotEmpty() }
                ?.let { cached ->
                    _state.update { state ->
                        if (state.itemsOf(category).isEmpty()) {
                            state.withNotificationPage(
                                category = category,
                                items = cached.items,
                                pagination = cached.pagination,
                                page = 1,
                                append = false,
                                stillLoading = true,
                            )
                        } else {
                            state
                        }
                    }
                }
            try {
                val page = repository.load(type = category.key, status = "all", page = 1)
                val unread = runCatching { repository.loadUnreadCount() }
                    .getOrDefault(_state.value.unreadCount)
                _state.update {
                    it.withNotificationPage(
                        category = category,
                        items = page.items,
                        pagination = page.pagination,
                        page = 1,
                        append = false,
                        unreadCount = unread,
                    )
                }
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_NOTIFICATIONS, true)
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loadingCategories = it.loadingCategories - category,
                        errorByCategory = it.errorByCategory + (category to readableError(error)),
                    )
                }
                if (notify) {
                    RefreshFeedback.finish(
                        RefreshFeedback.KEY_NOTIFICATIONS,
                        false,
                        readableError(error),
                    )
                }
            }
        }
    }

    fun loadMore(category: NotificationCategory = _state.value.category) {
        val current = _state.value
        if (current.requiresLogin) return
        if (current.loading(category) || current.loadingMore(category) || !current.hasMore(category)) {
            return
        }
        val next = current.pageOf(category) + 1
        _state.update {
            it.copy(loadingMoreCategories = it.loadingMoreCategories + category)
        }
        viewModelScope.launch {
            try {
                val page = repository.load(type = category.key, status = "all", page = next)
                _state.update { state ->
                    val merged = (state.itemsOf(category) + page.items)
                        .distinctBy { it.id }
                    state.withNotificationPage(
                        category = category,
                        items = merged,
                        pagination = page.pagination,
                        page = next,
                        append = true,
                        pageItemCount = page.items.size,
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        loadingMoreCategories = it.loadingMoreCategories - category,
                        hasMoreByCategory = it.hasMoreByCategory + (category to false),
                    )
                }
            }
        }
    }

    /** 标记单条已读；接口失败不阻塞界面，未读点由下次刷新纠正。 */
    fun markRead(item: NotificationItem) {
        if (item.hasRead) return
        _state.update { state ->
            state.copy(
                itemsByCategory = state.itemsByCategory.mapValues { (_, list) ->
                    list.map { if (it.id == item.id) it.copy(hasRead = true) else it }
                },
                unreadCount = (state.unreadCount - 1).coerceAtLeast(0),
            )
        }
        viewModelScope.launch {
            runCatching { repository.markRead(listOf(item.id)) }
        }
    }
}

private fun NotificationUiState.withNotificationPage(
    category: NotificationCategory,
    items: List<NotificationItem>,
    pagination: Pagination?,
    page: Int,
    @Suppress("UNUSED_PARAMETER") append: Boolean,
    pageItemCount: Int = items.size,
    unreadCount: Int = this.unreadCount,
    stillLoading: Boolean = false,
): NotificationUiState = copy(
    loadingCategories = if (stillLoading) loadingCategories else loadingCategories - category,
    loadingMoreCategories = loadingMoreCategories - category,
    itemsByCategory = itemsByCategory + (category to items),
    totalByCategory = totalByCategory + (category to (pagination?.total ?: items.size)),
    pageByCategory = pageByCategory + (category to (pagination?.page ?: page)),
    hasMoreByCategory = hasMoreByCategory + (category to pagination.hasNext(pageItemCount)),
    unreadCount = unreadCount,
)

data class ProfileUiState(
    val profile: MeProfile? = null,
    val membership: Membership = Membership(),
    val checkin: CheckinStatus = CheckinStatus(),
    /** P1：昨日活跃度奖励；null=还没查到。 */
    val yesterdayReward: YesterdayReward? = null,
    val checkinBusy: Boolean = false,
    val rewardBusy: Boolean = false,
    /** 签到 / 领奖成功后的一次性提示。 */
    val checkinMessage: String? = null,
    val medals: List<Medal> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val requiresLogin: Boolean = true,
    // 「我的」页自己的五个内容分区：与看别人时的 UserProfileScreen 用同一套 tab。
    val mySection: UserSection = UserSection.Articles,
    val myArticles: List<ArticleSummary> = emptyList(),
    val myBreezemoons: List<Breezemoon> = emptyList(),
    val myComments: List<UserComment> = emptyList(),
    val myFollowers: List<UserBrief> = emptyList(),
    val myFollowing: List<UserBrief> = emptyList(),
    val myLoaded: Set<UserSection> = emptySet(),
    val myPageBySection: Map<UserSection, Int> = emptyMap(),
    val myHasMoreBySection: Map<UserSection, Boolean> = emptyMap(),
    val myLoadingSection: UserSection? = null,
    val myLoadingMore: Boolean = false,
    val myError: String? = null,
) {
    fun myHasMore(section: UserSection): Boolean = myHasMoreBySection[section] == true

    fun myPage(section: UserSection): Int = myPageBySection[section] ?: 1
}

class ProfileViewModel(
    private val repository: ProfileRepository,
    private val userRepository: UserRepository,
    private val session: SessionManager,
) : ViewModel() {
    // 与聊天室同一个坑：首帧先按真实登录态初始化，避免「我的」页闪一下未登录。
    private val _state = MutableStateFlow(
        ProfileUiState(requiresLogin = session.tokenOrNull().isNullOrBlank())
    )
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private var observing = false

    fun start(session: SessionManager) {
        if (observing) return
        observing = true
        var boundUser = session.userName.value
        viewModelScope.launch {
            session.token.collect { token ->
                val hasToken = !token.isNullOrBlank()
                _state.update { it.copy(requiresLogin = !hasToken) }
                if (hasToken) {
                    boundUser = session.userName.value
                    load()
                } else {
                    boundUser = ""
                    _state.update {
                        it.copy(
                            profile = null,
                            membership = Membership(),
                            checkin = CheckinStatus(),
                            medals = emptyList(),
                            error = null,
                            myArticles = emptyList(),
                            myBreezemoons = emptyList(),
                            myComments = emptyList(),
                            myFollowers = emptyList(),
                            myFollowing = emptyList(),
                            myLoaded = emptySet(),
                            myLoadingSection = null,
                            myError = null,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            session.userName.collect { user ->
                if (user.isBlank() || session.tokenOrNull().isNullOrBlank()) return@collect
                if (user.equals(boundUser, ignoreCase = true)) return@collect
                boundUser = user
                load()
                loadYesterdayReward()
            }
        }
    }

    /** P1：查昨日活跃度奖励（失败静默，卡片就不显示领取按钮）。 */
    fun loadYesterdayReward() {
        viewModelScope.launch {
            val reward = runCatching { repository.loadYesterdayReward() }.getOrNull()
            _state.update { it.copy(yesterdayReward = reward) }
        }
    }

    /** P1：签到（v1 老接口）。成功后刷新签到状态与资料。 */
    fun checkIn() {
        if (_state.value.checkinBusy || _state.value.checkin.checkedIn) return
        _state.update { it.copy(checkinBusy = true, checkinMessage = null) }
        viewModelScope.launch {
            try {
                val message = repository.checkin()
                _state.update { it.copy(checkinBusy = false, checkinMessage = message) }
                // 签到会改变活跃度 / 积分，整页重拉最稳。
                load()
            } catch (error: Exception) {
                _state.update {
                    it.copy(checkinBusy = false, checkinMessage = readableError(error))
                }
            }
        }
    }

    /** P1：领取昨日活跃度奖励。成功后提示积分并刷新状态。 */
    fun claimYesterdayReward() {
        if (_state.value.rewardBusy) return
        val reward = _state.value.yesterdayReward ?: return
        if (!reward.claimable || reward.claimed) return
        _state.update { it.copy(rewardBusy = true, checkinMessage = null) }
        viewModelScope.launch {
            try {
                val amount = repository.claimYesterdayReward(
                    expectedDate = reward.date,
                    idempotencyKey = "yesterday-reward-${reward.date}",
                )
                _state.update {
                    it.copy(
                        rewardBusy = false,
                        checkinMessage = "领取成功，+${amount} 积分",
                        yesterdayReward = reward.copy(claimed = true, claimable = false),
                    )
                }
                load()
            } catch (error: Exception) {
                _state.update { it.copy(rewardBusy = false, checkinMessage = readableError(error)) }
            }
        }
    }

    /** 清一次性提示（UI 展示完自动清）。 */
    fun clearCheckinMessage() {
        _state.update { it.copy(checkinMessage = null) }
    }

    fun load(notify: Boolean = false) {
        if (_state.value.requiresLogin) return
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_PROFILE)) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            // 先画上次 /me，避免「我的」页冷启动空白。
            runCatching { repository.loadMe(cacheOnly = true) }
                .getOrNull()
                ?.let { cached ->
                    if (_state.value.requiresLogin) {
                        if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_PROFILE)
                        return@launch
                    }
                    if (_state.value.profile == null) {
                        _state.update { it.copy(profile = cached, loading = false) }
                    }
                }
            // 五个接口互相独立：主资料失败才算失败，其余降级为默认值，不让整页空白。
            val me = runCatching { repository.loadMe() }
            if (_state.value.requiresLogin) {
                if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_PROFILE)
                return@launch
            }
            val profile = me.getOrNull()
            val publicProfile = profile?.userName
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { repository.loadPublicUser(it) }.getOrNull() }
            if (_state.value.requiresLogin) {
                if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_PROFILE)
                return@launch
            }
            val merged = profile?.let { base ->
                // cardBg 与在线状态只在公开资料接口里；取不到就保持空，封面降级为纯色。
                publicProfile?.let {
                    base.copy(cardBg = it.cardBg, online = it.online)
                } ?: base
            }
            merged?.userAvatarUrl?.takeIf { it.isNotBlank() }?.let { session.updateActiveAvatar(it) }
            val meError = me.exceptionOrNull()
            val profileError = if (merged != null) {
                null
            } else {
                meError?.let { throwable ->
                    readableError(
                        if (throwable is Exception) throwable
                        else Exception(throwable.message, throwable)
                    )
                }
            }
            _state.update {
                val keepProfile = merged ?: it.profile
                it.copy(
                    loading = false,
                    profile = keepProfile,
                    checkin = runCatching { repository.loadCheckin() }
                        .getOrDefault(it.checkin),
                    medals = runCatching { repository.loadMedals() }
                        .getOrNull()?.medals
                        ?: it.medals,
                    error = if (keepProfile != null) null else profileError,
                )
            }
            if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_PROFILE, merged != null, profileError)
        }
    }

    /**
     * 「我的」页的五个内容分区，走和公开用户页相同的 `/users/{userName}/...` 接口。
     * 按 tab 懒加载，切回来不重复请求；[force] 用于点「重新加载」。
     */
    fun loadMySection(section: UserSection, force: Boolean = false, notify: Boolean = false) {
        val userName = _state.value.profile?.userName?.takeIf { it.isNotBlank() } ?: return
        val current = _state.value
        if (!force && current.myLoaded.contains(section)) {
            if (current.mySection != section) _state.update { it.copy(mySection = section) }
            return
        }
        if (current.myLoadingSection == section) return
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_MY_SECTION)) return
        _state.update {
            it.copy(
                mySection = section,
                myLoadingSection = section,
                myLoadingMore = false,
                myError = null,
                myPageBySection = it.myPageBySection + (section to 1),
                myHasMoreBySection = it.myHasMoreBySection + (section to false),
            )
        }
        viewModelScope.launch {
            fetchMySectionPage(userName, section, page = 1, append = false)
            if (notify) {
                val error = _state.value.myError
                RefreshFeedback.finish(RefreshFeedback.KEY_MY_SECTION, error == null, error)
            }
        }
    }

    fun loadMoreMySection() {
        val current = _state.value
        val section = current.mySection
        val userName = current.profile?.userName?.takeIf { it.isNotBlank() } ?: return
        if (current.myLoadingSection != null || current.myLoadingMore || !current.myHasMore(section)) return
        val next = current.myPage(section) + 1
        _state.update { it.copy(myLoadingMore = true, myError = null) }
        viewModelScope.launch { fetchMySectionPage(userName, section, page = next, append = true) }
    }

    private suspend fun fetchMySectionPage(
        userName: String,
        section: UserSection,
        page: Int,
        append: Boolean,
    ) {
        try {
            when (section) {
                UserSection.Articles -> {
                    val result = userRepository.loadArticles(userName, page = page)
                    _state.update {
                        val merged = if (append) {
                            (it.myArticles + result.articles).distinctBy { row -> row.id }
                        } else {
                            result.articles
                        }
                        it.copy(myArticles = merged).withMyPage(section, result.pagination, result.articles.size, page)
                    }
                }
                UserSection.Breezemoons -> {
                    val result = userRepository.loadBreezemoons(userName, page = page)
                    _state.update {
                        val merged = if (append) {
                            (it.myBreezemoons + result.items).distinctBy { row -> row.id }
                        } else {
                            result.items
                        }
                        it.copy(myBreezemoons = merged).withMyPage(section, result.pagination, result.items.size, page)
                    }
                }
                UserSection.Comments -> {
                    val result = userRepository.loadComments(userName, page = page)
                    _state.update {
                        val merged = if (append) {
                            (it.myComments + result.items).distinctBy { row -> row.id }
                        } else {
                            result.items
                        }
                        it.copy(myComments = merged).withMyPage(section, result.pagination, result.items.size, page)
                    }
                }
                UserSection.Followers -> {
                    val result = userRepository.loadFollowers(userName, page = page)
                    _state.update {
                        val merged = if (append) {
                            (it.myFollowers + result.users).distinctBy { row -> row.id }
                        } else {
                            result.users
                        }
                        it.copy(myFollowers = merged).withMyPage(section, result.pagination, result.users.size, page)
                    }
                }
                UserSection.Following -> {
                    val result = userRepository.loadFollowing(userName, page = page)
                    _state.update {
                        val merged = if (append) {
                            (it.myFollowing + result.users).distinctBy { row -> row.id }
                        } else {
                            result.users
                        }
                        it.copy(myFollowing = merged).withMyPage(section, result.pagination, result.users.size, page)
                    }
                }
            }
            _state.update { state ->
                val loaded = state.copy(
                    myLoaded = state.myLoaded + section,
                    myLoadingMore = false,
                )
                if (state.myLoadingSection == section) loaded.copy(myLoadingSection = null) else loaded
            }
        } catch (error: Exception) {
            _state.update { state ->
                val failed = state.copy(
                    myError = if (append) state.myError else readableError(error),
                    myLoadingMore = false,
                    myHasMoreBySection = if (append) {
                        state.myHasMoreBySection + (section to false)
                    } else {
                        state.myHasMoreBySection
                    },
                )
                if (state.myLoadingSection == section) failed.copy(myLoadingSection = null) else failed
            }
        }
    }
}

private fun ProfileUiState.withMyPage(
    section: UserSection,
    pagination: Pagination?,
    pageItemCount: Int,
    page: Int,
): ProfileUiState = copy(
    myPageBySection = myPageBySection + (section to (pagination?.page ?: page)),
    myHasMoreBySection = myHasMoreBySection + (section to pagination.hasNext(pageItemCount)),
)

data class ShellUiState(
    val tab: AppTab = AppTab.Chat,
    val themeMode: ThemeMode = ThemeMode.System,
    val renderQuality: RenderQuality = RenderQuality.Standard,
    val searchVisible: Boolean = false,
    val onlineSheetVisible: Boolean = false,
    val emojiSheetVisible: Boolean = false,
    /** 设置页（整页子页）是否打开。 */
    val settingsVisible: Boolean = false,
    /** 正在查看的别人的用户名；非空时主壳内容换成通用用户个人页。 */
    val viewingUser: String? = null,
    /** 「我的内容」里正在看的入口；非空时主壳内容换成内容列表页。 */
    val viewingMine: MineSection? = null,
    /** 「我的动态」里正在看的分区；非空时换成该分区自己的整页列表。 */
    val viewingMySection: UserSection? = null,
    // ── P0-6 / P0-8 / P0-9 的整页子页 ──
    /** 私信（会话列表 + 会话内页）。 */
    /** 发帖 / 编辑页。 */
    val composerVisible: Boolean = false,
    /** 清风明月全局流：从聊天室右上角那颗按钮进，整页盖在主壳上，不是底部 tab。 */
    val breezemoonVisible: Boolean = false,
    // ── P1：聊天小尾巴 ──
    val tailEnabled: Boolean = false,
    val tailText: String = "",
)

class ShellViewModel(private val settings: SettingsStore) : ViewModel() {
    private val _state = MutableStateFlow(
        ShellUiState(
            themeMode = settings.themeMode(),
            renderQuality = settings.renderQuality(),
        ).let {
            val (enabled, text) = settings.loadChatTail()
            it.copy(tailEnabled = enabled, tailText = text)
        }
    )
    val state: StateFlow<ShellUiState> = _state.asStateFlow()

    /** P1：保存聊天小尾巴设置并同步到状态。 */
    fun setChatTail(enabled: Boolean, text: String) {
        settings.saveChatTail(enabled, text)
        _state.update { it.copy(tailEnabled = enabled, tailText = text.trim()) }
    }

    fun selectTab(tab: AppTab) {
        // 切大 tab 时把个人页 / 我的内容 / 我的动态子页关掉，否则点底部导航没反应。
        _state.update {
            it.copy(
                tab = tab,
                viewingUser = null,
                viewingMine = null,
                viewingMySection = null,
                settingsVisible = false,
            )
        }
    }

    /** 设置落盘 + 立即生效；冷启动由 SettingsStore 读回。 */
    fun setThemeMode(mode: ThemeMode) {
        settings.setThemeMode(mode)
        _state.update { it.copy(themeMode = mode) }
    }

    /** 渲染质量：落盘并立即重组材质，不需要重启。 */
    fun setRenderQuality(quality: RenderQuality) {
        settings.setRenderQuality(quality)
        _state.update { it.copy(renderQuality = quality) }
    }

    fun openSettings() {
        _state.update { it.copy(settingsVisible = true) }
    }

    fun closeSettings() {
        _state.update { it.copy(settingsVisible = false) }
    }

    fun toggleSearch() {
        _state.update { it.copy(searchVisible = !it.searchVisible) }
    }

    fun setOnlineSheetVisible(visible: Boolean) {
        _state.update { it.copy(onlineSheetVisible = visible) }
    }

    fun setEmojiSheetVisible(visible: Boolean) {
        _state.update { it.copy(emojiSheetVisible = visible) }
    }

    fun openUser(userName: String) {
        if (userName.isBlank()) return
        _state.update { it.copy(viewingUser = userName, viewingMine = null, viewingMySection = null) }
    }

    fun closeUser() {
        _state.update { it.copy(viewingUser = null) }
    }

    fun openMine(section: MineSection) {
        _state.update { it.copy(viewingMine = section, viewingUser = null, viewingMySection = null) }
    }

    fun closeMine() {
        _state.update { it.copy(viewingMine = null) }
    }

    /** 「我的动态」五个入口：每个分区是独立页面，不看资料卡也不再带五个 tab。 */
    fun openMySection(section: UserSection) {
        _state.update {
            it.copy(viewingMySection = section, viewingUser = null, viewingMine = null)
        }
    }

    fun closeMySection() {
        _state.update { it.copy(viewingMySection = null) }
    }

    // ── P0-6 / P0-8 / P0-9 子页开关 ──


    fun setComposerVisible(visible: Boolean) {
        _state.update { it.copy(composerVisible = visible) }
    }

    fun setBreezemoonVisible(visible: Boolean) {
        _state.update {
            it.copy(
                breezemoonVisible = visible,
                // 进清风时把其它整页子页都收掉，免得叠成一摞。
                viewingUser = if (visible) null else it.viewingUser,
                viewingMySection = if (visible) null else it.viewingMySection,
                composerVisible = if (visible) false else it.composerVisible,
            )
        }
    }

}

/**
 * 表情面板。
 *
 * - 系统表情：`GET /me/settings/emotion-options` 的 `groups`（二维别名数组），点一下往输入框追加 `:别名:`；
 *   面板上用 [com.fishpix.app.data.EmojiShortcodes] 把别名画成表情字符。
 * - 个人图片表情：`GET /me/settings/emoji-groups` 拿分组，再按分组读 `/emojis`，
 *   点一下追加 `![名称](图片地址)`（聊天正文是 Markdown，服务端会渲染成图片）。
 */
data class EmojiUiState(
    val systemGroups: List<List<String>> = emptyList(),
    val defaults: List<String> = emptyList(),
    val myGroups: List<EmojiGroup> = emptyList(),
    val itemsByGroup: Map<String, List<EmojiItem>> = emptyMap(),
    val loading: Boolean = false,
    val loadingGroupId: String? = null,
    val error: String? = null,
    val loaded: Boolean = false,
    /** 正在上传加入 / 删除。 */
    val managing: Boolean = false,
)

class EmojiViewModel(
    private val repository: EmojiRepository,
    private val images: ImagePipeline,
    private val uploads: UploadRepository,
    private val cache: EmojiCacheStore,
) : ViewModel() {
    private val _state = MutableStateFlow(EmojiUiState())
    val state: StateFlow<EmojiUiState> = _state.asStateFlow()

    /** 快照时间：系统表情 24h 刷新一次，我的图片表情 5 分钟刷新一次（SWR）。 */
    private var systemFetchedAt = 0L
    private var mineFetchedAt = 0L
    private var sessionKey: String? = null

    init {
        restoreFromCache()
    }

    private fun restoreFromCache() {
        cache.loadSystem()?.let { snap ->
            systemFetchedAt = snap.savedAt
            _state.update {
                it.copy(systemGroups = snap.groups, defaults = snap.defaults, loaded = true)
            }
        }
        cache.loadMine()?.let { snap ->
            mineFetchedAt = snap.savedAt
            _state.update {
                it.copy(myGroups = snap.groups, itemsByGroup = snap.itemsByGroup)
            }
        }
    }

    /** 登录账号变化时清掉上一个账号的表情，避免串号。 */
    fun onSessionChanged(loggedIn: Boolean, userName: String) {
        val key = if (loggedIn) userName else ""
        if (sessionKey == null) {
            sessionKey = key
            if (!loggedIn) {
                systemFetchedAt = 0L
                mineFetchedAt = 0L
                _state.value = EmojiUiState()
            }
            return
        }
        if (key == sessionKey) return
        sessionKey = key
        systemFetchedAt = 0L
        mineFetchedAt = 0L
        _state.value = EmojiUiState()
        if (loggedIn) restoreFromCache()
    }

    fun load(force: Boolean = false) {
        val current = _state.value
        if (current.loading) return
        val now = System.currentTimeMillis()
        val needSystem = force || !current.loaded || now - systemFetchedAt > SYSTEM_TTL_MS
        val needMine = force || mineFetchedAt == 0L || now - mineFetchedAt > MINE_TTL_MS
        if (!needSystem && !needMine) return
        // 有快照时后台静默刷新，不把界面切回「正在读取表情…」。
        val silent = current.loaded || current.systemGroups.isNotEmpty() || current.myGroups.isNotEmpty()
        if (silent) {
            _state.update { it.copy(error = null) }
        } else {
            _state.update { it.copy(loading = true, error = null) }
        }
        viewModelScope.launch {
            if (needSystem) {
                try {
                    val options: EmotionOptions = repository.loadEmotionOptions()
                    systemFetchedAt = now
                    cache.saveSystem(options.groups, options.defaults, now)
                    _state.update {
                        it.copy(
                            systemGroups = options.groups,
                            defaults = options.defaults,
                            loaded = true,
                            error = null,
                        )
                    }
                } catch (error: Exception) {
                    if (_state.value.systemGroups.isEmpty()) {
                        _state.update { it.copy(loading = false, error = readableError(error)) }
                        return@launch
                    }
                }
            }
            if (needMine) {
                try {
                    val groups = repository.loadGroups()
                    mineFetchedAt = now
                    _state.update { it.copy(myGroups = groups) }
                    cache.saveMine(groups, _state.value.itemsByGroup, now)
                    groups.firstOrNull()?.let { loadGroup(it.id) }
                } catch (_: Exception) {
                    // 个人表情分组是可选能力：没绑手机 / 没开图片表情时接口可能报错，不影响系统表情。
                }
            }
            _state.update { it.copy(loading = false, loaded = true) }
        }
    }

    fun loadGroup(groupId: String) {
        if (_state.value.itemsByGroup.containsKey(groupId)) return
        if (_state.value.loadingGroupId == groupId) return
        _state.update { it.copy(loadingGroupId = groupId) }
        viewModelScope.launch {
            val items = try {
                repository.loadGroupEmojis(groupId)
            } catch (_: Exception) {
                emptyList()
            }
            _state.update {
                it.copy(
                    loadingGroupId = null,
                    itemsByGroup = it.itemsByGroup + (groupId to items),
                )
            }
            val current = _state.value
            if (current.myGroups.isNotEmpty()) {
                cache.saveMine(current.myGroups, current.itemsByGroup, mineFetchedAt)
            }
        }
    }

    private fun invalidateAndReload() {
        systemFetchedAt = 0L
        mineFetchedAt = 0L
        _state.update { it.copy(itemsByGroup = emptyMap(), loaded = false) }
        load(force = true)
    }

    /**
     * 把聊天室图片登记进本人表情包。
     * @return 成功提示；失败抛给调用方用 toast。
     */
    suspend fun addEmojiFromUrl(url: String): String {
        val trimmed = url.trim()
        require(trimmed.startsWith("https://", ignoreCase = true)) { "只能添加 HTTPS 图片" }
        repository.addEmojiByUrl(trimmed)
        // 立刻重拉分组，表情面板开着时也能看到新图（最新在前由 UI 反转）。
        invalidateAndReload()
        return "已加入表情包"
    }

    /**
     * 对齐 UniApp「我的表情」左上角 +：相册选图 → 上传 → 登记到全部组。
     */
    suspend fun addEmojiFromUri(uri: android.net.Uri): String {
        if (_state.value.managing) error("正在处理，请稍候")
        _state.update { it.copy(managing = true) }
        return try {
            val prepared = images.prepare(uri)
            val url = uploads.uploadImage(prepared.bytes, prepared.fileName, prepared.mimeType)
            repository.addEmojiByUrl(url)
            invalidateAndReload()
            "添加表情成功"
        } finally {
            _state.update { it.copy(managing = false) }
        }
    }

    /** 对齐 UniApp 长按删除：从「全部」组移出（会同步其它组）。 */
    suspend fun removeEmoji(item: EmojiItem): String {
        val groupId = item.groupId.ifBlank {
            _state.value.myGroups.firstOrNull { it.type == 1 }?.id
                ?: _state.value.myGroups.firstOrNull()?.id.orEmpty()
        }
        require(groupId.isNotBlank() && item.id.isNotBlank()) { "无法删除这个表情" }
        if (_state.value.managing) error("正在处理，请稍候")
        _state.update { it.copy(managing = true) }
        return try {
            repository.removeEmoji(groupId, item.id)
            invalidateAndReload()
            "删除成功"
        } finally {
            _state.update { it.copy(managing = false) }
        }
    }

    private companion object {
        /** 系统表情目录 24 小时刷新一次；我的图片表情 5 分钟刷新一次。 */
        const val SYSTEM_TTL_MS = 24L * 60L * 60L * 1000L
        const val MINE_TTL_MS = 5L * 60L * 1000L
    }
}

/** 通用用户个人页的五个内容分区。 */
enum class UserSection(val label: String) {
    Articles("文章"),
    Breezemoons("清风明月"),
    Comments("评论"),
    Followers("粉丝"),
    Following("关注"),
}

/**
 * 别人的个人主页。
 *
 * 资料和勋章是主体，分区列表按需加载（切到哪个 tab 才请求哪个），
 * 避免一进页面就打五个接口。列表按隐私设置开放，403 时给出「对方未公开」而不是报错。
 */
data class UserProfileUiState(
    val userName: String = "",
    val profile: MeProfile? = null,
    val medals: List<Medal> = emptyList(),
    val section: UserSection = UserSection.Articles,
    val articles: List<ArticleSummary> = emptyList(),
    val breezemoons: List<Breezemoon> = emptyList(),
    val comments: List<UserComment> = emptyList(),
    val followers: List<UserBrief> = emptyList(),
    val following: List<UserBrief> = emptyList(),
    val totals: Map<UserSection, Int> = emptyMap(),
    /** 当前分区已加载到第几页；翻页续拉。 */
    val sectionPage: Int = 1,
    val sectionHasMore: Boolean = false,
    val loadingProfile: Boolean = false,
    val loadingSection: Boolean = false,
    val loadingMore: Boolean = false,
    val profileError: String? = null,
    val sectionError: String? = null,
)

class UserProfileViewModel(
    private val repository: UserRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(UserProfileUiState())
    val state: StateFlow<UserProfileUiState> = _state.asStateFlow()

    /** 打开某个用户：换了人就整页重置。 */
    fun open(userName: String) {
        if (userName.isBlank()) return
        if (_state.value.userName == userName && _state.value.profile != null) return
        _state.value = UserProfileUiState(userName = userName, loadingProfile = true)
        viewModelScope.launch {
            val profile = runCatching { repository.loadProfile(userName) }
            val medals = runCatching { repository.loadMedals(userName) }.getOrNull()
            _state.update {
                it.copy(
                    loadingProfile = false,
                    profile = profile.getOrNull(),
                    medals = medals?.medals.orEmpty(),
                    profileError = profile.exceptionOrNull()?.let { throwable ->
                        readableError(
                            if (throwable is Exception) throwable
                            else Exception(throwable.message, throwable)
                        )
                    },
                )
            }
        }
        loadSection(UserSection.Articles)
    }

    fun loadSection(section: UserSection, force: Boolean = false, notify: Boolean = false) {
        val current = _state.value
        val userName = current.userName
        if (userName.isBlank()) return
        if (!force && current.section == section && current.sectionError == null) {
            val loaded = when (section) {
                UserSection.Articles -> current.articles.isNotEmpty()
                UserSection.Breezemoons -> current.breezemoons.isNotEmpty()
                UserSection.Comments -> current.comments.isNotEmpty()
                UserSection.Followers -> current.followers.isNotEmpty()
                UserSection.Following -> current.following.isNotEmpty()
            }
            if (loaded) {
                if (current.section != section) _state.update { it.copy(section = section) }
                return
            }
        }
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_USER)) return
        _state.update {
            it.copy(
                section = section,
                loadingSection = true,
                loadingMore = false,
                sectionError = null,
                sectionPage = 1,
                sectionHasMore = false,
            )
        }
        viewModelScope.launch {
            fetchSectionPage(userName, section, page = 1, append = false)
            if (notify) {
                val error = _state.value.sectionError
                RefreshFeedback.finish(RefreshFeedback.KEY_USER, error == null, error)
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val userName = current.userName
        if (userName.isBlank()) return
        if (current.loadingSection || current.loadingMore || !current.sectionHasMore) return
        val next = current.sectionPage + 1
        _state.update { it.copy(loadingMore = true, sectionError = null) }
        viewModelScope.launch {
            fetchSectionPage(userName, current.section, page = next, append = true)
        }
    }

    private suspend fun fetchSectionPage(
        userName: String,
        section: UserSection,
        page: Int,
        append: Boolean,
    ) {
        try {
            when (section) {
                UserSection.Articles -> {
                    val result = repository.loadArticles(userName, page = page)
                    _state.update {
                        if (it.section != section) return@update it
                        val merged = if (append) {
                            (it.articles + result.articles).distinctBy { row -> row.id }
                        } else {
                            result.articles
                        }
                        it.copy(
                            loadingSection = false,
                            loadingMore = false,
                            articles = merged,
                            sectionPage = result.pagination?.page ?: page,
                            sectionHasMore = result.pagination.hasNext(result.articles.size),
                            totals = it.totals + (section to (result.pagination?.total ?: merged.size)),
                        )
                    }
                }
                UserSection.Breezemoons -> {
                    val result = repository.loadBreezemoons(userName, page = page)
                    _state.update {
                        if (it.section != section) return@update it
                        val merged = if (append) {
                            (it.breezemoons + result.items).distinctBy { row -> row.id }
                        } else {
                            result.items
                        }
                        it.copy(
                            loadingSection = false,
                            loadingMore = false,
                            breezemoons = merged,
                            sectionPage = result.pagination?.page ?: page,
                            sectionHasMore = result.pagination.hasNext(result.items.size),
                            totals = it.totals + (section to (result.pagination?.total ?: merged.size)),
                        )
                    }
                }
                UserSection.Comments -> {
                    val result = repository.loadComments(userName, page = page)
                    _state.update {
                        if (it.section != section) return@update it
                        val merged = if (append) {
                            (it.comments + result.items).distinctBy { row -> row.id }
                        } else {
                            result.items
                        }
                        it.copy(
                            loadingSection = false,
                            loadingMore = false,
                            comments = merged,
                            sectionPage = result.pagination?.page ?: page,
                            sectionHasMore = result.pagination.hasNext(result.items.size),
                            totals = it.totals + (section to (result.pagination?.total ?: merged.size)),
                        )
                    }
                }
                UserSection.Followers -> {
                    val result = repository.loadFollowers(userName, page = page)
                    _state.update {
                        if (it.section != section) return@update it
                        val merged = if (append) {
                            (it.followers + result.users).distinctBy { row -> row.id }
                        } else {
                            result.users
                        }
                        it.copy(
                            loadingSection = false,
                            loadingMore = false,
                            followers = merged,
                            sectionPage = result.pagination?.page ?: page,
                            sectionHasMore = result.pagination.hasNext(result.users.size),
                            totals = it.totals + (section to (result.pagination?.total ?: merged.size)),
                        )
                    }
                }
                UserSection.Following -> {
                    val result = repository.loadFollowing(userName, page = page)
                    _state.update {
                        if (it.section != section) return@update it
                        val merged = if (append) {
                            (it.following + result.users).distinctBy { row -> row.id }
                        } else {
                            result.users
                        }
                        it.copy(
                            loadingSection = false,
                            loadingMore = false,
                            following = merged,
                            sectionPage = result.pagination?.page ?: page,
                            sectionHasMore = result.pagination.hasNext(result.users.size),
                            totals = it.totals + (section to (result.pagination?.total ?: merged.size)),
                        )
                    }
                }
            }
        } catch (error: Exception) {
            _state.update {
                if (it.section != section) it
                else it.copy(
                    loadingSection = false,
                    loadingMore = false,
                    sectionError = if (append) it.sectionError else readableError(error),
                    sectionHasMore = if (append) false else it.sectionHasMore,
                )
            }
        }
    }
}

/** 个人页 / 我的动态列表翻页：优先看 pagination，缺字段时用本页条数兜底。 */
private fun Pagination?.hasNext(pageItemCount: Int, pageSize: Int = 20): Boolean {
    if (this != null) {
        if (pageCount > 0) return page < pageCount
        if (total > 0 && size > 0) return page * size < total
    }
    return pageItemCount >= pageSize
}

/** 「我的内容」八个入口。 */
enum class MineSection(val title: String, val systemName: String) {
    Collections("收藏", "star"),
    Subscriptions("订阅", "book"),
    Drafts("草稿", "doc.text"),
    Columns("专栏", "rectangle.stack"),
    Follows("关注的人", "person.2"),
    FollowTags("关注的标签", "tag"),
    Bag("背包", "shippingbox"),
    Points("积分流水", "creditcard"),
}

data class MyContentUiState(
    val section: MineSection? = null,
    val articles: List<ArticleSummary> = emptyList(),
    val drafts: List<Draft> = emptyList(),
    val columns: List<ColumnSummary> = emptyList(),
    val users: List<UserBrief> = emptyList(),
    val tags: List<TagBrief> = emptyList(),
    val bag: List<BagItem> = emptyList(),
    val points: List<PointRecord> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val loadingMoreError: String? = null,
    val error: String? = null,
)

class MyContentViewModel(
    private val repository: MyContentRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MyContentUiState())
    val state: StateFlow<MyContentUiState> = _state.asStateFlow()

    fun open(section: MineSection, force: Boolean = false, notify: Boolean = false) {
        val current = _state.value
        if (!force && current.section == section && !current.loading && current.error == null) return
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_MY_CONTENT)) return
        _state.value = MyContentUiState(section = section, loading = true)
        viewModelScope.launch {
            try {
                load(section, page = 1, append = false)
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_MY_CONTENT, true)
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = readableError(error)) }
                if (notify) {
                    RefreshFeedback.finish(RefreshFeedback.KEY_MY_CONTENT, false, readableError(error))
                }
            }
        }
    }

    /** 触底 / 点「加载更多」：按当前分区带上页码拉下一页，按 id 去重追加。 */
    fun loadMore() {
        val current = _state.value
        val section = current.section ?: return
        if (section == MineSection.Bag) return
        if (current.loading || current.loadingMore || !current.hasMore) return
        _state.update { it.copy(loadingMore = true, loadingMoreError = null) }
        viewModelScope.launch {
            try {
                load(section, page = current.page + 1, append = true)
            } catch (error: Exception) {
                _state.update {
                    if (it.section != section) it
                    else it.copy(loadingMore = false, loadingMoreError = readableError(error))
                }
            }
        }
    }

    private suspend fun load(section: MineSection, page: Int, append: Boolean) {
        when (section) {
            MineSection.Collections -> {
                val res = repository.loadCollections(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.articles + res.articles).distinctBy { it.id } else res.articles
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        articles = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.articles.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.Subscriptions -> {
                val res = repository.loadSubscriptions(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.articles + res.articles).distinctBy { it.id } else res.articles
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        articles = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.articles.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.Drafts -> {
                val res = repository.loadDrafts(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.drafts + res.items).distinctBy { it.id } else res.items
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        drafts = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.items.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.Columns -> {
                val res = repository.loadColumns(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.columns + res.items).distinctBy { it.id } else res.items
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        columns = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.items.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.Follows -> {
                val res = repository.loadFollows(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.users + res.users).distinctBy { it.id } else res.users
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        users = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.users.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.FollowTags -> {
                val res = repository.loadFollowTags(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.tags + res.tags).distinctBy { it.id } else res.tags
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        tags = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.tags.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
            MineSection.Bag -> {
                val items = repository.loadBag()
                _state.update { st ->
                    if (st.section != section) return@update st
                    st.copy(loading = false, loadingMore = false, bag = items, total = items.size, hasMore = false)
                }
            }
            MineSection.Points -> {
                val res = repository.loadPoints(page)
                _state.update { st ->
                    if (st.section != section) return@update st
                    val merged = if (append) (st.points + res.items).distinctBy { r ->
                        "${r.time}-${r.type}-${r.amount}-${r.balance}-${r.operation}"
                    } else res.items
                    st.copy(
                        loading = false, loadingMore = false, loadingMoreError = null,
                        points = merged, page = res.pagination?.page ?: page,
                        hasMore = res.pagination.hasNext(res.items.size),
                        total = res.pagination?.total ?: merged.size,
                    )
                }
            }
        }
    }
}

// ═════════════════════════ P0-4 评论 ═════════════════════════

data class CommentUiState(
    val articleId: String? = null,
    val comments: List<Comment> = emptyList(),
    val niceComments: List<Comment> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** 仅评论发布失败的错误：输入弹窗只看它，避免点赞/感谢失败串到弹窗里。 */
    val postError: String? = null,
    /** 回复目标：非空时输入框处于「回复 xx」模式。 */
    val replyTo: Comment? = null,
    /** 正在提交评论。 */
    val posting: Boolean = false,
    /** 匿名开关（要有匿名权限才有意义，服务端会兜底）。 */
    val anonymous: Boolean = false,
    /** 正在执行动作（感谢 / 点赞 / 删除 / 表态）的评论 id。 */
    val busyCommentId: String? = null,
    /** 评论插图上传中。 */
    val uploadingImage: Boolean = false,
)

class CommentViewModel(
    private val repository: ArticleInteractRepository,
    private val session: SessionManager,
    private val images: ImagePipeline,
    private val uploads: UploadRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(CommentUiState())
    val state: StateFlow<CommentUiState> = _state.asStateFlow()

    /** 当前登录用户名：判断「自己的评论才能删」。 */
    val myUserName: String get() = session.userName.value

    fun open(articleId: String, force: Boolean = false) {
        if (!force && _state.value.articleId == articleId && _state.value.comments.isNotEmpty()) return
        _state.value = CommentUiState(articleId = articleId, loading = true)
        viewModelScope.launch {
            try {
                val page = repository.loadComments(articleId)
                _state.update {
                    it.copy(
                        loading = false,
                        comments = page.comments,
                        niceComments = page.niceComments,
                        page = page.pagination?.page ?: 1,
                        hasMore = (page.pagination?.pageCount ?: 1) > (page.pagination?.page ?: 1),
                        error = null,
                        postError = null,
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = readableError(error)) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val articleId = current.articleId ?: return
        if (current.loading || current.loadingMore || !current.hasMore) return
        _state.update { it.copy(loadingMore = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repository.loadComments(articleId, page = current.page + 1)
                _state.update {
                    val known = it.comments.mapTo(HashSet()) { c -> c.id }
                    val fresh = page.comments.filter { c -> c.id !in known }
                    it.copy(
                        loadingMore = false,
                        error = null,
                        comments = it.comments + fresh,
                        page = page.pagination?.page ?: (current.page + 1),
                        hasMore = (page.pagination?.pageCount ?: 1) > (page.pagination?.page ?: 1),
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loadingMore = false, error = readableError(error)) }
            }
        }
    }

    fun close() {
        _state.value = CommentUiState()
    }

    fun setReplyTo(comment: Comment?) {
        _state.update { it.copy(replyTo = comment) }
    }

    fun setAnonymous(value: Boolean) {
        _state.update { it.copy(anonymous = value) }
    }

    /**
     * 评论插图：上传后返回 Markdown `![图片](url)`，由输入框插入。
     * 对齐 UniApp detail.vue handleImageUpload。
     */
    suspend fun uploadCommentImage(uri: android.net.Uri): String {
        _state.update { it.copy(uploadingImage = true, error = null) }
        return try {
            val prepared = images.prepare(uri)
            val url = uploads.uploadImage(prepared.bytes, prepared.fileName, prepared.mimeType)
            _state.update { it.copy(uploadingImage = false) }
            "![图片]($url)"
        } catch (error: Exception) {
            _state.update { it.copy(uploadingImage = false, error = readableError(error)) }
            throw error
        }
    }

    /** 发表评论 / 回复。成功后清回复状态并把新评论插到列表顶部（服务端顺序以后刷新为准）。 */
    fun postComment(content: String) {
        val current = _state.value
        val articleId = current.articleId ?: return
        if (content.isBlank()) return
        if (current.posting) return
        if (session.tokenOrNull().isNullOrBlank()) {
            _state.update { it.copy(postError = "请先登录后再评论") }
            return
        }
        _state.update { it.copy(posting = true, postError = null) }
        viewModelScope.launch {
            try {
                repository.postComment(
                    articleId = articleId,
                    content = content.trim(),
                    parentId = current.replyTo?.id,
                    anonymous = current.anonymous,
                    idempotencyKey = UUID.randomUUID().toString(),
                )
                _state.update { it.copy(posting = false, replyTo = null) }
                // 服务端排序与匿名折叠复杂，直接重拉当前页最稳。
                open(articleId, force = true)
            } catch (error: Exception) {
                _state.update { it.copy(posting = false, postError = readableError(error)) }
            }
        }
    }

    /** 删除自己的评论；列表里就地移除。 */
    fun deleteComment(commentId: String) {
        if (_state.value.busyCommentId != null) return
        _state.update { it.copy(busyCommentId = commentId) }
        viewModelScope.launch {
            try {
                repository.deleteComment(commentId, UUID.randomUUID().toString())
                _state.update { state ->
                    state.copy(
                        busyCommentId = null,
                        comments = state.comments.filterNot { it.id == commentId },
                        niceComments = state.niceComments.filterNot { it.id == commentId },
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(busyCommentId = null, error = readableError(error)) }
            }
        }
    }

    /** 感谢评论（不可撤销，扣 15 积分）。乐观更新，失败回滚。 */
    fun thankComment(comment: Comment) {
        if (comment.thanked) return
        if (_state.value.busyCommentId != null) return
        _state.update { it.copy(busyCommentId = comment.id) }
        updateLocal(comment.id) { it.copy(thanked = true, thanksCount = it.thanksCount + 1) }
        viewModelScope.launch {
            try {
                repository.thankComment(comment.id, UUID.randomUUID().toString())
                _state.update { it.copy(busyCommentId = null) }
            } catch (error: Exception) {
                updateLocal(comment.id) { it.copy(thanked = false, thanksCount = it.thanksCount) }
                _state.update { it.copy(busyCommentId = null, error = readableError(error)) }
            }
        }
    }

    /** 评论点赞：已点则取消，未点则点赞。 */
    fun toggleVote(comment: Comment) {
        if (_state.value.busyCommentId != null) return
        _state.update { it.copy(busyCommentId = comment.id) }
        val turningOn = comment.voteState != 1
        updateLocal(comment.id) {
            it.copy(
                voteState = if (turningOn) 1 else 0,
                voteCount = it.voteCount + if (turningOn) 1 else -1,
            )
        }
        viewModelScope.launch {
            try {
                if (turningOn) {
                    repository.voteComment(comment.id, UUID.randomUUID().toString())
                } else {
                    repository.unvoteComment(comment.id, UUID.randomUUID().toString())
                }
                _state.update { it.copy(busyCommentId = null) }
            } catch (error: Exception) {
                updateLocal(comment.id) {
                    it.copy(
                        voteState = if (turningOn) 0 else 1,
                        voteCount = it.voteCount + if (turningOn) -1 else 1,
                    )
                }
                _state.update { it.copy(busyCommentId = null, error = readableError(error)) }
            }
        }
    }

    /** 评论表态：同值再点即取消。 */
    fun toggleReaction(comment: Comment, value: String) {
        if (_state.value.busyCommentId != null) return
        val current = comment.reactions
        val turningOn = current.currentUserReaction != value
        _state.update { it.copy(busyCommentId = comment.id) }
        updateLocal(comment.id) { it.copy(reactions = optimisticReaction(current, value, turningOn)) }
        viewModelScope.launch {
            try {
                // 取消没有专门接口：同值再提交一次即取消（文档口径）。
                repository.setCommentReaction(comment.id, value, UUID.randomUUID().toString())
                _state.update { it.copy(busyCommentId = null) }
            } catch (error: Exception) {
                updateLocal(comment.id) { it.copy(reactions = current) }
                _state.update { it.copy(busyCommentId = null, error = readableError(error)) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null, postError = null) }
    }

    private fun updateLocal(commentId: String, transform: (Comment) -> Comment) {
        _state.update { state ->
            state.copy(
                comments = state.comments.map { if (it.id == commentId) transform(it) else it },
                niceComments = state.niceComments.map { if (it.id == commentId) transform(it) else it },
            )
        }
    }
}

/** 表态乐观更新：把 value 加进 / 移出汇总，selected 与 currentUserReaction 同步。 */
internal fun optimisticReaction(current: ReactionState, value: String, turningOn: Boolean): ReactionState {
    if (!turningOn) {
        return ReactionState(
            currentUserReaction = "",
            summary = current.summary.mapNotNull { item ->
                if (item.value != value) return@mapNotNull item
                val count = (item.count - 1).coerceAtLeast(0)
                if (count == 0) null else item.copy(count = count, selected = false)
            },
            unavailable = current.unavailable,
        )
    }
    val existed = current.summary.any { it.value == value }
    val mapped = current.summary.mapNotNull { item ->
        when {
            item.value == value ->
                item.copy(count = item.count + if (item.selected) 0 else 1, selected = true)
            item.selected -> {
                val count = (item.count - 1).coerceAtLeast(0)
                if (count == 0) null else item.copy(count = count, selected = false)
            }
            else -> item.copy(selected = false)
        }
    }
    return ReactionState(
        currentUserReaction = value,
        summary = mapped + if (!existed) {
            listOf(ReactionItem(value = value, emoji = value, count = 1, selected = true))
        } else {
            emptyList()
        },
        unavailable = current.unavailable,
    )
}

// ═════════════════════════ P0-5 文章互动 ═════════════════════════

data class InteractionUiState(
    val articleId: String? = null,
    val vote: String = "",
    val thanked: Boolean = false,
    /** 是否已订阅该文章（跟帖更新）。 */
    val subscribed: Boolean = false,
    /** 是否已收藏。 */
    val collected: Boolean = false,
    val reactions: ReactionState = ReactionState(),
    /** 可用表情目录（点表情条时用）。 */
    val emojiOptions: List<ReactionItem> = emptyList(),
    val emojisLoaded: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

/**
 * 详情页互动条（点赞 / 感谢 / 表态）。
 *
 * 所有动作都是乐观更新 + 失败回滚；感谢不可撤销（扣 15 积分），UI 层做二次确认。
 */
class InteractionViewModel(private val repository: ArticleInteractRepository) : ViewModel() {
    private val _state = MutableStateFlow(InteractionUiState())
    val state: StateFlow<InteractionUiState> = _state.asStateFlow()

    fun bind(articleId: String, interactions: ArticleInteractions? = null) {
        if (_state.value.articleId == articleId && interactions == null) return
        val known = interactions
        _state.value = InteractionUiState(
            articleId = articleId,
            vote = known?.vote.orEmpty(),
            thanked = known?.thanked == true,
            subscribed = known?.subscribed == true,
            collected = known?.collected == true,
            reactions = known?.reactions ?: ReactionState(),
        )
        // 详情没带 interactions 时才单独问订阅 / 收藏，避免把刚读到的状态冲掉。
        if (known != null) return
        viewModelScope.launch {
            val subscribed = runCatching { repository.subscriptionState(articleId) }.getOrDefault(false)
            val collected = runCatching { repository.collectionState(articleId) }.getOrDefault(false)
            if (_state.value.articleId == articleId) {
                _state.update { it.copy(subscribed = subscribed, collected = collected) }
            }
        }
    }

    fun toggleSubscribe() {
        val articleId = _state.value.articleId ?: return
        if (_state.value.busy) return
        val turningOn = !_state.value.subscribed
        _state.update { it.copy(busy = true, subscribed = turningOn) }
        viewModelScope.launch {
            try {
                if (turningOn) repository.subscribeArticle(articleId)
                else repository.unsubscribeArticle(articleId)
                _state.update { it.copy(busy = false) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, subscribed = !turningOn, error = readableError(error))
                }
            }
        }
    }

    fun toggleCollect() {
        val articleId = _state.value.articleId ?: return
        if (_state.value.busy) return
        val turningOn = !_state.value.collected
        _state.update { it.copy(busy = true, collected = turningOn) }
        viewModelScope.launch {
            try {
                if (turningOn) repository.collectArticle(articleId)
                else repository.uncollectArticle(articleId)
                _state.update { it.copy(busy = false) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, collected = !turningOn, error = readableError(error))
                }
            }
        }
    }

    fun toggleVote() {
        val articleId = _state.value.articleId ?: return
        if (_state.value.busy) return
        val turningOn = _state.value.vote != "up"
        _state.update { it.copy(busy = true, vote = if (turningOn) "up" else "") }
        viewModelScope.launch {
            try {
                if (turningOn) repository.voteArticle(articleId, UUID.randomUUID().toString())
                else repository.unvoteArticle(articleId, UUID.randomUUID().toString())
                _state.update { it.copy(busy = false) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, vote = if (turningOn) "" else "up", error = readableError(error))
                }
            }
        }
    }

    /** 感谢作者：不可撤销，扣 15 积分；UI 先确认。 */
    fun thank() {
        val articleId = _state.value.articleId ?: return
        if (_state.value.busy || _state.value.thanked) return
        _state.update { it.copy(busy = true, thanked = true) }
        viewModelScope.launch {
            try {
                repository.thankArticle(articleId, UUID.randomUUID().toString())
                _state.update { it.copy(busy = false) }
            } catch (error: Exception) {
                _state.update { it.copy(busy = false, thanked = false, error = readableError(error)) }
            }
        }
    }

    /** 文章表态：同值再点即取消。 */
    fun toggleReaction(value: String) {
        val articleId = _state.value.articleId ?: return
        if (_state.value.busy) return
        val current = _state.value.reactions
        val turningOn = current.currentUserReaction != value
        _state.update { it.copy(busy = true, reactions = optimisticReaction(current, value, turningOn)) }
        viewModelScope.launch {
            try {
                repository.setArticleReaction(articleId, value, UUID.randomUUID().toString())
                _state.update { it.copy(busy = false) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, reactions = current, error = readableError(error))
                }
            }
        }
    }

    /** 拉一次表态表情目录；失败静默，UI 用内置兜底表情。 */
    fun loadEmojiOptions() {
        if (_state.value.emojisLoaded) return
        viewModelScope.launch {
            val options = runCatching { repository.loadReactionEmojis() }.getOrNull()
            _state.update {
                it.copy(emojiOptions = options.orEmpty(), emojisLoaded = true)
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}

// ═════════════════════════ P0-6 发帖 ═════════════════════════

enum class PostType(val value: Int, val label: String) {
    Normal(0, "普通"),
    Discussion(1, "讨论"),
    City(2, "同城"),
    Qna(5, "问答"),
    Long(6, "长篇"),
}

enum class PostStatement(val value: Int, val label: String) {
    None(0, "无声明"),
    Ai(1, "AI 生成"),
    Spoiler(2, "剧透"),
    Fiction(3, "虚构"),
}

data class ComposerUiState(
    /** 非空表示正在编辑已有文章。 */
    val editingArticleId: String? = null,
    val title: String = "",
    val content: String = "",
    val tags: String = "",
    val type: PostType = PostType.Normal,
    val statement: PostStatement = PostStatement.None,
    val anonymous: Boolean = false,
    val notifyFollowers: Boolean = false,
    val showInList: Boolean = true,
    val commentable: Boolean = true,
    /** 打赏：设置积分（>0 开启）和打赏正文。 */
    val rewardPoint: String = "",
    val rewardContent: String = "",
    /** 非空表示正在编辑服务端草稿；保存草稿走 PUT /me/drafts/{id}。 */
    val draftId: String? = null,
    val draftColumnId: String = "",
    val draftColumnTitle: String = "",
    val draftChapterNo: Int = 0,
    /** 发布时在文末加水印（对齐 UniApp addWatermark）；编辑旧帖不追加。 */
    val appendWatermark: Boolean = true,
    /** 编辑模式下的开关不可用项。 */
    val editing: Boolean = false,
    val submitting: Boolean = false,
    /** 正文插图上传中。 */
    val uploadingImage: Boolean = false,
    val publishedArticleId: String? = null,
    val error: String? = null,
) {
    val canSubmit: Boolean
        get() = title.isNotBlank() &&
            content.length >= 4 &&
            tagList.size <= 4 &&
            !submitting

    val tagList: List<String>
        get() = tags.split(',').map { it.trim() }.filter { it.isNotBlank() }
}

/**
 * 发帖 / 编辑（P0-6）。
 *
 * 草稿只保留「未编辑旧帖」的本地落盘（SharedPreferences，key=fishpix_composer_draft）：
 * 输入变化即写，冷启动可恢复；编辑旧帖不写草稿，避免覆盖原帖语义。
 */
class ArticleComposerViewModel(
    private val repository: ArticleComposerRepository,
    private val settings: SettingsStore,
    private val images: ImagePipeline,
    private val uploads: UploadRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(restoreDraft())
    val state: StateFlow<ComposerUiState> = _state.asStateFlow()

    /** startEdit / startDraft 刚塞好状态再打开发帖页时，跳过「打开即清空草稿」。 */
    private var intentionalOpen = false

    fun update(transform: (ComposerUiState) -> ComposerUiState) {
        val before = _state.value.appendWatermark
        _state.update(transform)
        val after = _state.value.appendWatermark
        if (before != after) settings.saveComposerWatermarkEnabled(after)
        saveDraft()
    }

    fun startEdit(detail: ArticleDetail) {
        intentionalOpen = true
        _state.value = ComposerUiState(
            editingArticleId = detail.summary.id,
            editing = true,
            title = detail.summary.title,
            content = detail.content,
            tags = detail.summary.tags,
            commentable = true,
            rewardPoint = detail.rewardPoint.takeIf { it > 0 }?.toString().orEmpty(),
            rewardContent = detail.rewardContent,
            appendWatermark = settings.loadComposerWatermarkEnabled(),
        )
    }

    /** 点服务端草稿：带正文和全部选项回到发帖页继续编辑。 */
    fun startDraft(detail: DraftDetail) {
        intentionalOpen = true
        _state.value = ComposerUiState(
            draftId = detail.id,
            draftColumnId = detail.columnId,
            draftColumnTitle = detail.columnTitle,
            draftChapterNo = detail.chapterNo,
            title = detail.title,
            content = detail.content,
            tags = detail.tags,
            type = PostType.entries.firstOrNull { it.value == detail.type } ?: PostType.Normal,
            statement = PostStatement.entries.firstOrNull { it.value == detail.statement }
                ?: PostStatement.None,
            anonymous = detail.anonymous,
            notifyFollowers = detail.notifyFollowers,
            showInList = detail.showInList,
            commentable = detail.commentable,
            rewardPoint = detail.rewardPoint.takeIf { it > 0 }?.toString().orEmpty(),
            rewardContent = detail.rewardContent,
            appendWatermark = settings.loadComposerWatermarkEnabled(),
        )
    }

    /** 发帖页打开时调用：普通新帖清空；从草稿/编辑进入则保留刚装好的状态。 */
    fun resetIfNeeded() {
        if (intentionalOpen) {
            intentionalOpen = false
        } else {
            reset()
        }
    }

    fun reset() {
        intentionalOpen = false
        _state.value = ComposerUiState(
            appendWatermark = settings.loadComposerWatermarkEnabled(),
        )
        settings.clearComposerDraft()
    }

    /**
     * 在正文光标处插入一段 Markdown（粗体 / 链接等）；[cursor] 越界时落到文末。
     * 对齐 UniApp `post.vue` 的 insertMarkdown。
     */
    fun insertMarkdown(prefix: String, suffix: String = "", cursor: Int = -1) {
        val current = _state.value.content
        val at = if (cursor in 0..current.length) cursor else current.length
        val next = current.substring(0, at) + prefix + suffix + current.substring(at)
        _state.update { it.copy(content = next, error = null) }
        saveDraft()
    }

    /**
     * 选图 → 压缩 → 上传 → 在光标处插入 `![图片](url)`。
     * 对齐 UniApp `handleUploadImage`。
     */
    fun uploadAndInsertImage(uri: android.net.Uri, cursor: Int = -1) {
        if (_state.value.uploadingImage) return
        _state.update { it.copy(uploadingImage = true, error = null) }
        viewModelScope.launch {
            try {
                val prepared = images.prepare(uri)
                val url = uploads.uploadImage(prepared.bytes, prepared.fileName, prepared.mimeType)
                val snippet = "![图片]($url)"
                val current = _state.value.content
                val at = if (cursor in 0..current.length) cursor else current.length
                val gapBefore = if (at > 0 && current[at - 1] != '\n') "\n" else ""
                val gapAfter = "\n"
                val next = current.substring(0, at) + gapBefore + snippet + gapAfter +
                    current.substring(at)
                _state.update {
                    it.copy(content = next, uploadingImage = false, error = null)
                }
                saveDraft()
            } catch (error: Exception) {
                _state.update {
                    it.copy(uploadingImage = false, error = readableError(error))
                }
            }
        }
    }

    fun submit() {
        val current = _state.value
        if (current.submitting) return
        // 按钮永远可点，校验失败就在页面里说清楚哪一条没过，而不是让按钮静默变灰。
        val reward = current.rewardPoint.trim().toIntOrNull()
        val rewardPoint = reward?.takeIf { it > 0 } ?: 0
        val problem = when {
            current.title.isBlank() -> "标题不能为空"
            current.content.trim().length < 4 -> "正文至少 4 个字"
            current.tagList.size > 4 -> "标签最多 4 个"
            current.rewardPoint.isNotBlank() && (reward == null || reward < 0) -> "打赏积分要填非负整数"
            rewardPoint > 0 && current.rewardContent.trim().length < 4 -> "打赏正文至少 4 个字"
            rewardPoint == 0 && current.rewardContent.isNotBlank() -> "填写打赏正文前先设置打赏积分"
            else -> null
        }
        if (problem != null) {
            _state.update { it.copy(error = problem) }
            return
        }
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                val articleId = if (current.editing) {
                    val id = current.editingArticleId ?: throw IllegalStateException("missing articleId")
                    repository.edit(
                        articleId = id,
                        title = current.title.trim(),
                        content = current.content,
                        tags = current.tagList.joinToString(","),
                        type = current.type.value,
                        commentable = current.commentable,
                        statement = current.statement.value,
                        idempotencyKey = UUID.randomUUID().toString(),
                        rewardPoint = rewardPoint,
                        rewardContent = current.rewardContent.trim(),
                    )
                    id
                } else {
                    // 新帖才追加发自水印（对齐 UniApp addWatermark）；编辑旧帖不重复塞。
                    val body = if (current.appendWatermark) {
                        appendComposerWatermark(current.content)
                    } else {
                        current.content
                    }
                    repository.post(
                        title = current.title.trim(),
                        content = body,
                        tags = current.tagList.joinToString(","),
                        type = current.type.value,
                        anonymous = current.anonymous,
                        notifyFollowers = current.notifyFollowers,
                        showInList = current.showInList,
                        commentable = current.commentable,
                        statement = current.statement.value,
                        goodPost = false,
                        idempotencyKey = UUID.randomUUID().toString(),
                        rewardPoint = rewardPoint,
                        rewardContent = current.rewardContent.trim(),
                    )
                }
                settings.clearComposerDraft()
                _state.update { it.copy(submitting = false, publishedArticleId = articleId) }
            } catch (error: Exception) {
                _state.update { it.copy(submitting = false, error = readableError(error)) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    /**
     * 显式「存草稿」（对齐 UniApp 本地草稿）。空标题且空正文时提示，不关页。
     * @return 是否写入成功
     */
    fun saveDraftNow(): Boolean {
        val s = _state.value
        if (s.editing) {
            _state.update { it.copy(error = "编辑已有文章时请直接保存修改") }
            return false
        }
        if (s.title.isBlank() && s.content.isBlank()) {
            _state.update { it.copy(error = "标题和内容都为空，无需保存") }
            return false
        }
        val draftId = s.draftId
        if (draftId != null) {
            // 服务端草稿：PUT 完整替换，保留列、选项和打赏设置。
            val reward = s.rewardPoint.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
            viewModelScope.launch {
                try {
                    repository.updateDraft(
                        draftId = draftId,
                        title = s.title.trim(),
                        content = s.content,
                        tags = s.tagList.joinToString(","),
                        type = s.type.value,
                        columnId = s.draftColumnId,
                        columnTitle = s.draftColumnTitle,
                        chapterNo = s.draftChapterNo,
                        rewardContent = if (reward > 0) s.rewardContent.trim() else "",
                        rewardPoint = reward,
                        commentable = s.commentable,
                        anonymous = s.anonymous,
                        notifyFollowers = s.notifyFollowers,
                        showInList = s.showInList,
                        statement = s.statement.value,
                        idempotencyKey = UUID.randomUUID().toString(),
                    )
                    _state.update { it.copy(error = null) }
                } catch (error: Exception) {
                    _state.update { it.copy(error = readableError(error)) }
                }
            }
            return true
        }
        settings.saveComposerDraft(s.title, s.content, s.tags)
        _state.update { it.copy(error = null) }
        return true
    }

    private fun saveDraft() {
        val s = _state.value
        if (s.editing) return
        if (s.title.isBlank() && s.content.isBlank()) return
        settings.saveComposerDraft(s.title, s.content, s.tags)
    }

    private fun restoreDraft(): ComposerUiState {
        val watermark = settings.loadComposerWatermarkEnabled()
        val draft = settings.loadComposerDraft()
            ?: return ComposerUiState(appendWatermark = watermark)
        return ComposerUiState(
            title = draft.first,
            content = draft.second,
            tags = draft.third,
            appendWatermark = watermark,
        )
    }
}

/**
 * 对齐 UniApp `post.vue` addWatermark 句式；下载链接用本项目 GitHub Releases，
 * 禁止照搬摸鱼派 APP 推广帖 `fishpi.cn/article/1745833503658`。
 */
internal fun appendComposerWatermark(content: String): String {
    val trimmed = content.trimEnd()
    if (trimmed.contains("本文发自") && trimmed.contains("FishPiX")) return trimmed
    val version = com.fishpix.app.BuildConfig.VERSION_NAME
    val block = buildString {
        append("\n\n---\n")
        append(" >本文发自 [FishPiX APP v")
        append(version)
        append("](https://github.com/woshiliuxu/fishpix/releases)，欢迎下载体验")
    }
    return trimmed + block
}

// ═════════════════════════ P0-7 关注 ═════════════════════════

data class FollowUiState(
    /** 每个用户 ID 的关注状态；进入个人页时拉一次。 */
    val followingByUserId: Map<String, Boolean> = emptyMap(),
    val busyUserId: String? = null,
    val error: String? = null,
)

class FollowViewModel(private val repository: FollowRepository) : ViewModel() {
    private val _state = MutableStateFlow(FollowUiState())
    val state: StateFlow<FollowUiState> = _state.asStateFlow()

    /** 打开个人页时查询一次关注状态；失败保持「未关注」默认值。 */
    fun queryState(userId: String) {
        if (userId.isBlank() || _state.value.followingByUserId.containsKey(userId)) return
        viewModelScope.launch {
            val following = runCatching { repository.followState(userId) }.getOrDefault(false)
            _state.update { it.copy(followingByUserId = it.followingByUserId + (userId to following)) }
        }
    }

    /** 关注 / 取关。乐观更新 + 失败回滚；取关由 UI 做确认。 */
    fun toggle(userId: String) {
        if (userId.isBlank()) return
        if (_state.value.busyUserId != null) return
        val turningOn = _state.value.followingByUserId[userId] != true
        _state.update {
            it.copy(
                busyUserId = userId,
                followingByUserId = it.followingByUserId + (userId to turningOn),
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                if (turningOn) repository.follow(userId, UUID.randomUUID().toString())
                else repository.unfollow(userId, UUID.randomUUID().toString())
                _state.update { it.copy(busyUserId = null) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        busyUserId = null,
                        followingByUserId = it.followingByUserId + (userId to !turningOn),
                        error = readableError(error),
                    )
                }
            }
        }
    }
}

// ═════════════════════════ P0-8 私信 ═════════════════════════

data class ConversationUiState(
    val conversations: List<Conversation> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    /** 未登录时私信页必须挡登录，不能继续展示上一次会话。 */
    val requiresLogin: Boolean = true,
    /** 当前打开的会话。 */
    val activePeerId: String? = null,
    val activePeerName: String = "",
    val activePeerUserName: String = "",
    val activePeerAvatarUrl: String = "",
    /** 自己的头像，气泡左侧/右侧用。 */
    val myAvatarUrl: String = "",
    val messages: List<PrivateMessage> = emptyList(),
    val loadingMessages: Boolean = false,
    val sending: Boolean = false,
    val pendingIdempotencyKey: String? = null,
    val pendingContent: String = "",
    val unreadCount: Int = 0,
    /** 转账 sheet 状态。 */
    val transferVisible: Boolean = false,
    val transferring: Boolean = false,
    /** 图片上传中（私信发图）。 */
    val uploadingImage: Boolean = false,
) {
    val hasMoreOlder: Boolean get() = messages.isNotEmpty()
}

class ConversationViewModel(
    private val repository: ConversationRepository,
    private val hub: RealtimeHub,
    private val images: ImagePipeline,
    private val uploads: UploadRepository,
    private val session: SessionManager,
) : ViewModel() {
    // 与聊天室同坑：首帧按真实登录态，避免退出后还闪一下旧会话。
    private val _state = MutableStateFlow(
        ConversationUiState(requiresLogin = session.tokenOrNull().isNullOrBlank()),
    )
    val state: StateFlow<ConversationUiState> = _state.asStateFlow()

    private var observing = false

    /** 当前会话的 chat-channel。离开会话就拆掉，不要挂着轮询。 */
    private val peerSocket = PrivateChatSocket(::onPeerFrame)

    fun start(session: SessionManager) {
        if (observing) return
        observing = true
        var boundUser = session.userName.value
        viewModelScope.launch {
            session.token.collect { token ->
                if (token.isNullOrBlank()) {
                    boundUser = ""
                    peerSocket.stop()
                    _state.value = ConversationUiState(requiresLogin = true)
                } else {
                    boundUser = session.userName.value
                    _state.update { it.copy(requiresLogin = false) }
                    refreshUnread()
                }
            }
        }
        viewModelScope.launch {
            session.userName.collect { user ->
                if (user.isBlank() || session.tokenOrNull().isNullOrBlank()) return@collect
                if (user.equals(boundUser, ignoreCase = true)) return@collect
                boundUser = user
                peerSocket.stop()
                _state.update {
                    it.copy(
                        conversations = emptyList(),
                        activePeerId = null,
                        activePeerName = "",
                        activePeerUserName = "",
                        activePeerAvatarUrl = "",
                        messages = emptyList(),
                    )
                }
                refreshUnread()
                refreshConversations()
            }
        }
        // 账号级频道只推「变了」，用来刷新列表和正在看的会话。发送不走这里。
        viewModelScope.launch {
            hub.signals.collect { signal ->
                if (signal.channel == RealtimeChannel.Messages &&
                    (signal.connected || signal.type == "messages.changed")
                ) {
                    refreshUnread()
                    refreshConversations(silent = _state.value.conversations.isNotEmpty())
                    reloadOpenThread()
                }
            }
        }
    }

    override fun onCleared() {
        peerSocket.stop()
        super.onCleared()
    }

    /** 详情页右上角刷新：重拉当前会话消息。 */
    fun refreshOpenThread() = reloadOpenThread()

    fun refreshUnread() {
        if (_state.value.requiresLogin) return
        viewModelScope.launch {
            val count = runCatching { repository.loadUnreadCount() }.getOrDefault(_state.value.unreadCount)
            // 退出登录后，在途请求不能把旧未读写回去。
            if (_state.value.requiresLogin) return@launch
            _state.update { it.copy(unreadCount = count) }
        }
    }

    fun refreshConversations(silent: Boolean = false, notify: Boolean = false) {
        if (_state.value.requiresLogin) return
        if (!silent && _state.value.loading) return
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_CONVERSATIONS)) return
        if (!silent) _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            if (_state.value.conversations.isEmpty()) {
                runCatching { repository.loadConversations(cacheOnly = true) }
                    .getOrNull()
                    ?.first
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { cached ->
                        if (_state.value.requiresLogin) {
                            if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_CONVERSATIONS)
                            return@launch
                        }
                        _state.update {
                            it.copy(loading = false, conversations = cached, error = null)
                        }
                    }
            }
            try {
                val (items, _) = repository.loadConversations()
                if (_state.value.requiresLogin) {
                    if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_CONVERSATIONS)
                    return@launch
                }
                _state.update { it.copy(loading = false, conversations = items, error = null) }
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_CONVERSATIONS, true)
            } catch (error: Exception) {
                if (_state.value.requiresLogin) {
                    if (notify) RefreshFeedback.cancel(RefreshFeedback.KEY_CONVERSATIONS)
                    return@launch
                }
                _state.update {
                    it.copy(
                        loading = false,
                        error = if (it.conversations.isNotEmpty()) null else readableError(error),
                    )
                }
                if (notify) {
                    RefreshFeedback.finish(
                        RefreshFeedback.KEY_CONVERSATIONS,
                        false,
                        readableError(error),
                    )
                }
            }
        }
    }

    /** 正在看的会话收到 messages.changed 时重拉，不先清空，避免闪一下空白。 */
    private fun reloadOpenThread() {
        val peerId = _state.value.activePeerId ?: return
        viewModelScope.launch {
            val page = runCatching { repository.loadMessages(peerId) }.getOrNull()
            if (_state.value.activePeerId != peerId || _state.value.requiresLogin) return@launch
            if (page != null) {
                val server = page.messages
                val known = server.map { it.content }.toSet()
                val pending = _state.value.messages.filter { message ->
                    message.id.startsWith("local-") && message.content !in known
                }
                _state.update {
                    it.copy(
                        messages = (server + pending).sortedBy { message -> message.sentAt },
                        loadingMessages = false,
                    )
                }
            }
            markPeerRead(peerId)
        }
    }

    private fun bindPeerSocket(userName: String) {
        val key = session.apiKeyOrNull().orEmpty()
        if (userName.isBlank()) return
        if (key.isBlank()) {
            _state.update {
                it.copy(error = "私聊密钥还没有，请退出后重新登录一次")
            }
            return
        }
        peerSocket.start(viewModelScope, key, userName)
    }

    /** chat-channel 推来的一帧。自己发出去的回声丢掉，对方的马上插进列表。 */
    private fun onPeerFrame(raw: String) {
        val peerId = _state.value.activePeerId ?: return
        val json = runCatching { JSONObject(raw) }.getOrNull()
        val content = json?.optString("content").orEmpty().ifBlank {
            if (json == null) raw.trim() else ""
        }
        if (content.isBlank()) return
        val sender = json?.optString("senderUserName").orEmpty()
        val mine = session.userName.value
        if (sender.isNotBlank() && sender.equals(mine, ignoreCase = true)) return
        val id = json?.optString("oId").orEmpty().ifBlank { "ws-${content.hashCode()}-${raw.length}" }
        if (_state.value.messages.any { it.id == id }) return
        val message = PrivateMessage(
            id = id,
            fromMe = false,
            content = content,
            sentAt = System.currentTimeMillis(),
            peerId = peerId,
        )
        _state.update { it.copy(messages = (it.messages + message).sortedBy { item -> item.sentAt }) }
        // 正在看这个会话：立刻标已读，返回列表时红点不该还在。
        viewModelScope.launch { markPeerRead(peerId) }
    }

    private suspend fun deliverOnSocket(text: String): Boolean {
        val userName = _state.value.activePeerUserName
        if (!peerSocket.isOpen) {
            val key = session.apiKeyOrNull().orEmpty()
            if (key.isBlank()) {
                _state.update { it.copy(error = "私聊密钥还没有，请退出后重新登录一次") }
                return false
            }
            if (userName.isNotBlank()) bindPeerSocket(userName)
        }
        val ok = peerSocket.sendWhenReady(text)
        if (!ok) {
            _state.update { it.copy(error = "私聊连接失败，正在重试，稍后再发") }
        }
        return ok
    }

    private fun appendLocal(peerId: String, text: String) {
        val now = System.currentTimeMillis()
        val local = PrivateMessage(
            id = "local-$now",
            fromMe = true,
            content = text,
            sentAt = now,
            peerId = peerId,
        )
        _state.update {
            it.copy(
                sending = false,
                uploadingImage = false,
                error = null,
                pendingContent = "",
                pendingIdempotencyKey = null,
                messages = it.messages + local,
            )
        }
    }

    /** 横幅点进来：按对方 id 打开会话。 */
    fun openIncoming(peerId: String, peerName: String) {
        if (peerId.isBlank() || _state.value.requiresLogin) return
        val existing = _state.value.conversations.firstOrNull { it.peerId == peerId }
        openConversation(
            existing ?: Conversation(
                peerId = peerId,
                peerName = peerName,
                peerUserName = peerName,
            ),
        )
    }

    /** 打开会话：拉历史 + 自动标记已读。 */
    fun openConversation(peer: Conversation) {
        if (_state.value.requiresLogin) return
        _state.update {
            it.copy(
                activePeerId = peer.peerId,
                activePeerName = peer.peerName.ifBlank { peer.peerUserName },
                activePeerUserName = peer.peerUserName,
                activePeerAvatarUrl = peer.peerAvatarUrl,
                loadingMessages = true,
                messages = emptyList(),
                error = null,
            )
        }
        bindPeerSocket(peer.peerUserName)
        viewModelScope.launch {
            val peerId = peer.peerId
            runCatching { repository.loadMessages(peerId, cacheOnly = true) }
                .getOrNull()
                ?.messages
                ?.takeIf { it.isNotEmpty() }
                ?.let { cached ->
                    if (_state.value.activePeerId != peerId) return@launch
                    _state.update {
                        it.copy(
                            loadingMessages = false,
                            messages = cached.sortedBy { m -> m.sentAt },
                            error = null,
                        )
                    }
                }
            try {
                val page = repository.loadMessages(peerId)
                if (_state.value.activePeerId != peerId) return@launch
                val messages = page.messages.sortedBy { it.sentAt }
                _state.update { it.copy(loadingMessages = false, messages = messages, error = null) }
                markPeerRead(peerId)
            } catch (error: Exception) {
                if (_state.value.activePeerId != peerId) return@launch
                // 从没聊过时服务端 404「资源不存在」——当空会话，别吓人。
                if (isMissingConversation(error)) {
                    _state.update { it.copy(loadingMessages = false, messages = emptyList(), error = null) }
                } else {
                    _state.update {
                        it.copy(
                            loadingMessages = false,
                            error = if (it.messages.isNotEmpty()) null else readableError(error),
                        )
                    }
                }
            }
        }
    }

    /** 从个人页发起私信：有会话就打开，没有就按用户名建一条空会话。 */
    fun openByUserName(userName: String, displayName: String = "", avatarUrl: String = "", userId: String = "") {
        if (userName.isBlank() || _state.value.requiresLogin) return
        val existing = _state.value.conversations.firstOrNull {
            it.peerUserName.equals(userName, ignoreCase = true) ||
                (userId.isNotBlank() && it.peerId == userId)
        }
        if (existing != null) {
            openConversation(existing)
            return
        }
        openConversation(
            Conversation(
                peerId = userId.ifBlank { userName },
                peerUserName = userName,
                peerName = displayName.ifBlank { userName },
                peerAvatarUrl = avatarUrl,
            ),
        )
    }

    fun closeConversation() {
        val peerId = _state.value.activePeerId
        peerSocket.stop()
        _state.update { it.copy(activePeerId = null, messages = emptyList(), pendingIdempotencyKey = null) }
        if (peerId != null) {
            viewModelScope.launch {
                markPeerRead(peerId)
                refreshConversations(silent = true)
            }
        } else {
            refreshConversations()
        }
    }

    /** 会话里看过的消息立刻清未读，列表红点不该还挂着。 */
    private suspend fun markPeerRead(peerId: String) {
        runCatching { repository.markRead(peerId, UUID.randomUUID().toString()) }
        _state.update { state ->
            state.copy(
                conversations = state.conversations.map { row ->
                    if (row.peerId == peerId) row.copy(unreadCount = 0) else row
                },
            )
        }
        refreshUnread()
    }

    private fun isMissingConversation(error: Exception): Boolean {
        if (error !is ApiException) return false
        return error.httpCode == 404 ||
            error.apiCode.contains("not_found", ignoreCase = true) ||
            error.message.orEmpty().contains("不存在") ||
            error.message.orEmpty().contains("不可访问")
    }

    fun send(content: String) {
        val peerId = _state.value.activePeerId ?: return
        val text = content.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.update { it.copy(sending = true, error = null, pendingContent = text) }
        viewModelScope.launch {
            if (!deliverOnSocket(text)) {
                _state.update { it.copy(sending = false) }
                return@launch
            }
            appendLocal(peerId, text)
        }
    }

    fun retrySend() {
        val content = _state.value.pendingContent
        if (content.isBlank()) return
        val peerId = _state.value.activePeerId ?: return
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            if (!deliverOnSocket(content)) {
                _state.update { it.copy(sending = false) }
                return@launch
            }
            appendLocal(peerId, content)
        }
    }

    fun setMyAvatarUrl(url: String) {
        if (url.isBlank()) return
        _state.update { it.copy(myAvatarUrl = url) }
    }

    fun setTransferVisible(visible: Boolean) {
        _state.update { it.copy(transferVisible = visible) }
    }

    /** 选图后立刻压缩上传并以 Markdown 图片发出（对齐聊天室发图）。 */
    fun sendImages(uris: List<android.net.Uri>) {
        val peerId = _state.value.activePeerId ?: return
        if (uris.isEmpty() || _state.value.uploadingImage || _state.value.sending) return
        _state.update { it.copy(uploadingImage = true, error = null) }
        viewModelScope.launch {
            try {
                val parts = uris.take(9).mapNotNull { uri ->
                    val prepared = images.prepare(uri)
                    val url = uploads.uploadImage(prepared.bytes, prepared.fileName, prepared.mimeType)
                    "![]($url)"
                }
                if (parts.isEmpty()) {
                    _state.update { it.copy(uploadingImage = false, error = "图片处理失败") }
                    return@launch
                }
                val content = parts.joinToString("\n")
                if (!deliverOnSocket(content)) {
                    _state.update {
                        it.copy(uploadingImage = false, sending = false, pendingContent = content)
                    }
                    return@launch
                }
                appendLocal(peerId, content)
            } catch (error: Exception) {
                _state.update { it.copy(uploadingImage = false, error = readableError(error)) }
            }
        }
    }

    /** 积分转账。amount 是含手续费的总额，UI 校验 ≥ 2。 */
    fun transfer(userName: String, amount: Int, memo: String) {
        if (amount < 2) {
            _state.update { it.copy(error = "转账总额至少 2 积分（含手续费）") }
            return
        }
        if (_state.value.transferring) return
        _state.update { it.copy(transferring = true, error = null) }
        viewModelScope.launch {
            try {
                repository.transfer(userName, amount, memo, UUID.randomUUID().toString())
                _state.update { it.copy(transferring = false, transferVisible = false) }
            } catch (error: Exception) {
                _state.update { it.copy(transferring = false, error = readableError(error)) }
            }
        }
    }
}

// ═════════════════════════ P0-9 清风明月 ═════════════════════════

data class BreezemoonUiState(
    val items: List<Breezemoon> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** 发布弹层。 */
    val composerVisible: Boolean = false,
    val posting: Boolean = false,
)

class BreezemoonViewModel(private val repository: BreezemoonRepository) : ViewModel() {
    private val _state = MutableStateFlow(BreezemoonUiState())
    val state: StateFlow<BreezemoonUiState> = _state.asStateFlow()

    fun load(force: Boolean = false, notify: Boolean = false) {
        if (_state.value.loading) return
        if (_state.value.items.isNotEmpty() && !force) return
        if (notify && !RefreshFeedback.begin(RefreshFeedback.KEY_BREEZEMOON)) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            if (_state.value.items.isEmpty()) {
                runCatching { repository.load(cacheOnly = true) }
                    .getOrNull()
                    ?.takeIf { it.items.isNotEmpty() }
                    ?.let { cached ->
                        _state.update {
                            it.copy(
                                loading = false,
                                items = cached.items,
                                page = cached.pagination?.page ?: 1,
                                hasMore = (cached.pagination?.pageCount ?: 1) >
                                    (cached.pagination?.page ?: 1),
                            )
                        }
                    }
            }
            try {
                val page = repository.load()
                _state.update {
                    it.copy(
                        loading = false,
                        items = page.items,
                        page = page.pagination?.page ?: 1,
                        hasMore = (page.pagination?.pageCount ?: 1) > (page.pagination?.page ?: 1),
                        error = null,
                    )
                }
                if (notify) RefreshFeedback.finish(RefreshFeedback.KEY_BREEZEMOON, true)
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = if (it.items.isNotEmpty()) null else readableError(error),
                    )
                }
                if (notify) {
                    RefreshFeedback.finish(
                        RefreshFeedback.KEY_BREEZEMOON,
                        false,
                        readableError(error),
                    )
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            try {
                val page = repository.load(page = current.page + 1)
                _state.update {
                    val known = it.items.mapTo(HashSet()) { b -> b.id }
                    it.copy(
                        loadingMore = false,
                        items = it.items + page.items.filter { b -> b.id !in known },
                        page = page.pagination?.page ?: (current.page + 1),
                        hasMore = (page.pagination?.pageCount ?: 1) > (page.pagination?.page ?: 1),
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(loadingMore = false, error = readableError(error)) }
            }
        }
    }

    fun setComposerVisible(visible: Boolean) {
        _state.update { it.copy(composerVisible = visible, error = null) }
    }

    fun post(content: String) {
        val text = content.trim()
        if (text.isEmpty() || text.length > BreezemoonMaxLength) return
        if (_state.value.posting) return
        _state.update { it.copy(posting = true, error = null) }
        viewModelScope.launch {
            try {
                repository.post(text, UUID.randomUUID().toString())
                _state.update { it.copy(posting = false, composerVisible = false) }
                load(force = true)
            } catch (error: Exception) {
                _state.update { it.copy(posting = false, error = readableError(error)) }
            }
        }
    }
}

// ═════════════════════════ P0-10 注册 ═════════════════════════

data class RegisterUiState(
    val step: Int = 1,
    val userName: String = "",
    val phone: String = "",
    val invitecode: String = "",
    val referral: String = "",
    val code: String = "",
    val password: String = "",
    val options: RegistrationOptions? = null,
    /** 短信倒计时剩余秒数；>0 表示正在倒计时。 */
    val countdown: Int = 0,
    val requesting: Boolean = false,
    val completing: Boolean = false,
    val error: String? = null,
)

class RegisterViewModel(
    private val api: FishpiApi,
    private val repository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    /** 打开注册页：拉一次注册选项（邀请码是否必填）。失败不阻塞，默认邀请码可空。 */
    fun loadOptions() {
        viewModelScope.launch {
            val options = runCatching { api.getRegistrationOptions(_state.value.referral) }.getOrNull()
            _state.update { it.copy(options = options) }
        }
    }

    fun update(transform: (RegisterUiState) -> RegisterUiState) {
        _state.update(transform)
    }

    /** 第一步：用户名 + 手机号 + 邀请码 → 申请短信。 */
    fun requestSms() {
        val s = _state.value
        if (s.requesting || s.countdown > 0) return
        if (s.userName.isBlank() || s.phone.isBlank()) {
            _state.update { it.copy(error = "请填写用户名和手机号") }
            return
        }
        if (!s.phone.matches(Regex("^1\\d{10}$"))) {
            _state.update { it.copy(error = "手机号格式不对，应为 11 位数字") }
            return
        }
        val inviteRequired = s.options?.invitationRequired ?: false
        if (inviteRequired && s.invitecode.isBlank()) {
            _state.update { it.copy(error = "当前注册需要邀请码") }
            return
        }
        _state.update { it.copy(requesting = true, error = null) }
        viewModelScope.launch {
            try {
                api.requestRegistration(
                    userName = s.userName.trim(),
                    phone = s.phone.trim(),
                    invitecode = s.invitecode.trim(),
                    referral = s.referral.trim(),
                    captcha = "",
                )
                startCountdown()
                _state.update { it.copy(requesting = false, step = 2, error = null) }
            } catch (error: Exception) {
                _state.update { it.copy(requesting = false, error = readableError(error)) }
            }
        }
    }

    /** 第二步：验证码 + 密码 → 完成注册。成功后 UI 引导回登录页。 */
    fun complete() {
        val s = _state.value
        if (s.completing) return
        if (s.code.isBlank() || s.password.isBlank()) {
            _state.update { it.copy(error = "请填写验证码和密码") }
            return
        }
        if (s.code.length != 6) {
            _state.update { it.copy(error = "验证码是 6 位数字") }
            return
        }
        _state.update { it.copy(completing = true, error = null) }
        viewModelScope.launch {
            try {
                api.completeRegistration(
                    phone = s.phone.trim(),
                    code = s.code.trim(),
                    password = s.password,
                    referral = s.referral.trim(),
                )
                _state.update { it.copy(completing = false, step = 3, error = null) }
            } catch (error: Exception) {
                _state.update { it.copy(completing = false, error = readableError(error)) }
            }
        }
    }

    private fun startCountdown() {
        viewModelScope.launch {
            for (left in 60 downTo 1) {
                _state.update { it.copy(countdown = left) }
                kotlinx.coroutines.delay(1000)
            }
        }
    }
}

// ═════════════════════════ P0-11 检查更新 ═════════════════════════

data class UpdateUiState(
    val checking: Boolean = false,
    val update: UpdateInfo? = null,
    /** 手动检查过但已是最新版：提示一句。 */
    val upToDate: Boolean = false,
    val error: String? = null,
    val downloading: Boolean = false,
    /** 0..100；仅 downloading 时有意义。 */
    val downloadProgress: Int = 0,
    /** 下载完成的本地路径；UI 拿去调安装。 */
    val localApkPath: String? = null,
    /** 下载失败：展示「去 GitHub」回落。 */
    val downloadFailed: Boolean = false,
    /** 已下载但缺「安装未知应用」权限。 */
    val needInstallPermission: Boolean = false,
    /**
     * 更新说明卡片是否盖在界面上。
     * 点「立即下载」后收起，进度走状态栏；失败 / 缺安装权限时再弹出。
     */
    val promptVisible: Boolean = false,
    /** 一次性轻提示（如下载已转到后台 / 请点状态栏安装）。 */
    val snackMessage: String? = null,
)

class UpdateViewModel(private val checker: UpdateChecker) : ViewModel() {
    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    val skippedVersion: String get() = checker.skippedVersion()

    init {
        // 前台下载服务把进度钉在状态栏；这里只接「失败 / 缺权限」好重新弹说明卡。
        viewModelScope.launch {
            UpdateDownloadBus.events.collect { event ->
                when (event) {
                    is UpdateDownloadEvent.Progress ->
                        _state.update {
                            it.copy(downloading = true, downloadProgress = event.percent)
                        }
                    is UpdateDownloadEvent.Ready ->
                        _state.update {
                            it.copy(
                                downloading = false,
                                downloadProgress = 100,
                                localApkPath = event.path,
                                downloadFailed = false,
                                needInstallPermission = false,
                                promptVisible = false,
                                snackMessage = "安装包已下载完成，请点状态栏通知安装",
                            )
                        }
                    is UpdateDownloadEvent.Failed ->
                        _state.update {
                            it.copy(
                                downloading = false,
                                downloadFailed = true,
                                promptVisible = true,
                                error = event.message,
                                snackMessage = null,
                            )
                        }
                    is UpdateDownloadEvent.NeedInstallPermission ->
                        _state.update {
                            it.copy(
                                downloading = false,
                                localApkPath = event.path,
                                needInstallPermission = true,
                                promptVisible = true,
                                snackMessage = null,
                            )
                        }
                }
            }
        }
    }

    /** 每次冷启动都检查；静默失败。有新版本就弹卡，点「继续摸鱼」只关本次。 */
    fun checkOnStartup(currentVersion: String) {
        viewModelScope.launch {
            val info = checker.checkLatest(GitHubRepo)
            checker.markChecked()
            if (info != null && isNewerVersion(info.versionName, currentVersion)) {
                _state.update {
                    it.copy(
                        update = info,
                        downloadFailed = false,
                        localApkPath = null,
                        needInstallPermission = false,
                        promptVisible = true,
                    )
                }
            }
        }
    }

    /** 关于页手动检查：显示明确结果。 */
    fun checkManually(currentVersion: String) {
        if (_state.value.checking) return
        _state.update {
            it.copy(
                checking = true,
                error = null,
                upToDate = false,
                downloadFailed = false,
                localApkPath = null,
            )
        }
        viewModelScope.launch {
            val info = checker.checkLatest(GitHubRepo)
            _state.update {
                when {
                    info == null -> it.copy(checking = false, error = "检查失败，请确认网络后重试")
                    isNewerVersion(info.versionName, currentVersion) ->
                        it.copy(
                            checking = false,
                            update = info,
                            promptVisible = true,
                            downloadFailed = false,
                            needInstallPermission = false,
                        )
                    else -> it.copy(checking = false, upToDate = true)
                }
            }
        }
    }

    /**
     * 点「立即下载」：收起说明卡，交给前台服务后台拉包。
     * 进度 / 完成都在状态栏；点通知再安装。没有直链或下载失败再弹卡。
     */
    fun downloadUpdate() {
        val info = _state.value.update ?: return
        if (_state.value.downloading) return
        val url = info.apkUrl
        if (url.isNullOrBlank()) {
            _state.update {
                it.copy(
                    downloadFailed = true,
                    promptVisible = true,
                    error = "没有直接下载地址，请到发布页获取",
                )
            }
            return
        }
        _state.update {
            it.copy(
                downloading = true,
                downloadProgress = 0,
                downloadFailed = false,
                error = null,
                localApkPath = null,
                needInstallPermission = false,
                promptVisible = false,
                snackMessage = "已在后台下载，完成后请点状态栏安装",
            )
        }
        checker.startBackgroundDownload(url, info.versionName)
    }

    /** 说明卡「继续安装」：缺权限引导后仍可从应用内再试一次。 */
    fun installDownloaded(): Boolean {
        val path = _state.value.localApkPath ?: checker.cachedApkPath()?.absolutePath ?: return false
        val file = java.io.File(path)
        if (!file.isFile) {
            _state.update {
                it.copy(
                    downloadFailed = true,
                    promptVisible = true,
                    error = "安装包丢失，请重试或去发布页",
                )
            }
            return false
        }
        if (checker.installApk(file)) {
            _state.update { it.copy(promptVisible = false, snackMessage = null) }
            return true
        }
        _state.update {
            it.copy(needInstallPermission = true, promptVisible = true, snackMessage = null)
        }
        return false
    }

    fun openInstallPermissionSettings() = checker.openUnknownSourcesSettings()

    fun consumeSnackMessage() {
        _state.update { it.copy(snackMessage = null) }
    }

    fun dismiss() {
        // 只关卡片：后台下载不受影响；没在下载则清掉本次更新提示。
        _state.update { state ->
            if (state.downloading || !state.localApkPath.isNullOrBlank()) {
                state.copy(promptVisible = false)
            } else {
                UpdateUiState(upToDate = state.upToDate)
            }
        }
    }

    private companion object {
        /** GitHub Releases：`owner/repo`，须公开仓库（无 token 拉 latest）。 */
        const val GitHubRepo = "woshiliuxu/fishpix"
    }
}

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AuthViewModel::class.java) ->
            AuthViewModel(container.authRepository, container.session) as T
        modelClass.isAssignableFrom(ArticleViewModel::class.java) ->
            ArticleViewModel(container.articleRepository) as T
        modelClass.isAssignableFrom(ChatViewModel::class.java) ->
            ChatViewModel(
                container.chatRepository,
                container.realtimeClient,
                container.imagePipeline,
                container.uploadRepository,
                container.settings,
                container.session,
            ) as T
        modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
            ProfileViewModel(
                container.profileRepository,
                container.userRepository,
                container.session,
            ) as T
        modelClass.isAssignableFrom(NotificationViewModel::class.java) ->
            NotificationViewModel(container.notificationRepository, container.realtimeHub, container.session) as T
        modelClass.isAssignableFrom(EmojiViewModel::class.java) ->
            EmojiViewModel(
                container.emojiRepository,
                container.imagePipeline,
                container.uploadRepository,
                container.emojiCache,
            ) as T
        modelClass.isAssignableFrom(UserProfileViewModel::class.java) ->
            UserProfileViewModel(container.userRepository) as T
        modelClass.isAssignableFrom(MyContentViewModel::class.java) ->
            MyContentViewModel(container.myContentRepository) as T
        modelClass.isAssignableFrom(ShellViewModel::class.java) ->
            ShellViewModel(container.settings) as T
        modelClass.isAssignableFrom(AlertViewModel::class.java) ->
            AlertViewModel(
                container.realtimeHub,
                container.notificationRepository,
                container.conversationRepository,
                container.alertCenter,
            ) as T
        modelClass.isAssignableFrom(CommentViewModel::class.java) ->
            CommentViewModel(
                container.articleInteractRepository,
                container.session,
                container.imagePipeline,
                container.uploadRepository,
            ) as T
        modelClass.isAssignableFrom(InteractionViewModel::class.java) ->
            InteractionViewModel(container.articleInteractRepository) as T
        modelClass.isAssignableFrom(ArticleComposerViewModel::class.java) ->
            ArticleComposerViewModel(
                container.articleComposerRepository,
                container.settings,
                container.imagePipeline,
                container.uploadRepository,
            ) as T
        modelClass.isAssignableFrom(FollowViewModel::class.java) ->
            FollowViewModel(container.followRepository) as T
        modelClass.isAssignableFrom(ConversationViewModel::class.java) ->
            ConversationViewModel(
                container.conversationRepository,
                container.realtimeHub,
                container.imagePipeline,
                container.uploadRepository,
                container.session,
            ) as T
        modelClass.isAssignableFrom(BreezemoonViewModel::class.java) ->
            BreezemoonViewModel(container.breezemoonRepository) as T
        modelClass.isAssignableFrom(RegisterViewModel::class.java) ->
            RegisterViewModel(container.api, container.authRepository) as T
        modelClass.isAssignableFrom(UpdateViewModel::class.java) ->
            UpdateViewModel(container.updateChecker) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
