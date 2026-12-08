# 摸鱼派 3.0 功能对齐与开发优先级

> 基准版本：**1.2.4**（uni-app / HBuilderX，`E:\kaifa\uni-app\fishpai`）
> 目标版本：**3.0**（原生 Compose，`D:\Tools\fishpiX\android`，当前 0.1.0）
> 编写日期：2026-12-06（16:35 修订：新增 P0-0 数据底座 + 第 10 节「基础架构补齐」）
> 分发方式：**GitHub Releases 直接分发 APK，不上架应用商店**
> 项目性质：摸鱼派（fishpi.cn）的**第三方开源公益客户端**，非商业项目，无服务器与运营预算；后续可能移交官方维护。

---

## 0. 一句话结论（2026-12-07 重写）

**P0-1 ~ P0-11 全部落地，3.0 已经是「能完整玩一遍」的社区客户端**：聊天室能发图/引用/@/撤回/发红包，文章能评论/点赞/感谢/表态/发帖，私信能聊能转账，清风明月能看能发，注册与检查更新都通了，P1 四件（通知批量已读、签到+昨日奖励、文章热度、聊天小尾巴）也补齐。

剩下的缺口集中在两处：

1. **数据底座（P0-0）还没做**：没有 Room 本地缓存，冷启动全靠重拉；应用内实时只连了 `chat` 一个频道，`notifications` / `messages` / `article` / `breezemoons` 四个频道未接，别人 @ 你、评论你、给你转账仍需手动切通知页。
2. **一批低频功能未做**：标签帖子页、资料编辑/换头像、表情包增删改、思过崖、音乐卡片播放器、弹幕、日历卡片、趣味 API、文章收藏/订阅的写操作、打赏解锁隐藏内容。

原结论里「只读 + 纯文字聊天」的判断已过期，保留在此仅作历史：

> （历史）3.0 的阅读与浏览骨架优于 1.x，但几乎所有主动操作都还没做。

### P0-0 数据底座：仍然缺（下面两段写于 12-06，问题依旧）

- **缓存**：全应用只有 `SharedPreferences` 存 token / cookie / 主题，**没有 Room、没有 DataStore**。冷启动、Activity 重建、进程被杀后重进，聊天 30 条、通知五类、文章四类、个人资料全部重新请求；断线重连触发的 `SyncRequired` 也是整窗重拉。图片有 Coil 磁盘缓存，文字一条都没有。
- **实时**：WebSocket 只订阅了 `chat` 一个频道，且只解析聊天室帧。**别人 @ 你、给你评论、给你转账，必须手动切到通知 tab 才会拉取**。服务端其实已提供 `notifications` / `messages` / `article` / `breezemoons` 四个频道，一个都没接。

这两项都不属于「某个页面缺功能」，而是**数据底座缺失**，越晚做越贵：等评论、私信、清风都写完再回头加缓存，等于把每个 ViewModel 重写一遍。

### 排序依据

1. **打开频次**：聊天室是主壳第一个 tab，用户每天第一眼就是它；文章是第二落点。
2. **缺失感知**：1.x 用户在聊天室发图、发红包、@人、撤回是肌肉记忆，缺一项立刻被发现；文章打赏、置顶属于低频操作，缺了不容易察觉。
3. **依赖复用**：上传管线被「聊天发图 / 发帖插图 / 换头像」三处共用，先做一次即可复用到后两处；同理，缓存层与实时层被**所有**模块共用，必须先落地。
4. **改造代价随时间上涨**：缓存要改的是 Repository 的返回形态（一次性值 → Flow），每多写一个模块，就多一处返工。实时同理，等四个页面各自写轮询再合并，成本翻倍。
5. **流量与弱网**：摸鱼派用户在通勤、地铁、电梯里刷，弱网下「先出缓存再刷新」和「一直转圈」是两种产品。

上一版把聊天室当成「文本发送已完成」的模块，把发图、红包、长按菜单压到 P1，是判断失误。本版已修正：**聊天室三项进入 P0，并排在文章之前**。

**本版（16:20）新增 P0-0「数据底座：本地缓存 + 应用内实时」，排在最前**。理由不是它「更显眼」，而是它决定后面每一项怎么落地：缓存要改 Repository 的返回形态，实时要统一收口到 `RealtimeHub`，越晚做返工越多。

---

## 1. 现状总览

图例：✅ 已完成　⚠️ 部分完成 / 只读　❌ 未开始　⏸ 移交官方后再做

