# CampusBridge 1.0 接口使用说明

**版本：** 1.9 · **更新日期：** 2026-12-13

下文的 HTTP 路径均以 `/api/v1` 为前缀。请求字段、查询参数、响应类型及全部管理入口见 [OpenAPI](../openapi.yaml)。任务与履约的状态图、争议裁决表见 [SRS 第 6 节](srs.md)。

## 登录、刷新与实名

1. 向 `POST /auth/register/send-code` 提交邮箱，再向 `POST /auth/register` 提交 `email`、`password`、六位 `code` 及可选的 `nickname`。验证码按用途、邮箱和有效期校验。注册成功返回用户编号，同时开立零余额积分账户和 70 分信用档案。欢迎通知在事务提交后写入。
2. 先调用 `GET /auth/csrf`，保存响应的 `XSRF-TOKEN` Cookie。向 `POST /auth/login` 提交邮箱与密码，同时发送该 Cookie 并把同一值放入 `X-XSRF-TOKEN` 请求头。登录和续期成功时，`data` 只含 `accessToken` 和 `expiresIn`（秒，值为 `900`）。设备刷新凭据存入 `HttpOnly; SameSite=Strict` 的 `CB-REFRESH` Cookie。默认同时为刷新和 CSRF Cookie 设置 `Secure`，可按[运行配置](development.md#运行配置)进行本地 HTTP 联调。同一浏览器再次登录时，服务端在完成账号复核和访问令牌签发后建立新会话，并撤销原刷新 Cookie 对应的会话。登录成功后先重新调用 `GET /auth/csrf`，再执行下一次认证写请求。
3. 受保护资源使用 `Authorization: Bearer <accessToken>`。访问令牌过期时，以同样的 CSRF 头和 Cookie 调用 `POST /auth/refresh`。一次只发起一次刷新，所有等待请求复用刷新结果。刷新凭据每次轮换，已消费的凭据被再次使用会撤销该设备会话。刷新期限从登录算起为七天。普通 HTTP 请求按访问令牌中签发时的角色和实名资格授权。账号封禁后，新登录和续期均被拒绝，当前访问令牌按原定时间到期；若为限时封禁且已到达 `disabled_until`，登录或续期时自动恢复账号启用状态并清空到期时间与封禁原因。
4. `POST /auth/logout` 使用刷新 Cookie 和 CSRF 凭据，撤销本设备会话并清除刷新和 CSRF Cookie。刷新 Cookie 缺失、无效或过期时仍返回 200。原刷新会话关联的 SSE 与 WebSocket 随撤销断开。已签发的访问令牌仍可用于普通 HTTP 请求直至到期。改密用 `PUT /account/password`；忘密使用 `POST /auth/password/send-code`、`POST /auth/password/reset`；换绑邮箱使用 `PUT /account/email`、`PUT /account/email/confirm`。验证码只通过配置的邮件通道投递。
5. 实名申请使用 `POST /verifications`，以 multipart 的 `data` JSON 部分提交姓名、学号、学校和可选院系，`file` 提交一张证明图。本人通过 `GET /verifications` 查状态和材料，或用 `DELETE /verifications/current` 撤回待审申请。管理员通过 `GET /admin/verifications` 按状态（`PENDING` / `VERIFIED` / `REJECTED`）及关键词分页查询实名审核记录（保留待审查询入口），并在 `/admin/verifications/{id}/approve`、`/reject` 下审批。审核通过后，客户端可立即续期取得带有新实名资格的访问令牌。学号首次核准授予 100 积分和 5 信用分。
6. 管理端通过 `GET /admin/users` 按关键词（邮箱/昵称）、账号状态与实名状态分页检索用户，通过 `POST /admin/users/{userId}/disable`（支持可选封禁天数与原因，留空为永久封禁，禁止封禁管理员账号）与 `POST /admin/users/{userId}/enable` 手动封禁和解禁账号。封禁同步撤销全部刷新会话并关闭 SSE/WebSocket；封禁与解禁均向目标用户发送站内通知。

本人账号和资料分别使用 `GET /users/me` 和 `GET /users/me/profile` 查询，后者提供昵称和头像。登录用户可通过 `GET /users/search` 按昵称检索已启用账号的公开基础信息（用于发起私聊等场景），通过 `POST /users/{id}/follow` 与 `DELETE /users/{id}/follow` 关注或取消关注其他已启用用户（首次关注向对方发送关联关注者主页的站内通知）。公开主页 `GET /users/{id}/profile` 展示昵称、头像、实名标记、信用、履约评价画像及关注数、粉丝数、当前用户关注态与互关标记；其 `/following`、`/followers`、`/posts`、`/tasks`、`/reviews`、`/review-summary` 子资源分别提供关注列表、粉丝列表（含昵称、可空头像、实名标记与互关标记）、公开发帖、公开发单记录（`PublicTaskSummary` 含报酬方式、线上金额、报酬说明、校区与地点、截止时间）、收到的评价及角色统计，本人发帖列表通过 `GET /users/me/posts` 查询（含待审、驳回与已关闭评论的帖子）。登录邮箱和原始实名材料属于私有数据。目标用户不存在时，公开评价列表和摘要返回 404。任务评价列表对缺失任务返回 404，对无权查看的登录用户返回 403。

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

JSON 请求中，星级、积分等整数字段使用整数，枚举字段使用名称字符串。小数传给整数字段或用数字表示枚举时返回 HTTP 400。

| HTTP 状态 | 典型错误码与调用处理 |
| --- | --- |
| 400 | `INVALID_REQUEST` 表示请求格式错误。`VALIDATION_FAILED` 会在 `errors` 中逐项返回 `field` 和 `message`。其他错误的 `errors` 为空数组 |
| 401、403 | `AUTHENTICATION_REQUIRED` 需要重新认证，`INVALID_CREDENTIALS` 表示邮箱或密码错误，`ACCESS_DENIED` 表示权限不足，`CSRF_VALIDATION_FAILED` 可重新获取 CSRF 凭据 |
| 404、409 | `RESOURCE_NOT_FOUND` 或具体业务资源错误码表示目标不存在。`TASK_STATE_CONFLICT`、`TASK_DEADLINE_EXPIRED`、`ALREADY_CHECKED_IN_TODAY` 等表示当前状态不允许操作 |
| 405、413、415 | 分别为 `METHOD_NOT_ALLOWED`、`REQUEST_TOO_LARGE`、`UNSUPPORTED_MEDIA_TYPE` |
| 429 | 登录频控返回 `LOGIN_RATE_LIMITED`，验证码频控按发送冷却和当日上限分别返回 `EMAIL_CODE_RATE_LIMITED` 或 `EMAIL_CODE_DAILY_LIMIT_REACHED`。响应头 `Retry-After` 以秒表示等待时间。通用限流响应使用 `RATE_LIMITED` |
| 500、503 | `INTERNAL_ERROR` 表示服务器内部错误，`AUTH_SERVICE_UNAVAILABLE` 表示会话、限流或验证码依赖的认证服务暂不可用，`SERVICE_UNAVAILABLE` 表示通用服务不可用 |

`/auth/csrf`、`/auth/login`、`/auth/refresh` 和 `/auth/logout` 的响应使用 `Cache-Control: no-store`。

| 查询 | 返回内容 |
| --- | --- |
| 使用 `PagedResult` 的任务、积分流水、帖子、通知、会话、评价及治理列表 | `data.items`、`data.page`、`data.size`、`data.total` |
| `GET /conversations/{id}/messages` | `items`、`hasMore`；`beforeId` 向前翻页，`afterId` 补拉更新，两者互斥 |

带图内容通过业务接口随业务记录提交。multipart 中的 `data` 使用 `application/json`，多张图片使用同名 `files` 部分。头像、实名证明和私聊单图使用 `file`。单张图片上限 5 MB。读取使用响应给出的业务 URL；实名、履约、争议、治理证据和私信图片分别校验读取者与所属记录的关系。

## 任务、积分与履约

`GET /users/me/frozen-tasks` 按当前账号列出仍在冻结积分的任务、金额和冻结时间。`GET /users/me/credit-history` 按流水倒序返回本人的实际信用变动、变动后分数及来源。两者均使用 `page`、`size` 分页。公开评价中的 `requesterReviewCount` 和 `providerReviewCount` 分别为两种身份收到的评价数，作为好评率的样本数。

`GET /content` 和 `GET /tasks` 的任务关键词可匹配标题、描述、公开地点和目的地。内容流中的任务提供 `matchingMode` 和 `deliveryLocation`。私信列表仅返回已有消息的会话，发出首条消息前通过会话详情访问。

`GET /users/me/tasks/overview` 按当前账号查询任务概览，使用 `page`、`size` 分页。默认 `section=PENDING` 按时限优先列出待办。`section=ACTIVE` 列出其余进行中的任务和待选申请，`section=ENDED` 列出已结束的任务，两组分别按更新时间倒序分页。`section=RECENT` 仍返回这两组的合并列表。概览包含报酬和关联的 `disputeId`。本人发布列表还提供当前履约状态和有效待选人数。选人按任务计一次，`candidateCount` 给出有效申请数。交付、补交、验收和答复协商按当前履约计一次。协商待答复时优先返回 `RESPOND` 和申请失效时间，`deliveryDeadline` 同时给出当前交付期限。列表的 `nextAction` 指明本人下一步，`dueAt` 仅在有明确时限时返回。选人打开 `taskId`，交付、答复与验收打开 `fulfillmentId`。`GET /users/me/tasks/pending-count` 只返回待办件数，与待办分页的 `total` 使用相同条件。

`GET /tasks` 和综合内容流 `GET /content` 的任务结果只含截止时间尚未到达的 `OPEN` 任务。使用 `GET /users/me/tasks`（支持按 `role` 筛选发布者或接单者）查看本人发布和参与的正式任务，使用 `GET /users/me/fulfillments`（支持按 `role`、履约状态 `status` 和任务标题或描述关键词 `keyword` 筛选）查看本人参与的单次履约列表，个人草稿箱独立使用 `/task-drafts`。公开主页的发单记录还包括执行中和已完成的任务。任务列表、个人任务和内容流的 `campus` 筛选值最多 50 个字符。内容流使用 `keyword`、`tag`、`itemTypes`、`sortBy`、`page` 和 `size` 查询，`followingOnly=true` 时只返回当前用户已关注作者发布的内容，未登录调用返回 401。`category`、`campus`、`rewardType` 三个任务条件设置后内容流只返回任务条目；`tag` 设置后只返回帖子条目，两类条件不能同时生效。每条 `ContentItemView` 附带作者头像 `authorAvatarUrl`、帖子配图地址 `images` 与 `imageCount`、`replyCount`、`likeCount`，以及当前请求用户的 `viewerLiked`、`viewerMarked`；帖子状态为 `PUBLISHED`，任务状态为 `OPEN`。任务条目另带任务品类 `category` 和 `deadline`，配图为空。积分账户、每日签到和积分流水分别使用 `GET /points`（含 `checkedInToday`、连续签到天数 `streakDays` 与最近七天的 `recentCheckInDates`）、`POST /points/check-ins` 和 `GET /points/transactions`，签到按北京时间自然日记账。今日尚未签到时，连续天数统计到昨天，签到后计入今天。积分流水按编号倒序分页，每条含 `remark`。可选参数 `before` 将分页结果限制为编号小于该值的流水。

| 操作 | 请求与结果 |
| --- | --- |
| 个人草稿箱 | `GET /task-drafts`、`GET /task-drafts/{draftId}`、`POST /task-drafts`、`PUT /task-drafts/{draftId}`、`DELETE /task-drafts/{draftId}` 维护本人可空草稿；`POST /task-drafts/{draftId}/publish` 提交完整 `CreateTaskRequest`，一步校验、创建正式任务并删除草稿，返回 `TaskView` |
| 发布正式任务 | `POST /tasks` 完整提交并返回 `TaskView`。正式发布和发布草稿均须提交招募截止 `deadline` 与交付截止 `deliveryDeadline`，交付须晚于招募截止，最晚为正式发单后 30 天。正式任务发布后内容不可修改，需调整需求时取消原任务并重新发布新任务 |
| 品类与报酬 | `ERRAND` 默认 `DIRECT_ACCEPT`，`AGENCY`、`TUTORING` 默认 `APPLICATION`；发布人可选模式。`ONLINE` 填正整数金额（单位：元，1.0 经站内积分渠道按 `1 积分 = ¥1` 结算），`OFFLINE` 填报酬说明，`FREE` 表示无偿 |
| 文本检查与冻结 | 合规则公开，疑似违规则进入 `PENDING_REVIEW` 并生成工单。两种结果均冻结 `ONLINE` 任务的托管资金。每条 `ONLINE` 任务至多一笔托管支付单，拒审（`REJECTED` 终态）或待审撤回会退款 |
| 确定接单人 | 直接接单调用 `POST /tasks/{id}/accept`。申请模式由申请人 `POST /tasks/{id}/applications`，发布人 `POST /tasks/{id}/applications/{applicationId}/accept` 选人。成功即创建一次履约，任务与当前履约进入 `IN_PROGRESS` |
| 交付与验收 | 接单人 `POST /tasks/{id}/completion` 提交图文凭证。发布者调用 `/completion/confirm` 确认或 `/completion/reject` 退回。两者的 JSON 请求体均须携带查看时的 `fulfillmentId` 和 `proofId`，退回另填 `reason`，每次履约最多退回两次。补交截止取当前有效期限和退回后 24 小时中的较晚者。履约或凭证已变化时返回 409，重新读取详情并由发布者核对后再决定 |
| 取消招募 | 发布人用 `POST /tasks/{id}/cancel` 取消待审或招募中任务 |
| 发起协商 | 执行中双方均可 `POST /tasks/{taskId}/fulfillments/{fulfillmentId}/negotiations`。提交 `kind` 和原因 `reason`（去除首尾空白后 1～300 字）。延期 `EXTEND` 另填 `proposedDeadline`，晚于当前时间和本轮期限，且不超过任务 `createdAt` 加 30 天。解除 `RELEASE` 不填提议时间 |
| 处理协商 | `POST /tasks/{taskId}/fulfillments/{fulfillmentId}/negotiations/{negotiationId}/decision` 提交 `action`。对方可同意 `ACCEPT` 或拒绝 `REJECT`，拒绝可附 `rejectionReason`（去除首尾空白后最多 300 字）。申请人可撤回 `WITHDRAW`。过期、已处理或当前履约变更返回 409，重新加载原履约 |
| 任务与履约查询 | `GET /tasks/{id}` 仅返回任务本体（含发布者/当前接单者公开信息、评价画像及按权限投影的 `routeHint`）。`GET /tasks/{id}/fulfillments` 返回当前用户在该任务下有权查看的履约列表，`GET /users/me/fulfillments` 可按角色、状态和任务关键词筛选，返回每次履约的本人角色 `myRole`、对方昵称 `peerName`、最近提交时间和实际提醒时间，`GET /fulfillments/{fulfillmentId}` 按单次履约参与关系返回履约本体、基础任务摘要 `PublicTaskSummary`（含报酬方式、线上金额、报酬说明、校区与地点与截止时间，完成标准按需通过 `GET /tasks/{taskId}` 组合读取）、按履约状态控制的 `routeHint`、凭证列表 `submissions`、协商记录 `negotiations`、履约历史 `history` 及关联争议摘要 |

任务的 `deliveryDeadline` 为原定交付期限，履约的同名字段为本轮有效期限，凭证的同名字段记录提交时适用的期限。旧版已结束任务和历史凭证可能没有该字段。待答复协商不暂停计时，`expiresAt` 为发起后 24 小时与提议期限中的较早者。超时、提交凭证、进入争议或自动取消会使申请失效，`expiryReason` 分别为 `TIMEOUT`、`SUBMITTED`、`DISPUTED`、`CANCELLED`。协商历史和通知通过 `negotiationId` 关联同一次申请，通知的 `relatedType` 为 `FULFILLMENT`，`relatedId` 为该次履约编号。

同意解除或裁决无责解除时，履约为 `WITHDRAWN`。生效时仍在招募期则任务恢复 `OPEN` 并继续冻结线上报酬，否则任务转为 `CANCELLED` 并退款。执行中逾期满 7 天仍未交付时，任务取消并退款，履约为 `TERMINATED`，履约历史记录 `DELIVERY_TIMEOUT_CANCELLED`。上述情形均不扣信用、不开放互评。

工作台列表使用 `page`、`size` 分页，`keyword` 匹配标题和描述。以下三个接口的 `sortBy` 默认为 `NEWEST`，可选 `OLDEST`。时间相同时按记录编号同向排序。

| 接口 | 时间依据 | 查询范围 |
|---|---|---|
| `GET /task-applications/mine/page` | 申请时间 | 本人申请，关键词也匹配申请留言。`status` 筛选申请结果，`taskId` 定位单个任务的本人申请 |
| `GET /users/me/fulfillments` | 接单时间 | 本人参与的协作，可按 `role`、`status` 筛选角色和协作状态 |
| `GET /task-drafts/page` | 最后编辑时间 | 已实名用户本人的草稿 |

`GET /task-applications/mine` 返回本人申请与任务公开摘要。招募取消、超时取消或举报下架时，待处理申请转为 `CANCELLED` 并获得 `handledAt`。任务重开后，可通过原申请入口重新提交并复用申请编号。摘要包含任务当前状态。

双方在执行或待确认时可调用 `POST /tasks/{taskId}/disputes` 发起争议。文字补证使用 `POST /disputes/{id}/evidence` 并填写 `note`，图片补证使用 `POST /disputes/{id}/evidence/images` 并上传 1～9 个 `files`，可附 `note`。管理员从 `GET /admin/disputes` 认领争议后读取材料，向 `POST /admin/disputes/{id}/ruling` 提交结论和说明。支持接单者或认定发布者违约且已履约时结算，并开放互评；接单者违约或发布者违约且未履约时退款并终止。双方无过错、无需结算且无法继续合作时可裁决 `NO_FAULT_RELEASE`。裁决结算与正常完成均返回 `COMPLETED`，违约退款返回 `TERMINATED`，具体责任查看 `ruling`。争议期间暂停自动取消与自动验收。补证记录为 `DISPUTE_EVIDENCE_ADDED`，裁决通知的 `relatedType` 为 `DISPUTE`，`relatedId` 为争议单编号。

互评通过 `POST /tasks/{id}/reviews` 提交，提交 `rating`、可选 `fulfillmentId` 与 `comment`。查询任务履约评价使用 `GET /tasks/{id}/reviews`（支持可选 `fulfillmentId` 按单次履约筛选）。系统从履约关系确定被评价方，每方在同一次完成的履约上限评一次。1～2 星须填原因。公开摘要中按发布者和接单者分别统计完成次数与收到评价的好评率，4～5 星计好评，好评率取 0～1。互评通知（`REVIEW_RECEIVED`）的 `relatedType` 为 `FULFILLMENT`、`relatedId` 为对应履约编号。

## 社区、审核与举报

`PostView` 额外提供 `coverUrl`（按图片顺序的第一张，无配图时为空）与 `imageCount`，供列表展示封面与配图数量，由列表查询统一带出。个人主页的发帖列表和本人的收藏列表按当前查看者返回 `viewerLiked` 与 `viewerMarked`。帖子支持 JSON 或图文 multipart 发布，附带 0～5 个去重话题标签 `tags`（每项 1～20 字），不设固定单选分类；列表接口与统一内容流支持按标签筛选，且 `PostView` 与 `ReplyView` 均含可空作者头像地址。编辑使用 `PUT /posts/{id}`，支持 JSON 提交标题、正文与 `tags`，并支持 `multipart/form-data`（`data` + `files`）维护配图（总数 0～9 张）。`keepFileIds` 缺省或为 `null` 时保留原图和原顺序，新图追加在末尾。传入数组时按数组顺序保留指定原图，传 `[]` 时清空原图。关闭评论和恢复评论分别使用 `POST /posts/{id}/close`（状态转为 `CLOSED`）和 `POST /posts/{id}/reopen`（恢复为 `PUBLISHED`）。帖子（含标签）与任务采用直接拦截、送审、通过三种结果；回复、昵称、简介和评价评语即时检查。回复支持作者删除（`DELETE /posts/{id}/replies/{replyId}`，不支持编辑回复）与点赞（`POST /posts/{id}/replies/{replyId}/like`、`DELETE /posts/{id}/replies/{replyId}/like`）。作者置顶使用 `POST /posts/{id}/replies/{replyId}/pin`（仅限本帖已发布一级回复，每帖限一条，重复置顶自动替换）与 `DELETE /posts/{id}/pin`（取消置顶）；被置顶的一级回复被删除或隐藏时自动清空置顶。非公开帖子上的作者删除回复请求返回 `404 POST_NOT_FOUND`。待审、隐藏与删除内容按身份限制访问。

普通端与管理端对帖子详情与回复列表保持拆分：`GET /posts/{id}` 与 `GET /admin/posts/{id}` 仅返回帖子本体、附件、点赞收藏态及当前置顶回复 `pinnedReply`（不含回复列表）。公开回复采用两级楼中楼分页：`GET /posts/{id}/replies` 按已发布一级回复（`root_reply_id IS NULL`）时间与编号升序分页，每条一级回复附带子回复总数 `childCount` 及前 2～3 条子回复预览；展开某一级回复下的全部楼中楼使用 `GET /posts/{id}/replies/{rootReplyId}/children` 分页查询。回复视图附带 `parentAuthorName` 与 `likedByCurrentUser`。一级回复被删除或隐藏后，公开端整楼不再展示；管理端 `GET /admin/posts/{id}/replies` 保留留档读取能力。

| 业务 | 调用 |
| --- | --- |
| 事前审核 | 作者用 `GET /users/me/content-reviews/{targetType}/{targetId}` 查询本人任务或帖子的最新审核状态、处理时间和对外说明，`targetType` 取 `TASK` 或 `POST`。`GET /admin/content-reviews` 查看待审队列；在 `/{id}` 下读取快照或图片，通过 `POST …/approve` 或 `POST …/reject` 回写业务对象。驳回须填原因。审核结论通知（`CONTENT_REVIEWED`）的 `relatedType` 与 `relatedId` 直接指向对应 `POST` 或 `TASK` 及其编号 |
| 用户举报 | `POST /reports` 提交 `targetType`、`targetId`、`reason`、`description`。目标可为帖子、回复、任务、用户或私信。本人用 `GET /reports` 查记录（含单行 `targetSummary`，不返回完整证据快照），用 `GET /reports/{id}/decision` 查已结案决定。处理人编号仅通过管理端接口返回；管理端举报聚合 `GET /admin/reports/targets` 按目标分组，并在 `targetSummary` 里给出最近一次举报的目标摘要，处理列表可直接辨认对象 |
| 合并处分 | 管理员用 `GET /admin/reports/targets` 按对象查看待办，使用 `POST /admin/reports/{id}/dismiss` 驳回（说明可选），或使用 `POST /admin/reports/{id}/punish` 处分（`severity` 与 `decisionNote` 必填）。只有 `SEVERE` 可同时设置 `disableAccount`，并支持指定可选封禁天数（留空表示永久封禁）。同一目标的待处理举报共用一次裁决和扣分。私聊证据通过治理快照读取 |
| 运营待办 | `GET /admin/dashboard/todos` 返回实名审核、内容审核、举报与履约争议四类待办；汇总、趋势和状态分布见同前缀的独立查询。`GET /admin/dashboard/trends` 的 `days` 默认为 7，可填 1～30 |

## 私聊与通知

`POST /conversations` 指定 `peerUserId`，同一对用户复用同一会话；`GET /conversations/{id}` 提供只读会话元数据（不触发已读）。`ConversationView` 附带可空 `peerAvatarUrl`。使用 `POST /conversations/{id}/messages` 提交 JSON 文字消息（`content`），使用 `POST /conversations/{id}/messages/image` 上传 `file`。两个请求均可带来源对象 `context`，同时提供 `type` 与 `id`。图片请求的 `context` 是 JSON 部分。发送消息会推进本人已读水位，也可调用 `POST /conversations/{id}/read` 主动标记。拉黑关系通过 `/blocks` 管理，`GET /blocks` 返回的 `UserBlockView` 含 `blockedNickname` 与可空 `blockedAvatarUrl`，`POST /blocks/{blockedUserId}` 同步双向解除双方关注并返回 `data.blocked`，`DELETE /blocks/{blockedUserId}` 成功时返回 204。

展示私信引用时，登录用户用 `GET /content/titles` 批量查询原文标题。`taskIds` 和 `postIds` 分别传入至多 100 个正整数，可重复传同名参数。按返回项的 `type` 和 `id` 匹配 `title`。已删除、无权查看或不存在的对象均省略。

客户端先带访问令牌调用 `POST /chat/ws-ticket`，再使用 `/api/v1/ws/chat?ticket=…` 建立原生 WebSocket。票据限用一次，有效 30 秒。连接建成时核验刷新会话，随后每 20 秒按已缓存的到期时间清理失效连接。通过连接接收消息和已读回执；查询在线状态或发送输入提示时，发送带 `conversationId` 的 `PRESENCE` 或 `TYPING` 消息。断线后用 HTTP 游标补拉，再取新票据重连。

`GET /notifications` 支持类型、关键词和未读筛选，`GET /notifications/{id}` 查询本人单条通知，`DELETE /notifications/{id}` 删除本人通知。`GET /notifications/unread-count` 查询未读数，单条和全部已读分别调用 `POST /notifications/{id}/read`、`POST /notifications/read-all`。后者返回本次实际更新的条数 `updatedCount` 和通知编号列表 `updatedIds`。没有未读通知时分别为 `0` 和 `[]`。

实时通知使用带 Bearer 头的 `GET /notifications/stream`。浏览器可用支持请求头的流式 fetch，监听推送并在重连时重新拉取列表和未读数。SSE 建连时按刷新会话的剩余时长设置超时，每 20 秒发送心跳注释。`connected` 的数据为 `ok`，`notification.created` 和 `notification.read` 的数据为通知对象，`notification.read-all` 的数据为含整数 `updatedCount` 的对象。通知流使用 `Cache-Control: no-store` 和 `X-Accel-Buffering: no`。会话撤销时从实时投递和信令路由移除关联连接，并关闭连接。

通知列表可用 `category` 按任务（`TASK`）、互动（`SOCIAL`）或系统（`SYSTEM`）筛选，与 `types` 同时提供时取交集。未读统计返回 `unreadCount`、`task`、`social` 和 `system`。列表和单条查询按权限提供 `actor`、`subjectTitle` 和 `reply`，`targetUnavailable` 表示关联入口不可用。新通知推送携带写入时的基本信息，展示时重新查询列表获取当前上下文。

`GET /posts/{postId}/replies/{replyId}/location` 返回公开讨论中的 `rootId` 和从零开始的 `rootOffset`，楼内回复另有 `childOffset`。分别按对应列表的每页条数整除偏移量再加一，即为目标页码。帖子、一级回复或目标回复不可见时返回 404。

### 履约验收提醒时间

`TaskFulfillmentView.confirmationTimeoutRemindedAt` 返回本次待验收提醒的实际发送时间；尚未提醒或提醒已因退回、争议而清空时为空。仅在履约为 `PENDING_CONFIRMATION` 且该字段非空时，可据此计算提醒满 24 小时的自动验收起始时间。自动验收由定时扫描执行，不能用提交时间加 48 小时替代实际提醒时间。
