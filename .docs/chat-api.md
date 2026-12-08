

===== DELETE /api/v3/chat/messages/{messageId}  [撤回聊天室消息] =====
权限范围为 `content.write`。

`DELETE /api/v3/chat/messages/{messageId}`

撤回当前账号发布的聊天室消息，需要 content.write 和 Idempotency-Key。第一方网页的管理员、OP、纪律委员另可沿用旧站权限撤回他人普通消息；第三方访问令牌始终只能撤回本人消息。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |
| Idempotency-Key（Header） | 本次操作的幂等键 | chat-withdraw-001 |
| messageId（Path） | 待撤回消息 ID | 1792304100000 |

请求示例：

```bash
curl --request DELETE 'https://fishpi.cn/api/v3/chat/messages/1792304100000' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Idempotency-Key: chat-withdraw-001'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 撤回结果 | |
| - id | 消息 ID | 1792304100000 |
| - removed | 已撤回 | true |
| - cost | 本次消耗积分 | 32 |

> 无需请求体，也可发送空 JSON 对象。普通用户每天可撤回多次，当天费用依次为 0、32、64……积分，与旧撤回接口共享计次；改名和服务重启不重置计次，平台自然日切换后重新计算。原有管理角色的免费规则保留。
>
> 不存在、已撤回或无权撤回的消息返回 HTTP 404；红包消息对所有角色返回 HTTP 409（message_not_removable），积分不足返回 HTTP 409（insufficient_points）。未提交成功的操作不会扣分或增加计次。 拒绝撤回时保留消息及已有互动，客户端无需按撤回成功清理记录。
>
> 同键重试返回首次成功回执，不重复扣分。报错或断线后请保留原消息 ID 和幂等键重试确认，不要换键；成功后可用消息查询接口确认 HTTP 404，并清理本地记录及 reaction。实时提示可能延迟或丢失。
>
> 回执仍绑定当前账号、目标 ID 和原幂等键，只包含 id、removed、cost。随后角色或客户端变化时可恢复该历史元数据，但不会再次删除、扣分或广播，也不授予新的管理操作；身份和 content.write 校验仍照常执行。
>
> 撤回后消息不再对外可读，平台保留非公开的撤回记录用于管理核查。保存记录失败时撤回不生效，也不会扣分或增加计次；同键重试不会重复生成撤回记录。


===== GET /api/v3/chat/messages/{messageId}  [查询单条消息] =====
权限范围为 `content.read`。

`GET /api/v3/chat/messages/{messageId}`

查询一条聊天室消息，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer 访问令牌；需要 content.read | Bearer ACCESS_TOKEN |
| messageId | 路径参数，消息 ID | 1792304100000 |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/messages/1792304100000' \
  --header 'Authorization: Bearer ACCESS_TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 | 0 |
| data | 消息对象，字段同消息列表 list 中的对象 | `{...}` |
| - id | 消息 ID | 1792304100000 |
| - type | 消息类型 | text |
| - content / contentHtml | 原始 Markdown / 清洗后 HTML | 大家好 |
| - author / card / client / createdAt | 作者、卡片、客户端及时间，结构同列表 | `{...}` |
| - petStatus / tail / medals / appearance | 宠物、小尾巴、勋章及外观，结构与可选规则同消息列表 | `{"text":"今天也来摸鱼 🐟"}`（tail） |

> 消息不存在或已撤回返回 HTTP 404；非法消息 ID 返回 HTTP 422。


===== DELETE /api/v3/chat/messages/{targetId}/reactions  [清除聊天室消息表态] =====
权限范围为 `reactions.write`。

`DELETE /api/v3/chat/messages/{targetId}/reactions`

清除当前账号对该聊天室消息的表情，需要 reactions.write。同一账号、同一目标同时保留一个表情。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | Bearer 访问令牌 | Bearer TOKEN |
| Idempotency-Key | 幂等键，1–128 位字母、数字或 . _ : - | reaction-example-1 |
| targetId | URL 参数，目标 ID | 1770000000000 |

请求示例：

```bash
curl --location --request DELETE 'https://fishpi.cn/api/v3/chat/messages/1770000000000/reactions' \
  --header 'Authorization: Bearer TOKEN' \
  --header 'Idempotency-Key: reaction-example-1'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 |  |
| data | 表态结果 |  |
| - targetId | 目标 ID | 字符串 |
| - targetType | 目标类型，可为 article、comment 或 chat | article |
| - groupType | 表态分组，固定为 emoji | emoji |
| - currentUserReaction | 当前账号的 value，无表态为空字符串；匿名读取为空字符串 | 字符串 |
| - summary | 表情汇总数组，仅包含数量大于零的表情 |  |
| -- value | 提交值 | 字符串 |
| -- emoji | 展示表情 | 字符串 |
| -- count | 表态数量 | 整数 |
| -- selected | 当前账号是否选择 | 布尔值 |
| -- users | 展示名称数组 | [] |
| -- userDetails | 公开用户展示资料数组 | [] |
| --- userName | 用户名 | 字符串 |
| --- displayName | 展示名称 | 字符串 |
| --- avatarURL | 头像地址 | 字符串 |
| - changed | 本次首次执行是否改变表态状态 | 布尔值 |

> 目标不存在或当前不可访问时返回 HTTP 404。相同幂等键重试返回原结果，不会覆盖后来更改的状态；同一目标设置与清除请使用不同键，否则返回 HTTP 409。请求体可省略或为 {}；没有表态时成功返回 changed=false。


===== GET /api/v3/chat/messages/{targetId}/reactions  [读取聊天室消息表态] =====
权限范围为 `content.read`。

`GET /api/v3/chat/messages/{targetId}/reactions`

读取当前可访问聊天室消息的表态汇总。需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | Bearer 访问令牌 | Bearer TOKEN |
| targetId | URL 参数，目标 ID | 1770000000000 |

请求示例：