| 模块 | 功能 | 1.x | 3.0 现状 |
|---|---|---|---|
| 账号 | 账号密码登录 | ✅ | ✅ |
| 账号 | 两步验证（MFA） | ✅ | ✅ |
| 账号 | 注册（短信验证码 + 邀请码） | ✅ | ✅ |
| 账号 | 隐私政策 / 用户协议弹窗 | ✅ | ⏸ |
| 账号 | 修改资料 / 更换头像 | ✅ | ❌ |
| 账号 | 扫码登录网页端 | ✅ | ❌ |
| 账号 | 退出登录 | ✅ | ✅ |
| 首页 | 日历卡片 | ✅ | ❌ |
| 首页 | 摸鱼周报快捷发帖 | ✅ | ❌ |
| 首页 | 活跃度 + 每日签到 | ✅ | ✅ |
| 首页 | 昨日活跃奖励领取 | ✅ | ✅ |
| 首页 | 鱼游活动页（WebView） | ✅ | ❌ |
| 首页 | 趣味 API（短视频 / 黑丝 / 舔狗日记 / 摸鱼日报） | ✅ | ❌ |
| 文章 | 四分类列表（最近 / 优选 / 热门 / 最近回复） | ✅ | ✅ |
| 文章 | 文章搜索 | ❌ | ✅（3.0 新增） |
| 文章 | 标签帖子页（5 种排序） | ✅ | ❌ |
| 文章 | 详情渲染（Markdown / 图片 / 视频） | ✅ | ✅ |
| 文章 | 思绪帖降级展示 | ⚠️ 播放器 | ⚠️ 文本提示 |
| 文章 | 在线阅读人数 | ✅ | ❌ |
| 文章 | 点赞文章 | ✅ | ✅ |
| 文章 | 打赏解锁隐藏内容 | ✅ | ❌ |
| 文章 | 感谢作者（扣积分） | ✅ | ✅ |
| 文章 | 置顶 / 取消置顶 | ✅ | ❌ |
| 文章 | Emoji reaction | ✅ 可提交 | ✅ |
| 文章 | 评论列表 + 优质评论 + 排序 | ✅ | ✅ |
| 文章 | 发表 / 回复 / 删除评论 | ✅ | ✅ |
| 文章 | 感谢评论 / 点赞评论 | ✅ | ✅ |
| 文章 | 发帖 / 编辑帖子 | ✅ | ✅ |
| 文章 | 草稿（本地草稿箱 + 服务端草稿） | ✅ | ⚠️ 仅本地自动草稿 |
| 文章 | 图片 / 视频上传 | ✅ | ⚠️ 正文仅支持外链图片 |
| 文章 | 收藏 / 订阅 / 专栏 | ❌ | ⚠️ 只读（3.0 新增入口） |
| 聊天 | 实时消息 + 历史分页 + 贴底滚动 | ✅ | ✅ |
| 聊天 | 在线用户列表 | ✅ | ✅ |
| 聊天 | 话题查看 / 修改 | ✅ | ✅ |
| 聊天 | 表情选择（系统 + 自定义） | ✅ | ✅ |
| 聊天 | 发送图片 / 拍照 | ✅ | ✅ |
| 聊天 | 复制 / 引用消息 | ✅ | ✅ |
| 聊天 | @ 用户 | ✅ | ✅ |
| 聊天 | 撤回消息 | ✅ | ✅ |
| 聊天 | 小尾巴（显示 + 设置） | ✅ | ✅ |
| 聊天 | 红包（5 种类型）发送 | ✅ | ✅ |
| 聊天 | 红包详情与领取记录 | ✅ | ✅（点开即拆） |
| 聊天 | 音乐卡片 + 播放器 | ✅ | ❌（占位） |
| 聊天 | 弹幕提示 | ✅ | ❌ |
| 聊天 | 表情包分组管理（增删改 / 上传） | ✅ | ⚠️ 只读 |
| 聊天 | 思过崖（禁言名单） | ✅ | ❌（占位） |
| 私信 | 会话列表 + 未读红点 | ✅ | ✅ |
| 私信 | 会话详情 + 表情 + 转账 | ✅ | ✅ |
| 私信 | 积分转账 | ✅ | ✅ |
| 清风明月 | 全局列表 | ✅ | ✅ |
| 清风明月 | 发布 | ✅ | ✅ |
| 通知 | 五类分类（积分 / 评论 / 回复 / @ / 关注） | ✅ | ✅ |
| 通知 | 未读数 | ✅ | ✅ |
| 通知 | 单条已读 | ✅ | ✅ |
| 通知 | 全部已读 / 按类已读 | ✅ | ✅（全部已读） |
| 个人 | 我的帖子 | ✅ | ✅ |
| 个人 | 勋章墙 | ✅ | ✅ |
| 个人 | 关注 / 粉丝数 | ✅ | ✅ |
| 个人 | 关注 / 取关操作 | ✅ | ✅ |
| 个人 | 会员 VIP | ❌ | ✅（3.0 新增） |
| 个人 | 我的内容八入口 | ❌ | ✅（3.0 新增） |
| 个人 | 他人主页（帖子 / 清风 / 评论 / 粉丝 / 关注 / 勋章） | ⚠️ 两 Tab | ✅ |
| 系统 | 检查更新 | ✅ | ✅（GitHub 渠道） |
| 系统 | 关于 APP | ✅ | ✅ |
| 系统 | 问题反馈 | ✅ | ❌（改用 GitHub Issues） |
| 系统 | 主题切换 | ✅ | ✅ |
| 系统 | 图片查看器 | ✅ | ✅ |
| 系统 | 通用 WebView 容器 | ✅ | ❌ |
| 数据 | 内容本地缓存（聊天 / 文章 / 通知 / 资料） | ❌ 只有草稿与设置的 `uni.setStorage` | ❌ 只有 token / 主题 |
| 数据 | 应用内实时通知（@ / 评论 / 私信 / 转账） | ⚠️ 仅文章详情与私信两个 socket | ❌ 只连了 `chat` 频道 |
| 数据 | 弱网 / 离线可读已加载内容 | ❌ | ❌ |

---

## 1.5　2026-12-07 本轮快照（唯一权威进度）

### 本轮做完的

**导航结构定稿（用户拍板，勿回退）**
- 底部**四个 tab**：聊天室 / 文章 / 私信 / 我的。
- **清风明月不再是 tab**：改成聊天室右上角、刷新钮左边的一颗 `wind` 图标钮，点开是整页叠层（带返回栏 + 刷新），走 `ShellUiState.breezemoonVisible`，不在分页里。
- **通知不是 tab**：从「我的 → 通知中心」进，底部高亮回落到「我的」。

**文章**
- 列表**无感翻页**：滚到倒数第 3 条自动拉下一页，按 id 去重，底部只显示「正在加载…／已经到底啦」；搜索态不翻页。
- 详情底部**悬浮操作胶囊**：点赞 / 评论(带数) / 表态 / 感谢，四个都带文字标签；点「评论」滚到评论区直接弹输入框。
- 发帖页**整页重做**：分组卡片 + 填充式输入框 + 可点的分类/声明 chip + 自绘开关行（匿名、通知关注者、展示在列表、允许评论）+ 底部「取消 / 发布」。发布按钮不再静默变灰，校验失败在页面里写原因。
- 列表右下角发帖钮之前被底部导航盖住（只剩一道黄边），现按底部预留抬高。

**聊天室 / 红包**
- **点开红包即拆**：普通 / 专属 / 心跳拉到详情后自动领取，显示「拆开中… → 金额」；只有猜拳红包保留出拳这一步（按钮改叫「出拳开红包」）。已领/已领完有明确状态。
- `SheetToggleChip` 之前**根本没有 clickable**（发帖类型、声明、匿名开关、红包类型、猜拳手势全都点不动），本轮修好——这是「按钮一个都点不动」的根因。

**账号**
- 注册页整页重写：状态栏让位 + 卡片分组 + 三步流程 + 填充式输入框 + 顶部返回。

**新增文件/产物**
- `D://Tools//fishpiX//FishPiX-release.apk`（约 7MB，R8 + debug 签名）、`FishPiX-debug.apk`。
- `compileDebugKotlin` / `assembleRelease` 全绿；真机冒烟由用户自己做。

### 还没做（按优先级）

| 优先级 | 事项 | 说明 |
|---|---|---|
| P0-0 A | **Room 本地缓存** | 冷启动全量重拉；进程被杀后聊天/文章/通知/资料都从零开始 |
| P0-0 B | **实时四频道** | 只连 `chat`；`notifications` / `messages` / `article` / `breezemoons` 未接 |
| P1 | 表情包管理 | 增删改 / 上传，接口 10 个 |
| P1 | 资料编辑 + 换头像 | 需复用上传管线 |
| P1 | 标签帖子页 | 5 种排序 |
| P1 | 全局搜索 | 目前只有文章标题/摘要/标签的本地过滤 |
| P1 | 分享卡片 | 文章 / 聊天消息生成长图 |
| P2 | 音乐卡片播放器、弹幕、思过崖、日历卡片、趣味 API、WebView 容器 | 占位或未做 |
| P2 | 文章收藏 / 订阅的写操作、打赏解锁隐藏内容、文章阅读人数 | 只读或未做 |
| ⏸ | 隐私弹窗、系统推送、商店上架、埋点 | 移交官方后再做 |

### 已知遗留

- 文章列表首屏第一张（置顶）卡片顶部会压进顶栏下方的渐进模糊带里，视觉上像被切了一块（内容起始位置比模糊带底边高了约二十来 dp，待查 padding 与实测栏高的差值）。
- 详情悬浮胶囊四个动作的点击区 44dp 左右，手指偏粗时点「表态 / 感谢」容易误触隔壁，可按实测再放宽。

---

## 2. 现在马上要做（P0）

> 判定标准：不做，用户就无法完成一次社区核心闭环，或无法正常安装新版。
> 顺序即建议开发顺序。与商店、推送、合规相关的项**不在此列**，见第 6 节。

### P0-0　数据底座：本地缓存 + 应用内实时（所有模块的前置）

