package com.fishpix.app.data

data class AuthToken(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val refreshExpiresIn: Long,
    val scope: String,
)

/** 文章置顶状态。expiresAt：未置顶为 0，永久置顶为 null。 */
data class ArticleStick(
    val active: Boolean = false,
    val permanent: Boolean = false,
    val expiresAt: Long? = null,
)

data class ArticleSummary(
    val id: String,
    val title: String,
    val preview: String,
    val tags: String,
    val authorName: String,
    val authorAvatarUrl: String,
    /** 作者的登录用户名（author.userName）：点头像进个人页要用它，昵称不能当路径。 */
    val authorUserName: String = "",
    val createdAt: Long,
    val commentCount: Int,
    val viewCount: Int,
    val permalink: String,
    val type: Int,
    val perfect: Boolean,
    val anonymous: Boolean = false,
    val stick: ArticleStick = ArticleStick(),
    /**
     * 收藏 / 订阅列表里才会出现：目标已删除或当前无权阅读时为 false，
     * 这时服务端只给 id，其余字段全空。
     */
    val available: Boolean = true,
) {
    /** tags 是逗号分隔字符串，拆成干净的标签列表。 */
    val tagList: List<String>
        get() = tags.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
}

data class ArticleDetail(
    val summary: ArticleSummary,
    val content: String,
    val contentHtml: String,
    val contentFormat: String,
    /** 登录且 `includeInteractions=true` 时才有；缺字段表示该项没拿到。 */
    val interactions: ArticleInteractions? = null,
    val rewardPoint: Int = 0,
    val rewarded: Boolean = false,
    val rewardContent: String = "",
    val rewardContentHtml: String = "",
    /** 打赏人数（UniApp 的 rewardedCnt）；v3 详情当前不返回该字段时为 0，供有值时展示。 */
    val rewardedCnt: Int = 0,
)

data class Pagination(
    val page: Int,
    val size: Int,
    val total: Int,
    val pageCount: Int,
)

data class ArticlePage(
    val articles: List<ArticleSummary>,
    val pagination: Pagination?,
)

/** 勋章（聊天消息里的 medals 快照 / 本人勋章列表共用）。 */
data class Medal(
    val id: String = "",
    val name: String,
    val type: String = "",
    val description: String = "",
    val displayed: Boolean = true,
    /** 到期时间（毫秒）；0 或负数表示永久。 */
    val expiresAt: Long = 0L,
)

/** 表态汇总项：value 提交值，emoji 展示表情，selected 当前账号是否选过。 */
data class ReactionItem(
    val value: String,
    val emoji: String,
    val count: Int,
    val selected: Boolean,
)

data class ReactionState(
    val currentUserReaction: String = "",
    val summary: List<ReactionItem> = emptyList(),
    val unavailable: Boolean = false,
)

/**
 * 聊天卡片。type 决定展示形态：
 * redPacket 红包 / music 音乐 / weather 天气；普通消息与 unavailable 为空。
 */
data class ChatCard(
    val kind: String = "",
    // redPacket
    val rpType: String = "",
    val rpMessage: String = "",
    val rpMoney: Int = 0,
    val rpCount: Int = 0,
    val rpGot: Int = 0,
    /** 红包皮肤 ID：缺失或 classic 都是默认红金款。 */
    val rpSkinId: String = "",
    // music
    val musicTitle: String = "",
    val musicCoverUrl: String = "",
    val musicFrom: String = "",
    /** 音乐 ID 或音频地址；不可用时为空。 */
    val musicSource: String = "",
    // weather
    val weatherDate: String = "",
    val weatherCode: String = "",
    val weatherMax: String = "",
    val weatherMin: String = "",
    val weatherTemp: String = "",
    val weatherFeel: String = "",
)

/** 气泡色板：incoming 用 [background]，自己用 [ownBackground]。 */
data class ChatBubblePalette(
    val background: String = "",
    val ownBackground: String = "",
    val border: String = "",
    val ink: String = "",
    val text: String = "",
)

