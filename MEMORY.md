# FishPiX 项目记忆（功能现状 / 待办清单）

> 这是**给人看的手写记忆**：记录「现在做到了哪、还差什么、为什么这么写」。
> 面向接手同事的上手说明见同目录 `README.md`。
> `.workbuddy/memory/` 是 AI 助手的工作记忆，与本文件无关，不要混着改。

- 最后更新：2026-12-05
- 当前可交付产物：`FishPiX-release.apk`（约 6.9MB，R8 混淆 + debug 签名，已在 Redmi K40 / Android 13 真机验证）
- 代码规模：`android/app/src/main/java/com/fishpix/app/` 约 8900 行 Kotlin（21 个源文件）

---

## 一、已完成的功能

### 1. 登录与会话
- 用户名/邮箱 + 密码登录，支持 **两步验证 mfaCode**。
- 登录 Cookie 与 accessToken 都落盘：token 用 AndroidKeyStore AES/GCM 加密后存 SharedPreferences（`fishpix_auth`），Cookie 存同一份 prefs。
- OkHttp `Authenticator` 在 401 时静默调 `POST /auth/refresh` 换新 token（加锁 + `X-FishPi-Token-Retried` 防并发/防循环）；续期失败才回登录页。
- 冷启动不会因为本地记录的 `expiresAt` 主动把用户踢回登录页（有效性交给服务端）。
- 登录限流（`too_many_attempts`，按出口 IP）有明确提示，**绝不自动重试**。
- 游客模式：可不登录浏览文章。

### 2. 主壳 / 导航 / 液态玻璃
- 四个大 tab：聊天室 / 文章 / 通知 / 我的，用 `HorizontalPager` 承载但**禁用手势滑动**，只认底部导航栏。
- 根布局一个 `GlasmioBackdropHost`：`sampledContent` 放可滚动内容，`overlayContent` 只放玻璃控件；顶栏是**整条渐进模糊玻璃带**（含状态栏区域）。
- 顶栏固定分类栏（文章 4 类 / 通知 5 类）与文章搜索框，列表滚动时它们不动。
- 聊天输入栏是玻璃胶囊；键盘弹起时底部导航栏自动收起。
- 分级系统返回栈（根级多个 `BackHandler`）：tab≠聊天室→回聊天室 / 搜索展开→收起 / 文章详情→关详情 / 用户页·我的内容→关闭 / 登录页(已进过主壳)→回主壳。冷启动未登录不拦截。
- 底部导航栏只在主壳四个 tab 显示；用户页、我的内容、文章详情、登录页都隐藏。

### 3. 聊天室
- 消息列表（REST 为唯一真相，WebSocket 实时帧只作为「重新同步」信号）。
- 左上角玻璃胶囊按钮「● 聊天室 (在线人数)」→ 打开在线用户弹窗；右上角刷新按钮。
- **无感加载历史消息**：滚动到顶部自动拉更早一批，用 key 锚定保持视觉位置不跳。
- 键盘弹起时消息贴底；关闭键盘回到底部。
- 消息正文走 **Markdown 渲染**（mikepenz 0.46.0），自定义气泡配色/排版/间距；`![alt](url)` 图片表情单独用 AsyncImage 渲染。
- 昵称后的标签**只保留会员 / 超级会员**（普通会员强调色、超级会员红色），其他标签不显示。
- 气泡外面下方有一行很小的「设备 · 时间」（10.5sp、页面浅灰字），随收发方向对齐。
- 自己发的消息客户端标识为 `Android/FishPiX`（显示成 `Android FishPiX`），不再是 web。
- 发送带 `Idempotency-Key`，失败重试复用原 key 与原 body。
- 头像 / 昵称可点击进入对方个人页。
- 表情面板：系统表情 + 我的表情（分组）两个 tab，高度约 300dp（接近输入法），点一下插入 `![名称](图片地址)`。
- **GIF / 动态 WebP 可播放**：`FishPiApplication` 实现 `ImageLoaderFactory` 并注册 `ImageDecoderDecoder`（依赖 `coil-gif:2.7.0`）。
- 红包 / 音乐 / 天气卡片只读展示；消息反应（reaction chip）只读展示。

