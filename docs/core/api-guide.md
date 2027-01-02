# CampusBridge 1.0 接口使用说明

**版本：** 1.29 · **更新日期：** 2027-01-02

HTTP 路径统一以 `/api/v1` 为前缀。本文仅说明公共响应与错误契约、认证调用顺序、文件与动态载荷约定、版本防冲突机制及实时通道协议；业务规则见 [SRS](srs.md)，全部端点路径、请求参数、字段校验与响应模型以代码导出的 [OpenAPI](../openapi.yaml) 为唯一权威来源。

## 1. 公共响应、序列化与错误契约

- **成功 JSON 响应**始终包含 `code`（`SUCCESS`）、`message`、`data` 与 `meta`。没有业务数据时返回 `"data": null`。错误响应始终包含 `code`、`message`、`errors` 与 `meta`。`meta.requestId` 与响应头 `X-Trace-Id` 一致，`meta.timestamp` 为服务端生成响应的时间。HTTP `204` 无响应体。图片读取返回对应媒体字节，通知流使用 `text/event-stream`。
- **字段缺失与空值**在 OpenAPI 中分别由 `required` 和字段的取值类型表达。未填写标题的草稿仍返回 `"title": null`。任务详情仅在调用者有权查看履约记录时返回 `history`、`submissions` 等履约字段。
- **严格类型序列化**：整数字段（星级、积分、金额等）仅接受整数，枚举字段仅接受名称字符串；传入小数或数字枚举返回 HTTP `400`。认证相关接口返回 `Cache-Control: no-store`。
- **业务 ID** 使用 UUID 字符串。路径、查询参数、JSON、WebSocket 信令与 JWT 的 `sub` 均保留完整字符串。版本号、消息序号和数量仍为整数。
- **分页与游标**。常规列表返回 `PagedResult`（`items`、`page`、`size`、`total`）。私聊消息按会话内的 `sequence` 升序返回 `items` 和 `hasMore`。首次不传游标时取最新一页，向前翻页传 `beforeSequence`，增量补拉传 `afterSequence`。两个游标互斥，均不含边界消息。`afterSequence=0` 从首条开始。

| HTTP 状态 | 典型错误码与客户端处理约定 |
| --- | --- |
| 400 | `INVALID_REQUEST` 表示请求格式错误；`VALIDATION_FAILED` 在 `errors` 数组中逐项返回 `field` 与 `message`；其余错误的 `errors` 为空数组 |
| 401、403 | `AUTHENTICATION_REQUIRED` 需重新认证，`INVALID_CREDENTIALS` 表示账号或密码错误，`ACCESS_DENIED` 表示权限不足，`CSRF_VALIDATION_FAILED` 需重新获取 CSRF 凭据 |
| 404、409 | `RESOURCE_NOT_FOUND` 或具体资源码表示目标不存在；`RESOURCE_CONFLICT`、`TASK_STATE_CONFLICT`、`TASK_DEADLINE_EXPIRED`、`ALREADY_CHECKED_IN_TODAY` 等表示状态或版本冲突，客户端应刷新最新业务状态后由用户重新核对 |
| 405、413、415 | 分别为 `METHOD_NOT_ALLOWED`、`REQUEST_TOO_LARGE`、`UNSUPPORTED_MEDIA_TYPE` |
| 429 | 登录频控返回 `LOGIN_RATE_LIMITED`，验证码频控返回 `EMAIL_CODE_RATE_LIMITED` 或 `EMAIL_CODE_DAILY_LIMIT_REACHED`，通用限流返回 `RATE_LIMITED`；响应头 `Retry-After` 给出等待秒数 |
| 500、503 | `INTERNAL_ERROR` 表示服务端异常；`AUTH_SERVICE_UNAVAILABLE` 表示认证依赖存储暂不可用；`SERVICE_UNAVAILABLE` 表示通用服务不可用 |

## 2. 认证、刷新与实名调用顺序

### 2.1 Web 端认证（Cookie + CSRF）