```bash
curl --location --request GET 'https://fishpi.cn/api/v3/chat/messages/1770000000000/reactions' \
  --header 'Authorization: Bearer TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 |  |
| data | 表态结果 |  |
| - targetId | 目标 ID | 字符串 |
| - targetType | 目标类型，可为 article、comment 或 chat | article |
| - groupType | 表态分组，固定为 emoji | emoji |
| - currentUserReaction | 当前账号的 value，无表态为空字符串；匿名读取为空字符串 | 字符串 |
| - summary | 表情汇总数组，仅包含数量大于零的表情 |  |
| -- value | 提交值 | 字符串 |
| -- emoji | 展示表情 | 字符串 |
| -- count | 表态数量 | 整数 |
| -- selected | 当前账号是否选择 | 布尔值 |
| -- users | 展示名称数组 | [] |
| -- userDetails | 公开用户展示资料数组 | [] |
| --- userName | 用户名 | 字符串 |
| --- displayName | 展示名称 | 字符串 |
| --- avatarURL | 头像地址 | 字符串 |

> 目标不存在或当前不可访问时返回 HTTP 404。

> unavailable 表示该历史消息暂不可读取；仍返回 id 以便继续翻页。详情接口也返回 reactions，需查看表态用户明细时可使用 `GET /api/v3/chat/messages/{targetId}/reactions`。读取红包摘要不会领取红包。


===== PUT /api/v3/chat/messages/{targetId}/reactions  [设置聊天室消息表态] =====
权限范围为 `reactions.write`。

`PUT /api/v3/chat/messages/{targetId}/reactions`

设置当前账号对该聊天室消息的表情，需要 reactions.write。同一账号、同一目标同时保留一个表情。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | Bearer 访问令牌 | Bearer TOKEN |
| Idempotency-Key | 幂等键，1–128 位字母、数字或 . _ : - | reaction-example-1 |
| targetId | URL 参数，目标 ID | 1770000000000 |
| value | 可用表情的 value，见可用表情接口 | heart |

请求示例：

```bash
curl --location --request PUT 'https://fishpi.cn/api/v3/chat/messages/1770000000000/reactions' \
  --header 'Authorization: Bearer TOKEN' \
  --header 'Idempotency-Key: reaction-example-1' \
  --header 'Content-Type: application/json' --data '{"value":"heart"}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 |  |
| data | 表态结果 |  |
| - targetId | 目标 ID | 字符串 |
| - targetType | 目标类型，可为 article、comment 或 chat | article |
| - groupType | 表态分组，固定为 emoji | emoji |
| - currentUserReaction | 当前账号的 value，无表态为空字符串；匿名读取为空字符串 | 字符串 |
| - summary | 表情汇总数组，仅包含数量大于零的表情 |  |
| -- value | 提交值 | 字符串 |
| -- emoji | 展示表情 | 字符串 |
| -- count | 表态数量 | 整数 |
| -- selected | 当前账号是否选择 | 布尔值 |
| -- users | 展示名称数组 | [] |
| -- userDetails | 公开用户展示资料数组 | [] |
| --- userName | 用户名 | 字符串 |
| --- displayName | 展示名称 | 字符串 |
| --- avatarURL | 头像地址 | 字符串 |
| - changed | 本次首次执行是否改变表态状态 | 布尔值 |

> 目标不存在或当前不可访问时返回 HTTP 404。相同幂等键重试返回原结果，不会覆盖后来更改的状态；同一目标设置与清除请使用不同键，否则返回 HTTP 409。重复设置相同 value 不会取消表态，changed=false；设置其他 value 会替换原表情。

> 成功回执可带 data.interaction，表示当前可见的表态状态。目标已不可查看时该字段为 null。状态补查失败时省略该字段。


===== GET /api/v3/chat/barrager/price  [查询弹幕价格] =====
权限范围为 `content.read`。

`GET /api/v3/chat/barrager/price`

读取当前弹幕价格，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/barrager/price' \
  --header 'Authorization: Bearer {accessToken}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 当前价格 | |
| - amount | 当前配置的积分费用 | 5 |
| - unit | 价格显示单位 | 积分 |

> 此接口不发送弹幕或扣分。unit 为显示文本，实际使用积分；价格可能调整，消耗以发送时的规则为准。


===== GET /api/v3/chat/bubbles  [聊天气泡] =====
权限范围为 `profile.read`。

- `GET /api/v3/chat/bubbles` 需要登录和 `profile.read`。返回 `{list}`，元素为 `{id,name,access,style,bubbleRevision}`，仅含已发布上架的免费和 VIP 气泡。积分气泡及独立报价版本纳入现有外观商城目录。

- 动态气泡消息的 `appearance` 额外包含 `bubbleRevision` 与发送时的完整 `bubbleStyle`。目录更新、下架、会员或积分权益到期均不改变历史快照。下架后停止首次装备和购买，当前已装备的免费/VIP 气泡可继续使用，积分气泡可用到权益到期。


===== GET /api/v3/chat/game-status  [查询聊天室作者游园状态] =====
权限范围为 `content.read`。

`GET /api/v3/chat/game-status?userIds=1,2`

第一方登录态需要 `content.read` 和 `profile.read`。参数是 1 到 50 个以半角逗号分隔的用户编号。响应的 `data.list` 通过 `userId` 关联作者，不可展示的账号会省略；没有可展示的游戏状态、也没有明确选择的账号会省略。

- 已选展示游戏的账号返回 `gameDisplay`，取值为 `pet`（宠物）、`cultivation`（修仙）、`parking`（抢车位）、`partner`（搭子）；即使对应玩法暂无状态，仍返回其选择。未设置时省略，兼容原展示规则。
- 作者明确选择宠物且当前仍领养宠物时，返回 `petStatus`（宠名 `name`、状态 `state`、等级 `level`、品种 `speciesId`、编号 `petId`）。这是当前状态，和普通发言随消息保存的宠物快照分别读取。
- 已有车位的账号返回 `parkingFree` 布尔值，表示该用户自己的车位当前是否空闲。
- 已开放搭子名片的账号返回 `partner.displayValue`（十进制身价字符串）和 `partner.full`（已到最高成交档）。
- 修仙角色返回 `cultivation`，包含 `realm`（0 到 8 依次为炼气至渡劫）、`ascended`、`realmName`（大境界）、`stageName`（完整小境界）和 `activity`。飞升后 `realm` 仍为 8，大境界显示「飞升」。
- `activity` 为 `idle`（洞府休息）、`meditate`（打坐）、`hunt`（后台历练）或 `boss`（迎战首领）。历练和首领战能确认地点时附 `region`（0 至 8 的地图编号）、`mapName`。确认本次同行且仍是当前灵宠时附 `companion`，仅含 `species` 和 `name`。消息原有的家园宠物快照独立展示。
- 可选的 `portraitVariant` 是该作者已选的立绘款式（`male` 男款、`female` 女款）。省略时按男款展示。
- `look` 是角色实际公开的纸娃娃，四个布尔图层为 `robe`、`hat`、`basket`、`sword`。具名套装可有 `outfit`，已公开的捏脸可有 `face`。已穿戴有效染色或本命时分别附 `dyeColor`（六位十六进制色值）和 `relic`（装备 ID）。
- 读取显示最近一次已结算的境界，保留已有角色的选择，不推进历练、战斗或营业，不为未游玩者建档。

旧站聊天室使用 `GET /chat-room/game-status?userIds=1,2`，由旧站网页登录 Cookie 验证身份，参数、响应字段及展示范围与上面一致。