### 4. 文章
- 四个分类：最新 / 优选 / 长篇 / 问答（`recent` / `perfect` / `long` / `qna`），分类栏固定在顶栏、页面可左右滑。
- 列表卡片：作者头像与昵称可点进个人页；底部元信息行**固定槽位**（作者 `weight(1f)`，时间 74dp / 浏览 58dp / 评论 44dp），不随作者名长度漂移。
- 详情：Markdown 正文（`contentFormat = markdown`）经 `normalizeRichText()` 清洗裸 HTML 后渲染，正文图片通过 `Coil2ImageTransformerImpl` 加载；`thought`（思绪帖）降级为提示 + 原文。
- 滚动到正文标题离开顶栏后，标题搬到顶栏。
- 文章搜索框：目前是**本地过滤**当前分类已加载的一页（未接服务端搜索接口）。

### 5. 通知
- 五个分类的列表、未读小圆点、未读总数（显示在顶栏标题）、点开标记已读。
- **点击通知只标记已读，不会跳到对应内容**（待办）。

### 6. 我的（个人主页）
- 资料卡：个性封面 `cardBg`、头像、昵称 + 会员徽标、在线/离线、`@username · No.编号`、角色/管理员徽标、简介、城市、累计在线、个人网址。
- 三指标：积分 / 连续签到 / 勋章数。
- 签到卡（只读状态，不执行签到）、会员卡（档位 / 到期 / 权益）、勋章。
- 「我的内容」八个入口：收藏、订阅、草稿、专栏、关注的人、关注的标签、背包、积分流水——每个点进去是真实接口列表页。
- 「我的动态」：文章 / 清风明月 / 评论 / 粉丝 / 关注五个 tab，与通用用户页一致，按 tab 懒加载。
- 设置分组：个人资料（空行）、功能与隐私（空行）、退出登录；「外观」三档分段控件（跟随系统 / 浅色 / 深色）落盘保存。

### 7. 通用用户个人页（点别人头像进入）
- 资料区：封面、头像、昵称、在线状态、用户名、编号、角色、简介、城市、累计在线、网址、积分、勋章。
- 五个 tab：文章 / 清风明月 / 评论 / 粉丝 / 关注。
- 评论 / 粉丝 / 关注在对方未公开时服务端返回 403，界面提示「对方没有公开这部分内容」（**这是隐私设置，不是 bug，不要绕过**）。
- 入口：聊天室头像与昵称、文章列表头像与作者名、关注/粉丝列表、我的内容里的用户行。

### 8. 我的内容列表页
- 收藏、订阅、草稿、专栏、关注的人、关注的标签、背包、积分流水。
- 背包 code 已映射中文名，处理了 `patchStart`（日期型数量）与 `sysCheckinRemain`。
- 真机验证过：收藏 0 项、积分流水 1170 项、背包 3 项、关注的人 2 项。

### 9. 主题与配色
- Glasmio 默认材质（背景 / 卡片 / 分隔线 / 玻璃色全部走库默认），主题只传强调色 `#F0D35E`（深色提亮 `#FFE27A`）。
- 气泡四色显式指定（收到：白 / 深灰；自己发：黑 / 白，深色反相），深色标志用 `LocalFishPiDark` 显式下发。
- 配色实现集中在 `ui/FishPiTheme.kt`。

### 10. 工具链与构建
- Gradle 9.7.1 / AGP 9.5.3 / Kotlin 2.4.21 / JDK 21 / Compose BOM 2026.09.00；minSdk 33、targetSdk 36、**compileSdk 37.1**（Glasmio AAR 硬要求）。
- SF Symbols 按需打包：`android/glasmio-icons/` 是本地源码副本，只打包「库模块自身 + app 源码引用到的符号」，assets 从 73MB 降到 0.75MB；release 开 R8 + 资源压缩，APK 约 6.9MB。
- ABI 实测含 arm64-v8a / armeabi-v7a / x86 / x86_64。
- 无线 ADB 装包流程可用（见 README 调试手册）。

---

## 二、上一轮 6 条待办 —— 已全部完成（2026-12-05）

