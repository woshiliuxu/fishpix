# 文章（articles）

共 58 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /articles` | 文章列表 | ✅ 文章列表（分类/排序/分页） |
| `POST /articles` | 发布文章 | ⬜ |
| `GET /articles/random` | 读取随机发现文章 | ⬜ |
| `DELETE /articles/{articleId}` | 删除本人文章 | ⬜ |
| `GET /articles/{articleId}` | 文章详情 | ✅ 详情（Markdown/HTML/思绪） |
| `PUT /articles/{articleId}` | 编辑本人文章 | ⬜ |
| `GET /articles/{articleId}/column` | 长篇章节导航 | ⬜ |
| `GET /articles/{articleId}/comments` | 文章评论列表 | ⬜ |
| `POST /articles/{articleId}/comments` | 发表评论或回复 | ⬜ |
| `GET /articles/{articleId}/heat` | 读取文章当前热度 | ⬜ |
| `GET /articles/{articleId}/paragraph-comments` | 长篇段评列表 | ⬜ |
| `GET /articles/{articleId}/paragraphs` | 长篇段落列表 | ⬜ |
| `POST /articles/{articleId}/reads` | 登记长篇阅读 | ⬜ |
| `POST /articles/{articleId}/realtime-ticket` | 获取文章连接票据 | ⬜ |
| `GET /articles/{articleId}/revisions` | 文章历史列表 | ⬜ |
| `GET /articles/{articleId}/revisions/{revisionId}` | 文章历史详情 | ⬜ |
| `GET /articles/{articleId}/reward` | 读取文章打赏状态 | ⬜ |
| `POST /articles/{articleId}/reward` | 打赏文章 | ⬜ |
| `POST /articles/{articleId}/stick` | 作者付费置顶 | ⬜ |
| `GET /articles/{articleId}/thanks` | 读取文章感谢状态 | ⬜ |
| `POST /articles/{articleId}/thanks` | 感谢文章 | ⬜ |
| `DELETE /articles/{articleId}/vote` | 清除文章投票 | ⬜ |
| `GET /articles/{articleId}/vote` | 读取文章投票 | ⬜ |
| `PUT /articles/{articleId}/vote` | 设置文章投票 | ⬜ |
| `DELETE /articles/{targetId}/reactions` | 清除文章表态 | ⬜ |
| `GET /articles/{targetId}/reactions` | 读取文章表态 | ⬜ |
| `PUT /articles/{targetId}/reactions` | 设置文章表态 | ⬜ |
| `GET /cities/{cityName}/articles` | 同城文章 | ⬜ |
| `GET /cities/{cityName}/users` | 同城用户 | ⬜ |
| `GET /columns` | 最新专栏 | ⬜ |
| `GET /columns/hot` | 热门专栏 | ⬜ |
| `DELETE /columns/{columnId}` | 删除空专栏 | ⬜ |
| `GET /columns/{columnId}` | 专栏详情 | ⬜ |
| `GET /columns/{columnId}/articles` | 专栏章节 | ⬜ |
| `PUT /columns/{columnId}/cover` | 修改或清空专栏封面 | ⬜ |
| `PUT /columns/{columnId}/title` | 修改专栏名称 | ⬜ |
| `GET /domains` | 领域目录 | ⬜ |
| `GET /domains/{domainId}` | 领域详情 | ⬜ |
| `GET /domains/{domainId}/articles` | 领域文章 | ⬜ |
| `GET /domains/{domainId}/tags` | 领域标签 | ⬜ |
| `GET /fish-games` | 鱼游列表 | ⬜ |
| `POST /fish-games` | 投稿鱼游 | ⬜ |
| `GET /fish-games/{gameId}` | 鱼游详情 | ⬜ |
| `PUT /fish-games/{gameId}` | 申请编辑本人鱼游 | ⬜ |
| `GET /fish-games/{gameId}/comments` | 鱼游评论列表 | ⬜ |
| `POST /fish-games/{gameId}/comments` | 发表鱼游评论 | ⬜ |
| `DELETE /fish-games/{gameId}/vote` | 清除鱼游投票 | ⬜ |
| `PUT /fish-games/{gameId}/vote` | 设置鱼游投票 | ⬜ |
| `POST /markdown/preview` | 预览 Markdown | ⬜ |
| `GET /repeater/items` | 复读机列表 | ⬜ |
| `POST /repeater/items` | 投稿复读内容 | ⬜ |
| `DELETE /repeater/items/{itemId}/like` | 设置复读内容点赞 | ⬜ |
| `PUT /repeater/items/{itemId}/like` | 设置复读内容点赞 | ⬜ |
| `GET /repeater/next` | 随机下一条复读机内容 | ⬜ |
| `GET /tags` | 标签目录 | ⬜ |
| `GET /tags/{tagId}` | 标签详情 | ⬜ |
| `GET /tags/{tagId}/articles` | 标签文章 | ⬜ |
| `POST /uploads/tickets` | 获取上传票据 | ⬜ |
