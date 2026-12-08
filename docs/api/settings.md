# 个人设置（settings）

共 71 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /me/appearance-items` | 查询本人购买的外观权益和当前装备的座驾 | ⬜ |
| `PUT /me/appearance-mount` | 装备本人已购买且仍有效的座驾，或卸下当前座驾 | ⬜ |
| `POST /me/appearance-purchases` | API v3 个人聊天外观 | ✅ |
| `GET /me/chat-appearance` | API v3 个人聊天外观 | ✅ |
| `PUT /me/chat-appearance` | API v3 个人聊天外观 | ✅ |
| `GET /me/cultivation` | 读取本人修仙状态 | ⬜ |
| `GET /me/cultivation/portrait-style` | 读取本人修仙立绘款式 | ⬜ |
| `PUT /me/cultivation/portrait-style` | 保存本人修仙立绘款式 | ⬜ |
| `GET /me/cultivation/spar` | 试剑台对战比较 | ⬜ |
| `POST /me/cultivation/{action}` | 执行修仙操作 | ⬜ |
| `GET /me/cultivation/{action}/receipt` | 查询上次坊市兑换或神器抽奖结果 | ⬜ |
| `GET /me/identity-applications` | 本人认证申请列表 | ⬜ |
| `POST /me/identity-applications/enterprise` | 提交企业认证申请 | ⬜ |
| `GET /me/identity-applications/{applicationId}` | 本人认证申请详情 | ⬜ |
| `GET /me/security/devices` | 查看网页登录设备 | ⬜ |
| `DELETE /me/security/devices/{deviceId}` | 退出其他网页登录设备 | ⬜ |
| `DELETE /me/security/mfa` | 停用 MFA | ⬜ |
| `GET /me/security/mfa` | MFA状态 | ⬜ |
| `PUT /me/security/mfa` | 启用 MFA | ⬜ |
| `POST /me/security/mfa/preparations` | 准备绑定 MFA | ⬜ |
| `GET /me/settings` | 读取个人设置 | ⬜ |
| `GET /me/settings/avatar` | 读取头像设置 | ⬜ |
| `PUT /me/settings/avatar` | 修改头像设置 | ⬜ |
| `GET /me/settings/card-background` | 个人卡片背景设置 | ⬜ |
| `PUT /me/settings/card-background` | 个人卡片背景设置 | ⬜ |
| `GET /me/settings/chat-game-display` | 读取本人展示偏好 | ⬜ |
| `PUT /me/settings/chat-game-display` | 保存本人展示偏好 | ⬜ |
| `GET /me/settings/chat-tail` | 读取本人小尾巴设置 | ⬜ |
| `PUT /me/settings/chat-tail` | 保存本人小尾巴设置 | ⬜ |
| `GET /me/settings/display` | 读取显示设置 | ⬜ |
| `PUT /me/settings/display` | 修改显示设置 | ⬜ |
| `PUT /me/settings/email` | 修改邮箱 | ⬜ |
| `POST /me/settings/email/verification` | 申请邮箱绑定验证码 | ⬜ |
| `POST /me/settings/emoji-group-imports` | 导入图片表情分享 | ⬜ |
| `GET /me/settings/emoji-groups` | 读取本人图片表情分组 | ✅ |
| `POST /me/settings/emoji-groups` | 创建图片表情分组 | ⬜ |
| `DELETE /me/settings/emoji-groups/{groupId}` | 删除图片表情分组 | ⬜ |
| `PUT /me/settings/emoji-groups/{groupId}` | 修改图片表情分组 | ⬜ |
| `GET /me/settings/emoji-groups/{groupId}/emojis` | 读取本人分组图片表情 | ✅ |
| `POST /me/settings/emoji-groups/{groupId}/emojis` | 添加图片表情到分组 | ⬜ |
| `DELETE /me/settings/emoji-groups/{groupId}/emojis/{itemId}` | 移出分组图片表情 | ⬜ |
| `PUT /me/settings/emoji-groups/{groupId}/emojis/{itemId}` | 修改分组图片表情 | ⬜ |
| `POST /me/settings/emoji-groups/{groupId}/shares` | 分享图片表情分组 | ⬜ |
| `POST /me/settings/emoji-migrations` | 迁移历史图片表情 | ⬜ |
| `POST /me/settings/emojis` | 登记图片表情到全部分组 | ⬜ |
| `GET /me/settings/emotion-options` | 读取常用表情可选项 | ✅ |
| `GET /me/settings/emotions` | 读取常用表情 | ⬜ |
| `PUT /me/settings/emotions` | 设置本人常用表情 | ⬜ |
| `GET /me/settings/functions` | 读取功能设置 | ⬜ |
| `PUT /me/settings/functions` | 修改功能设置 | ⬜ |
| `GET /me/settings/locale` | 读取语言和时区 | ⬜ |
| `PUT /me/settings/locale` | 修改语言和时区 | ⬜ |
| `GET /me/settings/locale-options` | 语言和时区可选项 | ⬜ |
| `GET /me/settings/location` | 读取位置公开设置 | ⬜ |
| `PUT /me/settings/location` | 修改位置公开设置 | ⬜ |
| `PUT /me/settings/password` | 修改密码 | ⬜ |
| `GET /me/settings/personality` | 读取 MBTI 设置 | ⬜ |
| `PUT /me/settings/personality` | 修改 MBTI 设置 | ⬜ |
| `GET /me/settings/personality-options` | 读取 MBTI 可选项 | ⬜ |
| `PUT /me/settings/phone` | 修改手机号 | ⬜ |
| `POST /me/settings/phone/verification` | 申请手机绑定验证码 | ⬜ |
| `GET /me/settings/privacy` | 读取隐私开关 | ⬜ |
| `PUT /me/settings/privacy` | 修改隐私开关 | ⬜ |
| `GET /me/settings/profile` | 读取个人资料 | ⬜ |
| `PUT /me/settings/profile` | 修改个人资料 | ⬜ |
| `GET /me/settings/qq` | 读取本人 QQ | ⬜ |
| `PUT /me/settings/qq` | 设置本人 QQ | ⬜ |
| `GET /me/settings/skins` | 可用皮肤目录 | ⬜ |
| `GET /me/settings/tags` | 读取本人个人标签 | ⬜ |
| `PUT /me/settings/tags` | 设置本人个人标签 | ⬜ |
| `PUT /me/settings/user-name` | 使用积分修改用户名 | ⬜ |
