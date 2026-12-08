# 评论（comments）

共 16 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `DELETE /comments/{commentId}` | 删除本人评论 | ⬜ |
| `GET /comments/{commentId}` | 评论详情 | ⬜ |
| `PUT /comments/{commentId}` | 编辑本人评论 | ⬜ |
| `GET /comments/{commentId}/accept` | 读取评论采纳状态 | ⬜ |
| `POST /comments/{commentId}/accept` | 采纳评论 | ⬜ |
| `GET /comments/{commentId}/location` | 读取评论当前位置 | ⬜ |
| `GET /comments/{commentId}/revisions` | 评论历史列表 | ⬜ |
| `GET /comments/{commentId}/revisions/{revisionId}` | 评论历史详情 | ⬜ |
| `GET /comments/{commentId}/thanks` | 读取评论感谢状态 | ⬜ |
| `POST /comments/{commentId}/thanks` | 感谢评论 | ⬜ |
| `DELETE /comments/{commentId}/vote` | 清除评论投票 | ⬜ |
| `GET /comments/{commentId}/vote` | 读取评论投票 | ⬜ |
| `PUT /comments/{commentId}/vote` | 设置评论投票 | ⬜ |
| `DELETE /comments/{targetId}/reactions` | 清除评论表态 | ⬜ |
| `GET /comments/{targetId}/reactions` | 读取评论表态 | ⬜ |
| `PUT /comments/{targetId}/reactions` | 设置评论表态 | ⬜ |