1. **气泡「设备 · 时间」移到气泡外下方**（`ui/ChatScreen.kt`）：`MessageBubble` 只画正文，新增 `MessageMetaLine()` 另起一行画在气泡外面，颜色改走页面 `tertiaryContent`，按收发方向对齐。
2. **Markdown 引用统一弱化**（`ui/UiCommon.kt` + 三个渲染点）：**最终方案见「二·三」**——只改 `typography.quote` 无效（库只拿它画竖条）；现走 `QuietQuoteComponents` 覆写引用块 + 内部替换 typography，文字真正缩小变淡。`QuietQuoteDimens` / `QuietQuotePadding` 仍负责竖条 3dp→1dp、内边距收紧。
3. **「我的」页五个分区**（`ui/ProfileScreen.kt` + `state/ViewModels.kt`）：经历三版——① 内联 tab + 无限列表 → ② 五个入口行 → **③ 最终两组四列宫格 `ProfileFeatureGrid`**（动态 5 + 内容 8 共 13 个入口，各占两行）。点进去复用 `viewingUser` 通用用户页子页。`ProfileUiState.my*` 字段与 `ProfileViewModel.loadMySection()` 保留但已不再用于我的页展示。
4. **主题设置持久化**（`data/Session.kt` + `state/ViewModels.kt`）：新增 `ThemeMode{System,Light,Dark}` 与 `SettingsStore`（SharedPreferences `fishpix_settings`，`commit()` 同步落盘）；`ShellUiState.dark` 换成 `themeMode`，`ShellViewModel.setThemeMode()` 落盘并即时生效；`FishPiApp` 用 `isSystemInDarkTheme()` 解析「跟随系统」；「我的」页外观改成三档分段控件。
5. **子页隐藏底部导航栏**（`ui/FishPiApp.kt`）：`showNavBar = !subPageOpen && !detailOpen`，`GlasmioNavigationBar` 只在主壳四 tab 显示；`contentPadding.bottom` 同步从 96dp 导航占位降到 24dp，不再留空白。
6. **进入子页返回保留页面状态**（`ui/FishPiApp.kt`）：`sampledContent` 里的 `when` 替换改为「ShellContent 常驻 + 子页整页叠层」，聊天列表 / 文章分页的 `remember*` 状态不再被销毁；子页背景显式铺 `fishPiBackdropColor()` 盖住下层。

---

## 二·二、第二轮反馈修复（2026-12-05，用户实测后提出）

1. **引用再淡化**：`QuietQuoteTypography` alpha 0.65→0.42、字号 0.92→0.88×。
2. **「我的」页五个 tab 改入口行**：无限列表内联会把设置/外观/退出登录顶到几屏外，用户原话「有几百个文章呢是不是得滑动半天」。改成五个入口行，点击进 `viewingUser` 子页。
3. **文章详情滑不动 / 返回跳到文章列表 / 状态刷新**（同一根因）：详情原本嵌在 `ArticleScreen` 的 `HorizontalPager(userScrollEnabled=false)` 里。
   - 详情提出来做**全局叠层**：`ArticleScreen` 只管列表（删 `onBack/onDetailRetry/onDetailTitleVisible` 参数）；`ArticleDetailScreen` 改 `internal`，由 `FishPiApp` 在 sampledContent 里、子页之上叠渲染。
   - 所有 `onOpenArticle` 只 `openArticle`，**不再 `selectTab(AppTab.Articles)`** → 从「我的」进详情返回就回「我的」，文章列表一直在组合里不重建。
   - 顶栏 `showDetailBack = detailOpen`（不限定 tab），navigation 里详情返回钮提到最前（优先于子页返回），详情态隐藏聊天输入栏与子页刷新钮。
   - 详情滚动 `Column.verticalScroll` → `LazyColumn`（`contentPadding` 走参数，标题用 `positionInRoot().y < insetPx` 判断顶栏显隐）。
   - **真机仅验证到「引用淡化」「我的动态入口行」两项**；文章滚动/返回因设备上了密码锁未能自动验证，需解锁后补验。

---

## 二·三、第三轮修复（2026-12-05，用户：引用没效果 / 我的页按钮 / 重写详情 / 新消息强制贴底）