1. **获取 CSRF 凭据**：调用 `GET /auth/csrf` 获取 `XSRF-TOKEN` Cookie，后续对登录、续期、退出请求同时携带该 Cookie 及同名值的 `X-XSRF-TOKEN` 请求头。
2. **登录与令牌保存**：调用 `POST /auth/login` 成功后返回 `accessToken` 与 `expiresIn`（900 秒），刷新凭据由 `HttpOnly; SameSite=Strict` 的 `CB-REFRESH` Cookie 下发（默认启用 `Secure`，本地 HTTP 联调见[运行配置](development.md#运行配置)）。访问令牌仅存内存，通过 `Authorization: Bearer <accessToken>` 访问受保护接口。登录成功后先重新调用 `GET /auth/csrf` 再发起后续认证写请求。
3. **单飞续期与登出**：访问令牌过期时调用 `POST /auth/refresh`，客户端同一时刻仅发起一次刷新并由并发等待请求复用结果。刷新凭据每次轮换，旧凭据重放会撤销整条 7 天会话。退出调用 `POST /auth/logout`（即使刷新 Cookie 缺失或已失效仍返回 `200`）。

### 2.2 原生客户端认证（JSON 令牌）

面向不支持浏览器 Cookie/CSRF 链路的原生客户端，后端提供平行的匿名 JSON 认证入口（响应均带 `Cache-Control: no-store`，与 Web 共用同一 Redis 7 天刷新会话、限流与重放撤销规则）：

| 路径 | 调用约定 |
| --- | --- |
| `POST /auth/token/login` | 提交 `email`、`password` 及可选旧 `refreshToken`（登录成功后撤销旧会话）；返回 `accessToken`、`expiresIn`、`refreshToken`、`refreshExpiresIn` |
| `POST /auth/token/refresh` | 提交当前 `refreshToken`，原子轮换并返回最新身份签发的访问令牌与新刷新令牌；客户端同一设备需保持单飞刷新 |
| `POST /auth/token/logout` | 可选提交 `refreshToken`，撤销对应会话并断开关联实时通道；令牌无效或缺失仍返回成功 |

客户端须将 `accessToken` 仅驻留内存，将 `refreshToken` 保存于平台提供的受保护凭据存储。

### 2.3 两步邮箱验证与实名资格刷新

- **注册与忘记密码**：先发送并校验 6 位邮箱验证码（`send-code` → `verify-code`），校验通过即消费验证码并返回 5 分钟有效的一次性操作凭证（仅存当前页面内存），再调用对应 `confirm` 接口完成注册或重置密码。凭证失效时需重新验证邮箱。
- **实名审核通过后刷新资格**：普通请求按访问令牌中签发时的角色与实名资格授权；用户通过实名审核后，客户端可立即调用刷新接口换取携带最新实名资格的访问令牌。

## 3. 文件上传与动态载荷约定

- **随业务请求提交**：带图接口使用 `multipart/form-data`，JSON 业务体放在 `data` 部分（`application/json`），单图接口使用 `file`（头像、实名证明），多图接口使用同名 `files`（帖子、完成凭证、争议举证、私聊，单次上限与像素限制见 [SRS 第 9.3 节](srs.md#93-文件存储与权限读取)）。
- **帖子编辑配图（`keepFileIds` 语义）**：编辑帖子支持纯 JSON 或 multipart 提交；在 multipart 中，`keepFileIds` 省略或为 `null` 时按原顺序保留已有图片并将新图追加至末尾，传入数组时按数组顺序保留指定旧图，传入空数组 `[]` 时清空已有图片。
- **私聊正文**　发送私信的 `content` 和创建会话时可选的 `initialMessage` 均为有序片段数组。文字用 `{type: "text", text}`，引用用 `{type: "task", taskId}`、`{type: "post", postId}`、`{type: "user", userId}` 或 `{type: "reply", postId, replyId}`。创建会话可附带文字和引用。向 `POST /conversations/{conversationId}/messages` 发送文字和引用时使用 JSON。带图时使用 multipart，在 `data.content` 中按顺序插入 `{type: "image", index}`，`index` 从 0 开始，与本次上传的 1～9 个 `files` 一一对应。HTTP 响应和 WebSocket 消息的图片片段均为 `{type: "image", fileId, imageUrl}`。
- **引用标题**　`GET /content/titles` 接受 `taskIds`、`postIds`、`userIds` 和 `replyIds`，每类最多 100 个。只返回当前用户可见的记录，类型值为 `TASK`、`POST`、`USER` 或 `REPLY`。回复返回所属 `postId` 和前 80 字，客户端同时匹配帖子和回复编号。
- **内容流互斥筛选**：综合内容流查询设置 `category`、`campus` 或 `rewardType` 时仅返回任务条目，设置 `tag` 时仅返回帖子条目，两类筛选不同时生效；`followingOnly=true` 要求已登录。
- **受权图片读取**：客户端始终使用业务响应返回的受权 URL 读取图片，不拼接内部路径；实名、交付凭证、争议举证、治理快照与私聊图片按当前访问身份实时校验权限。

## 4. 并发防冲突与版本回传约定

下列多步或高并发写操作要求客户端把最近一次读取到的版本或范围标识原样回传，服务端在持锁期间核对；不匹配时返回 `409`，客户端须重读最新数据并由用户确认后再提交：

| 业务场景 | 必传标识 | 防护目标 |
| --- | --- | --- |
| 撤回待审实名申请 | 查询参数 `verificationId` | 防止误撤回已变更或重新提交的申请 |
| 更新、删除或发布任务草稿 | 查询参数 `draftVersion` | 防止多标签页或跨端覆盖较新的草稿内容 |
| 招募期编辑、抢单、申请、选人 | 请求体 `termsVersion` | 确保操作基于用户实际核对过的任务约定 |
| 发布者确认验收或退回补交 | 请求体 `proofId` | 防止对已被补交替换的旧凭证执行验收或退回 |
| 管理员提交争议终局裁决 | 请求体 `evidenceVersion`（每次补证加一，初始为 `0`） | 防止忽略查阅后新增的双方举证材料 |
| 管理员合并驳回或处分举报 | 请求体 `scope`（`reportCount`、`latestReportId`） | 防止忽略查阅后新增的同目标举报 |

## 5. 实时通道协议

### 5.1 私聊 WebSocket（`/api/v1/ws/chat`）

1. **短效票据建连**：客户端凭有效访问令牌调用 `POST /chat/ws-ticket` 换取 30 秒有效的一次性票据，以 `/api/v1/ws/chat?ticket=…` 建连；服务端建连时核验刷新会话一次，并每 20 秒清理到期连接。
2. **读写分工与信令**：发送消息、上传图片与标记已读均走 HTTP 接口；WebSocket 推送对方新消息与已读回执，并支持携带 `conversationId` 的 `PRESENCE`（在线状态）与 `TYPING`（正在输入）瞬态信令。
3. **消息与已读回执**。`MESSAGE` 携带 `message` 及其 `sequence`，`READ` 的 `sequence` 是对方已读的最大序号。会话列表中 `lastSequence` 表示最新消息序号，`lastReadSequence` 表示当前用户已读的最大序号。空会话两者均为 `0`。
4. **断线恢复**。重新申请票据并建连后，把该会话上次通过 HTTP 连续同步到的序号作为 `afterSequence`，逐页补拉到 `hasMore` 为 `false`。与实时推送按消息 `id` 去重，按 `sequence` 排序。提前到达的推送不推进补拉游标。

### 5.2 站内通知 SSE（`/api/v1/notifications/stream`）

- **建连与心跳**：携带 `Authorization: Bearer <accessToken>` 建立流式连接，响应包含 `Cache-Control: no-store` 与 `X-Accel-Buffering: no`。服务端按刷新会话剩余有效期设置超时，每 20 秒发送心跳注释。
- **事件类型**：`connected`（数据 `ok`）、`notification.created`（通知基础对象，展示完整上下文时重拉列表）、`notification.read`（通知对象）、`notification.read-all`（含 `updatedCount`）。会话撤销时同步关闭连接；重连后重新查询通知列表与未读统计。
- **回复跨页定位**：从互动通知跳转楼中楼时，调用 `GET /posts/{postId}/replies/{replyId}/location` 获取 `rootId`、`rootOffset` 与可选 `childOffset`（均从 `0` 起算），按每页条数整除加一计算目标页码。
