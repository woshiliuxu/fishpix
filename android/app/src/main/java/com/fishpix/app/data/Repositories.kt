package com.fishpix.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

sealed interface LoginOutcome {
    data class Success(val token: AuthToken) : LoginOutcome
    data object MfaRequired : LoginOutcome
    data object CaptchaRequired : LoginOutcome
    data class Failed(
        val message: String,
        val apiCode: String,
        val httpCode: Int,
    ) : LoginOutcome
}

class AuthRepository(
    private val api: FishpiApi,
    private val session: SessionManager,
    private val cache: ResponseCache? = null,
    private val membershipStylesStore: MembershipStylesStore? = null,
    private val emojiCache: EmojiCacheStore? = null,
) {
    suspend fun login(nameOrEmail: String, password: String, mfaCode: String): LoginOutcome {
        return try {
            val token = api.login(nameOrEmail, password, mfaCode)
            // 先放开续期，再落盘 token，避免登录响应里的 Cookie 被拒。
            api.enableSession()
            session.save(token.accessToken, token.expiresIn, nameOrEmail)
            // 私聊 chat-channel 还认 1.x Key；多打一次 getKey，失败不影响 V3 登录。
            runCatching { api.getLegacyApiKey(nameOrEmail, password, mfaCode) }
                .onSuccess { session.saveApiKey(it) }
            LoginOutcome.Success(token)
        } catch (error: ApiException) {
            when (error.apiCode) {
                "mfa_required" -> LoginOutcome.MfaRequired
                "captcha_required" -> LoginOutcome.CaptchaRequired
                else -> LoginOutcome.Failed(error.message, error.apiCode, error.httpCode)
            }
        } catch (error: Exception) {
            LoginOutcome.Failed(error.message ?: "网络连接失败", "network_error", 0)
        }
    }

    fun logout() {
        // 必须先清内存 Cookie / 禁续期，再清 session。
        // 否则在途 401 会拿旧 Cookie 刷出新 token，表现成「退出后又登录、还跳聊天室」。
        api.clearSessionArtifacts()
        session.clear()
        // 主动退出：缓存里是上一个账号的通知 / 私信 / 资料 / 表情快照，必须一起清。
        cache?.clear()
        membershipStylesStore?.clear()
        emojiCache?.clear()
    }

    /** 当前会话先入库，再清活动态去登录页；已保存的其它账号不动。 */
    fun beginAddAccount() {
        // 先入库并清活动态（userName 置空），再 wipe Cookie——避免空 Cookie 写回账号库。
        session.clearActiveKeepingAccounts()
        api.clearSessionArtifacts()
        cache?.clear()
        membershipStylesStore?.clear()
        emojiCache?.clear()
    }

    /** 切到已保存账号；成功返回 true。 */
    fun switchAccount(userName: String): Boolean {
        val target = session.findSaved(userName) ?: return false
        if (session.userName.value.equals(userName, ignoreCase = true)) return true
        session.persistActive()
        api.wipeMemoryCookies()
        session.activate(target)
        api.restoreSessionCookies(target.cookies)
        cache?.clear()
        membershipStylesStore?.clear()
        emojiCache?.clear()
        return true
    }

    fun removeAccount(userName: String) {
        val removingActive = session.userName.value.equals(userName, ignoreCase = true)
        if (removingActive) {
            api.clearSessionArtifacts()
            session.clear()
            cache?.clear()
            membershipStylesStore?.clear()
            emojiCache?.clear()
        } else {
            session.removeSaved(userName)
        }
    }
}

class ArticleRepository(private val api: FishpiApi) {
    /** P1：文章当前热度（失败由调用方兜底）。 */
    suspend fun loadArticleHeat(articleId: String): Int = api.getArticleHeat(articleId)

