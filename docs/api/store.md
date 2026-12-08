# 积分 / 会员 / 背包（store）

共 20 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /appearance-shop` | API v3 个人聊天外观 | ✅ |
| `GET /me/activity/yesterday-reward` | 查询昨日活跃度奖励 | ⬜ |
| `POST /me/activity/yesterday-reward` | 领取昨日活跃度奖励 | ⬜ |
| `GET /me/bag` | 读取背包 | ✅ |
| `POST /me/bag/checkin1day/use` | 使用单日免签卡 | ⬜ |
| `POST /me/bag/checkin2days/use` | 使用两日免签卡 | ⬜ |
| `POST /me/bag/nameCard/use` | 使用改名卡 | ⬜ |
| `POST /me/bag/patchCheckinCard/use` | 使用补签卡 | ⬜ |
| `GET /me/checkin` | 读取签到状态 | ✅ |
| `GET /me/medals` | 读取本人勋章 | ✅ |
| `GET /me/medals/image` | 读取本人持有的勋章图片 | ✅ |
| `PUT /me/medals/{medalId}/display` | 设置勋章显示 | ⬜ |
| `POST /me/medals/{medalId}/move` | 移动本人勋章 | ⬜ |
| `POST /me/point-transfers` | 转账积分 | ⬜ |
| `GET /me/points` | 读取积分流水 | ✅ |
| `GET /membership/levels` | 读取会员档位 | ⬜ |
| `GET /membership/styles` | 全量会员昵称样式快照 | ✅ |
| `GET /milestones` | 大事记列表 | ⬜ |
| `POST /milestones` | 提交大事记 | ⬜ |
| `GET /milestones/{milestoneId}` | 大事记详情 | ⬜ |