===== GET /api/v3/chat/messages  [查询消息列表] =====
权限范围为 `content.read`。

`GET /api/v3/chat/messages`

查询聊天室历史消息，需要 content.read。列表按消息 ID 升序排列；不传游标时返回最近一批消息。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer 访问令牌；需要 content.read | Bearer ACCESS_TOKEN |
| size | 条数，1–50，默认20 | 20 |
| before | 可选，只查询此 ID 之前的消息，不含本条；不能与 after 同用 | 1792304100000 |
| after | 可选，只查询此 ID 之后的消息，不含本条；不能与 before 同用 | 1792304100000 |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/messages?size=20' \
  --header 'Authorization: Bearer ACCESS_TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 | 0 |
| data | 消息列表 | `{...}` |
| - list | 消息对象列表，按 ID 升序 | `[]` |
| -- id | 消息 ID | 1792304100000 |
| -- createdAt | 创建时间，毫秒时间戳 | 1792304100000 |
| -- type | text、redPacket、weather、music 或 unavailable | text |
| -- content | 普通消息的原始 Markdown；卡片及 unavailable 为空 | 大家好 |
| -- contentHtml | 普通消息的清洗后 HTML；其他类型为空 | `<p>大家好</p>` |
| -- author | 消息发布时的公开作者信息 | `{...}` |
| --- id | 作者 ID；系统机器人可能为空 | 1630399192600 |
| --- userName | 用户名 | reader |
| --- userNickname | 昵称 | 摸鱼中 |
| --- userAvatarURL | 头像地址 | https://example.com/image.png |
| -- client | 客户端标记，可能为空 | Web/PC网页端 |
| -- petStatus | 可选，普通消息发言时的宠物快照 | `{"petId":"1792304000001","speciesId":"hexiaotun","name":"荷小豚","state":"course","level":12}` |
| --- name | 宠物昵称，纯文本 | 荷小豚 |
| --- state | `idle` 空闲、`rest` 休息、`outing` 外出、`course` 上课、`work` 兼职、`claimable` 待领取 | course |
| --- level | 可选，发言时的宠物等级，整数 1–40 | 12 |
| --- speciesId | 可选，物种 ID，支持 `momota`、`hexiaotun`、`yubingmiao`、`paixiaoyu` | hexiaotun |
| --- petId | 可选，宠物 ID，字符串 | 1792304000001 |
| -- tail | 可选，小尾巴快照 | `{"text":"今天也来摸鱼 🐟"}` |
| --- text | 单行纯文本，可含 Emoji，按纯文本渲染 | 今天也来摸鱼 🐟 |
| -- appearance | 发言时的外观快照，动态气泡可额外含 `bubbleRevision` 和 `bubbleStyle` | `{"bubbleId":"classic","frameId":"none","version":1}` |
| -- medals | 可选，按原顺序返回发言时已公开的勋章，含 `name`、`type`、`description` 和可选 `id` | `[{"id":"12","name":"摸鱼派粉丝","type":"稀有","description":"感谢支持"}]` |
| -- card | 卡片数据；普通消息及 unavailable 为空对象，字段见下表 | `{}` |
| -- reactionsUnavailable | 表态查询失败时为 true，消息正文仍可读取 | true |
| -- reactions | 可读消息的表态快照，含汇总和当前账号的选择 | `{"targetId":"1792304000000","targetType":"chat","groupType":"emoji","currentUserReaction":"","summary":[]}` |
| - hasMore | 当前查询方向是否还有更多消息；不传游标时指更早消息 | true |
| - nextBefore | 本批最早消息 ID，用于继续查询更早消息；空列表为空 | `"1792304000000"` |
| - nextAfter | 本批最新消息 ID，用于查询之后的新消息；空列表为空 | `"1792304100000"` |

卡片字段：

| Key | 说明 | 示例 |
| --- | --- | --- |
| redPacket.type | random、average、specify、heartbeat、rockPaperScissors、dice 或 unknown | random |
| redPacket.message | 红包留言，纯文本 | 一起摸鱼 |
| redPacket.redPacketSkinId | 发送时的红包皮肤。缺失、classic 或未知值均显示默认红金款 | pet-momota |
| redPacket.money | 红包金额 | 256 |
| redPacket.count / got | 总份数 / 已领取份数 | 10 / 2 |
| weather.date | 日期文本，沿用消息中的逗号分隔格式 | 2026-10-18,2026-10-19 |
| weather.weatherCode | 天气代码文本 | CLEAR_DAY,CLOUDY |
| weather.max / min | 最高 / 最低温文本 | 25,26 / 18,19 |
| weather.t / st | 温度 / 体感文本 | 22 / 舒适 |
| music.title | 音乐标题，纯文本 | 一首歌 |
| music.source | 音乐 ID 或地址；不可用时为空 | 123456 |
| music.coverURL | 封面地址，可能为空 | https://example.com/image.png |
| music.from | 音乐来源标记，可能为空 | netease |

> card 中直接使用相应类型的字段，例如 `{"type":"random","message":"一起摸鱼","money":256,"count":10,"got":2}`。所有卡片文本按纯文本展示；content 是源文本，展示 HTML 时使用 contentHtml。
>
> before/after 是数字消息 ID。向前或向后翻页时保留原查询方向，并使用对应游标；空列表时保留上次非空游标。hasMore=false 表示本次查询时该方向已无更多消息，之后仍可能产生新消息。
>
> unavailable 表示该历史消息暂不可读取；仍返回 id 以便继续翻页。详情接口也返回 reactions，需查看表态用户明细时可使用 `GET /api/v3/chat/messages/{targetId}/reactions`。读取红包摘要不会领取红包。
>
> 历史、详情、上下文与实时的消息快照共用这套字段。宠物、小尾巴、勋章和外观用于展示发言时的状态。可选字段缺失时直接省略对应展示，保留正文。旧消息不会按当前配置补齐快照。
>
> `petStatus` 只出现在有作者的普通消息中。宠物资料可从 `GET /api/v3/chat/messages/{messageId}/pet` 查询，旧消息没有 `petId` 时也可用该入口。
>
> `tail.text` 独立于 `content` 和 `contentHtml`。有可见正文的文字、图文混排或「引用加正文」可附带小尾巴。纯引用、纯图片或其他纯媒体、红包、天气、音乐和独立即时事件均不附带。引用、复读读取原正文。精简模式的隐藏仅为前端显示设置。
>
> 勋章名称、类型和说明为纯文本；省略 `medals` 表示没有可用的公开勋章快照。外观缺少有效快照时，气泡和头像框分别采用 `classic` 和 `none`。
>
> 缺少访问凭据返回 HTTP 401，缺少 content.read 返回 HTTP 403；非法或冲突游标、条数超限返回 HTTP 422。


