# CampusBridge 接口使用说明

**版本：** 1.3 · **更新日期：** 2026-12-03

[OpenAPI](../openapi.yaml) 提供从 Controller 导出的路由、方法和可识别类型；本文说明公共响应、业务载荷和关键操作顺序。业务字段约束与状态条件在 [SRS](srs.md) 中维护，不另行复制全量接口清单。文件相关章节说明本地图片的提交与读取；实现与验证记录见[本地文件存储评审](../reviews/local-file-storage-gap.md)。

## 1. 契约来源与使用方式

当前导出覆盖 76 条路径、92 个操作。生成测试会比较实际 MVC 映射与 YAML 的路径、方法集合。该比较不证明业务字段完整，也不验证每条路径的认证、输入校验和响应语义。

Controller 使用 `ApiResponse<T>` 声明具体响应类型。请求字段由请求 DTO 定义，成功载荷由响应 DTO、视图或实体定义，分页保留元素类型。接口调用入口如下：

| 内容 | 代码入口 |
| --- | --- |
| 请求 DTO、枚举 | [业务模块](../../backend/src/main/java/com/campusbridge/core/)内的 dto/request、dto/query 与 enums |
| 成功外层 | [ApiResponse](../../backend/src/main/java/com/campusbridge/core/common/ApiResponse.java) |
| 异常外层及状态码 | [ErrorResponse](../../backend/src/main/java/com/campusbridge/core/common/ErrorResponse.java)、[ErrorCode](../../backend/src/main/java/com/campusbridge/core/common/ErrorCode.java) |
| 登录响应字段 | [AuthServiceImpl.login](../../backend/src/main/java/com/campusbridge/core/account/service/impl/AuthServiceImpl.java) |
| 账号修改请求字段 | [AccountController](../../backend/src/main/java/com/campusbridge/core/account/controller/AccountController.java) |
| 任务分页及动作 | [TaskController](../../backend/src/main/java/com/campusbridge/core/task/controller/TaskController.java)、[TaskServiceImpl](../../backend/src/main/java/com/campusbridge/core/task/service/impl/TaskServiceImpl.java) |
| 前端现有调用 | [api.js](../../frontend/src/services/api.js) |

## 2. 认证与请求格式

业务接口使用 /api/v1 前缀。除公开入口外，请求携带访问令牌；JSON 请求示例如下：

```http
Authorization: Bearer <登录结果中的 token>
Content-Type: application/json
```

POST /api/v1/auth/login 接受 username、password。成功 data 的实际字段如下，令牌文本为示意占位：

```json
{
  "userId": 101,
  "username": "demo_requester",
  "role": "USER",
  "token": "<access-token>",
  "refreshToken": "<refresh-token>"
}
```

访问令牌字段名是 token。刷新令牌不能调用普通业务接口，当前没有换取新访问令牌的 endpoint。公开接口允许不携带令牌访问；请求携带无效、过期或刷新令牌时返回 401。禁用账号的访问令牌返回 401；ADMIN 权限由当前账号角色判断。登录、注册及注册验证码请求不附带已有令牌。X-User-Id 即使仍在旧客户端发送，也不能作为身份凭据。

带图片的业务请求使用 multipart/form-data；浏览器发送 FormData 时由运行时生成带 boundary 的 Content-Type，不能沿用 JSON 请求头。图片提交与读取规则见第 6 节。

时间使用不带时区偏移的 LocalDateTime 文本，例如 2026-11-17T18:30:00；前后端及数据库运行环境需保持一致的业务时间配置。

## 3. 响应、分页和错误

### 3.1 成功响应

```json
{
  "code": "SUCCESS",
  "message": "OK",
  "data": null,
  "meta": {
    "requestId": "550e8400-e29b-41d4-a716-446655440000",
    "timestamp": "2026-11-16T12:00:00"
  }
}
```

data 由具体接口决定，可以是编号、对象、数组、分页对象或 null。注册成功 data 为用户编号；登录为上一节的对象。meta.requestId 在响应对象创建时生成，当前不能据此承诺已与每条服务端日志贯通。

### 3.2 分页差异

常用列表默认 page=1、size=20，上限 100，但不是所有列表都分页。响应必须按接口读取：

