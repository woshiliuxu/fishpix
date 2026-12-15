# FishPiX 开发规则（由 .cursor/rules/*.mdc 转成普通 Markdown）

> 原文件在 `.cursor/rules/`（Cursor 专用 frontmatter 格式）。这里是同样的内容，供 WorkBuddy / 其他 Agent 直接读取。
> 每次改代码前先看本文件。

## 一、搞不懂先查参考，禁止自造

任何功能、协议、UI 行为、表情渲染、私信、实时通道、接口字段——搞不清楚时先去查，不要自己发明一套。

优先顺序：

1. **UniApp 参考实现**：`E:\kaifa\uni-app\fishpai`（页面、组件、`src/api`、WebSocket）
2. **开源 / 正式网站实现**：仓库内 `.tmp\fp-index.js`、摸鱼派网页端行为、Vditor/Lute 相关逻辑
3. **官方 API 文档**：`摸鱼派-api-v3-开发文档.json`

查到怎么做的，再按同一语义在 Android（Compose + Glasmio）里落地。
**不允许**因为「看起来差不多」就自写映射表、自造轮询、自造发送路径、自造表情画法。

### 参考路径速记

| 用途 | 路径 |
| --- | --- |
| UniApp | `E:\kaifa\uni-app\fishpai` |
| 私聊页 | `E:\kaifa\uni-app\fishpai\src\pages\chat\chat-detail.vue` |
| 聊天室 | `E:\kaifa\uni-app\fishpai\src\pages\chat\` |
| API 文档 | `摸鱼派-api-v3-开发文档.json` |
| 网页打包参考 | `.tmp\fp-index.js` |

## 二、先想手机逻辑 / 用户逻辑

动手加 UI 或控件前，先问：

- 用户在这个页面上还需要这个操作吗？
- 有没有实时通道 / 自动刷新已经覆盖了？
- 放在这个位置是否突兀、是否和现有 Glasmio 顶栏 / 底栏冲突？

**反例（已踩过，禁止再犯）：**

- 私信详情页右上角「刷新」——会话内已有 WS / 变更信号，按钮无意义
- 个人页中间塞两个突兀黄按钮——应复用顶栏现成 `GlasmioIconButton`
- 人已经在私信列表 / 会话里还弹「有人给你发消息」横幅
- 私聊不用 chat-channel，却用 REST 或定时轮询硬凑

没有用户价值的控件不要加。已有同类能力时，对齐现有 UI 语言，不要另起一套视觉。

## 三、真机安装铁律（禁止擅自卸载）

每次用户说「安装 / 装机 / 还是刚才那个端口」时，按下面流程走，不得跳步。

### 硬规矩

1. **禁止擅自卸载**：未经用户明确说「可以卸载」，一律不得执行 `adb uninstall`，也不得做「先卸了再装」的自动兜底。
2. **安装失败 ≠ 可以卸载**：遇到下面错误，停下来只报告，等用户定：
   - `INSTALL_FAILED_UPDATE_INCOMPATIBLE` / 签名不一致
   - `INSTALL_FAILED_VERSION_DOWNGRADE`
   - `INSTALL_FAILED_USER_RESTRICTED`（手机上点允许后再重试安装即可）
   - 设备离线 / 端口变了
3. **昨天能装上、今天装不上，也不许自行卸载**。

### 标准流程

1. 确认目标设备：用户给的 `IP:端口`；未给新端口则用本对话里用户刚说的端口，不要猜旧端口。
2. `adb connect <ip:port>`，确认 `device`。
3. **装前先查机上包**（必做）：`dumpsys package com.fishpix.app` 看 `versionCode` / `versionName` / 是否 `DEBUGGABLE`。
   - 机上是 release 签名就打/装 **release**；是 debug 才装 debug。**禁止**拿 debug 去盖 release（会签名冲突）。
4. 核对将要打的包：`android/version.properties` 的 `versionCode` **必须 ≥ 机上**。
   若本地文件落后（例如机上 `30049`、文件还是 `22`），先改高再编，不要拿旧 code 去装。
5. 组装对应渠道 APK 后，**只做** `adb install -r <apk>`（保留数据覆盖）。
6. 成功 → 回报版本号 / versionCode / 设备地址。
   失败 → **原样贴失败原因**，给出可选方案（抬 versionCode、换同签名渠道、手机点允许、**用户明确同意后再卸载**），**停住等回复**。

### 已知根因

| 报错 | 真实原因 | 出在哪 |
| --- | --- | --- |
| `VERSION_DOWNGRADE: Update version code 22 is older than current 30049` | 机上已是高 code；本地 `version.properties` 还停在 `22` | `android/version.properties` + 装前没查机上 code |
| `UPDATE_INCOMPATIBLE` | 机上是 release 正式签名，却去装 debug（`CN=Android Debug`） | `app/build.gradle.kts`：debug 固定 debug 签名；release 才用 `FISHPIX_KEYSTORE` |

### 反例 / 正例

- ❌ 看到签名不一致就直接 `adb uninstall com.fishpix.app`
- ❌ 为了「快点装上」先卸后装，事后再解释
- ❌ 把 USER_RESTRICTED 当成要卸载
- ❌ 不问机上渠道，用 debug 盖 release
- ❌ `version.properties` 落后机上还硬装
- ✅ 先查机上 `30049` + 非 DEBUGGABLE → 打 release，且 code ≥ 30049，再 `install -r`
- ✅ 失败后说：「签名不一致，需要你确认是否卸载旧包再装；不确认我不动。」

## 四、版本号铁律（2026-12-15 用户定）

改 bug / 加小需求等内部迭代**一律不动 `android/version.properties`**，沿用当前值（当前 3.0.7 / 30053），装手机直接 `adb install -r`。

## 五、更新文案铁律（RELEASE_NOTES / 发版说明）

面向用户写，不面向开发者。

**只写：** 用户能直接感知的新功能；用户能直接感知的更好用（流程更顺、少一步、更清楚）。

**禁止写：** 修 bug、叠层、返回栈、点击路径、内部实现；「跨年」「相对时间」「详情盖住个人页」这类用户听不懂的话；开发备忘、方案、技术债务、对齐 UniApp 之类对用户无意义的表述。

写法：短句、口语、一看就懂；一条一个点；宁可不写，也不写莫名其妙的；拿不准用户会不会在意就删掉。

好例子：

- 聊天室图片可加入表情包，表情面板支持添加与删除
- 图片表情按最新优先排列，常用的更好找
- 私信列表进出会话后仍停在原来位置

坏例子：

- 文章评论点头像可直接进入个人页，返回仍回到文章
- 跨年内容会显示完整年份
- 修复详情叠层导致个人页被遮挡的问题

## 六、气泡 / 胶囊（Pill / Badge）上下边距必须相等（2026-12-15 用户定）

写任何自绘气泡、胶囊、标签、角标（如视频卡左上角「B站视频」、按钮胶囊、「N人打赏」、未读数）时，**上下留白必须严格相等**，不能上面多下面少、看起来字往下掉或往上飘。

**根因（踩过）：** Compose `Text` 只传 `fontSize` 时，会继承 `LocalTextStyle` 的主题行高（`MaterialTheme.typography.body*` 的 `lineHeight` 约 20~24sp），小字号在行框里垂直位置偏移，外加默认 `includeFontPadding` 上下留白不等。

**统一写法（照抄 `VideoPill` / `CountBadge`）：**

1. 外层用固定高度 + 居中：`Box(modifier = Modifier.height(h).clip(shape).background(bg).padding(horizontal = x), contentAlignment = Alignment.Center)`；或上下 padding 写**相同值**且不用主题行高。
2. `Text` 显式 `lineHeight = fontSize`（多行标题才用更大的行高）。
3. 样式里带 `PlatformTextStyle(includeFontPadding = false)`。
4. 水平方向左右 padding 对称；不要用 `padding(vertical = ...)` 去凑高度，高度交给外层固定高度居中。
5. 改完看一眼：气泡顶部到字的距离 == 字到底部的距离。

## 七、视频播放用现成播放器组件（Media3 PlayerView）；卡片不要随意加阴影（2026-12-15 用户定）

- **视频**：用 **Media3（androidx.media3）ExoPlayer + 官方 `PlayerView`** 播，控制条/进度条/全屏都用官方控件，不自己写播放控制 UI。`res/layout/fishpix_player_view.xml` 必须设 `app:surface_type="texture_view"`。B 站视频走公开接口拿 720p 单文件 MP4 直链（`/x/web-interface/view` 取 cid → `/x/player/playurl?qn=64&fnval=1&platform=html5&high_quality=1`），ExoPlayer 的 `DefaultHttpDataSource` 带 `Referer: https://www.bilibili.com/` 与移动 UA。
- **踩过的坑（禁止回头用）**：① 系统 `VideoView`（SurfaceView）在 Android 13 + Compose 里触发 `libgui.so` SIGSEGV 闪退（`SurfaceView.onSetSurfacePositionAndScale`）——必须用 TextureView；② WebView 加载 B 站外链播放器 `player.bilibili.com/player.html` 在这台手机上渲染进程崩溃/黑屏，别再用 WebView 当视频播放器。
- **阴影**：详情页里所有内容块本来都是平铺的，单个区块（打赏区等）不要加 `Modifier.shadow` / elevation，否则像浮在页面外的独立卡片；要和正文其它区域一致平铺。
