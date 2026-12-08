# 其它（搜索 / 排行 / 私信 / 实时 / 扩展玩法）

共 36 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /client-downloads` | API v3 客户端下载目录 | ⬜ |
| `GET /cultivation/catalog` | 读取修仙目录 | ⬜ |
| `GET /cultivation/ranking` | 读取修为榜 | ⬜ |
| `GET /game-save-options` | 获取游戏存档目录 | ⬜ |
| `POST /invitation-codes/status` | 查询邀请码状态 | ⬜ |
| `GET /logs` | 分页读取公开操作记录 | ⬜ |
| `GET /me/conversations` | 查询本人私信会话 | ⬜ |
| `POST /me/conversations/read` | 标记全部私信已读 | ⬜ |
| `GET /me/conversations/{peerId}` | 查询本人指定私信会话 | ⬜ |
| `GET /me/conversations/{peerId}/messages` | 查询本人私信历史 | ⬜ |
| `POST /me/conversations/{peerId}/messages` | 发送私信 | ⬜ |
| `POST /me/conversations/{peerId}/read` | 标记指定会话已读 | ⬜ |
| `GET /me/game-saves/{gameId}` | 读取本人游戏存档 | ⬜ |
| `PUT /me/game-saves/{gameId}` | 保存本人游戏存档 | ⬜ |
| `POST /me/game-saves/{gameId}/migrations` | 迁移本人旧游戏存档 | ⬜ |
| `POST /me/messages/realtime-ticket` | 获取私信连接票据 | ⬜ |
| `GET /me/messages/unread-count` | 查询本人私信未读数 | ⬜ |
| `DELETE /me/messages/{messageId}` | 撤回本人私信 | ⬜ |
| `GET /me/messages/{messageId}` | 查询本人私信消息详情 | ⬜ |
| `GET /oauth/authorize` | 打开授权页面 | ⬜ |
| `POST /oauth/consent` | 提交授权决定 | ⬜ |
| `POST /oauth/revoke` | 撤销本次授权 | ⬜ |
| `POST /oauth/token` | 换取或刷新令牌 | ⬜ |
| `GET /payments/donation-page` | 读取捐助页面链接 | ⬜ |
| `GET /pets/catalog` | 游园币钱包（宠物目录 v4） | ⬜ |
| `GET /pets/{petId}/profile` | 查看宠物资料 | ⬜ |
| `GET /professions` | 读取职业目录 | ⬜ |
| `GET /professions/{professionId}/guides` | 职业成长提示 | ⬜ |
| `GET /professions/{professionId}/ranking` | 职业排行榜 | ⬜ |
| `GET /rankings/{type}` | 获取排行榜 | ⬜ |
| `GET /realtime` | API v3 实时连接协议 | ⬜ |
| `POST /realtime/tickets` | 获取实时连接票据 | ⬜ |
| `GET /report/options` | 举报分类 | ⬜ |
| `POST /reports` | 提交举报 | ⬜ |
| `GET /search` | 搜索文章 | ⬜ |
| `GET /statistics` | 社区统计 | ⬜ |
