# CampusBridge 1.0 接口使用说明

**版本：** 1.26 · **更新日期：** 2026-12-24

HTTP 路径均以 `/api/v1` 为前缀。本文说明目标调用约定，任务状态与裁决规则见 [SRS 第 6 节](srs.md#6-一对一任务)。联调时按对应服务版本导出的 [OpenAPI](../openapi.yaml) 核对实际路径、请求字段和响应类型。

## 登录、刷新与实名

邮箱统一去除首尾空白并转为小写，最长 120 字符。验证码为 6 位数字字符串，保留前导零。注册、重置和修改密码时，新密码限 8～32 位 ASCII 可见字符（`!` 至 `~`），须含英文字母和数字。登录和改密时的原密码按原值提交。输入格式错误返回 `VALIDATION_FAILED`，可在原验证码或凭证有效期内修正后再提交。

1. 向 `POST /auth/register/send-code` 提交 `email`，再向 `POST /auth/register/verify-code` 提交 `email` 和六位 `code`。验证成功即消耗验证码，返回的 `data.registrationToken` 仅保存在当前页面内存。5 分钟内向 `POST /auth/register/confirm` 提交同一 `email`、`registrationToken`、`password` 及可选的 `nickname`。收到 `INVALID_REGISTRATION_TOKEN` 时重新验证邮箱。注册成功返回用户编号，同时开立零余额积分账户。欢迎通知在事务提交后写入。原 `POST /auth/register` 仍接受 `email`、未使用的 `code`、`password` 及可选的 `nickname` 一次提交。
2. 先调用 `GET /auth/csrf`，保存响应的 `XSRF-TOKEN` Cookie。向 `POST /auth/login` 提交邮箱与密码，同时发送该 Cookie 并把同一值放入 `X-XSRF-TOKEN` 请求头。登录和续期成功时，`data` 只含 `accessToken` 和 `expiresIn`（秒，值为 `900`）。设备刷新凭据存入 `HttpOnly; SameSite=Strict` 的 `CB-REFRESH` Cookie。默认同时为刷新和 CSRF Cookie 设置 `Secure`，可按[运行配置](development.md#运行配置)进行本地 HTTP 联调。同一浏览器再次登录时，服务端在完成账号复核和访问令牌签发后建立新会话，并撤销原刷新 Cookie 对应的会话。登录成功后先重新调用 `GET /auth/csrf`，再执行下一次认证写请求。
3. 受保护资源使用 `Authorization: Bearer <accessToken>`。访问令牌过期时，以同样的 CSRF 头和 Cookie 调用 `POST /auth/refresh`。一次只发起一次刷新，所有等待请求复用刷新结果。刷新凭据每次轮换，已消费的凭据被再次使用会撤销该设备会话。刷新期限从登录算起为七天。普通 HTTP 请求按访问令牌中签发时的角色和实名资格授权。账号封禁后，新登录和续期均被拒绝，当前访问令牌按原定时间到期；若为限时封禁且已到达 `disabled_until`，登录或续期时自动恢复账号启用状态并清空到期时间与封禁原因。
4. `POST /auth/logout` 使用刷新 Cookie 和 CSRF 凭据，撤销本设备会话并清除刷新和 CSRF Cookie。刷新 Cookie 缺失、无效或过期时仍返回 200。原刷新会话关联的 SSE 与 WebSocket 随撤销断开。已签发的访问令牌仍可用于普通 HTTP 请求直至到期。改密用 `PUT /account/password`，换绑邮箱使用 `PUT /account/email`、`PUT /account/email/confirm`。验证码只通过配置的邮件通道投递。
5. 忘记密码时向 `POST /auth/password/send-code` 提交 `email`，再向 `POST /auth/password/verify-code` 提交 `email` 和六位 `code`。验证成功即消耗验证码，返回的 `data.resetToken` 仅保存在当前页面内存。5 分钟内向 `POST /auth/password/confirm` 提交同一 `email`、`resetToken` 和 `newPassword`。凭证仅可使用一次，收到 `INVALID_PASSWORD_RESET_TOKEN` 时重新验证邮箱。原 `POST /auth/password/reset` 仍接受 `email`、未使用的 `code` 和 `newPassword` 一次提交。
6. 实名申请使用 `POST /verifications`，以 multipart 的 `data` JSON 部分提交姓名、学号、学校和可选院系，`file` 提交一张证明图。本人通过 `GET /verifications` 查状态和材料。调用 `DELETE /verifications/current` 撤回时，须将页面所示待审申请的 `id` 作为查询参数 `verificationId` 传入。若该编号不对应本人的待审申请，接口返回 409，客户端应重新查询实名状态。管理员通过 `GET /admin/verifications` 按状态（`PENDING` / `VERIFIED` / `REJECTED`）及关键词分页查询实名审核记录（保留待审查询入口），并在 `/admin/verifications/{id}/approve`、`/reject` 下审批。审核通过后，客户端可立即续期取得带有新实名资格的访问令牌。学号首次核准授予 100 积分。
7. 管理端通过 `GET /admin/users` 按关键词（邮箱/昵称）、账号状态与实名状态分页检索用户，通过 `POST /admin/users/{userId}/disable`（支持可选封禁天数与原因，留空为永久封禁，禁止封禁管理员账号）与 `POST /admin/users/{userId}/enable` 手动封禁和解禁账号。后台封禁与举报封禁均取较严的处罚，永久封禁优先，限时封禁取较晚的到期时间。已有处罚更严或期限相同时返回成功，保留原原因。新增或延长封禁同步撤销全部刷新会话并关闭 SSE/WebSocket，通知目标用户。手动解禁后通知目标用户。

注册时可省略 `nickname`，更新资料时必须填写。昵称长度为 1～20 个 Unicode 码点，首尾不含空白，全文不含控制字符。兴趣和技能标签数组中的每一项均须为字符串。

本人账号和资料分别使用 `GET /users/me` 和 `GET /users/me/profile` 查询，后者提供昵称和头像。登录用户可通过 `GET /users/search` 按昵称检索已启用账号。结果包含用户编号、昵称、头像、校区、院系 `college`、简介 `bio`、实名标记和当前用户的关注状态 `followedByCurrentUser`。完整匹配优先，组内按昵称和用户编号升序分页。通过 `POST /users/{id}/follow` 与 `DELETE /users/{id}/follow` 关注或取消关注其他已启用用户（首次关注向对方发送关联关注者主页的站内通知）。公开主页 `GET /users/{id}/profile` 展示昵称、头像、实名标记、分角色任务完成次数、违约次数、合作评价、关注数、粉丝数、当前用户关注态与互关标记；其 `/following`、`/followers`、`/posts`、`/tasks`、`/reviews`、`/review-summary` 子资源分别提供关注列表、粉丝列表（含昵称、可空头像、实名标记与互关标记）、公开发帖、公开发单记录（`PublicTaskSummary` 含报酬方式、线上金额、报酬说明、校区与地点、截止时间）、收到的评价及角色统计，本人发帖列表通过 `GET /users/me/posts` 查询（含待审、驳回与已关闭评论的帖子）。登录邮箱和原始实名材料属于私有数据。目标用户不存在时，公开评价列表和摘要返回 404。任务评价列表对缺失任务返回 404，对无权查看的登录用户返回 403。

## 原生客户端认证

原生客户端可匿名调用以下 JSON 接口。令牌通过请求体和响应体传递，无需 Cookie 或 CSRF 凭据。三个接口均使用 `Cache-Control: no-store`。

| 路径 | 请求 JSON | 成功响应 |
| --- | --- | --- |
| `POST /auth/token/login` | `email`、`password`、可选的 `refreshToken` | `200 ApiResponse<TokenLoginView>`。传入旧令牌可在登录成功后撤销对应会话。其他设备的会话独立保留 |
| `POST /auth/token/refresh` | 必填且非空白的 `refreshToken` | `200 ApiResponse<TokenLoginView>`。轮换刷新令牌，并按最新角色和实名资格签发访问令牌 |
| `POST /auth/token/logout` | 请求体可省略，也可提交可选的 `refreshToken` | `200 ApiResponse<Void>`。有效令牌撤销对应会话并断开关联 SSE 与 WebSocket，令牌缺失、无效或过期时仍返回成功 |

`TokenLoginView` 含 `accessToken`、`expiresIn`（900 秒）、`refreshToken`、`refreshExpiresIn`（刷新会话剩余秒数）。刷新会话从登录起最多有效七天，轮换不延长会话期限。同一设备同时只发起一个刷新请求，成功后用新令牌替换旧令牌。无效、过期或被重放的刷新令牌返回 `401 AUTHENTICATION_REQUIRED`，重放已消费的令牌时还会撤销整条会话。

登录与 Web 共用来源 IP 限流、账号失败冷却与封禁规则。账号封禁期间，登录和刷新均返回 `401 AUTHENTICATION_REQUIRED`。限时封禁到期后可重新登录，仍有效的刷新会话也可触发账号恢复。已被撤销的会话需要重新登录。

`accessToken` 仅驻留内存，通过 `Authorization: Bearer <accessToken>` 访问受保护资源。HarmonyOS 客户端将 `refreshToken` 保存于系统保护的凭据存储（Asset Store / HUKS）。

## JSON、分页与文件

普通成功响应使用 `application/json`，含 `code`、`message`、`data` 和 `meta`，成功码为 `SUCCESS`。错误响应含 `code`、`message`、`errors` 和 `meta`。`meta.requestId` 与响应头 `X-Trace-Id` 相同。HTTP 204 无响应体，图片接口返回媒体字节，事件流使用 `text/event-stream`。

JSON 请求中，星级、积分等整数字段使用整数，枚举字段使用名称字符串。小数传给整数字段或用数字表示枚举时返回 HTTP 400。资料、任务、草稿及筛选条件中的 `campus` 取 `仙林`、`鼓楼`、`浦口`、`苏州` 之一，正式任务必填，可选字段未选择时省略。

| HTTP 状态 | 典型错误码与调用处理 |
| --- | --- |
| 400 | `INVALID_REQUEST` 表示请求格式错误。`VALIDATION_FAILED` 会在 `errors` 中逐项返回 `field` 和 `message`。其他错误的 `errors` 为空数组 |
| 401、403 | `AUTHENTICATION_REQUIRED` 需要重新认证，`INVALID_CREDENTIALS` 表示邮箱或密码错误，`ACCESS_DENIED` 表示权限不足，`CSRF_VALIDATION_FAILED` 可重新获取 CSRF 凭据 |
| 404、409 | `RESOURCE_NOT_FOUND` 或具体业务资源错误码表示目标不存在。`RESOURCE_CONFLICT` 表示资源状态冲突，客户端按具体操作处理。`TASK_STATE_CONFLICT`、`TASK_DEADLINE_EXPIRED`、`ALREADY_CHECKED_IN_TODAY` 等表示当前状态不允许操作 |
| 405、413、415 | 分别为 `METHOD_NOT_ALLOWED`、`REQUEST_TOO_LARGE`、`UNSUPPORTED_MEDIA_TYPE` |
| 429 | 登录频控返回 `LOGIN_RATE_LIMITED`，验证码频控按发送冷却和当日上限分别返回 `EMAIL_CODE_RATE_LIMITED` 或 `EMAIL_CODE_DAILY_LIMIT_REACHED`。响应头 `Retry-After` 以秒表示等待时间。通用限流响应使用 `RATE_LIMITED` |
| 500、503 | `INTERNAL_ERROR` 表示服务器内部错误，`AUTH_SERVICE_UNAVAILABLE` 表示会话、限流或验证码依赖的认证服务暂不可用，`SERVICE_UNAVAILABLE` 表示通用服务不可用 |

`/auth/csrf`、`/auth/login`、`/auth/refresh` 和 `/auth/logout` 的响应使用 `Cache-Control: no-store`。

| 查询 | 返回内容 |
| --- | --- |
| 使用 `PagedResult` 的任务、积分流水、帖子、通知、会话、评价及治理列表 | `data.items`、`data.page`、`data.size`、`data.total` |
| `GET /conversations/{id}/messages` | `items`、`hasMore`；`beforeId` 向前翻页，`afterId` 补拉更新，两者互斥 |

带图内容通过业务接口随业务记录提交。multipart 中的 `data` 使用 `application/json`，多张图片使用同名 `files` 部分。发帖、编辑帖子、提交完成凭证及发起争议每次最多上传 9 张。编辑后保留和新增的图片合计最多 9 张。图片补证每次提交 1～9 张。头像、实名证明和私聊单图使用 `file`。单张图片上限 5 MB。读取使用响应给出的业务 URL；实名、履约、争议、治理证据和私信图片分别校验读取者与所属记录的关系。

## 任务与积分

### 公开查询与账目

`GET /users/me/frozen-tasks` 按 `page`、`size` 分页列出本人仍在冻结的任务、金额和冻结时间。每条任务至多一笔托管单，审核驳回后退款，该任务退出冻结列表。

`GET /content` 和 `GET /tasks` 只列出招募截止前的 `OPEN` 任务。关键词可匹配标题、描述、公开地点和目的地。

个人主页的 `GET /users/{userId}/tasks` 返回该用户公开发布的任务，状态为招募中（`OPEN`）、进行中（`IN_PROGRESS`）或已完成（`COMPLETED`）。主页与内容流中的任务都提供接单方式 `matchingMode`、送达地点 `deliveryLocation` 和描述摘要 `summary`。摘要取描述前 120 个字符，超出时追加 `...`。

内容流使用 `keyword`、`tag`、`itemTypes`、`sortBy`、`page` 和 `size` 查询，`followingOnly=true` 时只返回当前用户已关注作者发布的内容，未登录调用返回 401。`category`、`campus`、`rewardType` 三个任务条件设置后内容流只返回任务条目；`tag` 设置后只返回帖子条目，两类条件不能同时生效。每条 `ContentItemView` 附带作者头像 `authorAvatarUrl`、帖子配图地址 `images` 与 `imageCount`、回复数 `replyCount`、点赞数 `likeCount`、收藏总数 `markCount`，以及当前请求用户的点赞状态 `viewerLiked`、收藏状态 `viewerMarked` 和作者关注状态 `viewerFollowsAuthor`。未登录时这三个状态均为 `false`。帖子状态为 `PUBLISHED`，任务状态为 `OPEN`。任务条目另带任务品类 `category` 和 `deadline`，配图为空，三项互动计数均为 0。

积分账户、每日签到和积分流水分别使用 `GET /points`（含 `checkedInToday` 与 `recentCheckInDates`，后者按北京时间倒序列出含今日在内近七天的签到日期，数组长度即签到天数）、`POST /points/check-ins` 和 `GET /points/transactions`，签到按北京时间自然日记账。积分流水按编号倒序分页，每条含 `remark`。可选参数 `before` 将分页结果限制为编号小于该值的流水。

### 我的任务

| 查询 | 用途与筛选 |
| --- | --- |
| `GET /users/me/tasks/pending` | 待我处理。每项任务一行，返回 `taskId`、本人角色、报酬、主要动作 `nextAction`、相关时限 `dueAt` 和必要业务信息 |
| `GET /users/me/tasks/pending-count` | 当前待办件数，与待办分页的 `total` 使用同一判定条件 |
| `GET /users/me/tasks` | `role=REQUESTER` 查我发布的，`role=PROVIDER` 查我参与的接单记录。`status` 筛选任务状态 |
| `GET /task-applications/mine/page` | 我参与的申请记录。`status` 筛选申请结果，`taskId` 定位本人的申请，关键词还可匹配申请留言 |
| `GET /task-drafts/page` | 本人草稿，按最后编辑时间排序 |

列表使用 `page`、`size` 分页。记录按 `keyword` 搜索标题与描述。申请、接单和草稿分别按申请、接单和编辑时间排序，`sortBy` 默认 `NEWEST`，可选 `OLDEST`。发布记录可按发布时间或招募截止排序。时间相同按记录编号同向排序。

仅待办查询返回 `nextAction`。选人 `SELECT_PROVIDER` 附有效申请数 `candidateCount`，交付 `SUBMIT` 和补交 `RESUBMIT` 附当前有效期限，验收 `CONFIRM` 附自动验收时间。答复解除申请 `RESPOND` 优先于交付，仍返回 `deliveryDeadline` 和解除申请编号。每种动作均以 `taskId` 打开任务详情。读取或删除通知只影响消息状态。

### 从发布到验收

`GET /tasks/{taskId}` 返回任务约定、状态、约定版本 `termsVersion`、本人关系、有效期限与已确定的自动处理时间，并按权限提供 `routeHint`、历次凭证 `submissions`、解除记录 `negotiations`、任务历史 `history`、争议摘要和报酬结果。`GET /task-applications/mine` 返回本人申请与可见任务摘要，发布者可通过 `GET /tasks/{taskId}/applications` 查看有效候选人（有效申请判定规则见 [SRS 第 6.2 节](srs.md#62-需求发布草稿箱与双接单模式)）。任务详情中的用户摘要与候选人摘要提供实名标记、对应角色的完成次数、好评率和评价数；私密材料和附件按请求时的权限读取。

| 操作 | 请求与结果 |
| --- | --- |
| 个人草稿 | `GET /task-drafts`、`GET /task-drafts/{draftId}`、`POST /task-drafts`、`PUT /task-drafts/{draftId}`、`DELETE /task-drafts/{draftId}` 维护本人草稿。`POST /task-drafts/{draftId}/publish` 提交完整需求，成功后创建任务并移除草稿。更新、删除和发布均须携带查询参数 `draftVersion`，取读取或保存时返回的版本。版本过期返回 409，核对新稿后再操作 |
| 正式发布 | `POST /tasks` 提交完整需求，包含招募截止 `deadline` 和交付截止 `deliveryDeadline`。交付须晚于招募截止，最晚为首次正式提交后 30 天 |
| 品类与报酬 | `ERRAND` 默认 `DIRECT_ACCEPT`，`AGENCY`、`TUTORING` 默认 `APPLICATION`，发布者可切换。`ONLINE` 填正整数元金额，经站内积分按 1 积分抵 1 元结算。`OFFLINE` 填报酬说明，`FREE` 表示无偿 |
| 私密交付提示 | 发布和编辑时可在 `routeHint` 中填写联系方式，公开字段禁止填写。私密提示仍检查红线词和疑似违规内容 |
| 招募期编辑 | `PUT /tasks/{taskId}` 携带所见 `termsVersion` 和完整约定。仅发布者在 `OPEN`、招募未到期且无有效申请时可编辑。报酬类型和金额固定。重新检查内容，通过后继续招募。保存成功时将剩余待选申请置为 `CANCELLED` 并记录 `handledAt`。需要审核时另建工单。直接拦截保留原值和申请 |
| 冻结与退款 | 线上任务发布时冻结一次，编辑和再次送审沿用同一托管单。`POST /tasks/{taskId}/cancel` 用于待审撤回或取消招募。审核驳回或取消任务时退回冻结报酬 |
| 驳回后另发 | 原任务保留 `REJECTED` 和审核结论。对原任务发起编辑或取消返回 409。客户端预填需求并清空两项截止时间，允许改报酬。用户确认后通过 `POST /tasks` 或草稿发布接口创建新任务 |
| 申请与撤回 | `POST /tasks/{taskId}/applications` 携带所见 `termsVersion` 和留言，按访问令牌中的实名资格提交。`DELETE /task-applications/{applicationId}` 撤回待选申请。申请结束时记录 `handledAt`，再次申请产生新编号 |
| 接单与选人 | `POST /tasks/{taskId}/accept` 抢单，`POST /tasks/{taskId}/applications/{applicationId}/accept` 选人，均携带所见 `termsVersion`。服务端实时核对发布者和拟接单者的账号状态。任一方账号尚未恢复启用时，即使令牌有效也拒绝接单或选人 |
| 放宽交付期限 | 执行中的发布者调用 `POST /tasks/{taskId}/extend` 提交新的 `deliveryDeadline`，须晚于当前期限和操作时间，且在首次正式提交后 30 天内。成功即生效 |
| 协商解除 | 执行中的任一方调用 `POST /tasks/{taskId}/negotiations` 提交 `reason`。通过 `POST /tasks/{taskId}/negotiations/{negotiationId}/decision` 提交 `action`，发起人可 `WITHDRAW`，接收人可 `ACCEPT` 或 `REJECT`，拒绝可附 `rejectionReason`。同意后取消退款 |
| 交付与验收 | `POST /tasks/{taskId}/completion` 提交说明和图片。发布者向同一路径下的 `/confirm` 或 `/reject` 发送 `POST`，均须在 JSON 请求体中提交最新待验 `proofId`。退回另填 `reason`，最多两次。补交至少留足 24 小时 |

任务的 `deliveryDeadline` 表示当前有效交付期限，每轮凭证的同名字段为提交时快照。招募超时、交付逾期取消、自动验收及解除申请有效期按 [SRS 第 6.3 节](srs.md#63-交付解除超时与争议)执行，解除申请失效时的 `expiryReason` 区分 `TIMEOUT`、`SUBMITTED`、`DISPUTED` 和 `CANCELLED`。

约定已修改、申请已失效、凭证已更新或状态冲突时返回 409。客户端重读原任务，请用户核对后重新决定。任务通知以 `relatedType=TASK` 和 `relatedId=taskId` 定位，按事件附 `applicationId`、`proofId` 或 `negotiationId`。

### 争议与评价

双方在执行中或待验收时可调用 `POST /tasks/{taskId}/disputes` 发起争议。争议期间暂停自动处理与结算。以 `GET /disputes/{id}` 查看详情，`POST /disputes/{id}/evidence` 提交文字 `note`，`POST /disputes/{id}/evidence/images` 上传 1～9 个 `files` 并可附 `note`。争议通知以 `relatedType=DISPUTE` 和争议编号定位。

管理员从 `GET /admin/disputes` 查找案件，通过 `POST /admin/disputes/{id}/claim` 认领后查阅材料，向 `POST /admin/disputes/{id}/ruling` 提交结论、说明及争议详情返回的 `latestEvidenceId`（无补证为 0）。如有新增补证，返回 409，重新读取详情核对后再提交。裁决结算返回 `COMPLETED`，裁决退款或无责解除返回 `CANCELLED`。责任认定读取 `ruling`。

`POST /tasks/{taskId}/reviews` 提交 `rating` 和评语 `comment`，1～2 星必填原因。仅已完成任务的双方各可提交一次，服务端确定被评价人。`GET /tasks/{taskId}/reviews` 查询双方评价。公开摘要按角色返回完成次数、评价数和好评率（4～5 星占比，取值 0～1），平均星级按全部收到的评价计算。`requesterReviewCount` 和 `providerReviewCount` 分别为两种身份收到的评价数，作为好评率的样本数。

公开主页 `GET /users/{id}/profile` 与合作统计 `GET /users/{id}/review-summary` 中的 `requesterBreachCount`、`providerBreachCount` 分别表示用户作为发布者、接单者时经平台终局裁决认定的累计违约次数。两项均为非负整数，无记录返回 0。即使没有评价或裁决结果为退款，也按[违约统计规则](srs.md#7-合作评价与信誉)计数。这两个字段仅用于个人主页展示，公开响应不附违约任务、争议编号或裁决明细。

## 社区、审核与举报

`GET /posts/replied` 按原帖分页返回本人参与的公开讨论。`keyword` 匹配原帖标题、正文或本人仍可见的回复。每项的 `post` 提供原帖及首图，`replies` 按时间和编号倒序列出本人在该帖下的全部可见回复。直接回复的评论仍可见时，`parentAuthorName` 与 `parentContentPreview` 提供其作者与正文前 160 字。直接回复帖子或原评论不可见时省略摘要。

`PostView` 额外提供 `coverUrl`（按图片顺序的第一张，无配图时为空）与 `imageCount`，供列表展示封面与配图数量，由列表查询统一带出。个人主页的发帖列表和本人的收藏列表按当前查看者返回 `viewerLiked` 与 `viewerMarked`。帖子支持 JSON 或图文 multipart 发布，附带 0～5 个去重话题标签 `tags`（每项去除首尾空白后为 1～20 个 Unicode 码点），不设固定单选分类；列表接口与统一内容流支持按标签筛选，且 `PostView` 与 `ReplyView` 均含可空作者头像地址。编辑使用 `PUT /posts/{id}`，支持 JSON 提交标题、正文与 `tags`，并支持 `multipart/form-data`（`data` + `files`）维护配图（总数 0～9 张）。`keepFileIds` 缺省或为 `null` 时保留原图和原顺序，新图追加在末尾。传入数组时按数组顺序保留指定原图，传 `[]` 时清空原图。作者可在帖子公开期间通过 `POST /posts/{id}/close` 和 `POST /posts/{id}/reopen` 切换评论开关。公开帖子按开关返回并筛选 `status`，关闭时为 `CLOSED`，开放时为 `PUBLISHED`。重新审核保留原设置。帖子（含标签）与任务采用直接拦截、送审、通过三种结果；回复、用户公开资料（昵称、简介、院系、兴趣和技能标签）和评价评语即时检查。回复支持作者删除（`DELETE /posts/{id}/replies/{replyId}`，不支持编辑回复）与点赞（`POST /posts/{id}/replies/{replyId}/like`、`DELETE /posts/{id}/replies/{replyId}/like`）。作者置顶使用 `POST /posts/{id}/replies/{replyId}/pin`（仅限本帖已发布一级回复，每帖限一条，重复置顶自动替换）与 `DELETE /posts/{id}/pin`（取消置顶）；被置顶的一级回复被删除或隐藏时自动清空置顶。非公开帖子上的作者删除回复请求返回 `404 POST_NOT_FOUND`。待审、隐藏与删除内容按身份限制访问。

普通端与管理端对帖子详情与回复列表保持拆分：`GET /posts/{id}` 与 `GET /admin/posts/{id}` 仅返回帖子本体、附件、点赞收藏态及当前置顶回复 `pinnedReply`（不含回复列表）。公开回复采用两级楼中楼分页：`GET /posts/{id}/replies` 按已发布一级回复（`root_reply_id IS NULL`）时间与编号升序分页，每条一级回复附带子回复总数 `childCount` 及前 2～3 条子回复预览；展开某一级回复下的全部楼中楼使用 `GET /posts/{id}/replies/{rootReplyId}/children` 分页查询。回复视图附带 `parentAuthorName` 与 `likedByCurrentUser`。一级回复被删除或隐藏后，公开端整楼不再展示；管理端 `GET /admin/posts/{id}/replies` 保留留档读取能力。

| 业务 | 调用 |
| --- | --- |
| 事前审核 | 作者用 `GET /users/me/content-reviews/{targetType}/{targetId}` 查询本人任务或帖子的最新审核状态、处理时间和对外说明，`targetType` 取 `TASK` 或 `POST`。`GET /admin/content-reviews` 查看待审队列；在 `/{id}` 下读取快照或图片，通过 `POST …/approve` 或 `POST …/reject` 回写业务对象。驳回须填原因。审核结论通知（`CONTENT_REVIEWED`）的 `relatedType` 与 `relatedId` 直接指向对应 `POST` 或 `TASK` 及其编号 |
| 用户举报 | `POST /reports` 提交 `targetType`、`targetId`、`reason`、`description`。目标可为他人的帖子、回复、任务、账号或本人会话中对方发送的消息。本人用 `GET /reports` 查记录（含单行 `targetSummary`，不返回完整证据快照），用 `GET /reports/{id}/decision` 查已结案决定。举报人和被处分人均可从决定的 `targetSummary` 识别举报时的目标，私信仅摘要被举报的那条消息。处理人编号仅通过管理端接口返回；管理端举报聚合 `GET /admin/reports/targets` 按目标分组，并在 `targetSummary` 里给出最近一次举报的目标摘要，处理列表可直接辨认对象 |
| 合并处分 | 待处理举报详情 `GET /admin/reports/{id}` 返回 `scope`（`reportCount` 和 `latestReportId`）。两种结案请求均须回传该对象。若范围变化，返回 409，须重新核对举报证据。管理员使用 `POST /admin/reports/{id}/dismiss` 驳回（说明可选），或用 `POST /admin/reports/{id}/punish` 处分，填写 `decisionNote` 和 `severity`。一般违规取 `MODERATE`，严重违规取 `SEVERE`。仅严重违规可同时设置 `disableAccount`，可指定封禁天数，留空永久封禁。同一目标的待处理举报共用一次裁决，私聊证据通过治理快照读取 |
| 运营待办 | `GET /admin/dashboard/todos` 返回实名审核、内容审核、举报与履约争议四类待办；汇总、趋势和状态分布见同前缀的独立查询。`GET /admin/dashboard/trends` 的 `days` 默认为 7，可填 1～30 |

## 私聊与通知

私信列表仅返回已有消息的会话，发出首条消息前通过会话详情访问。

`POST /conversations` 指定 `peerUserId`，同一对用户复用同一会话；`GET /conversations/{id}` 提供只读会话元数据（不触发已读）。`ConversationView` 附带可空 `peerAvatarUrl`。使用 `POST /conversations/{id}/messages` 提交 JSON 文字消息（`content`），使用 `POST /conversations/{id}/messages/image` 上传 `file`。两个请求均可带来源对象 `context`，同时提供 `type` 与 `id`。图片请求的 `context` 是 JSON 部分。发送消息会推进本人已读水位，也可调用 `POST /conversations/{id}/read` 主动标记。拉黑关系通过 `/blocks` 管理，`GET /blocks` 返回的 `UserBlockView` 含 `blockedNickname` 与可空 `blockedAvatarUrl`，`POST /blocks/{blockedUserId}` 同步双向解除双方关注并返回 `data.blocked`，`DELETE /blocks/{blockedUserId}` 成功时返回 204。

展示私信引用时，登录用户用 `GET /content/titles` 批量查询原文标题。`taskIds` 和 `postIds` 分别传入至多 100 个正整数，可重复传同名参数。按返回项的 `type` 和 `id` 匹配 `title`。已删除、无权查看或不存在的对象均省略。

客户端先带访问令牌调用 `POST /chat/ws-ticket`，再使用 `/api/v1/ws/chat?ticket=…` 建立原生 WebSocket。票据限用一次，有效 30 秒。连接建成时核验刷新会话，随后每 20 秒按已缓存的到期时间清理失效连接。通过连接接收消息和已读回执；查询在线状态或发送输入提示时，发送带 `conversationId` 的 `PRESENCE` 或 `TYPING` 消息。断线后用 HTTP 游标补拉，再取新票据重连。

`GET /notifications` 支持类型、关键词和未读筛选，`GET /notifications/{id}` 查询本人单条通知，`DELETE /notifications/{id}` 删除本人通知。`GET /notifications/unread-count` 查询未读数，单条和全部已读分别调用 `POST /notifications/{id}/read`、`POST /notifications/read-all`。后者返回本次实际更新的条数 `updatedCount` 和通知编号列表 `updatedIds`。没有未读通知时分别为 `0` 和 `[]`。

实时通知使用带 Bearer 头的 `GET /notifications/stream`。浏览器可用支持请求头的流式 fetch，监听推送并在重连时重新拉取列表和未读数。SSE 建连时按刷新会话的剩余时长设置超时，每 20 秒发送心跳注释。`connected` 的数据为 `ok`，`notification.created` 和 `notification.read` 的数据为通知对象，`notification.read-all` 的数据为含整数 `updatedCount` 的对象。通知流使用 `Cache-Control: no-store` 和 `X-Accel-Buffering: no`。会话撤销时从实时投递和信令路由移除关联连接，并关闭连接。

通知列表可用 `category` 按任务（`TASK`）、互动（`SOCIAL`）或系统（`SYSTEM`）筛选，与 `types` 同时提供时取交集。未读统计返回 `unreadCount`、`task`、`social` 和 `system`。列表和单条查询按权限提供 `actor`、`subjectTitle` 和 `reply`，`targetUnavailable` 表示关联入口不可用。新通知推送携带写入时的基本信息，展示时重新查询列表获取当前上下文。

`GET /posts/{postId}/replies/{replyId}/location` 返回公开讨论中的 `rootId` 和从零开始的 `rootOffset`，楼内回复另有 `childOffset`。分别按对应列表的每页条数整除偏移量再加一，即为目标页码。帖子、一级回复或目标回复不可见时返回 404。