/** 气泡样式快照 / 目录项共用。 */
data class ChatBubbleStyle(
    val light: ChatBubblePalette = ChatBubblePalette(),
    val dark: ChatBubblePalette = ChatBubblePalette(),
    val radius: Int = 16,
    val borderWidth: Int = 0,
    val shadow: Boolean = false,
    val motif: String = "",
    val image: String = "",
    val shape: String = "",
)

/** 消息上的外观快照；动态气泡会带完整 [bubbleStyle]。 */
data class ChatMessageAppearance(
    val bubbleId: String = "classic",
    val frameId: String = "none",
    val version: Int = 1,
    val bubbleRevision: String = "",
    val bubbleStyle: ChatBubbleStyle? = null,
)

/** GET /chat/bubbles 目录项。 */
data class ChatBubbleCatalogItem(
    val id: String,
    val name: String,
    val access: String = "",
    val style: ChatBubbleStyle = ChatBubbleStyle(),
    val bubbleRevision: String = "",
)

/** GET/PUT /me/chat-appearance */
data class ChatAppearance(
    val bubbleId: String = "classic",
    val frameId: String = "none",
    val redPacketSkinId: String = "classic",
    val version: Int = 1,
)

/** GET /appearance-shop 商品。 */
data class AppearanceShopItem(
    val id: String,
    val kind: String,
    val styleId: String = "",
    val name: String,
    val version: Int = 1,
    val price7: Int = 0,
    val price30: Int = 0,
    val enabled: Boolean = true,
    val revision: String = "",
    val vipIncluded: Boolean = false,
    /** 商城商品自带的样式；没有时用目录里同 id 的样式。 */
    val style: ChatBubbleStyle? = null,
)

data class ChatMessage(
    val id: String,
    val type: String,
    val content: String,
    val contentHtml: String = "",
    val authorId: String = "",
    val authorName: String,
    val authorAvatarUrl: String,
    /** 作者登录用户名：点头像进他的个人页。 */
    val authorUserName: String = "",
    val createdAt: Long,
    val client: String,
    val medals: List<Medal> = emptyList(),
    val tail: String = "",
    val reactions: ReactionState = ReactionState(),
    val card: ChatCard = ChatCard(),
    val petName: String = "",
    val petState: String = "",
    val appearance: ChatMessageAppearance = ChatMessageAppearance(),
)

data class OnlineUser(
    val id: String,
    val userName: String,
    val avatarUrl: String,
)

/**
 * GET /api/v3/chat/messages 的一页结果。
 * hasMore / nextBefore 用于继续向前（更早）翻页：nextBefore 是本批最早一条的 ID。
 */
data class ChatMessagePage(
    val messages: List<ChatMessage>,
    val hasMore: Boolean,
    val nextBefore: String,
)

/** GET /api/v3/me/settings/emotion-options —— 系统表情选择器目录。 */
data class EmotionOptions(
    /** 按展示顺序排列的二维别名数组。 */
    val groups: List<List<String>> = emptyList(),
    val defaults: List<String> = emptyList(),
)

/** GET /api/v3/me/settings/emoji-groups 的单个分组。type：0 自定义，1 全部。 */
data class EmojiGroup(
    val id: String,
    val name: String,
    val sort: Int = 0,
    val type: Int = 0,
)

data class EmojiGroupPage(
    val groups: List<EmojiGroup>,
    val pagination: Pagination?,
)

/** GET /api/v3/me/settings/emoji-groups/{groupId}/emojis 的单张图片表情。 */
data class EmojiItem(
    val id: String,
    val emojiId: String = "",
    val name: String = "",
    val sort: Int = 0,
    val url: String = "",
    /** 所属分组；删除时要用。从「全部」组删会同步移出其它组。 */
    val groupId: String = "",
)

data class EmojiItemPage(
    val items: List<EmojiItem>,
    val pagination: Pagination?,
)