**为什么**：这不是「某个页面缺功能」，是**数据层缺两件基础设施**。现在每个 ViewModel 都是「进页面 → 全量请求 → 存内存 → 退出即丢」，每加一个模块就复制一遍这套逻辑；等评论、私信、清风都写完再回来改，等于全部返工。先把它做掉，后面的模块直接「读库 + 订阅事件」即可。

> 配套的另外 13 项基础能力（序列化、错误模型、outbox、Paginator、CI、测试、R8 keep……）见 **第 10 节**，与本节一起做成本最低。

**1.x 是什么情况**（先纠正一个常见误解）：1.x **也没有内容缓存**。它的 `uni.setStorage` 只存了草稿、日历设置、`userInfo`、隐私同意这类小状态；聊天记录、文章、通知全靠每次网络请求。所以这一项不是「对齐 1.x」，而是**3.0 要领先 1.x 的地方**。
1.x 唯一比 3.0 强的是实时：文章详情挂了 `article-channel`（在线人数 + reaction 实时），私信挂了 `chat-channel`；但**它同样没有全局通知实时**。

#### A. 本地缓存（Room）

**选型**：Room + KSP，不引 Hilt；`FishPiDatabase` 由 `AppContainer` 单例持有，`version = 1`、`exportSchema = true`、`fallbackToDestructiveMigration()`（缓存可丢，不值得写迁移）。

**表设计（统一用「原始 JSON + 索引列」）**：每个实体存 `payload TEXT`（`kotlinx.serialization` 原样序列化的响应 JSON），只把排序/过滤/计数需要的列提出来。这样服务端加字段**不需要迁移数据库**，改模型反序列化即可。

| 表 | 索引列 | 说明 |
|---|---|---|
| `chat_messages` | `oId` PK、`createdAt`、`sortKey`、`kind`、`pendingState` | 每房间保留最近 1000 条；`pendingState` = `sending / sent / failed`，用于本地乐观更新 |
| `articles` | `id` PK、`type`、`updatedAt`、`lastSeenAt` | 四个分类共用，`type` 建索引；`lastSeenAt` 供 LRU |
| `article_details` | `id` PK、`fetchedAt` | `content / contentHtml / contentFormat` 走 payload；详情页顺带存评论首屏 |
| `comments` | `id` PK、`articleId`、`createdAt` | 分页游标单独存 `keys` 表 |
| `notifications` | `id` PK、`type`、`hasRead`、`createdAt` | 五类共用一张表，按 `type` 过滤 |
| `conversations` / `dm_messages` | `peerId` / `id` PK、`createdAt` | 私信与通知含他人内容，见下方隐私说明 |
| `breezemoons` | `id` PK、`createdAt` | 全局流 |
| `profiles` | `userName` PK、`fetchedAt` | `Me` 与公开资料同表，`isSelf` 标记 |
| `keys` | `key` PK、`value` | 分页游标（聊天 `before`、文章 `p`）、各列表 `lastRefreshAt` |

**Repository 形态改造（这是重点）**
- 读：`fun chatMessages(): Flow<List<ChatMessage>>`（DAO 直接产 Flow），ViewModel 只 `collect`，不再在自己 state 里维护 `messages: List`。
- 写：`suspend fun refresh()` 拉网络 → 事务写库。**写入方只能是网络响应**，DB 永远是从属的缓存，不改变「REST 是唯一真相」这条铁律。
- 本地乐观更新（发消息 / 发评论）：先落 `pendingState=sending` 行 → 成功后用服务端返回的 `oId` 替换、置 `sent`；失败置 `failed`，点击可重试（复用原 `Idempotency-Key`）。
- 实时帧只唤 `refresh()`，**不接受帧内 payload 直接改库**（服务端多数帧就是 `{}`，也不该有两套真相）。

**首屏与刷新策略**
- **缓存命中即渲染**：有数据就不进全屏 loading，静默在后台刷新，回来用 LazyColumn 的稳定 `key` 做无跳动替换。
- 软 TTL（到点触发一次后台刷新，不影响展示）：文章列表 3 min、文章详情 30 min、评论 1 min、通知 2 min（有 WS 事件则立即刷）、个人资料 10 min、他人主页 5 min。
- 硬 TTL（超过视为陈旧，仍在 UI 上标「离线 / 需要联网更新」）：24 h。
- **不缓存**：在线用户列表（实时性要求高于省流量）。
- 断线重连触发的 `SyncRequired` 改为**按游标增量补拉**：聊天与私信接口都支持 `after=最后已知消息 ID`，只补新增；`after` 失败或游标过期再回退整窗重拉。消息游标与分页游标一起持久化进 `keys` 表。

**容量 / 清理 / 隐私**
- DB 上限 30 MB 或 5 万行，超限按 `lastSeenAt` LRU 淘汰；启动时低优先级 `VACUUM`。
- **退出登录**：清私信、通知、`profiles`；公开内容（文章、清风）保留。避免换账号时串号。
- `android:allowBackup="false"` + `dataExtractionRules` 排除 DB（否则聊天与私信会随系统备份进云端）。DB 本身不做加密（SQLCipher 会增加 ~2MB 与复杂度），在关于页「隐私说明」里写明「本地缓存仅存于应用私有目录，不含密码」。

#### B. 应用内实时（前台）

服务端 `GET /api/v3/realtime` 一共 **5 个频道**，现在只用了 1 个：

| 频道 | 票据接口 | 服务端帧 | 3.0 用途 |
|---|---|---|---|
| `chat` | `POST /api/v3/chat/realtime-ticket` | `chat.message.*` / `topic_changed` / `red_packet.claimed` / `presence.changed` | ✅ 已接 |
| `notifications` | `POST /api/v3/realtime/tickets` | `notifications.changed`，`data: {}` | **@ / 评论 / 回复 / 关注 / 积分变动 → 未读数 + banner** |
| `messages` | `POST /api/v3/me/messages/realtime-ticket` | `messages.changed`，`data: {}` | **私信 / 转账 → 会话未读 + banner** |
| `article` | `POST /api/v3/articles/{articleId}/realtime-ticket` | `article.changed`，`data.articleId` | 详情页评论与在线人数实时（按需挂载） |
| `breezemoons` | `POST /api/v3/breezemoons/realtime-ticket` | `breezemoons.changed`，`data: {}` | 清风流实时（按需） |

**架构**：把现有 `ChatRealtimeClient` 抽成 `RealtimeHub`，按频道维护连接：
- 共享一个 `OkHttpClient(readTimeout = 0)`；每频道独立 ticket → WS → `authenticate` → `ready` → 25 s `ping`。
- `ready` 之后与每次重连之后都发一次 `SyncRequired(channel)`；断线退避 3 s → 6 s → 12 s，上限 60 s（服务端 60 s 收不到 ping 会断，重连要重取票据）。
- **生命周期**：`ProcessLifecycleOwner` 的 `ON_START` 连接、`ON_STOP` 全部断开。不做后台保活、不引前台服务——这是「应用外无法控制」的边界，第 6 节已说明。
- 前台常驻连接数：`chat` + `notifications` + `messages` 三条；`article` 仅在详情页时挂载；`breezemoons` 仅在清风页挂载。实测确认服务端并发限制（文档只说「沿用连接限制」）。