| 返回来源 | data 结构 |
| --- | --- |
| 使用 PagedResult 的帖子、会话、消息、举报等接口 | items、page、size、total |
| GET /api/v1/tasks | tasks、page、size、total |
| 返回普通 List 的接口 | 数组；不能按 items 或 tasks 解包 |

普通分页空页返回空数组和对应总数。前端需要保留筛选条件，不能通过当前页长度推断全量匹配数。具体排序规则见 SRS 对应业务节。

### 3.3 异常响应

BusinessException 和已登记的 MVC 错误由 GlobalExceptionHandler 转换：

```json
{
  "code": "TASK_002_INVALID_STATUS_TRANSITION",
  "message": "任务状态流转不合法",
  "details": null,
  "meta": {
    "requestId": "550e8400-e29b-41d4-a716-446655440001",
    "timestamp": "2026-11-16T12:00:00"
  }
}
```

ErrorResponse 没有 data；details 是字符串列表或 null。业务失败由 Service 抛出 BusinessException，统一异常处理器按 ErrorCode 返回非 2xx 状态。认证和图片提交的失败同样使用此结构；前端公共请求函数根据 HTTP 状态、code 和 message 展示错误。

| HTTP | 具体含义或代表错误码 |
| --- | --- |
| 400 | COMMON_001_VALIDATION_ERROR、FILE_001_TOO_LARGE、FILE_002_UNSUPPORTED_TYPE、VERIFY_001_INVALID_INPUT、VERIFY_007_EMAIL_CODE_EXPIRED、VERIFY_008_EMAIL_CODE_MISMATCH；文件大小和附件校验失败也映射为 400 |
| 401 | AUTH_001_UNAUTHORIZED、AUTH_002_INVALID_CREDENTIALS |
| 403 | USER_002_NOT_VERIFIED、TASK_003_PERMISSION_DENIED、CONV_003_BLOCKED、MOD_001_PERMISSION_DENIED 等 |
| 404 | TASK_001_NOT_FOUND、POST_001_NOT_FOUND、CONV_001_NOT_FOUND、VERIFY_004_NOT_FOUND 等 |
| 409 | TASK_002_INVALID_STATUS_TRANSITION、TASK_007_ALREADY_APPLIED、REVIEW_001_DUPLICATE_REVIEW、COMMON_003_CONFLICT、VERIFY_002_ALREADY_PENDING_OR_VERIFIED、VERIFY_006_EMAIL_CODE_NOT_PENDING、VERIFY_009_CANNOT_CANCEL |
| 422 | CONTENT_001_BLOCKED |
| 500 | COMMON_999_INTERNAL_ERROR、FILE_005_SAVE_FAILED、VERIFY_003_SUBMIT_FAILED |
| 502 | VERIFY_005_EMAIL_SEND_FAILED |

应用对上传过大异常当前返回 400，不是 413；入口代理另行拒绝请求时可能使用自己的状态及响应体。错误码枚举中存在某个值不等于当前业务路径一定会触发它，例如验证码限流尚未实现。

## 4. 注册、账号邮箱与校园邮箱

这三类验证码用途独立：

| 流程 | 调用顺序 | 结果 |
| --- | --- | --- |
| 注册 | POST /auth/register/send-code，body 为 email；收到验证码后 POST /auth/register，提供 username/password/phone/email/code | 返回新用户编号，再登录取得 token |
| 修改账号邮箱 | PUT /account/email，提供 email；PUT /account/email/confirm，提供 code | 修改本人 users 邮箱 |
| 校园邮箱认证 | POST /verifications，提供 CAMPUS_EMAIL 和实名、学校、campusEmail；POST /verifications/email/confirm，提供 code | 当前校园认证从 PENDING 变 VERIFIED |

表中路径均相对于 /api/v1。校园邮箱待审验证码可通过 POST /verifications/email/code 重发。认证结果须读 data.status，HTTP 202 只说明请求按入口语义返回，不能当成已通过认证。

学生证或人工认证将认证资料和一张证明图片一起提交，进入待审，由管理员审核。客户端提供图片内容，服务端生成文件引用和受控读取地址；校园邮箱认证继续提交 campusEmail 并完成验证码确认。