data class OnlineUsersResult(
    val users: List<OnlineUser>,
    val total: Int,
    val hasMore: Boolean,
    val nodesSampledAt: Long,
    val nodesComplete: Boolean,
)

data class RealtimeTicket(
    val ticket: String,
    val expiresIn: Long,
    val path: String,
    val channel: String,
)

/**
 * GET /api/v3/me —— 当前登录用户基础资料。
 * userNo 用户编号、userRole 角色显示名、onlineMinute 累计在线分钟。
 */
data class MeProfile(
    val id: String = "",
    val userName: String = "",
    val userNickname: String = "",
    val userAvatarUrl: String = "",
    val userIntro: String = "",
    val userUrl: String = "",
    val userPoint: Int = 0,
    val userRole: String = "",
    val userNo: String = "",
    val userCity: String = "",
    val onlineMinute: Int = 0,
    val isAdmin: Boolean = false,
    val userLatestLoginTime: Long = 0,
    // GET /api/v3/users/{userName} 的 cardBg：个性卡片背景
    val cardBg: String = "",
    // 同上的 userOnlineFlag：当前是否在线（/me 不返回，只有公开资料接口给）
    val online: Boolean = false,
) {
    /** 展示用昵称：昵称为空时退回用户名。 */
    val displayName: String
        get() = userNickname.ifBlank { userName.ifBlank { "未命名用户" } }
}

/** GET /api/v3/breezemoons 与 /users/{userName}/breezemoons 单条。 */
data class Breezemoon(
    val id: String,
    val content: String,
    val contentHtml: String,
    val createdAt: Long,
    val updatedAt: Long,
    val authorName: String = "",
    /** 登录名：点头像进个人页。 */
    val authorUserName: String = "",
    val authorAvatarUrl: String = "",
    /** 城市（老接口字段；v3 可能为空）。 */
    val city: String = "",
)

data class BreezemoonPage(
    val items: List<Breezemoon>,
    val pagination: Pagination?,
)

/** GET /api/v3/users/{userName}/comments 单条。 */
data class UserComment(
    val id: String,
    val articleId: String,
    val parentId: String = "",
    /** 0 普通评论，1 段评。 */
    val type: Int = 0,
    val content: String,
    val contentHtml: String = "",
    val contentVisible: Boolean = true,
    val createdAt: Long,
    val anonymous: Boolean = false,
    val articleTitle: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
)

data class UserCommentPage(
    val items: List<UserComment>,
    val pagination: Pagination?,
)

/** 粉丝 / 关注列表里的用户公开资料。 */
data class UserBrief(
    val id: String,
    val userName: String,
    val userNickname: String,
    val avatarUrl: String,
) {
    val displayName: String get() = userNickname.ifBlank { userName.ifBlank { "未命名用户" } }
}

data class UserBriefPage(
    val users: List<UserBrief>,
    val pagination: Pagination?,
)

/** 标签公开资料（/tags 与 /me/follows/tags 共用）。 */
data class TagBrief(
    val id: String,
    val title: String,
    val uri: String = "",
    val description: String = "",
    val iconUrl: String = "",
    val articleCount: Int = 0,
    val followerCount: Int = 0,
)

data class TagBriefPage(
    val tags: List<TagBrief>,
    val pagination: Pagination?,
)