**应用内通知的表现**（这是用户要的「应用里实时」）
- **顶部玻璃 banner**：`Glasmio` 玻璃条从顶栏下方滑入，3.5 s 自动收起，可点击直达（@ → 对应文章/评论；转账/私信 → 会话；红包 → 红包详情）。**必须放在 `overlayContent`**，别掉进 `sampledContent`。
- **tab 角标**：通知 tab、我的 tab（私信）显示未读数字，来源 = `unread-count` 接口 + 频道事件触发重读。
- **去重与克制**：同一 `id` 60 s 内不重复弹；用户正在该页面时不弹 banner，只静默更新列表；连续多条合并为「N 条新消息」。
- 收到 `notifications.changed` → 重读 `/me/notifications/unread-count`（必要时拉未读列表）→ 写库 → 用最新一条内容出 banner。**服务端帧不带内容，不要指望从帧里取标题。**

#### C. 验收标准

- 飞行模式冷启动：聊天室出上次缓存、文章可读、通知列表在（顶部标「离线」），不出现全屏错误。
- 弱网（限速 200 KB/s + 5% 丢包）：进聊天室 **300 ms 内出内容**，无白屏闪烁。
- 应用在前台时，另一账号 @ 我、给我转账：**3 s 内**顶部 banner + 角标 +1，点 banner 直达正确页面。
- 切后台 10 分钟再回前台：不重复全量拉取（看日志），未读能补齐。
- 冷启动到可交互的阻塞式网络请求：从当前约 10 个降到 **≤ 2**。
- 重度使用 7 天 DB < 30 MB；退出登录后私信/通知被清空。

---

### P0-1　聊天室 · 发图与拍照（含上传管线）

**为什么**：摸鱼派聊天室一半的内容是图（表情包、截图、斗图）。只能发文字，等于把聊天室最日常的玩法砍掉。顺带把上传管线做成公共能力，发帖插图与换头像直接复用。

**接口**
- 上传：`POST https://fishpi.cn/upload`，`multipart/form-data`，字段名 **`file[]`**，`formData.apiKey`；限制 20 MB、jpg/jpeg/png/gif/mp4；返回 `data.succMap[fileName] = url`
- 发送：`POST /chat-room/send`，`content` 直接用 Markdown 图片语法 `![](url)`，多图按行拼接
- 需要 `Idempotency-Key`（沿用现有发送逻辑）

**落点**
- 新增 `data/UploadRepository.kt`（供聊天、发帖、头像共用）
- `ui/ChatScreen.kt` 的「+」面板接相册（`PickVisualMedia`）与拍照（`TakePicture` + `FileProvider` 临时文件）
- 选图后先本地预览再上传，失败可重试，不阻塞输入框

**验收**：单图/多图发送成功、上传中显示占位与进度、失败提示可重试、发出后列表立即出现图片且能点开大图、不在主线程做压缩。

---

### P0-2　聊天室 · 消息长按菜单（复制 / 引用 / @ / 撤回）

**为什么**：1.x 用户长按消息就能复制、引用、@人，这是聊天室的基本操作层。3.0 现在没有任何长按手势，消息完全「只读」。

**行为与实现**
- **复制**：整段纯文本进剪贴板（Markdown 图片链接要还原成可读文本，或直接复制 URL）
- **引用**：1.x 的做法是拼 Markdown 引用块，不是 `replyToMessageId`：
  `\n\n##### 引用 @{userName} [↩](https://fishpi.cn/cr#chatroom{oId} "跳转至原消息")\n\n> {content}\n\n`
  3.0 直接沿用这套文本格式，兼容性最好；`ChatUiState` 里加一个 `quotedMessage`，输入区顶部显示引用条，可取消
- **@ 用户**：点消息头像/昵称的长按项，把 `@{userName} ` 插入输入框并聚焦
- **撤回**：`DELETE /chat-room/revoke/{oId}`，仅自己的消息可撤回，需二次确认；成功后本地移除或标记「已撤回」

**落点**：`ChatScreen.kt` 消息块改 `combinedClickable`，用 `GlasmioBottomSheet`（fitContent）做菜单；`ChatViewModel` 增加 `quote / revoke / atUser`。

**验收**：四种操作都可用的、引用发送后能跳回原消息、撤回后双方视图一致、长按不误触图片查看器。

---

### P0-3　聊天室 · 红包（发送 5 种 + 领取 + 详情记录）

**为什么**：红包是摸鱼派聊天室的核心玩法，也是社区特色。3.0 现在只能看卡片、领别人的，**不能发**——上线后会被立刻吐槽。

**红包类型**：拼手气 `random` / 平分 `average` / 专属 `specify` / 心跳 `heartbeat` / 猜拳 `rockPaperScissors`

**发送载荷**（这是 1.x 验证过、服务端认的格式，走普通发消息接口）
```
[redpacket]{"type":"random","money":"32","count":"5","msg":"摸鱼者，事竟成！"}[/redpacket]
```
- 专属红包追加 `recivers`（**注意服务端字段就是拼错的 `recivers`**，不是 receivers）
- 猜拳红包追加 `gesture`（0 石头 / 1 剪刀 / 2 布）
- 校验：总积分 **≥ 32**；心跳红包个数 **≥ 5**；专属红包个数 = 接收人数
- 接口：`POST /chat-room/send`（content 为上面的字符串）；猜拳税费由服务端计算，前端不要重复扣

**领取**：`POST /chat-room/red-packet/open` `{ oId, gesture }`（猜拳红包必须带手势，其他类型可不传）

**详情页**：从消息卡片里的红包数据读类型、总金额、个数、领取记录；猜拳红包要展示每个领取者的手势与输赢结果。

**落点**：新增 `ui/RedPacketComposer.kt`（类型选择 / 金额 / 个数 / 留言 / 接收人选择 / 猜拳手势）+ `ui/RedPacketDetailScreen.kt`；`ChatActionsSheet` 里「发红包」从占位改为真实入口。

**验收**：5 种类型都能发、余额不足有明确提示、发出后聊天室立即出现卡片、领取后状态刷新（本地 + WS 事件都要处理）、详情页能翻领取记录。

---

### P0-4　文章 · 评论区（读 + 写）

**为什么**：文章详情目前只有正文，用户看完既看不到讨论也发不了言，等于把社区最核心的互动面砍掉了。1.x 详情页一半的代码都在评论上。

**接口**
- 列表：`GET /api/comment/{articleId}?p=1`（`data.comments` + `data.pagination`；第一页额外返回 `articleNiceComment` 优质评论）
- 发表：`POST /comment` `{ articleId, commentContent }`
- 回复：`POST /comment` 追加 `commentOriginalCommentId`
- 删除：`POST /comment/{commentId}/remove`
- 感谢：`POST /comment/thank` `{ commentId }`（不可取消，扣 15 分，不能感谢自己）
- 点赞：`POST /vote/up/comment` `{ dataId }`
- 表情：`POST /comment/reaction` `{ commentId, groupType, value }`（重复提交同值 = 取消）

**落点**：`ui/ArticleDetailScreen.kt` 正文下方新增评论分区；`state/ViewModels.kt` 新增 `CommentViewModel`；`data/FishpiApi.kt` 补 6 个方法。

**验收**：能翻页、能发、能回复、能删自己的、感谢与点赞有二次确认、reaction 能选中/取消、未登录点击弹登录提示（对齐 1.x 交互）。

