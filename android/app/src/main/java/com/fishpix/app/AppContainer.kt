package com.fishpix.app

import android.content.Context
import com.fishpix.app.data.ArticleComposerRepository
import com.fishpix.app.data.ArticleInteractRepository
import com.fishpix.app.data.ArticleRepository
import com.fishpix.app.data.AuthRepository
import com.fishpix.app.data.BreezemoonRepository
import com.fishpix.app.data.ChatRealtimeClient
import com.fishpix.app.data.ChatRepository
import com.fishpix.app.data.ConversationRepository
import com.fishpix.app.data.EmojiCacheStore
import com.fishpix.app.data.EmojiRepository
import com.fishpix.app.data.FishpiApi
import com.fishpix.app.data.FollowRepository
import com.fishpix.app.data.ImagePipeline
import com.fishpix.app.data.MembershipStylesStore
import com.fishpix.app.data.MyContentRepository
import com.fishpix.app.data.NotificationRepository
import com.fishpix.app.data.ProfileRepository
import com.fishpix.app.data.RealtimeHub
import com.fishpix.app.data.ResponseCache
import com.fishpix.app.data.SessionManager
import com.fishpix.app.data.SettingsStore
import com.fishpix.app.data.UploadRepository
import com.fishpix.app.data.UpdateChecker
import com.fishpix.app.data.UserRepository
import com.fishpix.app.state.AlertCenter

class AppContainer(applicationContext: Context) {
    val session = SessionManager(applicationContext)
    val settings = SettingsStore(applicationContext)

    /** 磁盘响应缓存。里面是私有数据（通知、私信、资料），退出登录必须清。 */
    val cache = ResponseCache(applicationContext)

    /** 表情目录快照：按账号数据，退出 / 切号必须清。 */
    val emojiCache = EmojiCacheStore(applicationContext)

    /**
     * 昵称样式快照：须在 [api] 之后赋值，但又要在会话失效回调里清掉。
     * 用 lateinit 打断「api ↔ store」初始化环。
     */
    lateinit var membershipStylesStore: MembershipStylesStore

    /** 注册（P0-10）等无登录态流程也要走同一套 API 客户端，公开给 Factory。 */
    val api = FishpiApi(
        tokenProvider = { session.tokenOrNull() },
        cookieProvider = { session.loadCookies() },
        cookieConsumer = { session.saveCookies(it) },
        onTokenRefreshed = { token, expiresIn -> session.updateToken(token, expiresIn) },
        onSessionExpired = {
            // CookieJar 由 FishpiApi 在回调前自清；失效账号从多账号库里拿掉。
            session.clearExpiredCurrent()
            cache.clear()
            emojiCache.clear()
            if (::membershipStylesStore.isInitialized) {
                membershipStylesStore.clear()
            }
        },
        cache = cache,
    ).also {
        membershipStylesStore = MembershipStylesStore(it)
    }

    val authRepository = AuthRepository(api, session, cache, membershipStylesStore, emojiCache)
    val articleRepository = ArticleRepository(api)
    val chatRepository = ChatRepository(api)
    val profileRepository = ProfileRepository(api)
    val userRepository = UserRepository(api)
    val myContentRepository = MyContentRepository(api)
    val notificationRepository = NotificationRepository(api)
    val emojiRepository = EmojiRepository(api)
    val realtimeClient = ChatRealtimeClient(api)

    /** 上传管线：聊天发图、发帖插图、换头像共用。 */
    val imagePipeline = ImagePipeline(applicationContext)
    val uploadRepository = UploadRepository(api) { session.tokenOrNull() }

    /** 通知 / 私信两个频道的长连接。与 chat 频道分开，因为它们的帧不带内容。 */
    val realtimeHub = RealtimeHub(api)

    /** 应用内提示队列。横幅是全局的，所以生命周期跟着容器走，不跟着某个页面。 */
    val alertCenter = AlertCenter()

    // ── P0-2 ~ P0-11 的新仓库 ──

    /** 评论 + 文章互动（点赞 / 感谢 / 表态）。 */
    val articleInteractRepository = ArticleInteractRepository(api)

    /** 发帖与编辑。 */
    val articleComposerRepository = ArticleComposerRepository(api)

    /** 关注 / 取关。 */
    val followRepository = FollowRepository(api)

    /** 私信。 */
    val conversationRepository = ConversationRepository(api)

    /** 清风明月全局流与发布。 */
    val breezemoonRepository = BreezemoonRepository(api)

    /** GitHub Releases 检查更新。 */
    val updateChecker = UpdateChecker(applicationContext)

    /** 发帖 / 清风 / 私信共用的草稿与限频小状态。 */
    val updateContext: Context = applicationContext
}