/** GET /api/v3/me/drafts 单条。 */
data class Draft(
    val id: String,
    val title: String,
    val summary: String,
    val tags: String,
    val type: Int = 0,
    val columnId: String = "",
    val columnTitle: String = "",
    val chapterNo: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

/** GET /api/v3/me/drafts/{draftId} —— 草稿详情（含正文与全部发布选项）。 */
data class DraftDetail(
    val id: String,
    val title: String,
    val content: String = "",
    val thoughtContent: String = "",
    val tags: String = "",
    val type: Int = 0,
    val columnId: String = "",
    val columnTitle: String = "",
    val chapterNo: Int = 0,
    val rewardContent: String = "",
    val rewardPoint: Int = 0,
    val qnaOfferPoint: Int = 0,
    val commentable: Boolean = true,
    val anonymous: Boolean = false,
    val notifyFollowers: Boolean = false,
    val showInList: Boolean = true,
    val statement: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

data class DraftPage(
    val items: List<Draft>,
    val pagination: Pagination?,
)

/** GET /api/v3/me/columns 单条。 */
data class ColumnSummary(
    val id: String,
    val title: String,
    val coverUrl: String = "",
    val order: Int = 0,
    val articleCount: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

data class ColumnPage(
    val items: List<ColumnSummary>,
    val pagination: Pagination?,
)

/** GET /api/v3/me/points 单条。 */
data class PointRecord(
    val time: Long,
    val amount: Int,
    /** 记账方向：`+` 或 `-`。 */
    val operation: String,
    val balance: Int,
    val type: Int = 0,
    val displayType: String = "",
    val descriptionHtml: String = "",
)

data class PointPage(
    val items: List<PointRecord>,
    val pagination: Pagination?,
)

/** GET /api/v3/me/bag 单项：物品编码 + 数量。 */
data class BagItem(
    val code: String,
    val count: Int,
)

/**
 * 会员昵称展示样式（[GET /membership/styles] 的 configJson / [GET /me/membership] 的 config）。
 *
 * - [colorHex]：`#RRGGBB`，与 [effect] 互斥
 * - [effect]：VIP4 八种特效名（rainbow / neon / …），区分大小写
 * - 快照里 `configJson=null` 用 [unknown]；`{}` 用 [isVip]=true 且无样式字段
 */
data class MembershipNicknameStyle(
    val isVip: Boolean = false,
    val bold: Boolean = false,
    val underline: Boolean = false,
    val colorHex: String = "",
    val effect: String = "",
    val unknown: Boolean = false,
) {
    val hasVisual: Boolean
        get() = isVip && (bold || underline || colorHex.isNotBlank() || effect.isNotBlank())

    companion object {
        val EFFECTS = listOf(
            "rainbow", "neon", "fire", "ocean", "forest", "sunset", "metal", "galaxy",
        )

        fun fromConfig(
            bold: Boolean = false,
            underline: Boolean = false,
            color: String = "",
            isVip: Boolean = true,
        ): MembershipNicknameStyle {
            val trimmed = color.trim()
            val effect = if (trimmed in EFFECTS) trimmed else ""
            val hex = if (effect.isEmpty() && HEX_COLOR.matches(trimmed)) trimmed else ""
            return MembershipNicknameStyle(
                isVip = isVip,
                bold = bold,
                underline = underline,
                colorHex = hex,
                effect = effect,
            )
        }

        private val HEX_COLOR = Regex("^#[0-9a-fA-F]{6}$")
    }
}

/** GET /api/v3/me/membership —— config 里是可选权益字段，未识别的不返回。 */
data class Membership(
    val active: Boolean = false,
    val levelCode: String = "",
    val expiresAt: Long = 0,
    val nicknameBold: Boolean = false,
    val nicknameUnderline: Boolean = false,
    val nicknameColor: String = "",
    val autoCheckin: Boolean = false,
    val checkinCard: Int = 0,
    val metal: Boolean = false,
    val jointVip: Boolean = false,
) {
    /** expiresAt 为 0 表示永久有效。 */
    val isPermanent: Boolean get() = active && expiresAt == 0L

    /** 是否 VIP4 档（年/月），可配八种特效色。 */
    val supportsEffects: Boolean
        get() = levelCode.uppercase().startsWith("VIP4")

    val nicknameStyle: MembershipNicknameStyle
        get() = if (!active) {
            MembershipNicknameStyle()
        } else {
            MembershipNicknameStyle.fromConfig(
                bold = nicknameBold,
                underline = nicknameUnderline,
                color = nicknameColor,
                isVip = true,
            )
        }

    val perks: List<String>
        get() = buildList {
            if (nicknameBold) add("昵称加粗")
            if (nicknameUnderline) add("昵称下划线")
            if (nicknameColor.isNotBlank()) add("昵称配色")
            if (autoCheckin) add("自动签到")
            if (metal) add("勋章权益")
            if (jointVip) add("联合会员")
            if (checkinCard > 0) add("签到卡 ×$checkinCard")
        }
}

/** GET /api/v3/me/activity/yesterday-reward —— 昨日活跃度奖励（P1）。 */
data class YesterdayReward(
    val date: Int = 0,
    val amount: Int = 0,
    val claimed: Boolean = false,
    val claimable: Boolean = false,
)

/** GET /api/v3/me/checkin —— 只读状态，不执行签到。 */
data class CheckinStatus(
    val checkedIn: Boolean = false,
    val liveness: Double = 0.0,
    val threshold: Int = 100,
    val streak: Int = 0,
)

/**
 * GET /api/v3/me/notifications 单项。
 * category：commented / reply / at / following / point / broadcast / sys-ann。
 * actor 为操作用户；article 为关联文章摘要（都可选）。
 */
data class NotificationItem(
    val id: String,
    val category: String,
    val title: String,
    val description: String,
    /** 通知说明的 HTML 版本；系统通知正文可能带段落 / 链接 / 图片。 */
    val descriptionHtml: String = "",
    val hasRead: Boolean,
    val createdAt: Long,
    val url: String = "",
    val contentAvailable: Boolean = true,
    val actorName: String = "",
    val actorUserName: String = "",
    val actorAvatarUrl: String = "",
    val articleId: String = "",
    val articleTitle: String = "",
)

data class NotificationPage(
    val items: List<NotificationItem>,
    val pagination: Pagination?,
    val unreadCount: Int = 0,
)

data class MedalPage(
    val medals: List<Medal>,
    val pagination: Pagination?,
)

// ───────────────────────── 评论（P0-4） ─────────────────────────

/**
 * 文章评论单条。
 *
 * 服务端字段较散（v3 文档没有给出完整 schema），解析全部走 optXxx 防御式读取；
 * `parentId` 非空表示这是对某条评论的回复。
 */
data class Comment(
    val id: String,
    val articleId: String,
    val parentId: String = "",
    val content: String,
    val contentHtml: String = "",
    val createdAt: Long = 0,
    val authorName: String = "",
    val authorUserName: String = "",
    val authorAvatarUrl: String = "",
    val anonymous: Boolean = false,
    /** 0 = 无 / down，1 = up；点赞接口用 vote 字符串读写。 */
    val voteState: Int = 0,
    val voteCount: Int = 0,
    val thanked: Boolean = false,
    val thanksCount: Int = 0,
    val reactions: ReactionState = ReactionState(),
    /** 当前登录用户是否为作者（只有作者能删）。服务端字段不统一时按 userName 比对。 */
    val isMine: Boolean = false,
)

data class CommentPage(
    val comments: List<Comment>,
    /** 第一页才有的优质评论。 */
    val niceComments: List<Comment> = emptyList(),
    val pagination: Pagination?,
)

// ───────────────────────── 文章互动（P0-5） ─────────────────────────

/** GET /articles/{id}?includeInteractions=true 的 interactions。缺字段表示该项没拿到。 */
data class ArticleInteractions(
    val vote: String = "",
    val thanked: Boolean = false,
    val subscribed: Boolean = false,
    val collected: Boolean = false,
    val reactions: ReactionState = ReactionState(),
)

// ───────────────────────── 红包（P0-3） ─────────────────────────

/** GET /chat/red-packet-types 的一个红包类型目录项。 */
data class RedPacketType(
    val type: String,
    val name: String = "",
    val minMoney: Int = 0,
    val maxMoney: Int = 0,
    val minCount: Int = 0,
    val maxCount: Int = 0,
)

/**
 * GET /chat/red-packets/{id} 的详情。
 *
 * 领取记录在 claims 里，猜拳红包每条 claim 带 gesture（0 石头 / 1 剪刀 / 2 布）与输赢。
 */
data class RedPacketDetail(
    val id: String,
    val type: String = "random",
    val message: String = "",
    val money: Int = 0,
    val count: Int = 0,
    val got: Int = 0,
    /** 拼手气 / 心跳的每人金额在 claims 里；average 是每份固定额。 */
    val averageMoney: Int = 0,
    val senderName: String = "",
    val senderUserName: String = "",
    val claims: List<RedPacketClaim> = emptyList(),
    /** 当前账号已领过（claims 里能找到自己，或服务端直接给字段）。 */
    val claimedByMe: Boolean = false,
    /** 本次领到的金额；没领过为 null。 */
    val myClaimAmount: Int? = null,
)

data class RedPacketClaim(
    val userName: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    /** 领取积分；心跳/猜拳可为 0 或负数。 */
    val amount: Int = 0,
    /** 领取时间（毫秒）；没有就 0。 */
    val claimedAt: Long = 0,
    /** 猜拳红包：0 石头 / 1 剪刀 / 2 布；非猜拳为 null。 */
    val gesture: Int? = null,
    /** 猜拳输赢：win / lose / tie 或中文描述。 */
    val result: String = "",
)

// ───────────────────────── 私信（P0-8） ─────────────────────────

/** GET /me/conversations 单条会话。 */
data class Conversation(
    /** peerId = 对方的用户 ID，会话详情按它取消息。 */
    val peerId: String,
    val peerUserName: String = "",
    val peerName: String = "",
    val peerAvatarUrl: String = "",
    val lastMessagePreview: String = "",
    val lastMessageAt: Long = 0,
    /** 最新一条是否自己发的；对齐 UniApp `isSelfSender`，列表预览前缀「我: 」。 */
    val lastMessageFromMe: Boolean = false,
    val unreadCount: Int = 0,
    val available: Boolean = true,
    /** 对方在线；接口没给就 null，列表不显示在线标。 */
    val peerOnline: Boolean? = null,
)

/** GET /me/conversations/{peerId}/messages 单条私信。 */
data class PrivateMessage(
    val id: String,
    val fromMe: Boolean,
    val content: String,
    val contentHtml: String = "",
    val sentAt: Long = 0,
    val peerId: String = "",
    val peerName: String = "",
    val peerAvatarUrl: String = "",
)

data class PrivateMessagePage(
    val messages: List<PrivateMessage>,
    val hasMore: Boolean = false,
    val nextBefore: Long? = null,
)

// ───────────────────────── 清风明月（P0-9） ─────────────────────────

/** 发布清风明月时的校验常量：正文 1–512 字符。 */
const val BreezemoonMaxLength = 512

// ───────────────────────── 注册（P0-10） ─────────────────────────

/** GET /auth/registration-options —— 注册开关与邀请要求。 */
data class RegistrationOptions(
    /** 平台是否开放注册。 */
    val registrationAvailable: Boolean = false,
    /** 是否需要邀请码。 */
    val invitationRequired: Boolean = false,
)

// ───────────────────────── 检查更新（P0-11） ─────────────────────────

/** GitHub Releases 最新一条的解析结果。 */
data class UpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    /** Release 网页地址；应用内下载失败时回落浏览器打开。 */
    val htmlUrl: String,
    /** APK 直链（`browser_download_url`）；没有则只能走网页。 */
    val apkUrl: String? = null,
)

/** 版本比较：三段式 `3.0.0`。left > right 返回 true；解析失败按相等处理。 */
fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").split('.').map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
    val l = parts(latest)
    val r = parts(current)
    for (i in 0 until maxOf(l.size, r.size)) {
        val a = l.getOrElse(i) { 0 }
        val b = r.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}