1. **引用弱化的真正根因**：multiplatform-markdown-renderer 0.46.0 的 `MarkdownBlockQuote.kt` 里 `typography.quote` **只用来画竖条颜色 + 算空行高度**；引用内部的段落/文字由 `MarkdownElement` 递归渲染，读 `LocalMarkdownTypography.current.paragraph/.text`。所以改 `quote` 永远看不到文字变化。`ui/UiCommon.kt` 现提供 `QuietQuoteComponents(typography, fallbackColor)`：用 `markdownComponents(blockQuote=...)` 覆写，在递归前 `CompositionLocalProvider(LocalMarkdownTypography provides QuietQuoteTypography(...))` 把 text/paragraph/quote 缩 0.82×、alpha×0.28，离开引用自动还原。三处调用都传 `components = QuietQuoteComponents(...)`。
2. **⚠️ 崩溃铁律**：`LocalMarkdownColors.current` **只在 Markdown 组件内部有 provider**。在 `Markdown(...)` 参数求值时读它会抛 `IllegalStateException: No local MarkdownColors`，应用启动即崩（真机验证抓到）。`QuietQuoteComponents` 的兜底色必须由调用方传入，绝不能在 composable 里读该 Local。
3. **我的页功能入口**：改成两组四列宫格（`ProfileFeatureGrid`，13 个入口各两行），删掉「个人资料」「功能与隐私」两个无 onClick 的死行；设置区只剩外观 + 退出登录。
4. **文章详情重写**：独立文件 `ui/ArticleDetailScreen.kt`（`ArticleScreens.kt` 里旧的已删）。单个 `LazyColumn`，header（徽标/大标题/作者）/ body（Markdown）/ footer（标签/发布信息/返回）各占 item；顶栏标题用**标题底边** `positionInRoot().y + height < topBarInset` 判断（不是顶边）；换文章 `scrollToItem(0)`；思绪帖降级原文。
5. **看历史时新消息不再强制贴底**（`ui/ChatScreen.kt`）：维护 `atBottom`（snapshotFlow 看最后可见项是否接近末尾）；首次加载 / 自己发的 / 用户本就在底部 → 贴底；否则只累计 `unseenCount`，显示「N 条新消息 · 回到最新」`PlainPillButton`，点击才滚到底。键盘 `imeInset` 贴底也加 `atBottom` 门禁（`rememberUpdatedState` 读最新值）。
6. **真机验证受阻**：adb 无线调试端口 38627 走网易 UU 远程通道；`pm disable-user com.netease.uuremote` 会把通道一起关掉导致设备 offline。**不要 disable UU 远程**。UU 远程还会周期性抢前台，导致 `am start` 后几秒内 app 被顶回桌面（不是崩溃）；装包前确认 `pm enable com.fishpix.app`。判断真崩溃要看 `logcat -d | grep IllegalStateException`，别只看当前 activity。

---

## 三、其他已知缺口（还没做，也没排期）

- **所有写操作都没做**：发文章、评论、点赞、收藏、关注/取关、签到、发清风明月、发红包、抢红包、消息反应、撤回/引用回复、聊天发本地图片/文件（现在只能通过表情面板插入图片链接）。
- **分页**：文章、用户内容、我的内容、通知都只取第一页，没有上拉加载更多（只有聊天做了向上加载历史）。
- **搜索**：未接服务端搜索接口，仅本地过滤当前分类已加载的一页。
- **文章详情**：没有评论列表，没有点赞/收藏操作。
- **通知**：点击不跳转目标内容；没有「全部已读」。
- **设置页**：个人资料、功能与隐私都是空行，没有真实页面；没有消息推送、没有多账号。
- **人机验证**：登录遇到 `captcha_required` 只提示，未实现验证码流程。
- **主题**：已有跟随系统 / 浅色 / 深色三档持久化；暂无多主题与字号设置。
- **工程**：无 Hilt / Room / DataStore（手动 DI + SharedPreferences）；无单元测试与 UI 测试；release 用 **debug 签名**，没有正式 keystore；无 CI。
- **适配**：未做平板/横屏适配；部分颜色仍是硬编码（`FishPiColors`），改主题时要一起检查。

---

## 四、必须遵守的约定（改代码前先读）

