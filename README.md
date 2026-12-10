# FishPiX

摸鱼派（[fishpi.cn](https://fishpi.cn)）的 Android 原生客户端。

基于摸鱼派全新 **API v3**，原生渲染、直连官方接口，无广告、无 WebView 套壳。

> 本项目为第三方客户端，与摸鱼派官方无关。内容版权归摸鱼派及各原作者。

## 关于

FishPiX 把摸鱼派常用能力收进一个原生应用：聊天室、帖子、通知、私信、个人主页等，
尽量贴近手机使用习惯，而不是把网页塞进壳子。

你需要先有摸鱼派账号，才能登录使用。

界面基于 [Glasmio](https://github.com/neoruaa/Glasmio) 构建——在 Jetpack Compose 上实现的 Liquid Glass 风格 UI 框架。感谢作者 [neoruaa](https://github.com/neoruaa) 的开源工作。

## 功能

- 聊天室：实时消息、引用 / @、表情与自定义表情包、红包、口令联想
- 帖子：浏览、详情、评论与互动
- 通知：站内通知集中查看
- 私信：一对一会话
- 个人页：资料、签到与活跃度、收藏 / 关注等内容入口
- 多账号切换、浅色 / 深色 / 跟随系统
- 应用内检查更新：下载进度在状态栏，完成后点通知安装

## 截图

（待补充）

## 下载

- 最新安装包：[GitHub Releases](https://github.com/woshiliuxu/fishpix/releases)
- 系统要求：Android 13（API 33）及以上

安装来源仅为上述 Releases；请勿从不明渠道下载。

## 权限说明

应用会按需申请：

- **网络访问**：登录与同步摸鱼派数据
- **通知**：更新下载进度、安装提醒（以及后续可能的消息提醒）
- **相机 / 相册**（使用时）：发图、拍照、管理表情包
- **安装未知应用**（更新时）：安装从本应用下载的更新包

不会申请与上述无关的权限。

## 反馈

- 提交问题或建议：[Issues](https://github.com/woshiliuxu/fishpix/issues)
- 摸鱼派私信（任选其一）：[mada888](https://fishpi.cn/member/mada888)、[otis1026](https://fishpi.cn/member/otis1026)
- 摸鱼派官网：[fishpi.cn](https://fishpi.cn)

## 贡献

欢迎提 Issue、修 Bug 或改进体验。大改动前建议先开 Issue 对齐方向。

自己编译、改代码、加功能，请看 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 致谢

- [Glasmio](https://github.com/neoruaa/Glasmio) — UI 框架（Liquid Glass / Compose）
- [摸鱼派](https://fishpi.cn) — 社区与 API

## 许可

暂未声明开源许可证。使用、分发前请先与仓库维护者确认。
摸鱼派名称与相关内容的权利归其权利人所有。