===== POST /api/v3/chat/messages  [发送普通消息] =====
权限范围为 `content.write`。

`POST /api/v3/chat/messages`

发送当前账号的普通聊天室正文，需要 content.write 和 Idempotency-Key。成功后可使用消息查询接口读取详情，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| content | 消息正文，支持 Markdown，最多4096字符。仅发送引用时可留空 | 大家好！ |
| replyToMessageId | 可选，原消息 ID，1 至 32 位数字组成的字符串。设置后另需 content.read | 1792304100000 |
| client | 客户端标记，可选，格式为品牌/版本，支持 `Deepseek Harness`、`Codex`、`WPS` 等客户端名，最多128字符 | WPS/1.0 |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/messages' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: chat-message-001' \
  --data '{"content":"大家好！","client":"Web/MyClient"}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 发送结果 | |
| - id | 消息 ID | 1792304100000 |
| - createdAt | 发送时间 | 1792304100000 |

> 发送引用时，只需传原消息 ID 和自己写的正文。服务端读取当前可见原消息并生成旧客户端可显示的 Markdown，合并后仍受 4096 字符上限和内容规则约束。来源不可见或已撤回时返回 HTTP 404。已提交的同键重放直接返回回执，无需再次读取来源。
>
> 普通正文也支持管理员执法命令：账号具备旧版执法权限时，`执法` 或 `zf` 前缀会复用旧聊天室命令处理；无权限返回 HTTP 403（forbidden）。命令首次提交成功后执行一次，同键同内容重试不会重复执行。完整的红包、音乐、天气、话题、弹幕业务包装及红包/天气/音乐卡片 JSON 仍返回 HTTP 422（special_message_required）；解释性引用按普通正文发送，不执行业务命令或自动 AI 回复。
>
> 正文按平台规则处理并去除首尾空白。client 使用支持的品牌和格式，不能识别的标记不展示。未绑定手机或当前账号不可发言时拒绝发送；需要再次确认正文时返回 HTTP 409（confirmation_required），请使用原 Idempotency-Key 和原请求体再次发送。
>
> 同键同内容重试返回首次结果，不重复发送或扣分；同键不同内容返回 HTTP 409（idempotency_conflict）。服务端错误或断线后也请使用原键和原请求体重试确认结果。广播和提醒可能延迟或丢失，客户端应结合消息查询与实时提示同步记录。

> 服务端按发送时的设置为符合条件的 V3 消息生成可选 `tail`，并按当前宠物状态生成可选 `petStatus`。客户端只发送原正文和可选 `client`，新字段从消息读取接口取得。小尾巴在发送时也会经过内容审核，审核未通过返回 HTTP 422 `content_rejected`，本次消息不会保存。


===== GET /api/v3/chat/messages/{messageId}/context  [查询消息上下文] =====
权限范围为 `content.read`。

`GET /api/v3/chat/messages/{messageId}/context`

查询本条消息及前后相邻消息，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer 访问令牌；需要 content.read | Bearer ACCESS_TOKEN |
| messageId | 路径参数，上下文中心消息 ID | 1792304100000 |
| radius | 前后各取的条数，1–25，默认10；最多返回51条 | 10 |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/messages/1792304100000/context?radius=10' \
  --header 'Authorization: Bearer ACCESS_TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 | 0 |
| data | 上下文 | `{...}` |
| - anchorId | 中心消息 ID | 1792304100000 |
| - list | 消息对象列表，含中心消息一次，按 ID 升序；对象结构同消息列表 | `[]` |
| - hasMoreBefore / hasMoreAfter | 前方 / 后方是否还有更多消息 | true / false |
| - nextBefore | 本批最早消息 ID；前方无消息时为中心 ID | `"1792304000000"` |
| - nextAfter | 本批最新消息 ID；后方无消息时为中心 ID | `"1792304200000"` |

> 中心消息不存在或已撤回返回 HTTP 404；非法 ID 或 radius 超限返回 HTTP 422。位于历史边缘时，仅返回实际存在的相邻消息；可用列表接口及 before/after 继续读取。


===== GET /api/v3/chat/messages/{messageId}/pet  [查询消息列表] =====
权限范围为 `content.read`。

> `petStatus` 只出现在有作者的普通消息中。宠物资料可从 `GET /api/v3/chat/messages/{messageId}/pet` 查询，旧消息没有 `petId` 时也可用该入口。

`GET /api/v3/chat/messages/{messageId}/pet`

需要 `content.read`。返回可见消息的宠物资料与发送人摘要 `user`，活动状态 `state` 取自发言时。宠物仍由同一主人领养时，返回当前等级、经验、`learning` 和 `career`；已归档宠物附加 `archived: true`，学习与职业等级仍按旧宠物 ID 读取。没有宠物 ID 的旧快照通过主人、品种及领养与归档时间核对。无法匹配的历史宠物仍显示发言时的资料，省略成长等级。消息已撤回、不可见或无宠物快照时返回 404。


===== GET /api/v3/chat/mutes  [查询思过崖] =====
权限范围为 `content.read`。

`GET /api/v3/chat/mutes`

查询当前尚未到期的个人聊天室禁言，按解除时间、用户ID升序分页。需要 Bearer 访问令牌及 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer 访问令牌 | Bearer ACCESS_TOKEN |
| p | 页码，默认1 | 1 |
| size | 每页条数，默认20，最多50 | 20 |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/mutes?p=1&size=20' \
  --header 'Authorization: Bearer {accessToken}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 查询结果 | |
| - list | 当前页记录 | [] |
| -- id | 用户ID | 123456 |
| -- userName | 当前用户名 | Fish |
| -- userNickname | 昵称，可空 | 鱼 |
| -- userAvatarURL | 头像地址，可空 | https://example.com/image.png |
| -- expiresAt | 解除时间，毫秒时间戳 | 1793116800000 |
| - pagination | 分页信息 | {} |
| -- p | 当前页码 | 1 |
| -- size | 每页条数 | 20 |
| -- total | 本次查询的有效记录数 | 42 |
| -- pageCount | 总页数 | 3 |
| - hasMore | 是否有下一页 | true |

> 仅包含当前有效账号的个人禁言，不含全体禁言、风控记录、禁言原因或操作者。状态改变或到期后，分页结果可能变化；服务暂不可用时返回503，请勿当作空名单。


===== GET /api/v3/chat/online-users  [查询在线用户] =====
权限范围为 `content.read`。

`GET /api/v3/chat/online-users`