帖子编辑使用 PUT /api/v1/posts/{postId}，完整提交 title 和 content；两者均非空，title 最长 100 字符。status 可选，提供时按作者可执行的状态变更规则处理，省略时保留原状态。请求字段校验由入口完成，业务服务检查归属、状态权限和内容审核后保存。

输入校验统一在 Controller 执行：请求 DTO 使用 Validation 约束，草稿保存与正式发布分别使用独立请求 DTO，取消原因的查询参数最多 300 字符。校园认证的字段及认证方式相关输入约束失败时返回 VERIFY_001_INVALID_INPUT，其余普通输入校验失败返回 COMMON_001_VALIDATION_ERROR；错误详情放在 details 中。

## 5. 任务主流程调用

调用前准备两个登录用户，发布者须 VERIFIED。以下仅列主流程操作，完整路径和请求形状查 OpenAPI。

| 顺序 | 操作 | 必须保留的结果 |
| --- | --- | --- |
| 1 | POST /tasks 提交符合 SRS 第 5 节的任务字段 | data.id，状态 OPEN |
| 2 | 另一用户 POST /tasks/{taskId}/applications，提供 message | applicationId |
| 3 | 发布者 POST /tasks/{taskId}/applications/{applicationId}/accept | 被选 provider 和 ACCEPTED 状态 |
| 4 | 接单者 POST /tasks/{taskId}/status-transitions，body 为 action=START | IN_PROGRESS |
| 5 | 接单者 POST /tasks/{taskId}/completion，同时提供 description 和可选图片 | 完成凭证；任务进入 PENDING_CONFIRMATION |
| 6 | 发布者 POST /tasks/{taskId}/completion/confirm | 查询详情确认 COMPLETED、积分和历史 |
| 7 | 双方分别 POST /tasks/{taskId}/reviews，提供另一方 revieweeId、rating、可选 comment | 各自唯一评价 |

正式任务示例，deadline 必须替换为执行时的未来时间：

```json
{
  "category": "ERRAND",
  "title": "帮忙取一份打印材料",
  "description": "到校内打印店领取已装订的课程材料。",
  "campus": "仙林校区",
  "location": "校内打印店",
  "deliveryLocation": "图书馆门口",
  "deadline": "<未来的本地时间，如 YYYY-MM-DDTHH:mm:ss>",
  "rewardType": "POINTS",
  "rewardAmount": 5,
  "completionStandard": "材料完整交付并在站内确认。",
  "requiresProof": false,
  "onlyInAppContact": true
}
```

