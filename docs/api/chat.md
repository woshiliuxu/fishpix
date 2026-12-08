# 聊天室（chat）

权限前缀：`content.read` / `content.write` / `reactions.write` / `settings.write` / `activity.write`。
实时通道：`POST /chat/realtime-ticket` → `WS /api/v3/realtime`（authenticate → ready，25s ping）。

## 接口与状态

| 接口 | 说明 | 状态 | 备注 |
| --- | --- | --- | --- |
| `GET /chat/messages` | 历史消息，`size` 1–50，`before`/`after` 游标 | ✅ | 首屏 30 条 + 滚顶向前翻页 |
| `POST /chat/messages` | 发普通消息，`content`、`replyToMessageId`、`client`，需幂等键 | 🟡 | 只发文本；`replyToMessageId` 未接 |
| `GET /chat/messages/{id}` | 单条消息 | ⬜ | 用于撤回确认 / 深链 |
| `GET /chat/messages/{id}/context` | 前后各 `radius` 条（1–25） | ⬜ | 点引用定位原消息 |
| `DELETE /chat/messages/{id}` | 撤回本人消息，当天费用 0/32/64… 积分 | ⬜ | 红包消息 409 不可撤 |
| `GET /chat/messages/{id}/pet` | 旧消息宠物资料（无快照 404） | ⬜ | |
| `GET /chat/messages/{id}/reactions` | 读表态汇总 | ⬜ | 消息已带回 reactions 快照 |
| `PUT /chat/messages/{id}/reactions` | 设置表态 `{"value":"heart"}` | ⬜ | 需幂等键 |
| `DELETE /chat/messages/{id}/reactions` | 清除表态 | ⬜ | 与设置用不同幂等键，否则 409 |
| `GET /reactions/emojis` | 可用表态 `value ↔ emoji` | ⬜ | 表态面板数据源 |
| `POST /chat/realtime-ticket` | 一次性票据（60s、仅一次） | ✅ | WS 客户端已用 |
| `WS /api/v3/realtime` | `chat.message.created/updated/deleted/reactions`、`chat.topic_changed`、`chat.barrager`、`chat.sync_required` | 🟡 | 只当「需要重新同步」信号；deleted/reactions 未增量处理 |
| `GET /chat/online-users` | 在线用户，`p`/`size` ≤50 | ✅ | 底部弹层，分页 50 |
| `GET /chat/topic` | 当前话题 | ✅ | 输入面板顶部一行（`#` + 话题，整行可点=引用话题） |
| `PUT /chat/topic` | 改话题，≤64 字符，16 积分/次 | ✅ | 「+」面板 → 修改话题 → 单行输入 + 字数计数，409 insufficient_points / 422 直接显示在面板里，不自动重试 |
| `GET /chat/barrager/price` | 弹幕价格 `{amount, unit}` | ⬜ | |
| `POST /chat/barrager` | 弹幕，`content`（去 HTML 后 1–32）、`color` | ⬜ | 即时动画，不入历史 |
| `POST /chat/music` | 音乐卡片，`title`/`from`/`source`/`coverURL` | ⬜ | 卡片渲染已做 |
| `POST /chat/weather` | 五日天气卡片 | ⬜ | 卡片渲染已做 |
| `GET /chat/red-packet-types` | 红包目录（5 类）+ `mayLosePoints` | ⬜ | |
| `POST /chat/red-packets` | 创建红包 | ⬜ | 心跳/猜拳需 `riskAccepted=true` |
| `GET /chat/red-packets/{id}` | 红包详情与领取记录 | ⬜ | |
| `POST /chat/red-packets/{id}/claims` | 领取红包 | ⬜ | 每人一次；猜拳出拳不可改 |
| `GET /chat/mutes` | 思过崖（当前有效个人禁言） | ⬜ | |
| `GET /chat/game-status` | 批量游园状态（userIds 1–50） | ⬜ | 宠物/修仙/车位/搭子 |
| `GET /chat/bubbles` | 气泡目录（免费 + VIP） | ✅ | |
| `GET /me/chat-appearance` | 本人气泡/头像框/红包皮肤 | ✅ | |
| `PUT /me/chat-appearance` | 设置外观（`bubbleId`+`frameId`） | ✅ | 需幂等键 |
| `GET /me/settings/chat-tail` | 小尾巴 | ⬜ | 消息已渲染 `tail` |
| `PUT /me/settings/chat-tail` | 小尾巴 ≤24 字素 | ⬜ | 拒换行 |
| `GET /me/settings/chat-game-display` | 展示偏好 | ⬜ | |
| `PUT /me/settings/chat-game-display` | `pet`/`cultivation`/`parking`/`partner` | ⬜ | |

## 客户端已具备（UI）

| 能力 | 状态 |
| --- | --- |
| 消息列表、滚顶加载更早（顶部转圈指示 + 到顶继续下拉再拉一批）、贴底策略 | ✅ |
| 新消息提示（居中细文字 + 下箭头，不压胶囊） | ✅ |
| 气泡按文字收敛、纯图片不套气泡、四角统一 16dp | ✅ |
| 消息头昵称与时间同行，去掉设备字样；同人 3 分钟内合并头像昵称 | ✅ |
| 自己消息按 `author.userName` 判定左右（不再用昵称），右侧头像 32dp | ✅ |
| 红包 / 音乐 / 天气卡片渲染（card 扁平结构解析） | ✅ |
| 图片点开全屏查看（Dialog 铺满、双指缩放）；多图 2 列网格 | ✅ |
| 表态 chip 展示（`reactions.summary`） | ✅ |
| 在线用户弹层、表情面板 | ✅ |
| 话题行收进输入面板顶部（`#` + 话题，点整行引用） | ✅ |
| 系统公告（`chat.red_packet.claimed` / `chat.presence.changed`）居中淡字按时间插进消息流，在底部时跟着贴底 | ✅ |
| 音乐卡：封面 http→https（明文被 NetworkSecurityPolicy 拦），点击用 MediaPlayer 播放，悬浮 CD 可拖动、右上角叉关闭 | ✅ |
| 历史加载：锚定第一条可见消息，前插不跳页；顶部提示固定 26dp 高淡入淡出 | ✅ |
| 「修改话题」入口在「+」面板，单行输入 + 64 字计数 + 提交中置灰 | ✅ |
| 翻历史收起底部导航；往下滑立即恢复（不等回到底部） | ✅ |
| 输入框空态「+」→ 1/3 屏操作面板 | ✅（面板为入口层） |
| 长按消息菜单（复制 / 回复 / 表态 / 撤回） | ⬜ |
| 回复（引用）发送与渲染 | ⬜ |
| 发送音乐 / 天气卡片 | ⬜ |
| 弹幕播放 | ⬜ |
| 红包创建 / 领取 | ⬜ |