---

### P0-5　文章 · 点赞 / 感谢 / reaction

**为什么**：1.x 详情页底部操作条的三个高频动作。缺了它，文章只能「读」。

**接口**
- 点赞：`POST /vote/up/article` `{ dataId }`
- 感谢：`POST /article/thank?articleId=`
- 反应：`POST /article/reaction` `{ articleId, groupType, value }`

**落点**：详情页底部玻璃操作条（`GlasmioBottomToolbar`）+ 顶部作者行。

**验收**：状态即时回写、积分不足有明确提示、reaction 选中/取消与数量同步。

> **打赏解锁**与**置顶**属低频 + 权限场景，已移到 P1：不影响「读—互动」主链路，缺了也不容易被感知。

---

### P0-6　发帖 + 草稿

**为什么**：不能发帖，3.0 就永远只是「读者端」。上传管线在 P0-1 已建好，这里直接复用。

**接口**
- 发帖：`POST /article`，字段照 1.x：
  `articleTitle` `articleContent` `articleTags`（逗号分隔，≤4 个） `articleType` `articleShowInList` `articleCommentable` `articleAnonymous` `articleNotifyFollowers` `articleRewardContent` `articleRewardPoint` `isGoodArticle` `articleIsOriginal`
- 编辑：`PUT /article/{articleId}`
- 插图：复用 P0-1 的 `/upload`

**落点**：新增 `ArticleEditorScreen.kt` + Markdown 编辑器（等宽、可预览）；图片走系统相册选择器，压缩后再传。

**验收**：标题/正文必填校验、标签上限 4、草稿自动保存（每 5 秒或失焦）、发布成功后跳详情、失败保留内容不清空。

---

### P0-7　关注 / 取关

**为什么**：他人主页的关注数、粉丝数、我的关注列表都已存在，唯独没有「点一下关注」。这直接卡住通知里的 `following` 类型和关注流。

**接口**：`POST /follow/user` `{ followingId }`、`POST /unfollow/user` `{ followingId }`

**落点**：`ui/UserProfileScreen.kt` 头部按钮（现在是静态提示文案）；`ui/ProfileScreen.kt` 的关注/粉丝数字可点进列表（列表已实现）。

**验收**：按钮状态切换有乐观更新 + 失败回滚；自己主页不显示关注按钮；取关有确认。

---

### P0-8　私信（会话列表 + 会话详情 + 转账）

**为什么**：1.x 有独立的「消息」入口与浮动聊天室入口，私信是社区关系沉淀的主要通道。3.0 目前只有公共聊天室。

**接口**
- 列表：`GET /chat/get-list`
- 详情：`GET /chat/get-message?toUser=&page=&pageSize=20`
- 发送：`POST /chat/send` `{ username, content }`
- 未读：`GET /chat/has-unread`
- 已读：`GET /chat/mark-as-read?fromUser=`
- 转账：`POST /point/transfer` `{ userName, amount, memo }`

**落点**：聊天室顶栏加「私信」入口；新增 `DirectMessageScreen.kt`（复用聊天气泡与表情组件）；底栏 tab 的未读角标（本地轮询，不依赖推送）。

**验收**：未读红点、进入会话自动已读、发送失败可重试（复用 `Idempotency-Key`）。

---

### P0-9　清风明月（全局流 + 发布 + 入口）

**为什么**：1.x 的四种内容形态之一是短动态，3.0 只在他人主页能看到列表，自己既看不到全局流也发不了。

**接口**
- 全局：`GET /api/breezemoons?p=&size=20`
- 发布：`POST /breezemoon` `{ breezemoonContent }`
- 用户维度：已有（3.0 已接）

**落点**：文章 tab 增加分段（文章 / 清风），或作为首页第二屏。发布用底部弹层（`GlasmioBottomSheet`）。

**验收**：发布后列表插入顶部、字数限制与服务端一致、支持话题标签渲染（移植 1.x `formatContent` 的逻辑）。

---

### P0-10　注册（短信验证码 + 邀请码）

**为什么**：现在 3.0 只能登录，新用户必须去网页注册再回来，这是最容易被卡死的一步。注册走摸鱼派官方接口，不需要我们提供任何服务端能力。

**接口**
- 注册：`POST /register`（手机号等）
- 验证：`GET /verify?code=`
- 完成：`POST /register2?r={邀请人}`（设置用户名/密码/邮箱）

**落点**：`ui/LoginScreen.kt` 增加「注册」入口 → 新增 `RegisterScreen.kt` 三步流程。

**验收**：验证码倒计时、邀请码可空、注册成功自动登录进主壳。

> 隐私协议与用户协议弹窗**不在本项范围**：本项目不收个人信息、不做数据分析，首次启动以「关于页说明」代替正式合规弹窗，正式版留到移交官方（见第 6 节）。

---

### P0-11　检查更新（GitHub 通道）

**为什么**：不上商店，GitHub 是唯一分发渠道，这条链路直接决定用户能不能拿到新版。

**做法**
- 不做应用内下载与静默安装，不申请 `REQUEST_INSTALL_PACKAGES`。
- 启动时（24 小时限频）请求 GitHub Releases API，取最新 `tag_name` 与当前 `BuildConfig.VERSION_NAME` 比较；有新版本弹窗：版本号 + `body` 更新说明 + 「前往下载」按钮，用 `CustomTabs` 打开 Release 页。
- 请求公开仓库无需 token；注意未认证有速率限制，24 小时限频足够。
- 版本比较沿用三段式（`3.0.0` 而非 `3.0`），与 1.x 规则一致，便于以后若接回官方版本服务也无缝。
- Release 页提供 APK 直链与「请先卸载旧版」的说明（3.0 与 1.x 包名不同，无法覆盖）。

**落点**：新增 `data/UpdateChecker.kt` + `ui/AboutScreen.kt`；`BuildConfig.VERSION_NAME` 作为当前版本。

**验收**：无网不崩、限频生效、点击跳转正确、关于页显示版本号与项目主页链接。

---

## 3. 可以留在后面做（P1）

> 这些是「1.x 有、体验重要，但不阻塞核心闭环」，放在 P0 全部合并之后。
> 原表中的「离线缓存」「消息未读角标」已升入 **P0-0**（它们是底座，不是补丁）。

| 项 | 说明 | 关键接口 / 落点 |
|---|---|---|
| 小尾巴设置页 | 3.0 只显示，不能配。1.x 三种模式：自定义 / 活跃度 / 每日一句，发送时拼 `\n\n >内容` | 本地存储 + 发送前拼接 |
| 表情包管理 | 分组创建/改名/删除、加删表情、上传 URL、迁移 | Emoji V2 共 10 个接口 |
| 文章打赏解锁 | 展示 `articleRewardContent`，扣积分后解锁 | `POST /article/reward?articleId=` |
| 文章置顶 / 取消置顶 | 作者与管理员权限，权限不足由服务端拒 | `POST /article/stick?articleId=` |
| 标签帖子页 | 标签 chip 现在不可点；5 种排序 | `/api/articles/tag/{tagURI}`、`/hot` `/good` `/reply` `/perfect` |
| 在线阅读人数 | 详情页展示「N 人正在阅读」 | `GET /api/article/heat/{articleId}` |
| 通知全部已读 / 按类已读 | 现在只能逐条 | `GET /notifications/all-read`、`/notifications/make-read/{type}` |
| 资料编辑 + 头像上传 | 昵称、签名、城市、头像（上传复用 P0-1） | `PUT /api/user`、`POST /settings/avatar` |
| 分享卡片 | 生成文章分享图（二维码 + 标题），便于发群 | 本地绘制，无需接口 |
| 关于页 | 项目介绍、作者、开源协议、GitHub 链接、免责说明 | 静态页，配合 P0-11 |
| 签到与昨日奖励 | 3.0 目前只读，补齐签到与领取动作 | `/user/checkedIn`、`/activity/yesterday-liveness-reward-api` |