查询当前统计范围内的聊天室在线用户，需要 content.read。按用户名升序排列，同一用户的多个连接只返回一次。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| p | 页码，默认1 | 1 |
| size | 每页条数，默认20，最多50 | 20 |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/online-users?p=1&size=20' \
  --header 'Authorization: Bearer {accessToken}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 在线用户结果 | |
| - list | 当前页用户 | [] |
| -- id | 用户 ID | 123456 |
| -- userName | 用户名 | Fish |
| -- userAvatarURL | 头像地址 | https://example.com/image.png |
| - pagination | 分页信息 | {} |
| -- p | 当前页码 | 1 |
| -- size | 每页条数 | 20 |
| -- total | 本次结果中对当前阅读者可见的用户数 | 42 |
| -- pageCount | 总页数 | 3 |
| - hasMore | 是否有下一页 | true |
| - nodesSampledAt | 最近一次节点采样时间，尚未采样为0 | 1792304100000 |
| - nodesComplete | 该次采样是否包含全部配置节点 | true |

> 结果合并当前服务实例的聊天室连接及最近一次节点名单；v3 连接只有完成聊天室订阅认证才计入，通知或文章订阅不计入。其他服务实例独立建立的 v3 连接不在此统计范围内。人数为该范围内有效在线账号数，不代表全站实时总人数。
>
> 名单不受资料在线状态设置或查看者角色影响，停用或无效用户不展示。节点名单是采样值，nodesComplete 只描述该次采样是否完整，不保证当前仍在线；请结合 nodesSampledAt 判断时间，连接变化时分页结果可能改变。


===== GET /api/v3/chat/red-packet-types  [读取红包类型目录] =====
权限范围为 `content.read`。

`GET /api/v3/chat/red-packet-types`

获取红包类型及积分风险提示，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer accessToken | Bearer YOUR_ACCESS_TOKEN |

请求示例：

```bash
curl 'https://fishpi.cn/api/v3/chat/red-packet-types' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 0 表示成功 | 0 |
| data | 类型目录 | `{...}` |
| - types | 类型列表 | `[]` |
| -- id | 类型标识：random、average、specify、heartbeat、rockPaperScissors | random |
| -- name | 类型名称 | 拼手气红包 |
| -- mayLosePoints | 领取该类型是否可能损失积分，心跳和猜拳为 true | false |
| - creationSupported | 当前是否提供 v3 创建接口（支持目录中的五类） | true |
| - claimSupported | 当前是否提供 v3 领取接口（支持目录中的五类） | true |

> 当前v3支持目录中五类红包的创建和领取。心跳与猜拳的创建和领取均须显式riskAccepted=true，可能扣除领取者积分。当前未列入骰子红包。


===== GET /api/v3/chat/red-packets/{id}  [读取红包详情] =====
权限范围为 `content.read`。

`GET /api/v3/chat/red-packets/{id}`

读取当前仍可访问的红包消息及领取记录，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer accessToken | Bearer YOUR_ACCESS_TOKEN |
| id | 路径参数，红包消息ID | 1782119519493 |

请求示例：

```bash
curl 'https://fishpi.cn/api/v3/chat/red-packets/1782119519493' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 0 表示成功 | 0 |
| data | 当前红包详情 | `{...}` |
| - id | 红包消息ID | 1782119519493 |
| - type | 红包类型 | average |
| - message | 纯文本留言 | 一起摸鱼 |
| - money | 创建时的税前金额，含义同创建请求 | 100 |
| - count | 总份数 | 2 |
| - got | 已领取份数，含0积分份额 | 1 |
| - redPacketSkinId | 发送时的皮肤，可为 classic、pet-momota、pet-hexiaotun、pet-yubingmiao、sakura-letter 或 sakura-moon。历史红包可缺省，显示默认红金款 | sakura-moon |
| - principalPoints | 支付的总积分 | 200 |
| - poolPoints | 初始奖池总积分 | 194 |
| - taxPoints | 红包税额 | 6 |
| - createdAt | 创建时间，毫秒时间戳 | 1782119519493 |
| - sender | 发送者公开资料 | `{...}` |
| -- id | 用户ID | 123 |
| -- userName | 用户名 | fish |
| -- userNickname | 昵称 | 摸鱼人 |
| -- userAvatarURL | 头像地址 | https://example.com/avatar.png |
| - claims | 已领取记录，按时间排序 | `[...]` |
| -- user | 领取者公开资料，字段同sender | `{...}` |
| -- amount | 领取积分，可为0；心跳和猜拳可能为负数，表示扣款 | 97 |
| -- claimedAt | 领取时间，毫秒时间戳 | 1782119519500 |
| -- gesture | 猜拳领取者出拳，仅猜拳记录存在 | 2 |
| -- outcome | 猜拳领取者结果，win、lose或tie | win |
| -- senderRefundPoints | 猜拳结算退回发送者的积分 | 0 |
| - currentUserClaim | 本人领取结果，未领取时为null | `{...}` |
| -- amount | 本人领取积分，可为0或负数 | 97 |
| -- claimedAt | 本人领取时间 | 1782119519500 |
| -- gesture | 猜拳领取者的出拳，0石头、1剪刀、2布；仅猜拳结果存在 | 2 |
| -- outcome | 猜拳领取者结果，win、lose或tie；仅猜拳结果存在 | win |
| -- senderRefundPoints | 猜拳本次结算退回发送者的积分；仅猜拳结果存在 | 0 |
| - senderGesture | 猜拳发送者出拳，仅发送者本人或已结算后可见 | 0 |
| - recipientIds | 仅专属红包发送者本人可见的接收人ID | `["456"]` |

> 新版红包沿用上表。经典站新发红包使用相同结算服务。旧经典红包返回 `legacy: true` 和已保存的发送者、类型、留言、份数、领取进度、原红包金额（可用时）及公开领取记录，省略无法可靠还原的结算字段；只可查看，不支持通过 v3 领取。消息不存在或已删除时返回404。未领取者和非专属接收人可查看当前可读红包的公开领取记录，但不能取得接收人名单。


===== GET /api/v3/chat/topic  [查询当前话题] =====
权限范围为 `content.read`。

`GET /api/v3/chat/topic`

读取当前聊天室话题，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |

请求示例：