1. **玻璃控件绝不能放进 `sampledContent`**：backdrop 会递归采样自己，真机实测 RenderThread SIGSEGV 栈溢出。玻璃控件只能放 `overlayContent`；采样层里的分段控件/按钮用 `PlainSegmentedControl` / `PlainPillButton`。
2. **不要用 `GlasmioBackdropHost(sampledColor = ...)`**：它把采样层填成纯色，模糊完还是那块纯色，等于没有玻璃。
3. **不要覆盖 `colorScheme.background / surface`**：会废掉 Glasmio 自带的整套 iOS 27 材质体系。只传强调色。
4. **富文本一律先过 `normalizeRichText()`（`ui/RichText.kt`）**：接口吐的聊天消息与文章正文都混着裸 HTML。顺序：围栏代码块占位保护 → `<br>`/块级结束标签转换行 → embed 转 `[嵌入内容](src)` → `<img>`→`![]()`、`<a>`→`[text](url)` → 剥剩余标签 → **实体解码（必须在剥标签之后）** → 相对链接补绝对 → 整理空白 → 还原代码块。
5. **Markdown 正文图片必须显式传 `imageTransformer = Coil2ImageTransformerImpl`**，否则图片全空白。
6. **登录态**：`TokenStore.read()` 只解密，绝不本地按 `expiresAt` 作废；写盘一律 `commit()`；`/auth/refresh` 依赖落盘的登录 Cookie，且刷新成功后服务端会**轮换** Cookie（重复使用刷新前的 Cookie 会让登录失效）。
7. **聊天贴底滚动**：话题胶囊占了 LazyColumn 的 index 0，最后一条是 `messages.size` 不是 `lastIndex`；且必须再传一个足够大的 `scrollOffset`（用 `100_000`）才能夹到真正的最大滚动量。
8. **不要重复表达页面标题**：底部 tab 已标明当前页面，主壳顶栏不要再写「聊天室/文章/通知/我的」大标题。
9. **AGP 9 的两个坑**：不能再 `id("org.jetbrains.kotlin.android")`；`android { kotlinOptions { jvmTarget } }` 已移除，jvmTarget 跟随 `compileOptions.targetCompatibility`。
10. **不要用 Gradle wrapper**（其 Java 下载器连不上 CDN），用本机 Gradle 发行版。
11. **子页必须叠在主壳上，不能替换掉 `ShellContent`**：否则 `ChatScreen` / `ArticleScreen` 离开组合，`rememberLazyListState()` / `rememberPagerState()` 被销毁，返回后滚动位置丢失。叠加层自己铺 `fishPiBackdropColor()` 盖住下层。
12. **文章详情也是全局叠层，绝不嵌进任何 `HorizontalPager`**：`userScrollEnabled=false` 的 Pager 会吞掉正文的垂直手势（真机「文章滑不动」）；而且嵌在 Articles tab 里就必须 `selectTab(Articles)` 才能显示，从「我的」进详情返回就错跳到文章列表、列表还被重建。详情统一由 `FishPiApp` 叠在最上层，`onOpenArticle` 一律不切 tab。

---

## 五、已知坑

- 在线用户总数在 `data.pagination.total`，不是 `data.total`。
- `authenticate` / `chat.presence` / `ping` 帧字段在顶层，不在 `data` 里。
- 文章详情 `data` 直接包含列表摘要字段 + `content` / `contentHtml` / `contentFormat`，无外层包裹。
- 文章 `type` 合法值：recent / long / qna / perfect；`sort` 默认 latest。
- 登录限流按公网出口 IP 计，与账号密码对错无关；换网络或等窗口过去。
- 403 可能是对方隐私设置，不要误判成客户端 bug，也不要绕过。
- 屏幕左边缘那条灰色竖条是 MIUI 侧边栏入口，不是 app 的问题。
- 设备会自己熄屏；误触控制中心会打开自动旋转导致横屏（调试完记得还原 `accelerometer_rotation 1`）。
- `LocalGlasmioSheetContentPadding` 只能在 `GlasmioBottomSheet` 的内容 lambda 里读。
- `LocalMarkdownColors` / `LocalMarkdownTypography` 等 Markdown CompositionLocal 只在 `Markdown` 组件内部有 provider；在组件外（含参数求值）读会抛 `No local ...` 直接崩溃。