---

## 4. 可以不做（P2）

> 明确不做，避免把工期耗在低价值或与项目定位不符的边角上。

| 项 | 不做的理由 |
|---|---|
| **1.x 原地升级通道**（`plus.runtime.install`） | 已决定走 GitHub 提示重下。包名与签名都不同，硬做要么装成两个 App，要么覆盖失败。 |
| **趣味 API**（小姐姐短视频 / 黑丝 / 舔狗日记） | 第三方接口 `api.dwo.cc`，内容与摸鱼派社区调性无关；开源公益项目内置这类接口既无必要也不合适。 |
| **鱼游活动页 WebView** | 纯外链，用 `CustomTabs` 打开浏览器即可，不值得为它维护 WebView 容器。 |
| **日历卡片** | 1.x 的日历是纯装饰（节日/周末文案），信息价值低于签到卡，且 3.0 已有签到。 |
| **摸鱼周报快捷发帖** | 本质是「带预设标题/标签的发帖」，P0-6 完成后用一个发帖模板即可覆盖，不必单独页面。 |
| **弹幕提示（Barrager）** | 聊天室内横幅动效，实现成本高、收益低，且与 Liquid Glass 的克制风格冲突。 |
| **音乐卡片 + 播放器** | 聊天里贴音乐链接已能表达；音频焦点、后台播放、版权都是长期维护负担。若确有需求再单独排期。 |
| **扫码登录网页端** | 使用频次极低（1.x 里也只是个小按钮），让用户去网页端登录即可。 |
| **MBTI 外链等个人页外链** | 纯跳转，`CustomTabs` 打开即可，不必专门做入口。 |
| **思过崖（禁言名单）** | 管理向功能，普通用户几乎不看；接口保留，UI 后置到「聊天设置」里再说。 |
| **自建问题反馈系统** | 1.x 依赖自建后端，开源项目没有这个预算；直接用 GitHub Issues 承接（关于页给入口）。 |
| **通用 WebView 容器** | 站内所有外链都可用 `CustomTabs`，不引入 WebView 可减少一类安全与性能问题。 |

---

## 5. 3.0 要新增的功能（1.x 没有）

按「投入小 / 感知强」排序，穿插在 P0 之后。**均已排除需要服务端或推送通道的能力。**

1. **全局搜索**：文章搜索已有，扩到「用户 / 标签 / 文章」三类聚合结果。
2. **草稿自动保存**：输入过程中本地落盘，冷启动可恢复（配合 P0-6）。
3. **桌面小组件**：签到状态 + 今日活跃度（纯本地读取，无需推送）。
4. **阅读体验**：字号调节、阅读进度、长文目录（从 Markdown 标题提取）。
5. **分享卡片**：文章生成带二维码的分享图，便于发到群里。
6. **液态玻璃动效打磨**：列表滚动视差、玻璃高光微动（低成本高质感）。
7. **桌面图标角标**：依赖系统通知（`NotificationChannel` + Android 13 通知权限），归第 6 节；**应用内**的 tab 角标与 banner 已在 P0-0。

> **推送通知**需要服务端与厂商通道（或 FCM），开源项目没有持续运营预算，故不列入 3.0，见第 6 节。

---

## 6. 移交官方后再做（⏸ 暂缓）

这些能力依赖「有稳定的服务端、有合规主体、有运营投入」，当前个人开源项目不具备条件。代码层面预留接口与文案位置，等移交时再落地。

| 项 | 为什么现在做不了 | 预留方式 |
|---|---|---|
| **隐私政策 / 用户协议弹窗** | 需要法律主体与正式文本；个人项目写正式合规文件意义不大 | 首次启动与关于页放「非官方客户端说明 + 数据仅用于登录摸鱼派」的简短免责声明 |
| **推送通知（应用外）** | 需要服务端下发与厂商通道接入（小米/华为/OPPO/vivo）或 FCM，个人项目无服务器与维护成本 | **应用内实时已在 P0-0 用 WebSocket 频道解决**；只剩「杀掉进程 / 后台时收到 @」这件事做不了。通知模型已分层，未来接推送只需替换入口 |
| **应用商店上架** | 需要主体资质、备案、软著与审核维护 | 保持包名与签名规范、权限最小化，未来可直接走审核 |
| **崩溃与埋点统计** | 第三方 SDK 涉及用户数据收集与隐私声明 | 不接入任何统计 SDK；问题靠用户 GitHub Issues 反馈 |
| **账号安全（改密 / 注销 / 设备管理）** | 依赖官方账号体系配合 | 引导至网页端处理 |
| **内容举报与审核后台** | 需要后台与人力 | 举报跳转网页端 |
| **多语言** | 维护成本，用户群为中文社区 | 文案集中管理，暂只做中文 |

---

## 7. 已经领先 1.x，不要重复做

以下 3.0 已完成且 1.x 没有，不要因为「对齐 1.x」而退回旧方案：

- 原生渲染 + Liquid Glass 视觉体系（1.x 是 uni-app 的普通卡片风）
- 文章搜索
- 会员 VIP 卡片
- 我的内容八入口（收藏 / 订阅 / 草稿 / 专栏 / 关注 / 关注标签 / 背包 / 积分流水）
- 他人主页三 Tab（帖子 / 清风 / 评论）+ 粉丝关注列表
- 我的动态聚合页
- 签到卡片细化（连续天数 / 活跃度百分比 / 阈值说明）
- Token 自动刷新 + 登录态持久化（1.x 只存 apiKey，过期即掉线）
- 富文本清洗（裸 HTML → Markdown，聊天与文章共用）
- 聊天消息幂等发送与失败重试
- 聊天室表现层（时间并入昵称行、连续消息合并、图片全屏查看、红包/音乐/天气卡片渲染）

---

## 8. 升级通道约定（已定）

- **不做**应用内下载安装 APK，不申请 `REQUEST_INSTALL_PACKAGES`。
- 版本信息来源：**GitHub Releases**（`tag_name` 作版本号，`body` 作更新说明）。
- 交互：发现新版本 → 弹窗（版本 / 说明 / 「前往下载」/「稍后」）→ `CustomTabs` 打开 Release 页面。
- 频率：启动检查 + 24 小时限频；关于页可手动检查。
- 3.0 与 1.x 包名不同（`com.fishpix.app` vs `cn.fishpi.app`），1.x 用户装 3.0 后两版共存，Release 说明必须写明「请先卸载旧版」。
- Release 附件只放 APK（必要时附 arm64 专用包），文件名带版本号，便于用户辨认。

---

## 9. 版本与发布约定