```bash
curl --request GET 'https://fishpi.cn/api/v3/chat/topic' \
  --header 'Authorization: Bearer {accessToken}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 当前话题 | |
| - text | 话题纯文本 | 今天摸什么鱼？ |

> text 应作为纯文本展示。话题修改后会保存，重启不会清空；后续修改会更新当前值。

> 同键同内容重试返回原结果，不重复扣费；同键换内容返回 HTTP 409（idempotency_conflict）。断线或服务端错误后也请保留原键重试。另用新键修改，即使文本相同仍按一次修改收费。原结果不代表最新话题，读取当前值请调用 GET /api/v3/chat/topic。

`WS /api/v3/realtime`

使用票据响应中的 path 连接，等待 authentication.required 后发送 authenticate，认证成功返回 ready。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| type | 认证消息固定为 authenticate | authenticate |
| ticket | 上一步返回的一次性聊天室票据 | OPAQUE_TICKET |

请求示例：

```bash
SOCKET_TICKET='OPAQUE_TICKET' node --input-type=module <<'JS'
const socket = new WebSocket('wss://fishpi.cn/api/v3/realtime');
let heartbeat;
socket.addEventListener('close', () => clearInterval(heartbeat));
socket.addEventListener('message', ({ data }) => {
  const message = JSON.parse(data);
  if (message.type === 'authentication.required') {
    socket.send(JSON.stringify({ type: 'authenticate', ticket: process.env.SOCKET_TICKET }));
  } else if (message.type === 'ready') {
    heartbeat = setInterval(() => {
      if (socket.readyState === WebSocket.OPEN) socket.send(JSON.stringify({ type: 'ping' }));
    }, 25000);
  } else if (message.type === 'chat.sync_required') {
    console.log('丢弃旧缓存并重新读取当前消息窗口');
  } else if (message.type.startsWith('chat.message.')) {
    console.log(message.type, message.data.messageId);
  } else if (message.type === 'chat.topic_changed') {
    console.log('重新读取 GET /api/v3/chat/topic');
  }
});
JS
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| type | authentication.required、ready、pong、chat.sync_required、chat.topic_changed 或下列消息变更类型 | ready |
| data | 消息数据；authentication.required、pong、chat.sync_required 为空对象 | `{...}` |
| - channel | ready 中的订阅类型 | chat |
| - expiresAt | ready 中的连接授权到期时间，毫秒时间戳 | 1792304100000 |
| - messageId | chat.message.* 中的目标消息 ID | 1792304100000 |
| - revision | chat.message.* 或 chat.topic_changed 中的变更版本，字符串 | `"123"` |
| - message | 创建、更新事件可选的完整消息对象，含可用的 `petStatus`、`tail`、`medals` 和 `appearance` | `{...}` |

> 变更类型为 chat.message.created、chat.message.updated、chat.message.deleted、chat.message.reactions，分别表示消息创建、内容/卡片更新、撤回及 emoji reaction 变化。
>
> 创建或更新事件可携带 data.message，表态事件可携带 data.reactions。表态快照包含当前连接所属账号的选择。消息快照或表态事件标记 reactionsUnavailable=true 时，显示表态暂不可用并跳过自动补查。未带标记的旧事件缺失快照时，可按消息 ID 补读相应接口。撤回后移除对应缓存。

> 聊天室实时事件仍逐条发送，每帧为一个 JSON 对象；客户端无需接收事件数组。快照表示读取时的消息或表态状态，revision 仍用于变更顺序及缺口同步。
>
> chat.topic_changed 的 data 仅包含 revision；收到后重新读取 GET /api/v3/chat/topic，不按消息 ID 查询。客户端应忽略无法识别的提示类型。
>
> 首次连接、重连后应主动读取 HTTP 状态。收到 chat.sync_required 时，清除旧消息缓存及版本去重状态，重新同步当前窗口。提示可能重复，不提供按版本断点续传；不能只依赖提示恢复历史状态。
>
> 地址不带查询参数，认证仅提交 type 和 ticket；成功后需定期发送 {"type":"ping"}，收到 pong；建议每25秒一次，连续60秒未发送会关闭连接。服务端推送不会代替客户端心跳，连接授权到期仍需重新取票连接。票据重放/过期、非法消息、令牌或账号失效时连接关闭；刷新访问令牌不会延长已有连接，需重新取票连接。
>
> 本订阅支持已保存消息、emoji reaction、话题变更提示、即时弹幕及下列聊天室公告。发送仍使用 HTTP 接口；不提供在线人数事件。


===== PUT /api/v3/chat/topic  [修改聊天室话题] =====
权限范围为 `content.write`。

`PUT /api/v3/chat/topic`

设置聊天室话题，需要 content.write，每次成功修改消耗 16 积分。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |
| Content-Type（Header） | JSON 请求体 | application/json |
| Idempotency-Key（Header） | 本次操作的唯一键，重试时保持不变 | topic-20261019-1 |
| text | 话题文本，最多 64 个 UTF-16 单位；按聊天室话题字符规则过滤并去除首尾空白，结果不能为空 | 今天摸什么鱼？ |

请求示例：

