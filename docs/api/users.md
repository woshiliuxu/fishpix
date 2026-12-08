# 用户与关注（users）

共 18 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /recent-members` | 读取最近注册用户 | ⬜ |
| `GET /suggestions/tags` | 按名称联想标签 | ⬜ |
| `GET /suggestions/users` | 按用户名联想 | ⬜ |
| `GET /users/{userName}` | 公开用户资料 | ✅ 个人页资料 |
| `GET /users/{userName}/articles` | 用户文章 | ✅ |
| `GET /users/{userName}/breezemoons` | 用户清风明月 | ✅ |
| `GET /users/{userName}/comments` | 用户评论 | ✅ |
| `GET /users/{userName}/followers` | 用户粉丝 | ✅ |
| `GET /users/{userName}/following/articles` | 用户收藏的文章 | ⬜ |
| `GET /users/{userName}/following/tags` | 用户关注的标签 | ⬜ |
| `GET /users/{userName}/following/users` | 用户关注的用户 | ✅ |
| `GET /users/{userName}/medals` | 读取用户公开勋章 | ✅ |
| `GET /users/{userName}/medals/image` | 读取用户公开展示的勋章图片 | ✅ |
| `GET /users/{userName}/points` | 读取会员积分记录 | ⬜ |
| `GET /users/{userName}/professions` | 读取用户公开职业资料 | ⬜ |
| `GET /users/{userName}/professions/summary` | 按职业隐私设置查询主职业摘要，供会员资料卡展示 | ⬜ |
| `GET /users/{userName}/watching` | 用户关注动态 | ⬜ |
| `GET /users/{userName}/watching/articles` | 用户订阅文章 | ⬜ |