[SRS 第 6 节](srs.md#6-履约取消争议和超时)要求相同业务动作遵循统一规则；现有协议的以下差异在后续对齐前仍需由调用方识别：

| 动作 | 通用 status-transitions | 专用入口 |
| --- | --- | --- |
| 取消 | CANCEL 在 OPEN 也要求非空原因，最多 300 字符 | DELETE 任务在 OPEN 可省略原因，其余可取消状态必填，最多 300 字符 |
| 驳回 | REJECT_COMPLETION 原因必填，最多 300 字符 | completion/reject 原因必填，最多 500 字符 |
| 争议 | DISPUTE 允许 ACCEPTED / IN_PROGRESS / PENDING_CONFIRMATION，原因最多 300 字符 | completion/dispute 允许 IN_PROGRESS / PENDING_CONFIRMATION，原因最多 500 字符 |

重复确认返回冲突，客户端应重新读取当前状态。

任务详情的 history 数组使用 eventType 标识历史事件，取值见 OpenAPI 的 TaskHistory 定义；fromStatus、toStatus 保留动作前后状态。note 是可选的补充说明或操作原因，可为 null，客户端按 eventType 映射展示名称，并单独显示 note。

任务详情 `GET /api/v1/tasks/{taskId}` 在 `fulfillments` 返回本人可读取的历次履约，按履约编号倒序排列。默认展示最近一次，传入 `fulfillmentId` 可切换；`selectedFulfillmentId` 标明当前记录。选中记录的 `submissions` 按提交时间倒序返回各次凭证及附件；原有凭证和附件字段展示最近一次提交。履约历史与互评也限定在选中记录。发布者还可查看招募阶段历史。退出后，接单者保留其原履约记录的读取权。争议单已记录裁决管理员时，该管理员可读取对应履约与凭证附件。

### 草稿保存与继续编辑

`POST /api/v1/tasks/drafts` 创建草稿；`PUT /api/v1/tasks/{taskId}/draft` 更新已有草稿，二者使用相同的草稿请求结构。更新仅允许已认证的发布者操作 DRAFT，每次提交完整草稿快照；允许字段不完整或清空可选值，编号与创建时间保持不变。发布后的任务拒绝草稿更新。

客户端首次保存取得 `data.id`，后续保存复用该编号。补齐正式发布字段后调用 `POST /api/v1/tasks/{taskId}/resend`，提交完整发布表单并沿用原编号。保存失败保留用户输入并提示重试。

PUT /api/v1/tasks/{taskId} 完整替换任务的可编辑字段。请求必须提供 title、description、deadline、rewardType、completionStandard、requiresProof、onlyInAppContact、allowOfflineContact；rewardDescription 和 rewardAmount 为可选值，传 null 或省略均表示清除，不保留旧值。category、campus、location、发布者及任务状态等不属于此接口的可编辑字段。服务端检查任务归属及 DRAFT/OPEN 状态，OPEN 任务的更新内容须通过内容审核。草稿保存使用 POST /api/v1/tasks/drafts，允许字段未填完整。

POST /api/v1/tasks/{taskId}/resend 接受与正式创建任务相同的完整发布请求。DRAFT 或 CANCELLED 的发布者可提交修订后的内容和未来截止时间；服务端重新检查校园认证、请求约束、奖励及内容审核，在同一事务中保存新内容、清空接单者、将状态设为 OPEN 并记录历史。任务编号、发布者和原创建时间保留，可选字段省略或传 null 时按本次表单保存。草稿恢复发布也使用此接口。

## 6. 图片随业务提交与受控读取

前端选图后在浏览器本地预览。提交时将业务字段和文件放在同一请求中，成功后采用服务端返回的业务对象与图片读取地址。失败时保留本次表单和已选文件；超时且结果未知时先重新查询业务结果，再决定是否重试。

| 业务动作 | 请求组织 |
| --- | --- |
| 修改头像 | 沿用头像修改入口，以 multipart 字段 file 提交一张图片 |
| 提交学生证或人工认证 | multipart 字段 data 为认证资料 JSON，files 为一张证明图片 |
| 发布帖子 | multipart 字段 data 为帖子 JSON，files 为可选的多张图片 |
| 提交完成 | multipart 字段 data 为完成说明 JSON，files 为可选的多张履约图片 |
| 发送图片消息 | multipart 字段 data 为 type=IMAGE 的消息 JSON，files 为一张图片 |

data 部分使用 application/json，多个 files 部分使用相同字段名重复提交。无图片的帖子与履约请求可继续使用 JSON；校园邮箱认证及文本消息沿用 JSON。字段和媒体类型由 Controller/DTO 导出为 OpenAPI。

文件所属用户、用途和业务关系由服务端确定。业务提交直接携带本次文件内容，不接受客户端提供的磁盘路径、远端图片 URL 或先前上传的文件编号作为新图片来源。图片消息的 content 由服务端按保存结果生成，TEXT 消息仍提交正文。数量、单文件大小和整次请求限制见 SRS FR-FILE-01。

业务查询返回允许用户查看的图片信息和同源读取地址，不返回存储路径。客户端使用业务读取地址获取文件；服务端每次根据当前业务状态、身份与关系判定访问资格。公开头像及公开帖子图片按公开资源访问；认证、履约、私聊图片须携带访问令牌，不能因取得地址而跳过鉴权。

私密图片通过带 Authorization 的 fetch 获取内容，转为浏览器对象 URL 显示，不能把 JWT 放入 URL 查询参数。离开页面、替换图片或退出登录时撤销对象 URL；私密响应使用 Cache-Control: no-store。权限拒绝后移除当前展示，不缓存为永久公开链接。

## 7. 私聊、通知与已读

POST /conversations 接受 relatedType、relatedId、peerUserId、可选 initialMessage。当前按用户对复用会话，relatedType 只允许 POST/TASK；关联对象存在性及双方可见性未校验，不能将传入 relatedId 当作后端已验证的资源授权。

GET /conversations/{conversationId}/messages 在分页前标记整会话已读。GET /conversations/unread-count 返回 data.unreadCount，表示当前用户全部私聊未读消息数。消息类型为 TEXT 或 IMAGE。

站内通知使用独立接口，下表路径均以 /api/v1 为前缀。

| 方法与路径 | 请求与响应 |
| --- | --- |
| GET /notifications | page 默认 1，size 默认 20、上限 100；可传 types（NotificationType 编码逗号分隔）、unreadOnly 和 keyword。返回 items/page/size/total，按 createdAt、id 倒序 |
| GET /notifications/unread-count | 返回 data.unreadCount，统计本人所有未读通知 |
| POST /notifications/{notificationId}/read | 返回该通知的当前数据；重复操作保持首次 readAt；非本人或不存在的记录返回 NOTICE_001_NOT_FOUND |
| POST /notifications/read-all | 标记本人全部未读通知，返回 data.updatedCount；不受列表分页或筛选限制 |

NotificationView 返回 id、type、title、content、relatedType、relatedId、readAt、createdAt。readAt 为 null 表示未读。relatedType 为 TASK 或 POST，relatedId 对应业务对象编号。type 表示具体通知事件，枚举值以 OpenAPI 为准；客户端按类型决定分类和样式，直接显示 title/content，并根据关联对象跳转详情。列表查询不改变已读状态，已读操作不影响私聊。导航总未读数为两个 unread-count 接口结果之和。

## 8. 内容查询、采纳回复与统计

任务大厅 `GET /api/v1/tasks`、统一内容流及首页推荐仅展示仍在招募期的 `OPEN` 任务，分页总数遵循同一条件。显式筛选其他任务状态也受大厅条件约束。登录用户用 `GET /api/v1/tasks?mine=true` 查询本人发布的任务及本人历次承接且当前可见的任务，工作台支持状态筛选。列表省略交付提示；可接任务的 `matchingMode` 区分直接接单和申请选人。

GET /api/v1/content 返回混合内容列表。itemType 区分 POST 和 TASK，sourceId 为对应业务编号；category 和 status 返回该业务类型的编码。任务奖励分别通过 rewardType、rewardAmount、rewardDescription 返回，帖子这三个字段为 null。客户端负责将编码映射为显示文案并组织奖励说明。

POST /api/v1/posts/{postId}/replies/{replyId}/accept 成功后，data 返回 postId 和 acceptedReplyId，表示该帖子当前采纳的回复。

后台任务状态、举报状态及举报对象分布接口返回 code/count 列表，仅包含查询所得的分组计数。前端分别使用任务状态、举报状态和举报对象选项生成标签、补齐零计数项及排序。

举报裁决请求使用 ReportStatus 编码，只允许 APPROVED、REJECTED、RESOLVED、PUNISHED 四种终态；PENDING 和 PROCESSING 不能作为裁决结果。

内容列表的 itemTypes 使用 POST、TASK，多个类型以逗号分隔；rewardType 使用奖励类型枚举；sortBy 使用 CREATED_AT、DEADLINE。非法枚举编码返回 HTTP 400。

任务列表的 sortBy 使用 CREATED_AT_DESC、DEADLINE_ASC、DEADLINE_DESC。举报查询 status、会话 relatedType 按 OpenAPI 中的大写枚举编码传入；非法编码返回 HTTP 400。图片用途由所属业务入口决定，格式和数量约束见 SRS FR-FILE-01。

## 9. 导出和维护

从仓库根目录执行：

```bash
(cd backend && mvn -Dtest=OpenApiExportTest -DexportOpenApi=true test)
```

导出写入 docs/openapi.yaml。修改 Controller、DTO、枚举或响应类型后重新导出并检查差异。业务条件变更同步 SRS，公共结构或调用顺序变更同步本说明。完善响应 DTO 后，应优先让 OpenAPI 表达确定字段，避免长期依靠手写示例弥补类型缺失。