```bash
curl --request PUT 'https://fishpi.cn/api/v3/chat/topic' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: topic-20261019-1' \
  --data '{"text":"今天摸什么鱼？"}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 本次修改结果 | |
| - text | 保存后的话题纯文本 | 今天摸什么鱼？ |
| - cost | 本次话题费用 | 16 |
| - revision | 字符串形式的变更版本 | 123 |

> 超长或无有效内容返回 HTTP 422；余额不足返回 HTTP 409（insufficient_points）。需要再次确认时返回 HTTP 409（confirmation_required），使用原键及原请求体再次发送。
>
> 同键同内容重试返回原结果，不重复扣费；同键换内容返回 HTTP 409（idempotency_conflict）。断线或服务端错误后也请保留原键重试。另用新键修改，即使文本相同仍按一次修改收费。原结果不代表最新话题，读取当前值请调用 GET /api/v3/chat/topic。
>
> 新旧话题修改均保存当前值，话题与费用未提交成功时不扣分；旧入口正常请求和成功字段保持。客户端应将话题作为纯文本展示。


===== POST /api/v3/chat/barrager  [发送聊天室弹幕] =====
权限范围为 `content.write`。

`POST /api/v3/chat/barrager`

发送即时弹幕，需要 content.write，费用以发送时的弹幕价格为准。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |
| Content-Type（Header） | JSON 请求体 | application/json |
| Idempotency-Key（Header） | 本次发送的唯一键，重试保持不变 | barrage-20261019-1 |
| content | 正文，原始输入最多4096个UTF-16单位；去除HTML后为1至32个UTF-16单位的纯文本，超长拒绝 | 今天也要开心 😀 |
| color | 可选，#RRGGBB颜色，默认#FFFFFF；返回事件统一为大写 | #66CCFF |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/barrager' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: barrage-20261019-1' \
  --data '{"content":"今天也要开心 😀","color":"#66CCFF"}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 本次受理结果 | |
| - id | 弹幕标识，不是聊天历史消息ID | 00000000-0000-4000-8000-000000000001 |
| - createdAt | 受理时间，毫秒时间戳 | 1792304100000 |
| - cost | 本次费用，积分数 | 5 |
| - unit | 当前价格的显示单位 | 积分 |

> 空白、清洗后为空、超长或颜色无效返回 HTTP 422（invalid_barrage）；余额不足返回 HTTP 409（insufficient_points）。需要再次确认时返回 HTTP 409（confirmation_required），使用原键和原请求体再次发送；发送过于频繁返回 HTTP 429。
>
> 同键同请求重试返回原回执，不再次扣费或播放；同键换请求返回 HTTP 409（idempotency_conflict）。发送后价格变化不改变原回执；另用新键视为另一次发送。服务端错误或断线后也请保留原键重试确认结果。
>
> 弹幕为即时动画，不保存到聊天历史，不支持按标识读取、撤回或离线补播。回执表示已受理及扣费成功，不保证每个在线客户端收到动画；提交后的断线或传输失败也不会因同键重试而补播。v3 的 chat.barrager 事件发送给接收请求实例上已连接的 chat 订阅，客户端必须将正文和作者资料按纯文本展示。


===== POST /api/v3/chat/music  [发送音乐卡片] =====
权限范围为 `content.write`。

`POST /api/v3/chat/music`

发送音乐卡片，需要 content.write。标题和来源作为纯文本展示，沿聊天室普通发言资格。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |
| Content-Type（Header） | JSON 请求体 | application/json |
| Idempotency-Key（Header） | 本次发送的唯一键，重试保持不变 | music-20261024-1 |
| title | 去首尾空白，1至128个UTF-16字符的纯文本 | 午后音乐 |
| from | 可省略或空，去首尾空白，最多64个UTF-16字符的纯文本 | 分享者 |
| source | 1至32位网易云歌曲ID，或最多2048字符的合法HTTPS音频地址 | 123456 |
| coverURL | 可省略或空，最多2048字符的合法HTTPS封面地址 | https://example.com/cover.png |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/music' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: music-20261024-1' \
  --data '{"title":"午后音乐","from":"分享者","source":"123456","coverURL":""}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 发送结果 | |
| - id | 消息ID | 1792800000000 |
| - createdAt | 创建时间，毫秒时间戳 | 1792800000000 |

> 不接受HTML标签、控制字符、无效Unicode或超长文本；URL不接受用户凭据、片段、反斜杠及无效端口，完整查询参数会保留。服务端不抓取封面或音频，不保证远程地址可播放，版权、来源服务器限制和浏览器支持会影响播放。
>
> 同键同内容重试返回原发送结果；同键换内容返回409。成功回执不保证消息当前仍存在。需要再次确认时返回409（confirmation_required），保留原键和请求体再次发送；其他发言资格与禁言规则沿聊天室规则。卡片文本不会触发执法、红包、话题等命令，也不会因标题或URL中的用户名产生提及通知。


===== POST /api/v3/chat/realtime-ticket  [获取聊天室连接票据] =====
权限范围为 `content.read`。

`POST /api/v3/chat/realtime-ticket`

获取公共聊天室消息变更订阅票据，需要 content.read。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer 访问令牌；需要 content.read | Bearer ACCESS_TOKEN |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/realtime-ticket' \
  --header 'Authorization: Bearer ACCESS_TOKEN' \
  --header 'Content-Type: application/json' \
  --data '{}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code / msg | 结果码 / 提示 | 0 |
| data | 连接凭据 | `{...}` |
| - ticket | 一次性连接票据 | OPAQUE_TICKET |
| - expiresIn | 可用于认证的剩余秒数，最多60秒 | 60 |
| - path | 同一服务上的 WebSocket 路径，包含部署路径 | /api/v3/realtime |
| - channel | 订阅类型，固定为 chat | chat |

> 请求体可省略或为 {}，不接受用户、房间、频道、scope 或有效期等自定义字段。每次请求签发新票据，无需 Idempotency-Key；最多成功使用一次。
>
> 无访问凭据返回 HTTP 401，缺少 content.read 返回 HTTP 403，多余字段返回 HTTP 422；实时聊天室服务暂不可用返回 HTTP 503（realtime_unavailable）。


===== POST /api/v3/chat/red-packets  [创建聊天室红包] =====
权限范围为 `content.write`。

`POST /api/v3/chat/red-packets`

创建拼手气、普通、专属、心跳或猜拳红包，需要 content.write、activity.write，发送者需满足聊天室发言条件。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer accessToken | Bearer YOUR_ACCESS_TOKEN |
| Idempotency-Key | 请求头，同一次创建重试保持不变 | red-packet-create-001 |
| type | random（拼手气）、average（普通）、specify（专属）、heartbeat（心跳）、rockPaperScissors（猜拳） | average |
| money | 整数积分；猜拳256至10240，其他类型32至10240；普通和专属为每份金额，其他类型为总额 | 100 |
| count | 拼手气和普通必填，1至100份；心跳必填，5至100份；猜拳可不传或传1；专属不传 | 2 |
| recipientIds | 专属必填，1至100个当前有效的其他用户ID，不重复；其他类型不传 | `["123","456"]` |
| message | 可选留言，沿聊天室红包字符过滤后最多20个UTF-16单位，超长返回422 | 一起摸鱼 |
| riskAccepted | 心跳和猜拳必填，必须为布尔值true，表示接受可能扣积分的风险；其他类型不传 | true |
| gesture | 猜拳发送者出拳，整数0石头、1剪刀、2布；其他类型不传 | 0 |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/red-packets' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  --header 'Idempotency-Key: red-packet-create-001' \
  --header 'Content-Type: application/json' \
  --data '{"type":"average","money":100,"count":2,"message":"一起摸鱼"}'
```

猜拳创建示例（心跳改用heartbeat并传count，不传gesture）：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/red-packets' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  --header 'Idempotency-Key: red-packet-rps-create-001' \
  --header 'Content-Type: application/json' \
  --data '{"type":"rockPaperScissors","money":1000,"riskAccepted":true,"gesture":0}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 0 表示成功 | 0 |
| data | 红包创建结果 | `{...}` |
| - id | 聊天消息ID，也是红包ID | 1782119519493 |
| - createdAt | 创建时间，毫秒时间戳 | 1782119519493 |
| - principalPoints | 发送者支付的总积分 | 200 |
| - poolPoints | 可领取的总积分 | 194 |
| - taxPoints | 红包税额 | 6 |

> 普通、拼手气和心跳税率3%，专属税率1%，猜拳税率15%；税后金额向下取整，税额为差额。普通/专属按每份计算后乘份数，专属份数为接收人数；principalPoints = poolPoints + taxPoints。精确有效的 VIP4_YEAR、VIP4_MONTH 免税，所有发送者适用相同金额和份数上限。
>
> 留言保留英文字母、数字、中文基本汉字、空白及 `,，.。！!?？《》`，不接受控制字符。拼手气允许领到0积分，分配保存后不再重抽；红包无自动过期或退款，领完为止，专属接收人发出后固定。未领完的红包消息不能撤回或删除，返回409；领完后按原删除权限处理。失败不部分扣款或创建；遇到暂不可用或响应中断，请保留原键与原参数重试。同键重试返回原结果，不重复发红包；同键不同内容返回409。