- 版本号三段式：`3.0.0`、`3.0.1`……（1.x 的版本比较函数只认三段，写两段会被判成「无更新」）。
- `versionCode`：从 **15** 起（1.x 最后一版是 14），正式包必须大于它。
- **签名**：当前 debug 签名仅内测。正式分发前必须生成并长期保存 release keystore —— 不上商店意味着没有平台代管证书，一旦丢失或更换，所有用户都必须卸载重装才能升级。keystore 与密码纳入密码管理器备份，CI 用 Secret 注入。
- 渠道：GitHub Releases 为唯一官方渠道；可自建镜像（网盘/Gitee Release）但版本号与签名必须一致。
- 发布前检查：`clean assembleRelease` → 装真机 → 聊天/文章四条主链路 → 包体与 ABI 核对 → Release 说明与 tag 一致。

---

## 10. 基础架构补齐（先还架构债）

> 判定标准：这项能力**被多个功能共用**、**越晚改越贵**、或者**缺失会导致数据错误/崩溃**，而不是"某个页面少个按钮"。
> 参照：Android 官方离线优先指南（本地数据源是 UI 的唯一读取源）、Now in Android 的 data/domain/ui 三层、以及 Paging 3 在聊天场景的公开失败案例。

### 10.1 现在就该做（和 P0-0 一起，成本最低）

> **进度（2026-12-06 已落地）**：第 **1、2、8、9、10、11** 项完成 ——
> `gradle/libs.versions.toml` 版本目录、`version.properties` 版本号单一来源（`-P` 可覆盖、`BuildConfig` 已开）、
> `kotlinx-serialization` + `AppJson.decodeJson`、`AppError` 结构化错误（`readableError` 已改为委托）、
> R8 keep 规则、GitHub Actions 骨架、**24 个单元测试全绿**。
> **release 包已在真机（Redmi K40 / Android 13）验证：**登录态跨版本保留、聊天室收发、
> 文章列表与详情、通知五类、我的页全部正常，`FATAL EXCEPTION` 为 0 —— R8 与 keep 规则未误裁。
> 剩余 3 / 4 / 5 / 6 / 7 / 12 / 13 随 P0-0 一起实现（3 属于 P0-0 的同步逻辑，4/5 是 P0-0 的配套件）。

| # | 缺的基础设施 | 现状 | 要做什么 / 为什么现在 |
|---|---|---|---|
| 1 | **统一序列化层** | `FishpiApi.kt` 里 **85 处手写 `JSONObject`、41 个 data class 全靠 `optXxx` 手工拼**；无 `kotlinx.serialization` | 引入 `kotlinx-serialization-json`，写一个 `inline fun <reified T> decode(json): T`；**新接口一律走它**，老接口按模块逐步迁移。评论/私信/红包/发帖/上传加起来还要再加 100+ 处解析，现在统一能省一半代码与一半字段容错 bug |
| 2 | **结构化错误模型** | 全应用 `error: String?` + 一个 `readableError()` 映射成中文 | 定义 `sealed AppError`：`Network`（可重试）、`Timeout`、`Auth`（引导重登）、`RateLimit`（带 retryAfter）、`Http(code)`、`Business(code,msg)`、`Parse`，附 `retryable: Boolean`。否则以后没法统一「自动重试」「429 退避」「登录失效跳转」 |
| 3 | **真实增量同步（`after` 游标）** | 断线重连、`SyncRequired` 一律 `refreshAll()`，整窗重拉 30 条 | **接口支持 `after`**（`GET /chat/messages`、`/me/conversations/{peerId}/messages` 都有 `before` 与 `after`，互斥）。把「已同步到的最大消息 ID」持久化，重连时 `after=lastId` 只补新增；失败再回退整窗。这是省流量与秒开的关键，且现在改成本最低 |
| 4 | **离线写队列（Outbox）** | 发消息失败只标 `failed`，用户手动重试；网络一断消息就丢 | 新增 `outbox` 表（`clientKey` 主键、`target`、`payload`、`idempotencyKey`、`attempts`、`state`），发送/评论/点赞/关注都先写队列，由 `WorkManager` 在网络恢复时重发，**复用原幂等键**。聊天类客户端的标准做法，也是"发出去不会丢"的唯一可靠实现 |
| 5 | **统一 Paginator（不用 Paging 3）** | 每处手写 `page / hasMore / loading / error`，聊天另外手写 `before` 前插与去重 | 抽一个 `Paginator<T>`：支持 `PageStrategy.Offset(p)` 与 `Cursor(before/after)` 两种；**按业务 ID 去重**（服务端 offset 分页在"边翻边有新内容"时必然漂移，会重复或漏项）。评论是 `view=flat/threads/replies + rootId` 的两段式分页，Paging 3 很难适配 |
| 6 | **网络状态监听** | `ACCESS_NETWORK_STATE` 权限已声明，但代码里 0 处使用 | `ConnectivityManager.NetworkCallback` → 全局 `isOnline: StateFlow`。用途：离线时直接读缓存不发请求、恢复时自动触发 outbox 与刷新、顶部显示离线条。没有它，「离线优先」只能靠 `catch IOException` 兜底 |
| 7 | **DataStore 替代 SharedPreferences** | 主题、Cookie、Token 全在 `SharedPreferences`（Token 加密存 prefs 是对的） | 非敏感设置（主题、字号、小尾巴、通知偏好、上次 tab）迁到 `DataStore`（Proto 或 Preferences），异步、无 ANR、可 Flow 观察。Token 继续留 Keystore + prefs |
| 8 | **版本目录 + 版本号注入** | **没有 `libs.versions.toml`**，依赖版本硬编码在 `build.gradle.kts`；`versionName` 手改 | 建 `gradle/libs.versions.toml`；`versionName/versionCode` 由单一常量或 `-PversionName=` 注入并暴露为 `BuildConfig`。检查更新与关于页都依赖它，手改迟早忘 |
| 9 | **R8 keep 规则** | `proguard-rules.pro` 只有两条 `-dontwarn` | 引入 serialization 后必须加 `-keepclassmembers class **$$serializer`、`-keep @Serializable class *` 等规则，否则 **release 包能编译、运行时必崩**（debug 正常，最容易漏测） |
| 10 | **CI：构建 + 测试 + 签名发布** | **无 `.github`**，全靠本机手工 `gradle assembleRelease` | GitHub Actions：push/PR 跑 `test` + `lint` + `assembleDebug`；打 tag 跑 `assembleRelease`，keystore 从 Secrets 还原，产物直接上传 Release。开源分发没有 CI 就等于每次发版都在赌 |
| 11 | **测试基线** | **无 `src/test`、无 `androidTest`**，10985 行零测试 | 先只测"纯函数与解析"：`normalizeRichText`（最容易错）、`parseChatMessage/parseArticleSummary`（用真实响应 JSON 做 fixture）、分页合并去重、红包载荷拼装、版本比较、相对时间。目标不是覆盖率，是**给即将新增的 12 个 P0 功能一张回归网** |
| 12 | **Compose 稳定性** | 0 处 `@Immutable/@Stable`，数据类里带 `List`/`Map` | 给 UI 模型标 `@Immutable`，`LazyColumn` 的 `items` 统一传 `key`（聊天用 `oId`，本地待发用 `clientKey`）。聊天每秒都在刷，不稳定会导致整列表重组、掉帧 |
| 13 | **日志与自诊断** | 只有 `Log`/`println`，崩溃后什么都拿不到 | 自写环形文件日志（`filesDir/logs/`，滚动 2 MB）+ `Thread.setDefaultUncaughtExceptionHandler` 落崩溃栈；关于页「导出诊断信息」→ 生成 txt 走系统分享。不接任何统计 SDK，靠用户附日志提 Issue |

