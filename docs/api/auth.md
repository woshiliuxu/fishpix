# 登录与会话（auth）

共 17 个接口。状态：✅ 已接入 · 🟡 部分 · ⬜ 未做。

| 接口 | 说明 | 状态 |
| --- | --- | --- |
| `POST /auth/app-login/app-decision` | APP 明确确认或拒绝 | ⬜ |
| `POST /auth/app-login/app-status` | APP 读取等待状态 | ⬜ |
| `POST /auth/app-login/claim` | APP 绑定扫码请求 | ⬜ |
| `POST /auth/app-login/decision` | 网页批准或拒绝 APP 登录 | ⬜ |
| `POST /auth/app-login/exchange` | APP 一次换取 v3 令牌 | ⬜ |
| `POST /auth/app-login/requests` | 创建 APP 扫码请求 | ⬜ |
| `POST /auth/app-login/status` | 读取网页登录确认状态 | ⬜ |
| `GET /auth/captcha-options` | 查询账号验证组件 | ⬜ |
| `POST /auth/login` | 登录 | ✅ |
| `POST /auth/logout` | 退出登录 | ⬜ |
| `POST /auth/password-reset/complete` | 完成密码重置 | ⬜ |
| `POST /auth/password-reset/request` | 申请找回密码短信 | ⬜ |
| `POST /auth/refresh` | 刷新登录状态 | ✅ 由 OkHttp Authenticator 自动调用 |
| `GET /auth/registration-options` | 查询注册选项 | ⬜ |
| `POST /auth/registration/complete` | 完成注册 | ⬜ |
| `POST /auth/registration/request` | 申请注册短信 | ⬜ |
| `POST /auth/session` | API v3 接口 | ⬜ |