> 心跳可能领取负积分，发送者也可参与。以初始税后奖池P及份数N计算，额外金额E=floor(P/N)+10：一个大奖为P+E，其余份额合计为-E，全部份额之和仍为P。领取前余额至少为P，失败不占份额；未领取的份额不公开。
>
> 猜拳发送者不能领取，领取者余额至少为税后金额P。领取者获胜得到P；失败扣P且发送者收回2P；平局领取者不增减、发送者收回P，税额不退。发送者出拳仅本人及结算后可见。客户端必须明确告知风险后再提交riskAccepted=true，不能为用户自动确认。


===== POST /api/v3/chat/red-packets/{id}/claims  [领取聊天室红包] =====
权限范围为 `activity.write`。

`POST /api/v3/chat/red-packets/{id}/claims`

领取一份当前可领取的红包，需要 activity.write，仍须满足当前禁言及领取资格条件。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization | 请求头，Bearer accessToken | Bearer YOUR_ACCESS_TOKEN |
| Idempotency-Key | 请求头，同一次领取重试保持不变 | red-packet-claim-001 |
| id | 路径参数，红包消息ID | 1782119519493 |
| riskAccepted | 心跳和猜拳必填，必须为布尔值true；其他类型不传 | true |
| gesture | 猜拳领取者出拳，整数0石头、1剪刀、2布；其他类型不传 | 2 |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/red-packets/1782119519493/claims' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  --header 'Idempotency-Key: red-packet-claim-001' \
  --header 'Content-Type: application/json' \
  --data '{}'
```

猜拳领取示例（心跳只传riskAccepted，不传gesture）：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/red-packets/1782119519493/claims' \
  --header 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  --header 'Idempotency-Key: red-packet-rps-claim-001' \
  --header 'Content-Type: application/json' \
  --data '{"riskAccepted":true,"gesture":2}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 0 表示成功 | 0 |
| data | 本人领取结果 | `{...}` |
| - id | 红包消息ID | 1782119519493 |
| - amount | 本次领取积分，可为0；心跳和猜拳可能为负数，表示扣款 | 97 |
| - claimedAt | 领取时间，毫秒时间戳 | 1782119519500 |
| - gesture | 猜拳领取者出拳，仅猜拳结果存在 | 2 |
| - outcome | 猜拳领取者结果，win、lose或tie；仅猜拳结果存在 | win |
| - senderRefundPoints | 猜拳本次结算退回发送者的积分；仅猜拳结果存在 | 0 |

> 每人对同一红包只能领取一次，重复操作返回原领取结果，不重复入账。同键换红包或换出拳返回409；猜拳本人已经领取后，换新键也不能改变出拳，返回409；红包领完返回409，非专属接收人领取返回403。领取金额、领取状态及消息更新一起提交，失败不消费份额或部分入账。旧领取接口兼容省略 riskAccepted，并可传 viewOnly=true 只看详情。v3 领取接口仍要求心跳与猜拳显式传 riskAccepted=true。猜拳发送者停用但账号仍存在时继续结算返还；账号已删除返回409，不扣领取者积分或占份额。旧历史红包的原领取规则保持。


===== POST /api/v3/chat/weather  [发送天气卡片] =====
权限范围为 `content.write`。

`POST /api/v3/chat/weather`

分享客户端提供的五日天气卡片，需要 content.write。此接口保存客户端数据，不提供权威天气查询。

请求：

| Key | 说明 | 示例 |
| --- | --- | --- |
| Authorization（Header） | Bearer 访问令牌 | Bearer {accessToken} |
| Content-Type（Header） | JSON 请求体 | application/json |
| Idempotency-Key（Header） | 本次发送的唯一键，重试保持不变 | weather-20261024-1 |
| city | 去首尾空白，1至64个UTF-16字符的纯文本 | 北京 |
| description | 可省略或空，去首尾空白，最多128个UTF-16字符的纯文本 | 客户端预报 |
| days | 固定5项，按日期连续递增 | |
| - date | 有效日期yyyy-MM-dd，年份0001至9999 | 2026-10-24 |
| - code | 天气代码，区分大小写 | CLEAR_DAY |
| - min / max | -100至100的整数，最低不得高于最高 | 5 / 15 |

请求示例：

```bash
curl --request POST 'https://fishpi.cn/api/v3/chat/weather' \
  --header 'Authorization: Bearer {accessToken}' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: weather-20261024-1' \
  --data '{"city":"北京","description":"客户端预报","days":[{"date":"2026-10-24","code":"CLEAR_DAY","min":5,"max":15},{"date":"2026-10-25","code":"CLOUDY","min":6,"max":16},{"date":"2026-10-26","code":"WIND","min":4,"max":14},{"date":"2026-10-27","code":"LIGHT_RAIN","min":5,"max":13},{"date":"2026-10-28","code":"CLEAR_DAY","min":6,"max":17}]}'
```

响应：

| Key | 说明 | 示例 |
| --- | --- | --- |
| code | 状态码 | 0 |
| msg | 结果说明 | |
| data | 发送结果 | |
| - id | 消息ID | 1792800000000 |
| - createdAt | 创建时间，毫秒时间戳 | 1792800000000 |

> code允许：CLEAR_DAY、CLEAR_NIGHT、PARTLY_CLOUDY_DAY、PARTLY_CLOUDY_NIGHT、CLOUDY、LIGHT_HAZE、MODERATE_HAZE、HEAVY_HAZE、LIGHT_RAIN、MODERATE_RAIN、HEAVY_RAIN、STORM_RAIN、FOG、LIGHT_SNOW、MODERATE_SNOW、HEAVY_SNOW、STORM_SNOW、DUST、SAND、WIND。
>
> 日期可跨月或跨年，但必须连续且恰好5天；不限制为今日开始。文本拒绝HTML标签、控制字符、无效Unicode及超长内容，不截断。不接收字符串或小数温度。无效字段返回422，不保存任何消息。同键重试、发言资格及409确认方式与音乐卡片一致。
>
> 两类卡片发送后可通过消息列表、详情和上下文读取。音乐card含title/from/source/coverURL；天气card沿现有date/weatherCode/max/min/t/st格式，前四项为逗号分隔的五日文本，t为城市、st为描述。新卡片文字及URL按保存值返回，客户端需将文字作为纯文本展示。