### 10.2 结构上要预留、可以稍后做（P1）

| # | 项 | 现状 | 建议 |
|---|---|---|---|
| 14 | **Media3 视频播放** | 只有 `MediaPlayer` 播音乐卡（`ChatScreen`），文章里的 mp4 与思绪帖**直接降级成文字提示** | 引 `androidx.media3:media3-exoplayer` + `media3-ui-compose`（**1.11.1**，2026-11 稳定版，已有官方 Compose UI）。列表内自动播放策略、生命周期释放、音频焦点要一次定好，晚改成本高 |
| 15 | **WorkManager** | 无 | 承载 outbox 重发、草稿落盘、缓存修剪、更新检查（24h 限频）。与 P0-0 的缓存配合，不要自己写 `Timer` |
| 16 | **深链 / 站外打开** | 只有 LAUNCHER intent-filter | 自定义 scheme `fishpix://article/{id}` 等；站内 `fishpi.cn` 链接在自己的 WebView 之外一律 `CustomTabs`。**App Links 需要 fishpi.cn 放 `assetlinks.json`，我们没有该域控制权，不要指望** |
| 17 | **分享（Sharesheet）** | 无 | `ACTION_SEND` 分享文章/用户/聊天消息，P1 的分享卡片可复用 |
| 18 | **图片管线（上传前处理）** | 无 | 压缩（长边 ≤ 2048）、EXIF 旋转、HEIC 兼容、进度与取消、20 MB 预检。被聊天发图/发帖/头像三处共用，P0-1 必须一次做对 |
| 19 | **Baseline Profile + 启动优化** | 无 | Glasmio 多层模糊采样较重，冷启动有风险。用 `baselineprofile` 插件生成 + Macrobenchmark 量首帧，成本低、收益直接 |
| 20 | **无障碍 / 大屏 / 横屏** | `contentDescription` 仅 11 处；横屏、折叠屏、分屏未验证 | 补关键图片与按钮的描述、跟随系统字体缩放、`rememberSaveable` 保状态；大屏用 `WindowSizeClass` 做双栏（文章列表+详情） |
| 21 | **草稿与输入恢复** | 无 `SavedStateHandle`、仅 1 处 `rememberSaveable` | 输入中的聊天内容、发帖正文、评论草稿在进程死亡后可恢复；发帖草稿落 Room（配合 P0-6） |

### 10.3 明确不引入（引了反而欠债）

| 项 | 不引的理由 |
|---|---|
| **Hilt / Koin** | 单模块 11k 行、依赖十来个，`AppContainer` + `ViewModelProvider.Factory` 完全够用；Hilt 会带来 KSP、编译变慢、错误信息难读。等模块化或依赖爆炸再评估 |
| **模块化拆分（`:core:*` / `:feature:*`）** | 现在拆只会增加 Gradle 配置与 Glasmio 本地模块的耦合成本；先靠包边界（data/state/ui）守住依赖方向，**超过 3 万行再拆** |
| **Paging 3** | 聊天场景有三处硬伤：`PagingDataAdapter` 不支持 stable id（实时插入会跳/崩，StackOverflow 上有大量同类问题）、反向分页要靠 `reverseLayout` 绕、评论的 `threads/replies` 两段式分页无法用单一 `PagingSource` 表达。自建 `Paginator` 更可控 |
| **Retrofit** | 接口已手写 URL 与参数，OkHttp + 序列化解码器足够；引 Retrofit 只是多一层注解与反射 |
| **SQLCipher** | 增加 ~2 MB 与全库加解密开销；靠 `allowBackup=false` + 应用沙箱已能挡住主要风险，关于页写明即可 |
| **证书固定（Certificate Pinning）** | fishpi.cn 换证书就会把所有用户锁死在新版之外，开源项目没有强制升级通道，**绝对不要做** |
| **Firebase / Crashlytics / 埋点 SDK** | 涉数据收集与隐私声明，与"开源公益、无服务端"定位冲突；用第 13 项自建日志替代 |

### 10.4 已经就位，别重复造

- `allowBackup="false"` + `usesCleartextTraffic="false"` + `network_security_config`（只放行 `126.net` / `music.163.com` / `fishpi.cn` 的 http 媒体）
- `enableEdgeToEdge()` + `WindowInsets.statusBars/navigationBars/ime`（targetSdk 36 强制 edge-to-edge，已处理）
- **16 KB page size 已达标**：`libandroidx.graphics.path.so`、`libglasmio_liquid_menu_sdf.so` 的 LOAD 段对齐实测均为 16384，Android 15+ 的 16KB 设备不会加载失败
- Token AndroidKeyStore 加密 + `Authenticator` 静默刷新 + Cookie 持久化
- Coil `ImageLoaderFactory`（GIF/动态 WebP）+ Markdown `Coil2ImageTransformerImpl`
- 富文本清洗 `normalizeRichText()`、聊天幂等发送、贴底滚动与锚定

### 10.5 验收（架构基线）

- [ ] 断网发消息 → 进 outbox → 恢复网络自动发出，**不产生重复消息**（同幂等键）
- [ ] 断线 5 分钟后重连 → 只发 1 次 `after=lastId` 增量请求，不整窗重拉
- [x] `assembleRelease` 装真机：登录、聊天、文章详情、通知全通（验证 R8 + serialization keep 规则）
      — ✅ 2026-12-06 已在 Redmi K40 / Android 13 验证，含登录态跨版本保留与发送消息，0 崩溃
- [ ] 打 tag 后 GitHub Actions 自动产出可安装的签名 APK
- [x] `./gradlew test` 全绿，覆盖富文本、解析、分页去重 — 24 例全绿（分页去重待 P0-0 补）
- [ ] 冷启动到首帧 < 2 s（中端机），滚动不掉帧

---

## 附：P0 完成后的「可发布」定义

满足以下全部条件即可对外发 3.0 首个版本：

- [ ] **底座**：冷启动先出缓存再刷新；应用在前台时收到 @ / 评论 / 转账，3 秒内出 banner 与角标，点击直达
- [ ] **聊天室**：文本 / 图片 / 拍照发送，复制 / 引用 / @ / 撤回，红包发送与领取、详情记录，在线用户与话题
- [ ] **文章**：列表 / 详情 / 搜索 / 评论（读+写）/ 点赞 / 感谢 / reaction
- [ ] **生产**：发帖、图片上传、草稿自动保存、清风明月发布
- [ ] **关系**：关注 / 取关、私信、转账
- [ ] **进入**：注册可用（登录 → 注册 → 自动登录闭环）
- [ ] **升级**：GitHub 检查更新可用，关于页版本号与免责说明到位
- [ ] **架构基线**：第 10.5 节全绿（outbox 不重发、`after` 增量、release 包真机全通、CI 出签名包、测试全绿）
- [ ] **稳定**：冷启动 → 登录态恢复 → 弱网重试 → 断网可读缓存，崩溃日志可导出（无统计 SDK）。
