# 参与 FishPiX

本文面向想**自己编译 / 改代码 / 加功能**的人。日常安装使用请看 [README.md](README.md)。

## 环境要求

| 项 | 要求 |
| --- | --- |
| JDK | 21 |
| Android SDK | 能装到 compileSdk **37.1**（AGP 构建时会按需拉取） |
| 系统 | Android 13+ 真机或模拟器（minSdk 33） |
| IDE | Android Studio 最新稳定版即可 |

仓库根目录下的可构建工程在 `android/`。用 Gradle Wrapper，不要另装一套随意版本的 Gradle。

## 克隆与构建

```bash
git clone https://github.com/woshiliuxu/fishpix.git
cd fishpix/android
./gradlew assembleDebug          # Linux / macOS
# 或
.\gradlew.bat assembleDebug      # Windows
```

产物：`android/app/build/outputs/apk/debug/app-debug.apk`。

Release：

```bash
./gradlew assembleRelease
```

未配置正式 keystore 时会自动用 debug 签名，方便本地安装。正式发版由 CI 在打 `v*` tag 时签名上传，见下方「发版」。

指定版本号（可选）：

```bash
./gradlew assembleRelease \
  -Pfishpix.versionName=3.0.7-dev \
  -Pfishpix.versionCode=30047
```

版本默认值在 `android/version.properties`。

### 装到手机

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

无线调试时端口会变，以手机「开发者选项 → 无线调试」当前端口为准。

### 单元测试

```bash
./gradlew testDebugUnitTest
```

报告在 `app/build/reports/tests/testDebugUnitTest/`。

## 工程怎么组织

大致分层（都在 `android/app/src/main/java/com/fishpix/app/`）：

| 目录 | 职责 |
| --- | --- |
| `data/` | 网络、模型、Session、Repository、WebSocket、`ResponseCache`、更新下载 |
| `state/` | `UiState` + ViewModel + `AppViewModelFactory` |
| `ui/` | Compose 页面与组件；根装配在 `FishPiApp.kt` |

依赖注入是手动的：`AppContainer` 创建仓库与客户端，Factory 创建 ViewModel。没有 Hilt。

**本地缓存**：GET 成功响应会进 `ResponseCache`（SQLite，按 URL 存原始 JSON）。列表/详情冷启动应「先 `cacheOnly=true` 再普通请求」暖启动；退出登录必须 `cache.clear()`。不要为内容缓存再引 Room（AGP9 + KSP 不稳，见 `ResponseCache.kt` 注释）。

聊天室等实时能力：**WebSocket 只当「有变化」的信号，列表真相以 REST 为准**，不要改成只靠推送拼 UI。

UI 使用 [Glasmio](https://github.com/neoruaa/Glasmio)。根布局只有一个 `GlasmioBackdropHost`：

- `sampledContent`：可滚动的页面内容（供玻璃模糊采样）
- `overlayContent`：**只放玻璃控件**（顶栏、底栏、输入栏、玻璃按钮等）

玻璃控件放进采样层会导致真机 RenderThread 崩溃。配色尽量走 Glasmio 默认材质，主题只传强调色；细节看 `ui/FishPiTheme.kt`。

## 加功能之前

1. **先想有没有必要**  
   用户在这个页面还需要这个操作吗？实时通道 / 自动刷新是否已经覆盖？会不会和现有顶栏、底栏、输入栏抢位置？没有用户价值的控件不要加。

2. **先查参考，再写代码**  
   摸鱼派相关行为（私信通道、表情、红包、引用格式、接口字段等）以**现有客户端或官网行为 + 官方 API**为准，不要「看起来差不多」就自造轮询、自造字段映射、自造发送路径。  
   接口字段以摸鱼派 API 文档为准；本仓库若未附带 OpenAPI 文件，请自行对照 [fishpi.cn](https://fishpi.cn) 与社区公开接口说明。

3. **对齐现有 UI 语言**  
   能用现成的 `GlasmioIconButton` / BottomSheet / 输入栏面板就复用，不要另起一套突兀按钮。

## 加功能怎么落代码

常见路径是「接口 → 状态 → 界面」：

1. **`data/`**  
   在 `FishpiApi` / 对应 `*Repository` 增加请求与解析；模型放 `Models.kt`（或同模块已有文件）。登录态、Cookie、401 续期已有现成链路，不要平行再写一套鉴权。

2. **`state/`**  
   扩展对应 `*UiState` 与 ViewModel；需要注入新依赖时改 `AppViewModelFactory` 与 `AppContainer`。

3. **`ui/`**  
   在已有 Screen / Sheet 上接线；聊天室相关面板多挂在 `FishPiApp` 的输入栏区域或 overlay。新玻璃控件放 `overlayContent`，可滚动正文放采样层。

4. **富文本**  
   服务端常夹杂 HTML。正文、气泡等展示前先走 `normalizeRichText()`（`ui/RichText.kt`），Markdown 图片需传 Coil 的 `imageTransformer`。

5. **写操作**  
   发送类接口尽量带 `Idempotency-Key`（聊天发消息、领奖励等已有先例），失败重试复用同一 key。

6. **自测**  
   至少用真机或模拟器走通主路径；涉及 R8 反射的逻辑请打 **release** 包再验一次（debug 通过 ≠ release 正常）。

### 反例（不要再犯）

- 会话里已有 WebSocket / 变更信号，仍在标题栏塞「刷新」
- 人已经在私信列表或会话里，还弹「有人给你发消息」
- 私聊不用官方 chat-channel，却用 REST 定时轮询硬凑
- 个人页中间另起两个突兀大按钮，而不走顶栏现有图标按钮

## 发版（维护者）

1. 更新 `android/RELEASE_NOTES.md`（用户能看懂的更新说明；应用内更新弹窗会用到）
2. 视需要更新 `android/version.properties`
3. 推送到 `main`，再打 tag 并推送，例如：

```bash
git tag v3.0.7
git push origin main
git push origin v3.0.7
```

GitHub Actions 会构建签名 APK 并挂到 [Releases](https://github.com/woshiliuxu/fishpix/releases)。  
正式签名依赖仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`；未配置时回落 debug 签名。

## 反馈与协作

- Bug / 功能建议：[Issues](https://github.com/woshiliuxu/fishpix/issues)
- 也可在摸鱼派私信维护者：[mada888](https://fishpi.cn/member/mada888)、[otis1026](https://fishpi.cn/member/otis1026)
- 大改动建议先开 Issue 对齐方向，再提 PR

## 致谢

UI 能力来自 [Glasmio](https://github.com/neoruaa/Glasmio)。社区与 API 来自 [摸鱼派](https://fishpi.cn)。
