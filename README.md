# FishPiX

摸鱼派（fishpi.cn）的 Android 原生客户端。Kotlin + Jetpack Compose + [Glasmio](https://github.com/neoruaa/Glasmio) 0.1.6（Jetpack Compose 复刻 iOS 27 Liquid Glass 液态玻璃）。

直连真实 API，没有本地代理、没有 WebView、没有后端。

- 功能现状 / 待办清单 / 铁律：`MEMORY.md`（**接手先读这个**）
- 接口权威文档：`摸鱼派-api-v3-开发文档.json`（OpenAPI 3，字段以它为准）
- 最新可装包：`FishPiX-release.apk`

---

## 1. 环境与构建

### 版本要求

| 项 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | |
| Gradle | 9.7.1 | **不要用 wrapper**（其 Java 下载器连不上 CDN） |
| AGP | 9.5.3 | 内置 Kotlin，不能再应用 `org.jetbrains.kotlin.android` |
| Kotlin | 2.4.21 | |
| compileSdk | **37.1** | Glasmio AAR 硬要求 `minCompileSdk=37` + `minCompileMinorSdk=1` |
| minSdk / targetSdk | 33 / 36 | |
| Compose BOM | 2026.09.00 | |
| Android SDK | 见 `android/local.properties` | 本机指向 `D:\Tools\myTv\_sdk` |

### 构建命令（Windows / Git Bash）

```bash
cd D:/Tools/fishpiX/android
JAVA_HOME=/d/Tools/_jdk21/jdk-21.0.5+11 \
GRADLE_USER_HOME=/d/Tools/_gradle-home \
ANDROID_HOME=/d/Tools/myTv/_sdk \
/d/Tools/_gradle-dist/gradle-9.7.1/bin/gradle clean assembleDebug --no-daemon --console=plain
```

- 产物：`android/app/build/outputs/apk/{debug,release}/app-{debug,release}.apk`
- release 开 R8 + 资源压缩，约 6.9MB；debug 未混淆 dex 约 76MB，交付前跑 `clean`。
- **release 包必须装真机验证**：R8 会裁剪序列化器之类的"只用反射访问"的代码，构建成功不等于运行正常。
- 换机器时把上面三个路径换成自己的 JDK / Gradle / SDK 路径即可；`local.properties` 里的 `sdk.dir` 也要改。

### 单元测试

```bash
cd D:/Tools/fishpiX/android
# 同样的 JAVA_HOME / GRADLE_USER_HOME / ANDROID_HOME
/d/Tools/_gradle-dist/gradle-9.7.1/bin/gradle testDebugUnitTest --console=plain
```

测试在 `app/src/test/`（纯 JVM）：富文本清洗、错误分类与文案、JSON 解码。报告在
`android/app/build/reports/tests/testDebugUnitTest/index.html`。

> 注意：JVM 单测里的 `org.json` 是 mockable android.jar 的空壳，一调用就抛
> `Method ... not mocked`。要测 `JSONObject` 相关逻辑得放 `androidTest`（真机/模拟器）。

### 版本号与发版

版本号只有一个来源：`android/version.properties`（`versionName=3.0.0-dev`、`versionCode=15`）。
**不要**在 `build.gradle.kts` 里写死，也不要在两个地方各改一次。

- 本地出指定版本：追加 `-Pfishpix.versionName=3.0.1 -Pfishpix.versionCode=17`
- 发版：打 tag `v3.0.1` 推到 GitHub，Actions 会自动构建签名 APK 并挂到 Release。
  - Secrets：`KEYSTORE_BASE64`（keystore 的 base64）、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`
  - 没配 keystore 时自动落回 debug 签名，fork 出去的仓库也能直接出包
- 规则：`versionName` 必须三段式；`versionCode` 必须 ≥ 15（1.x 最后一版是 14）。

### 装包（无线调试）

```bash
ADB=/d/Tools/myTv/_sdk/platform-tools/adb.exe
$ADB connect 192.168.1.11:<端口>          # 端口是动态的，从手机「无线调试」页读
$ADB -s 192.168.1.11:<端口> install -r FishPiX-release.apk
$ADB -s 192.168.1.11:<端口> shell monkey -p com.fishpix.app -c android.intent.category.LAUNCHER 1
```

---

## 2. 目录结构

```
fishpiX/
├── MEMORY.md                     # 功能现状 / 待办 / 铁律（接手先读）
├── README.md                     # 本文件
├── 摸鱼派-api-v3-开发文档.json    # OpenAPI 3 权威文档
├── FishPiX-release.apk           # 最新可装包
├── docs/glasmio/                 # Glasmio README、组件文档与关键源码（核对真实 API 签名用）
├── design-demos/                 # 早期 HTML 设计稿（已废弃，仅供参考）
└── android/
    ├── local.properties          # sdk.dir
    ├── settings.gradle.kts       # include(":app", ":glasmio-icons")
    ├── gradle.properties         # 含 SF Symbols 按需打包配置
    ├── glasmio-icons/            # Glasmio icons 模块的本地源码副本（只为按需打包 SF Symbols）
    ├── scripts/                  # package_sfcompose.py / generate_sf_symbol_catalog.py（需 python3 在 PATH）
    └── app/src/main/
        ├── AndroidManifest.xml   # application android:name=".FishPiApplication"
        └── java/com/fishpix/app/
            ├── MainActivity.kt          # 入口
            ├── FishPiApplication.kt     # ImageLoaderFactory：注册 GIF/动态 WebP 解码器
            ├── AppContainer.kt          # 手动 DI（无 Hilt）
            ├── data/
            │   ├── Models.kt            # 全部数据模型
            │   ├── Session.kt           # TokenStore（KeyStore AES/GCM）+ SessionManager
            │   ├── FishpiApi.kt         # OkHttp 客户端 + 全部接口 + 401 静默续期
            │   ├── Repositories.kt      # Auth/Article/Chat/Emoji/Profile/User/MyContent/Notification
            │   ├── Realtime.kt          # 聊天室 WebSocket
            │   └── EmojiShortcodes.kt   # 系统表情别名渲染
            ├── state/
            │   └── ViewModels.kt        # 全部 UiState + ViewModel + AppViewModelFactory
            └── ui/
                ├── FishPiApp.kt         # 根总装配：backdrop 宿主、顶栏/底栏/输入栏、返回栈
                ├── FishPiTheme.kt       # 配色与主题（FishPiColors / LocalFishPiDark）
                ├── UiCommon.kt          # 通用小组件（Avatar/Badge/Plain*/Empty/Error/Loading…）
                ├── RichText.kt          # normalizeRichText()：裸 HTML → Markdown 清洗
                ├── LoginScreen.kt
                ├── ChatScreen.kt        # 聊天室 + 气泡 + Markdown + 在线用户弹窗
                ├── EmojiPicker.kt       # 表情面板（系统 / 我的表情）
                ├── ArticleScreens.kt    # 文章列表 + 详情
                ├── NotificationsScreen.kt
                ├── ProfileScreen.kt     # 我的
                └── UserProfileScreen.kt # 通用用户页 + 我的内容列表页
```

---

## 3. 架构与数据流

- **单 Activity + Compose**，无 Navigation 组件：页面切换靠 `ShellUiState` 里的状态位（`tab` / `searchVisible` / `viewingUser` / `viewingMine`）+ `ArticleUiState.selectedArticleId`。
- **手动 DI**：`AppContainer` 持有 `SessionManager`、`FishpiApi`、各 Repository、RealtimeClient；`AppViewModelFactory` 统一创建 ViewModel。
- **状态**：`MutableStateFlow` + `StateFlow`，UI 侧 `collectAsState()`。无 Room、无 DataStore（登录态用 SharedPreferences）。
- **网络**：OkHttp 4.12.0 + 手写 `org.json` 解析（不用 Retrofit / Gson / kotlinx.serialization）。
- **实时**：聊天室 WebSocket 只当「重新同步」信号，**REST 结果才是 UI 唯一真相**。
- **图片**：Coil 2.7.0 + `coil-gif`（GIF/动态 WebP 解码器在 `FishPiApplication` 注册）。
- **Markdown**：mikepenz `multiplatform-markdown-renderer` 0.46.0（+ m3 + coil2 三个模块）。

### 已接入接口一览

| 领域 | 接口 |
| --- | --- |
| 登录 | `POST /auth/login`、`POST /auth/refresh` |
| 聊天 | 消息列表、发消息（带 `Idempotency-Key`）、在线用户、话题、realtime ticket、`/api/v3/realtime`（WebSocket） |
| 表情 | `/me/settings/emotion-options`、`/me/settings/emoji-groups`、`/me/settings/emoji-groups/{id}/emojis` |
| 文章 | 列表（recent/perfect/long/qna）、详情 |
| 我的 | `/me`、`/me/membership`、`/me/checkin`、`/me/medals`、`/me/notifications`、`/me/notifications/unread-count`、`/me/notifications/read` |
| 我的内容 | `/me/collections`、`/me/subscriptions`、`/me/drafts`、`/me/columns`、`/me/follows/users`、`/me/follows/tags`、`/me/bag`、`/me/points` |
| 公开用户 | `/users/{userName}`、`/users/{userName}/articles`、`/breezemoons`、`/comments`、`/medals`、`/followers`、`/following/users` |

---

## 4. UI 约定（Glasmio 铁律）

1. **根布局只有一个 `GlasmioBackdropHost`**：`sampledContent` 放可滚动的页面内容（宿主内部已包 `layerBackdrop`），`overlayContent` **只放玻璃控件**。内容用 `contentPadding` 留出栏位，滚动时才会真正滑到玻璃底下被模糊。
2. **玻璃控件绝不能放进 `sampledContent`**——backdrop 会递归采样自己，真机实测 RenderThread SIGSEGV（`stack pointer is not in a rw map`）。
   - 玻璃控件：`GlasmioSegmentedControl` `GlasmioButton` `GlasmioIconButton` `GlasmioCard` `GlasmioSwitch` `GlasmioSlider` `GlasmioSearchBar` `GlasmioNavigationBar` `GlasmioTopBar` `GlasmioBottomToolbar` `GlasmioSheet*` `GlasmioTabBar` `GlasmioBottomSheet`。
   - 可放采样层：`GlasmioTextField` `GlasmioMessageBubble` `GlasmioGroupedList` `GlasmioListRow` `GlasmioSectionTitle` `GlasmioGroupedTableFooter`。采样层内的分段控件/按钮用 `PlainSegmentedControl` / `PlainPillButton`。
3. **不要用 `GlasmioBackdropHost(sampledColor = ...)`**：它把采样层填成纯色，玻璃模糊完还是那块纯色。
4. **顶栏是整条玻璃带**（`progressiveBlurBackdrop(backdrop, active = true, alpha = { 1f }, maxRadius = 26.dp)`），从 y=0 铺满（含状态栏），不是两个悬空圆钮。
5. **配色**：背景 / 卡片 / 分隔线 / 玻璃材质全部走 Glasmio 默认，**不要覆盖 `colorScheme.background / surface`**；主题只传强调色 `#F0D35E`（深色 `#FFE27A`）。强调色只用于选中/强调等小面积。配色集中在 `ui/FishPiTheme.kt`，别处不要硬编码颜色。
6. **用 Glasmio 原生组件搭页面**（`GlasmioTopBar` / `GlasmioSectionTitle` / `GlasmioGroupedList` / `GlasmioListRow` / `GlasmioGroupedTableFooter` / `GlasmioBottomToolbar` / `GlasmioMessageBubble` / `GlasmioNavigationBar`），不要拿 Material3 的 `Column`+`Text`+`Spacer` 堆表单。
7. `SfIcon` 字符串重载可直接用 SF Symbol 名（`"chevron.left"` / `"person.2"` / `"arrow.up"`…）；`SfSymbol` enum 只有 36 个常量，`GlasmioTabItem.symbol` 必须用 enum。
8. **不要重复表达页面标题**：底部 tab 已标明当前页面，主壳顶栏不要再写大标题。
9. **富文本一律先过 `normalizeRichText()`（`ui/RichText.kt`）**；Markdown 正文图片必须显式传 `imageTransformer = Coil2ImageTransformerImpl`。
10. **聊天贴底滚动**：话题胶囊占了 LazyColumn 的 index 0，最后一条是 `messages.size` 不是 `lastIndex`；只传 index 会把最后一条顶部对齐到视口顶部，必须再传一个足够大的 `scrollOffset`（`100_000`）。
11. `LocalGlasmioSheetContentPadding` 只能在 `GlasmioBottomSheet` 的内容 lambda 里读；`topBarBlurProgress = 1f` 时顶栏下方还有 34dp 渐进模糊淡出带，内容要让出 `sheetPadding.top + 34.dp`。

---

## 5. 上一轮六件事（已完成）

用户 2026-12-05 提出的六条，现已全部落地（细节见 `MEMORY.md` 第二节）：

1. 聊天气泡里的「设备 · 时间」已挪到**气泡外面下方**。
2. Markdown 引用 `>` 已统一弱化：三处共用 `QuietQuoteComponents` 覆写引用块（只改 `typography.quote` 无效，库拿它只画竖条），引用文字 0.82× + alpha×0.28、1dp 竖条。
3. 「我的」页 13 个功能入口是两组四列宫格（动态 5 + 内容 8），点进去是独立子页，设置区紧跟其后。
4. **主题设置已持久化**：跟随系统 / 浅色 / 深色三档，SharedPreferences 落盘。
5. 底部导航栏只在主壳四 tab 显示；子页与文章详情隐藏。
6. 子页改为整页叠加层，进入个人页再返回不会丢聊天 / 文章列表状态。

### 第二轮反馈修复（同日）

- **文章详情改为全局叠层**：不再嵌在 Articles tab 的 Pager 里（修「滑不动」）；进详情不切 tab（修「从我的页进详情返回却跳到文章列表」+「列表状态被刷新」）。

### 第三轮反馈修复（同日）

- **引用淡化真正生效**：改 `typography.quote` 只影响竖条，文字读的是 `paragraph/text`；现用 `QuietQuoteComponents` 覆写引用块 + 内部替换排版，文字真正缩小变淡（0.82×、alpha×0.28）。⚠️ 兜底色由调用方传，绝不能在 composable 里读 `LocalMarkdownColors.current`（只在 Markdown 内部有 provider，读了启动即崩）。
- **我的页功能按钮改宫格**：13 个入口两组四列，删掉两个点了没反应的死行。
- **文章详情重写**：独立 `ui/ArticleDetailScreen.kt`，单个 `LazyColumn` 分 header / body / footer，顶栏标题按标题底边判定。
- **看历史时来新消息不再强制贴底**：只有首次 / 自己发的 / 本就在底部才跟随；否则显示「N 条新消息 · 回到最新」按钮。

其余缺口（写操作、分页、服务端搜索、评论列表、通知跳转、设置页、测试、正式签名……）见 `MEMORY.md` 第三节。

---

## 6. 调试手册

```bash
ADB=/d/Tools/myTv/_sdk/platform-tools/adb.exe
DEV=192.168.1.11:<端口>

$ADB connect $DEV
$ADB -s $DEV shell input keyevent KEYCODE_WAKEUP          # 设备会自己熄屏
$ADB -s $DEV shell settings put system screen_off_timeout 900000
$ADB -s $DEV shell settings put system accelerometer_rotation 0   # 锁竖屏
$ADB -s $DEV shell settings put system user_rotation 0
$ADB -s $DEV exec-out screencap -p > shot.png              # 截图
$ADB -s $DEV shell uiautomator dump /sdcard/ui.xml && $ADB -s $DEV pull /sdcard/ui.xml
# 调试完还原自动旋转
$ADB -s $DEV shell settings put system accelerometer_rotation 1
```

- 截图存 `D:\Tools\fishpiX\.shots\`，转 JPG 缩略后再看（`/tmp` 路径看不了）。
- `GlasmioBottomSheet` 打开时 UI dump 坐标不可靠：按截图换算坐标，或先关掉 sheet 再 dump。
- 聊天列表有实时滚动/自动加载时头像坐标会漂移：从文章列表点，或先 dump 再点。
- 屏幕左边缘那条灰色竖条是 MIUI 侧边栏入口，不是 app 的问题。
- 无线调试端口是动态的，连不上让对方从「无线调试」页重报；USB 早期只挂 MTP、无 ADB 接口。

---

## 7. 常见坑速查

| 现象 | 原因 / 处理 |
| --- | --- |
| 玻璃完全看不见 | 用了 `sampledColor` 重载，或内容全放在 `overlayContent`、没有采样源 |
| 真机崩在 RenderThread（`stack pointer is not in a rw map`） | 玻璃控件被放进了 `sampledContent` |
| 页面发灰发闷、白卡片与白底糊在一起 | 覆盖了 `colorScheme.background / surface` |
| 聊天/文章正文里显示 `<div id="IceNet-…">` 之类标签源码 | 没走 `normalizeRichText()` |
| 正文图片全空白 | Markdown 没传 `imageTransformer = Coil2ImageTransformerImpl` |
| GIF 表情发出去不动 | ImageLoader 没注册 `ImageDecoderDecoder`（见 `FishPiApplication`） |
| 「聊一会重开就要重登」 | 本地按 `expiresAt` 主动作废 / Cookie 只在内存 / 没调 `/auth/refresh` |
| 登录报 `too_many_attempts` | 服务端按出口 IP 限流，与密码对错无关；换网络或等窗口，**不要自动重试** |
| 个人页评论/粉丝/关注 403 | 对方隐私设置，提示「对方没有公开这部分内容」，不要绕过 |
| 在线人数不对 | 总数在 `data.pagination.total`，不是 `data.total` |
| APK 149MB | Maven 的 glasmio-icons AAR 带完整 SF Symbols 目录；必须排除并用本地源码副本按需打包 |
| 编译报 `minCompileSdk` 不满足 | compileSdk 必须是 37.1（`compileSdk { version = release(37) { minorApiLevel = 1 } }`） |
