# 通知（notifications）

共 7 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `DELETE /me/notifications` | 按分类删除通知 | ⬜ |
| `GET /me/notifications` | 通知列表 | ✅ |
| `POST /me/notifications/read` | 批量标记通知已读 | ✅ |
| `GET /me/notifications/unread-count` | 通知未读计数 | ✅ |
| `DELETE /me/notifications/{notificationId}` | 删除单条通知 | ⬜ |
| `GET /me/notifications/{notificationId}` | 通知详情 | ⬜ |
| `POST /me/notifications/{notificationId}/read` | 标记单条通知已读 | ✅ |
