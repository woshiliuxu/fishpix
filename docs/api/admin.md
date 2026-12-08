# 管理端（admin，本期不做）

共 152 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `GET /admin/ads` | 读取侧边广告与顶栏横幅配置（需 `menuAdminAD`） | ⬜ |
| `PUT /admin/ads` | 更新侧边广告与顶栏横幅配置（需 `menuAdminAD`） | ⬜ |
| `GET /admin/appearance/bubbles` | 聊天气泡管理 | ⬜ |
| `PUT /admin/appearance/bubbles/{bubbleId}` | 聊天气泡管理 | ⬜ |
| `GET /admin/articles` | 分页查询管理文章列表 | ⬜ |
| `POST /admin/articles` | 管理员新建文章 | ⬜ |
| `POST /admin/articles/reindex` | IP 管理、站点设置、安全监控与索引维护 | ⬜ |
| `DELETE /admin/articles/{articleId}` | 移除管理文章 | ⬜ |
| `GET /admin/articles/{articleId}` | 查询管理文章详情 | ⬜ |
| `PUT /admin/articles/{articleId}` | 编辑管理文章 | ⬜ |
| `POST /admin/articles/{articleId}/cancel-stick` | 取消置顶文章 | ⬜ |
| `POST /admin/articles/{articleId}/reindex` | IP 管理、站点设置、安全监控与索引维护 | ⬜ |
| `POST /admin/articles/{articleId}/stick` | 置顶文章 | ⬜ |
| `GET /admin/audit-logs` | 查询全站管理操作审计日志 | ⬜ |
| `POST /admin/bags/adjust` | 调整用户背包道具数量（需管理员或 `userAdjustBag`） | ⬜ |
| `GET /admin/breezemoons` | 分页查询清风明月列表 | ⬜ |
| `DELETE /admin/breezemoons/{breezemoonId}` | 移除清风明月 | ⬜ |
| `GET /admin/breezemoons/{breezemoonId}` | 查询清风明月详情 | ⬜ |
| `PUT /admin/breezemoons/{breezemoonId}` | 编辑清风明月 | ⬜ |
| `GET /admin/capabilities` | 读取当前登录用户的后台能力矩阵 | ⬜ |
| `GET /admin/client-downloads` | 下载目录管理 | ⬜ |
| `PUT /admin/client-downloads/{id}` | 下载目录管理 | ⬜ |
| `GET /admin/comments` | 分页查询管理评论列表 | ⬜ |
| `DELETE /admin/comments/{commentId}` | 移除管理评论 | ⬜ |
| `GET /admin/comments/{commentId}` | 查询管理评论详情 | ⬜ |
| `PUT /admin/comments/{commentId}` | 编辑管理评论 | ⬜ |
| `GET /admin/coupons` | 查询优惠券列表（需管理员） | ⬜ |
| `POST /admin/coupons` | 创建优惠券（`times = -1` 表示无限次，需管理员） | ⬜ |
| `DELETE /admin/coupons/{couponId}` | 删除优惠券（需管理员） | ⬜ |
| `PUT /admin/coupons/{couponId}` | 更新优惠券可用次数（需管理员） | ⬜ |
| `GET /admin/cultivation/draws` | 后台修仙抽奖积分 | ⬜ |
| `GET /admin/cultivation/economy` | 后台修仙经济报表 | ⬜ |
| `GET /admin/dashboard` | 读取管理后台工作台概览 | ⬜ |
| `GET /admin/domains` | 分页查询领域及已绑定标签（需 `menuAdminDomains`） | ⬜ |
| `POST /admin/domains` | 新增领域（需 `menuAdminDomains`） | ⬜ |
| `DELETE /admin/domains/{domainId}` | 删除领域（需 `menuAdminDomains`） | ⬜ |
| `PUT /admin/domains/{domainId}` | 更新领域（需 `menuAdminDomains`） | ⬜ |
| `POST /admin/domains/{domainId}/tags` | 为领域绑定标签（需 `menuAdminDomains`） | ⬜ |
| `DELETE /admin/domains/{domainId}/tags/{tagId}` | 解绑领域标签（需 `menuAdminDomains`） | ⬜ |
| `GET /admin/fish-games` | 分页查询鱼游投稿、待审修改与列表（需管理员或 `menuAdminMisc`） | ⬜ |
| `POST /admin/fish-games` | 后台手工新增鱼游（需管理员或 `menuAdminMisc`） | ⬜ |
| `GET /admin/fish-games/export` | 导出鱼游 | ⬜ |
| `POST /admin/fish-games/import` | 批量导入鱼游 | ⬜ |
| `PUT /admin/fish-games/{gameId}` | 后台直接编辑鱼游（需管理员或 `menuAdminMisc`） | ⬜ |
| `POST /admin/fish-games/{gameId}/review` | 审核鱼游投稿或待审修改（需管理员） | ⬜ |
| `GET /admin/images` | 查询待审核图片 | ⬜ |
| `POST /admin/images/{imageId}/review` | 提交图片审核结果 | ⬜ |
| `GET /admin/invitecodes` | 角色与邀请码 | ⬜ |
| `POST /admin/invitecodes/generate` | 批量生成邀请码（需 `menuAdminIcs`） | ⬜ |
| `PUT /admin/invitecodes/{invitecodeId}` | 更新邀请码状态与备注（需 `menuAdminIcs`） | ⬜ |
| `GET /admin/ips` | 查询防火墙与验证码盾运行状态摘要（需 `ipManage`） | ⬜ |
| `POST /admin/ips` | 批量封禁或解封 IP（`action=ban|unban`，需 `ipManage`） | ⬜ |
| `GET /admin/medals` | 勋章管理 | ⬜ |
| `POST /admin/medals` | 新增勋章定义（需管理员） | ⬜ |
| `POST /admin/medals/batch-grant` | 批量授予勋章并返回逐条成功/失败结果（需管理员或 `userGiveMetal`） | ⬜ |
| `POST /admin/medals/grant` | 勋章管理 | ⬜ |
| `POST /admin/medals/hold-check` | 批量检测目标用户是否已持有指定勋章 | ⬜ |
| `POST /admin/medals/revoke` | 单个回收勋章（需管理员或 `userRemoveMetal`） | ⬜ |
| `POST /admin/medals/sponsor/reorder` | 由服务端重排全部赞助勋章展示顺序 | ⬜ |
| `GET /admin/medals/users/{target}` | 查询指定用户持有勋章列表 | ⬜ |
| `DELETE /admin/medals/{medalId}` | 删除勋章定义（需管理员） | ⬜ |
| `PUT /admin/medals/{medalId}` | 更新勋章定义（需管理员） | ⬜ |
| `GET /admin/medals/{medalId}/owners` | 查询勋章持有者列表 | ⬜ |
| `GET /admin/milestones` | 鱼游、大事记与图片审核 | ⬜ |
| `DELETE /admin/milestones/{milestoneId}` | 删除大事记（需管理员或 `menuManageMilestone`） | ⬜ |
| `PUT /admin/milestones/{milestoneId}` | 审核状态变更或编辑大事记（需管理员或 `menuManageMilestone`） | ⬜ |
| `GET /admin/oauth/clients` | 读取客户端列表 | ⬜ |
| `POST /admin/oauth/clients` | 登记第三方客户端 | ⬜ |
| `DELETE /admin/oauth/clients/{clientId}` | 停用第三方客户端 | ⬜ |
| `GET /admin/oauth/clients/{clientId}` | 读取客户端详情 | ⬜ |
| `PUT /admin/oauth/clients/{clientId}` | 修改第三方客户端 | ⬜ |
| `GET /admin/parking/ledger` | 后台车行与流水 | ⬜ |
| `GET /admin/parking/metrics` | 近七日停车指标 | ⬜ |
| `GET /admin/parking/models` | 后台车行与流水 | ⬜ |
| `PUT /admin/parking/models/{model}` | 后台车行与流水 | ⬜ |
| `GET /admin/partners/ledger` | 搭子运营管理 | ⬜ |
| `PUT /admin/partners/rate` | 搭子运营管理 | ⬜ |
| `GET /admin/partners/report` | 搭子运营管理 | ⬜ |
| `GET /admin/pets` | 后台宠物管理 | ⬜ |
| `GET /admin/pets/coffee` | 读取咖啡配置 | ⬜ |
| `PUT /admin/pets/coffee` | 保存咖啡配置 | ⬜ |
| `GET /admin/pets/logs` | 宠物风控日志（严格只读） | ⬜ |
| `PUT /admin/pets/{petId}/moderate-name` | 后台宠物管理 | ⬜ |
| `POST /admin/points/charge` | 积分、工资与背包 | ⬜ |
| `POST /admin/points/deduct` | 扣除违规积分（需管理员或 `userDeductPoint`） | ⬜ |
| `POST /admin/points/exchange` | 积分兑换扣减（需管理员或 `userExchangePoint`） | ⬜ |
| `POST /admin/points/init` | 初始化用户积分（需管理员或 `userAddPoint`） | ⬜ |
| `POST /admin/professions/automation/copy` | 复制自动化规则为新草稿 | ⬜ |
| `POST /admin/professions/automation/draft` | 创建自动化规则草稿 | ⬜ |
| `GET /admin/professions/automation/metadata` | 读取自动化规则编辑器元数据 | ⬜ |
| `POST /admin/professions/automation/publish` | 发布自动化规则版本 | ⬜ |
| `POST /admin/professions/automation/retire` | 停用自动化规则 | ⬜ |
| `POST /admin/professions/automation/rollback` | 回滚自动化规则至历史版本 | ⬜ |
| `POST /admin/professions/automation/test` | 测试/模拟自动化规则配置 | ⬜ |
| `GET /admin/professions/catalog` | 读取全部职业定义、版本、等级方案与自动化规则 | ⬜ |
| `GET /admin/professions/catalog-summary` | 分页摘要查询职业目录 | ⬜ |
| `POST /admin/professions/catalog/order` | 重排职业目录顺序 | ⬜ |
| `GET /admin/professions/config/export` | 导出全部或单个职业配置 JSON | ⬜ |
| `POST /admin/professions/config/import` | 执行配置 JSON 导入 | ⬜ |
| `POST /admin/professions/config/precheck` | 配置 JSON 导入预检 | ⬜ |
| `POST /admin/professions/definition/copy` | 复制历史版本为新草稿 | ⬜ |
| `POST /admin/professions/definition/draft` | 创建职业定义草稿 | ⬜ |
| `GET /admin/professions/definition/metadata` | 读取职业定义展示元数据 | ⬜ |
| `POST /admin/professions/definition/publish` | 发布职业定义版本 | ⬜ |
| `POST /admin/professions/definition/retire` | 停用/归档职业定义 | ⬜ |
| `POST /admin/professions/definition/rollback` | 回滚职业定义至历史版本 | ⬜ |
| `POST /admin/professions/scheme/copy` | 复制等级方案为新草稿 | ⬜ |
| `POST /admin/professions/scheme/draft` | 创建等级方案草稿 | ⬜ |
| `POST /admin/professions/scheme/publish` | 发布等级方案 | ⬜ |
| `POST /admin/professions/scheme/retire` | 停用等级方案 | ⬜ |
| `POST /admin/professions/scheme/rollback` | 回滚等级方案至历史版本 | ⬜ |
| `GET /admin/professions/{professionId}` | 读取单个职业完整版本树与操作员名称 | ⬜ |
| `GET /admin/professions/{professionId}/schemes/{schemeId}/impact` | 预估等级方案变更影响人数 | ⬜ |
| `GET /admin/repeater/items` | 读取后台添加的复读记录 | ⬜ |
| `POST /admin/repeater/items` | 添加复读记录 | ⬜ |
| `POST /admin/repeater/{id}/remove` | 移除被举报复读机内容 | ⬜ |
| `GET /admin/reports` | 分页检索举报列表 | ⬜ |
| `POST /admin/reports/{reportId}/handle` | 标记举报为已处理 | ⬜ |
| `POST /admin/reports/{reportId}/ignore` | 标记举报为已忽略 | ⬜ |
| `GET /admin/reserved-words` | 查询保留词列表（需 `menuAdminRWs`） | ⬜ |
| `POST /admin/reserved-words` | 新增保留词（需 `menuAdminRWs`） | ⬜ |
| `POST /admin/reserved-words/remove` | 删除保留词（需 `menuAdminRWs`） | ⬜ |
| `GET /admin/roles` | 角色与邀请码 | ⬜ |
| `POST /admin/roles` | 新增角色（需 `menuAdminRoles`） | ⬜ |
| `DELETE /admin/roles/{roleId}` | 删除非内置且无绑定用户的角色（需 `menuAdminRoles`） | ⬜ |
| `GET /admin/roles/{roleId}/permissions` | 查看角色权限矩阵（需 `menuAdminRoles`） | ⬜ |
| `PUT /admin/roles/{roleId}/permissions` | 角色与邀请码 | ⬜ |
| `POST /admin/salary/pay` | 批量发放工资并返回逐条结果明细（需管理员） | ⬜ |
| `GET /admin/security/monitor` | 查询安全监控、爬虫统计、近期事件与当前开关状态（仅管理员分组） | ⬜ |
| `GET /admin/security/self-check` | 执行安全自检（仅管理员分组） | ⬜ |
| `POST /admin/security/switches` | 保存临时安全开关（仅管理员分组且仅开发模式可写，生产模式只读返回 403） | ⬜ |
| `GET /admin/settings` | 读取站点杂项配置 | ⬜ |
| `PUT /admin/settings` | 更新站点杂项配置 | ⬜ |
| `GET /admin/tags` | 分页查询标签列表（需 `menuAdminTags`） | ⬜ |
| `POST /admin/tags` | 新增标签（需 `menuAdminTags`） | ⬜ |
| `POST /admin/tags/remove-unused` | 清理未使用标签 | ⬜ |
| `PUT /admin/tags/{tagId}` | 更新标签（需 `menuAdminTags`） | ⬜ |
| `GET /admin/tasks/{taskId}` | 查询后台任务 | ⬜ |
| `GET /admin/users` | 分页查询管理用户列表 | ⬜ |
| `GET /admin/users/{userId}` | 查询管理用户详情 | ⬜ |
| `PUT /admin/users/{userId}` | 更新用户资料与状态 | ⬜ |
| `POST /admin/users/{userId}/deactivate` | 永久停用用户账号 | ⬜ |
| `POST /admin/users/{userId}/remove-mfa` | 清除用户两步验证（MFA） | ⬜ |
| `GET /admin/vip/levels` | 查询 VIP 等级配置列表（需管理员） | ⬜ |
| `POST /admin/vip/levels` | 新增 VIP 等级（需管理员） | ⬜ |
| `DELETE /admin/vip/levels/{levelId}` | 删除 VIP 等级（需管理员） | ⬜ |
| `PUT /admin/vip/levels/{levelId}` | 更新 VIP 等级（需管理员） | ⬜ |
| `GET /admin/vip/users` | 分页查询用户 VIP 实例（需管理员） | ⬜ |
| `POST /admin/vip/users` | 管理员免费授予用户 VIP 并发放初始礼包（需管理员） | ⬜ |
| `PUT /admin/vip/users/{userId}` | 修改用户 VIP 等级、状态、到期时间与配置（需管理员） | ⬜ |
| `POST /admin/vip/users/{userId}/extend` | 按天数延长用户 VIP 有效期（需管理员） | ⬜ |
| `POST /admin/vip/users/{userId}/refund` | 按剩余天数折算退还积分并停用 VIP（需管理员） | ⬜ |