    suspend fun loadArticles(
        page: Int = 1,
        type: String,
        cacheOnly: Boolean = false,
    ): ArticlePage =
        api.getArticles(
            page = page,
            size = 20,
            type = type,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun loadArticleDetail(
        articleId: String,
        cacheOnly: Boolean = false,
    ): ArticleDetail =
        api.getArticleDetail(
            articleId,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun rewardArticle(articleId: String, idempotencyKey: String) =
        api.rewardArticle(articleId, idempotencyKey)

    /**
     * 批量解析文章标题（带内存缓存）。合集帖正文常是裸 URL，网页端才有真实锚文本。
     * 限并发，避免一次打开合集帖把接口打爆。
     */
    suspend fun resolveArticleTitles(ids: List<String>): Map<String, String> {
        val distinct = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (distinct.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        val missing = ArrayList<String>()
        distinct.forEach { id ->
            val cached = ArticleLinkTitles.cached(id)
            if (cached != null) out[id] = cached else missing += id
        }
        if (missing.isEmpty()) return out
        coroutineScope {
            missing.chunked(3).forEach { chunk ->
                val part = chunk.map { id ->
                    async {
                        runCatching {
                            val title = api.getArticleDetail(id).summary.title.trim()
                            if (title.isNotBlank()) {
                                ArticleLinkTitles.put(id, title)
                                id to title
                            } else {
                                null
                            }
                        }.getOrNull()
                    }
                }.mapNotNull { it.await() }
                part.forEach { (id, title) -> out[id] = title }
            }
        }
        return out
    }
}

class ChatRepository(private val api: FishpiApi) {
    /**
     * [cacheOnly] = true 时只读磁盘缓存，用于「先把上次的内容画出来」；
     * 缓存里没有这一页就照常请求网络。
     */
    suspend fun loadMessages(
        before: String? = null,
        cacheOnly: Boolean = false,
    ): ChatMessagePage =
        api.getChatMessages(
            size = 30,
            before = before,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun sendMessage(content: String, idempotencyKey: String): String? =
        api.sendChatMessage(content, idempotencyKey)

    suspend fun loadOnlineUsers(): OnlineUsersResult = api.getOnlineUsers(size = 50)

    suspend fun loadTopic(): String = api.getChatTopic()

    suspend fun setTopic(text: String, idempotencyKey: String): String =
        api.setChatTopic(text, idempotencyKey)

    // ── P0-2 撤回 / P0-3 红包 ──

    suspend fun revokeMessage(messageId: String, idempotencyKey: String) =
        api.revokeChatMessage(messageId, idempotencyKey)

    suspend fun setMessageReaction(
        messageId: String,
        value: String,
        idempotencyKey: String,
    ): ReactionState = api.setChatMessageReaction(messageId, value, idempotencyKey)

    suspend fun createRedPacket(
        type: String,
        money: Int,
        count: Int,
        message: String,
        recipientIds: List<String>,
        gesture: Int?,
        idempotencyKey: String,
    ): String? = api.createRedPacket(type, money, count, message, recipientIds, gesture, idempotencyKey)

    suspend fun loadRedPacket(id: String): RedPacketDetail = api.getRedPacket(id)

    suspend fun claimRedPacket(id: String, gesture: Int?, idempotencyKey: String): Int? =
        api.claimRedPacket(id, gesture, idempotencyKey)

    suspend fun loadBubbles(): List<ChatBubbleCatalogItem> = api.getChatBubbles()

    suspend fun loadChatAppearance(): ChatAppearance = api.getChatAppearance()

    suspend fun setChatAppearance(
        bubbleId: String,
        frameId: String = "none",
    ): ChatAppearance = api.putChatAppearance(bubbleId = bubbleId, frameId = frameId)

    suspend fun loadAppearanceShop(): List<AppearanceShopItem> =
        api.getAppearanceShop(includeVipWeekly = true, includeRedPacketSkins = false)

    suspend fun purchaseAppearance(productId: String, days: Int, revision: String): Long =
        api.purchaseAppearance(productId, days, revision)
}

/** 评论 + 文章互动（点赞 / 感谢 / 表态）：都挂在文章维度下。 */
class ArticleInteractRepository(private val api: FishpiApi) {
    suspend fun loadComments(articleId: String, page: Int = 1): CommentPage =
        api.getArticleComments(articleId, page = page)

    suspend fun postComment(
        articleId: String,
        content: String,
        parentId: String?,
        anonymous: Boolean,
        idempotencyKey: String,
    ): String? = api.postComment(articleId, content, parentId, anonymous, idempotencyKey)

    suspend fun deleteComment(commentId: String, idempotencyKey: String) =
        api.deleteComment(commentId, idempotencyKey)

    suspend fun thankComment(commentId: String, idempotencyKey: String) =
        api.thankComment(commentId, idempotencyKey)

    suspend fun voteComment(commentId: String, idempotencyKey: String) =
        api.voteComment(commentId, "up", idempotencyKey)

    suspend fun unvoteComment(commentId: String, idempotencyKey: String) =
        api.unvoteComment(commentId, idempotencyKey)

    suspend fun setCommentReaction(targetId: String, value: String, idempotencyKey: String) =
        api.setCommentReaction(targetId, value, idempotencyKey)

    suspend fun voteArticle(articleId: String, idempotencyKey: String) =
        api.voteArticle(articleId, "up", idempotencyKey)

    suspend fun unvoteArticle(articleId: String, idempotencyKey: String) =
        api.unvoteArticle(articleId, idempotencyKey)

    suspend fun subscriptionState(articleId: String): Boolean = api.getSubscriptionState(articleId)

    suspend fun subscribeArticle(articleId: String): Boolean = api.putSubscription(articleId)

    suspend fun unsubscribeArticle(articleId: String): Boolean = api.deleteSubscription(articleId)

    suspend fun collectionState(articleId: String): Boolean = api.getCollectionState(articleId)

    suspend fun collectArticle(articleId: String): Boolean = api.putCollection(articleId)

    suspend fun uncollectArticle(articleId: String): Boolean = api.deleteCollection(articleId)

    suspend fun thankArticle(articleId: String, idempotencyKey: String) =
        api.thankArticle(articleId, idempotencyKey)

    suspend fun setArticleReaction(targetId: String, value: String, idempotencyKey: String) =
        api.setArticleReaction(targetId, value, idempotencyKey)

    suspend fun loadReactionEmojis(): List<ReactionItem> = api.getReactionEmojis()
}

/** 发帖与编辑。 */
class ArticleComposerRepository(private val api: FishpiApi) {
    suspend fun post(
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
    ): String = api.postArticle(
        title, content, tags, type, anonymous, notifyFollowers,
        showInList, commentable, statement, goodPost, idempotencyKey,
        rewardPoint = rewardPoint, rewardContent = rewardContent,
    )

    suspend fun edit(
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
    ) = api.editArticle(
        articleId, title, content, tags, type, commentable, statement, idempotencyKey,
        rewardPoint = rewardPoint, rewardContent = rewardContent,
    )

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
    ) = api.updateDraft(
        draftId, title, content, tags, type, columnId, columnTitle, chapterNo,
        rewardContent, rewardPoint, commentable, anonymous, notifyFollowers,
        showInList, statement, idempotencyKey,
    )
}

/** 关注 / 取关。 */
class FollowRepository(private val api: FishpiApi) {
    suspend fun follow(userId: String, idempotencyKey: String) = api.followUser(userId, idempotencyKey)

    suspend fun unfollow(userId: String, idempotencyKey: String) = api.unfollowUser(userId, idempotencyKey)

    suspend fun followState(userId: String): Boolean = api.getFollowState(userId)
}

/** 私信：会话列表 / 详情 / 发送 / 已读 / 转账。 */
class ConversationRepository(private val api: FishpiApi) {
    suspend fun loadConversations(
        page: Int = 1,
        cacheOnly: Boolean = false,
    ): Pair<List<Conversation>, Pagination?> =
        api.getConversations(
            page = page,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun loadConversation(peerId: String): Conversation? = api.getConversation(peerId)

    suspend fun loadMessages(
        peerId: String,
        size: Int = 30,
        before: Long? = null,
        cacheOnly: Boolean = false,
    ): PrivateMessagePage =
        api.getPrivateMessages(
            peerId,
            size = size,
            before = before,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun send(peerId: String, content: String, idempotencyKey: String) =
        api.sendPrivateMessage(peerId, content, idempotencyKey)

    suspend fun markRead(peerId: String, idempotencyKey: String) =
        api.markConversationRead(peerId, idempotencyKey)

    suspend fun loadUnreadCount(): Int = api.getPrivateUnreadCount()

    suspend fun transfer(userName: String, amount: Int, memo: String, idempotencyKey: String) =
        api.transferPoints(userName, amount, memo, idempotencyKey)
}

/** 清风明月全局流与发布。 */
class BreezemoonRepository(private val api: FishpiApi) {
    suspend fun load(
        page: Int = 1,
        size: Int = 20,
        cacheOnly: Boolean = false,
    ): BreezemoonPage =
        api.getBreezemoons(
            page = page,
            size = size,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun post(content: String, idempotencyKey: String) = api.postBreezemoon(content, idempotencyKey)
}

/** 表情：系统表情别名目录 + 本人图片表情分组。 */
class EmojiRepository(private val api: FishpiApi) {
    suspend fun loadEmotionOptions(): EmotionOptions = api.getEmotionOptions()

    suspend fun loadGroups(): List<EmojiGroup> = api.getEmojiGroups().groups

    suspend fun loadGroupEmojis(groupId: String): List<EmojiItem> =
        api.getGroupEmojis(groupId).items

    /** 聊天室图片加入表情包：登记到「全部」分组（缺省自动创建）。 */
    suspend fun addEmojiByUrl(url: String): EmojiItem = api.addEmojiByUrl(url)

    /** 从分组移出图片表情（全部组会同步其它组）。 */
    suspend fun removeEmoji(groupId: String, itemId: String) =
        api.removeGroupEmoji(groupId, itemId)
}

/** 个人主页：/me + 公开资料(cardBg) + 会员 + 签到 + 勋章。 */
class ProfileRepository(private val api: FishpiApi) {
    suspend fun loadMe(cacheOnly: Boolean = false): MeProfile =
        api.getMe(cacheMode = if (cacheOnly) CacheMode.ONLY else null)

    suspend fun loadPublicUser(userName: String): MeProfile = api.getPublicUser(userName)

    suspend fun loadMembership(): Membership = api.getMembership()

    suspend fun updateMembershipConfig(
        bold: Boolean? = null,
        underline: Boolean? = null,
        color: String? = null,
    ): MembershipNicknameStyle = api.putMembershipConfig(bold, underline, color)

    suspend fun loadCheckin(): CheckinStatus = api.getCheckin()

    suspend fun loadMedals(): MedalPage = api.getMedals()

    // ── P1：签到动作 / 昨日活跃度奖励 ──
    suspend fun checkin(): String = api.doCheckin()

    suspend fun loadYesterdayReward(): YesterdayReward = api.getYesterdayReward()

    suspend fun claimYesterdayReward(expectedDate: Int, idempotencyKey: String): Int =
        api.claimYesterdayReward(expectedDate, idempotencyKey)
}

/**
 * 别人的个人主页：公开资料 + 勋章 + 各个内容列表。
 * 所有列表都按用户的隐私设置开放，收回公开权限时服务端返回 403。
 */
class UserRepository(private val api: FishpiApi) {
    suspend fun loadProfile(userName: String): MeProfile = api.getPublicUser(userName)

    suspend fun loadMedals(userName: String): MedalPage = api.getUserMedals(userName)

    suspend fun loadArticles(userName: String, page: Int = 1, size: Int = 20): ArticlePage =
        api.getUserArticles(userName, page = page, size = size)

    suspend fun loadBreezemoons(userName: String, page: Int = 1, size: Int = 20): BreezemoonPage =
        api.getUserBreezemoons(userName, page = page, size = size)

    suspend fun loadComments(userName: String, page: Int = 1, size: Int = 20): UserCommentPage =
        api.getUserComments(userName, page = page, size = size)

    suspend fun loadFollowers(userName: String, page: Int = 1, size: Int = 20): UserBriefPage =
        api.getUserFollowers(userName, page = page, size = size)

    suspend fun loadFollowing(userName: String, page: Int = 1, size: Int = 20): UserBriefPage =
        api.getUserFollowing(userName, page = page, size = size)
}

/** 「我的内容」八个入口背后的真实接口。 */
class MyContentRepository(private val api: FishpiApi) {
    suspend fun loadCollections(page: Int = 1): ArticlePage = api.getMyCollections(page = page)

    suspend fun loadSubscriptions(page: Int = 1): ArticlePage = api.getMySubscriptions(page = page)

    suspend fun loadDrafts(page: Int = 1): DraftPage = api.getMyDrafts(page = page)

    suspend fun loadDraftDetail(draftId: String): DraftDetail = api.getDraftDetail(draftId)

    suspend fun loadColumns(page: Int = 1): ColumnPage = api.getMyColumns(page = page)

    suspend fun loadFollows(page: Int = 1): UserBriefPage = api.getMyFollows(page = page)

    suspend fun loadFollowTags(page: Int = 1): TagBriefPage = api.getMyFollowTags(page = page)

    suspend fun loadBag(): List<BagItem> = api.getMyBag()

    suspend fun loadPoints(page: Int = 1): PointPage = api.getMyPoints(page = page)

    // ── P1：签到动作 / 昨日活跃度奖励 ──
}

class NotificationRepository(private val api: FishpiApi) {
    suspend fun load(
        type: String,
        status: String,
        page: Int = 1,
        size: Int = 20,
        cacheOnly: Boolean = false,
    ): NotificationPage =
        api.getNotifications(
            type = type,
            status = status,
            page = page,
            size = size,
            cacheMode = if (cacheOnly) CacheMode.ONLY else null,
        )

    suspend fun loadUnreadCount(): Int = api.getNotificationUnreadCount()

    suspend fun markRead(ids: List<String>) = api.markNotificationsRead(ids)

    /** P1：批量已读（type=null 表示全部）。返回变更条数。 */
    suspend fun markAllRead(type: String? = null): Int = api.markAllNotificationsRead(type)
}
