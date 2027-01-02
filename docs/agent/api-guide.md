# CampusBridge 2.0 助手接口指南

接口前缀为 `/api/agent/v1`。本文面向客户端，说明新增输入、流式输出和重新进入会话时怎样衔接。业务规则见[需求规格](srs.md)，职责分工见[总体架构](architecture.md)。各接口的参数、请求体和响应类型见 [OpenAPI](openapi.yaml)，运行中的服务通过 `/openapi.json` 提供同一份契约。

## 1. 登录与会话

除 `GET /health` 外，请求使用 1.0 签发的 `Authorization: Bearer <accessToken>`。客户端可传 `X-Trace-Id`，响应头返回本次追踪号。JSON 响应结构、追踪号和通用错误码沿用[公共响应与错误契约](../core/api-guide.md#1-公共响应序列化与错误契约)。

| 方法与路径 | 用法 |
| --- | --- |
| `POST /threads` | 创建会话，可传 `title` 和 `confirmImportantActions`。响应的 `data.threadId` 用于后续请求 |
| `GET /threads?page=1&size=20` | 按最近更新时间倒序返回 `items`、`page`、`size`、`hasMore`。每页最多 100 条 |
| `GET /threads/{threadId}?limit=30` | 读取会话状态、最近一页消息、画布目录和当前画布。每页最多 100 项 |
| `GET /threads/{threadId}?before={nextBefore}&limit=30` | 向前翻页，仅返回 `timeline`、`hasMore`、`nextBefore` 以及本页的 `referencedSurfaces` |
| `PATCH /threads/{threadId}` | 提交 `title`、`confirmImportantActions` 中的一项或两项，返回更新后的会话目录项 |
| `DELETE /threads/{threadId}` | 归档会话，移出当前账号的会话目录。执行中的会话返回 409 |

会话目录项和详情中的 `confirmImportantActions` 表示本会话的重要操作确认方式。`true` 表示逐项确认（默认），`false` 表示直接办理。切换方式只影响本会话的后续调用，已有待确认调用仍需处理。

标题去除首尾空白后为 1 至 120 个字符。未指定标题的会话在首条图文消息入队时，取合并连续空白后的前 120 个字符作为标题，业务引用取名称，名称为空时取类型名。纯图片使用“图片消息”。后续消息保留已有标题。

时间线各页遵循会话消息顺序，较早的一页接到列表顶部。`itemId` 标识展示项。`nextBefore` 对应当前页首项的 `itemId`，下一页返回该项之前的内容。`createdAt` 仅表示已记录的发生时间，原生工具等未记录时间的项目省略该字段。

时间线的 `turnStartedAt` 标明本轮输入的接收时间。Steer、同步答复和审批沿用起点，点击继续开启新一轮。执行中或等待时，会话详情的 `turnStartedAt` 提供当前起点。助手最终回答的 `durationMs` 表示从接收输入到确认业务完成的毫秒数，包含等待时间。

`message` 在 `content` 中返回文字或[图文内容块](#23-图文消息)，`form_reply` 在 `payload` 中返回结构化答复。用户和助手的[业务对象引用](#21-业务对象引用)保留在原文中。`question` 保存问题及答复关系，`decision` 保存用户对具体工具调用的决定。

首屏和历史页的 `referencedSurfaces` 按 `surfaceId` 去重返回当前页助手正文和表单答复引用的[内嵌界面](#51-内嵌界面)。每份快照包含 `surfaceId` 和 `operations`。快照不占 `timeline` 的分页条数，空列表时省略该字段。

时间线为每次工具调用保留 `tool_call`，沿用流式事件中的 `toolCallId` 关联授权决定和执行回执。用户拒绝的调用以 `decision` 结束。业务与文件工具沿用各自的参数和回执格式。其他工具的历史调用参数为 `{}`，成功时实时和历史回执的 `content` 为字符串 `"{}"`，客户端用操作名和状态展示进度。提问答复、内嵌界面和 Canvas 由各自的消息或快照提供。

会话详情用 `executionState` 表示当前执行状态。`canContinue` 表示当前能否点击继续。只有会话空闲且有未完成的工作时才为 `true`，包括停止、异常中断和仍有已接收的输入待处理的情况。`canvases` 仅列出本会话每份画布的 `surfaceId`、`title`、`summary` 和 `revision`。`activeCanvas` 提供[当前画布的完整快照](#52-canvas-查询与保存)，没有打开的画布时为 `null`。`timeline` 先按会话历史顺序展示消息，再按接收顺序展示待处理的用户输入。输入进入会话历史后沿用原消息编号，在时间线中只展示一次。

| `executionState` | 当前窗口可用操作 |
| --- | --- |
| `idle` | 编辑 Canvas、发送新消息、提交表单。`canContinue` 为 `true` 时可点击继续 |
| `running` | `isInitiator` 为 `true` 时可追加或停止。其他窗口可查看历史，在执行结束或进入等待后刷新详情 |
| `waiting` | 从 `pendingInterrupts` 读取待答问题和待确认调用，按 `interruptId` 分别处理，直接发送消息或停止全部等待 |

**服务重启。** 重新读取会话详情，按当前状态提交答复、发送新消息或继续。执行恢复后，从时间线查看上次调用的回执。写入缺少结果时，回执含 `outcome: "unknown"`。已确认的操作保留决定，仍待答的中断沿用原标识。

**窗口标识。** 每个客户端窗口创建时生成一个随机 UUID，在该窗口存续期间沿用。启动、继续、恢复执行和调用 Steer、Stop 时通过 `X-Window-Id` 请求头发送。查询详情时带上同一请求头，服务端按登录会话和窗口标识返回 `isInitiator`。仅当前执行的发起窗口为 `true`，省略请求头查询时为 `false`。所有请求均按登录账号校验会话归属。

## 2. 开始、追加、停止与继续

`POST /threads/{threadId}/runs/stream` 接收 JSON，客户端用 `Accept: text/event-stream` 读取 AG-UI 1.0 事件。正文的 `threadId` 与路径一致。每次新执行使用新的 `runId`，由 1 至 80 个英文字母、数字、下划线或短横线组成。客户端只发送新增内容。

每次请求在新增一条用户消息、`forwardedProps.userAction`、`forwardedProps.continue` 和 `resume` 中选一项。第一种请求的 `messages` 恰有一条 `role: user` 消息，后三种传 `messages: []`。文字最多 8,000 字。消息数量、角色或触发条件不符，或 `forwardedProps` 包含未定义的应用字段时，返回 `400 VALIDATION_FAILED`。

### 2.1 业务对象引用

用户和助手在正文中用 `[名称](cb://类型/定位字段)` 引用具体记录。名称取标题、昵称或简短摘要，按 Markdown 规则转义方括号和反斜杠。路径按下表的定位字段顺序填入标准 UUID 字符串，用 `/` 分隔。任务和草稿有可用的所见版本时，在地址末尾追加 `?version=版本号`。

| `type` | 对象 | 必填定位字段 | 可选的所见版本 |
| --- | --- | --- | --- |
| `task` | 任务 | `taskId` | `termsVersion` |
| `draft` | 任务草稿 | `draftId` | `draftVersion` |
| `application` | 接单申请 | `taskId`、`applicationId` | — |
| `proof` | 交付凭证 | `taskId`、`proofId` | — |
| `negotiation` | 解除申请 | `taskId`、`negotiationId` | — |
| `post` | 社区帖子 | `postId` | — |
| `reply` | 社区回复 | `postId`、`replyId` | — |
| `user` | 用户 | `userId` | — |
| `notification` | 站内通知 | `notificationId` | — |

例如，普通消息和 Steer 均可在同一段文字中引用多条记录。

```markdown
帮我比较[取快递](cb://task/01950000-0000-7000-8000-000000000045?version=3)和[搬书](cb://task/01950000-0000-7000-8000-000000000048?version=1)，哪个更符合[这条回复](cb://reply/01950000-0000-7000-8000-00000000007d/01950000-0000-7000-8000-000000000015)的要求？
```

业务工具在可引用的记录上返回 `uri`，列表项、嵌套记录和单条记录使用相同的地址。模型调用工具时使用结构化编号和版本，回复时沿用返回的 URI。分页容器、计数和错误响应没有资源地址。

助手可以用 `[查看照片](cb://post/01950000-0000-7000-8000-000000000086/image/01950000-0000-7000-8000-000000000011)` 提供查看入口，也可以用 `![校园猫咪](cb://post/01950000-0000-7000-8000-000000000086/image/01950000-0000-7000-8000-000000000011)` 将同一张图片放在正文中。客户端按[图片资源路径](#24-业务图片读取回执)取图。

引用本身可以构成一条消息。图文消息在文字块中保留引用。内嵌表单通过 `userAction.context` 传递所选对象和字段，文本值可包含相同的引用。同步答复与审批沿用各自的结构化输入。

流式文本与历史正文使用相同的 Markdown。客户端将引用解析为业务对象，按本端导航规则打开详情或预览，访问权限由业务服务校验。助手回复中无法识别的 `cb:` 链接只显示文字。

### 2.2 执行控制

| 操作 | 请求和响应 |
| --- | --- |
| 运行中追加 | `POST /threads/{threadId}/steer`。正文传 `messages` 中的一条用户消息，或 `forwardedProps.userAction`。按[编辑上下文约定](#53-随输入携带编辑上下文)附上已打开的 Canvas。保存成功返回 `data.messageId`，后续事件沿原流发送 |
| 停止 | `POST /threads/{threadId}/stop`，无请求体。结束当前执行或全部等待后返回 `data.cancelled: true`。会话空闲时，或本轮已成功或失败、仅剩内部收尾时，返回 `data.cancelled: false` |
| 继续 | 服务端重新检查继续条件。空闲会话没有未完成的工作时返回 `409 BUSINESS_CONFLICT`。以新 `runId` 调用流接口，传 `"forwardedProps": {"continue": true}`。助手结合原会话和本次所附的编辑上下文重新推理，时间线保留已有内容 |
| 等待时直接发消息 | 通过流接口提交一条普通图文消息。受理后，服务端将所有待答问题标为 `cancelled`，对每个待确认调用记录 `reject`，按追加输入处理新消息并沿用本轮计时。等待期间提交表单或点击继续返回 `409 INTERRUPT_PENDING` |
| 恢复中断 | 以新 `runId` 调用流接口，传 `resume`，`messages` 为空数组，省略 `forwardedProps`。同步问题和工具确认的答复分别见下文 |

Steer 和 Stop 由 `threadId` 定位当前工作。`runId` 只关联执行请求及其事件。等待答复时，同一账号的任一窗口可提交答复、直接发消息或停止。恢复执行后，提交窗口成为发起窗口。

**追加输入。** Steer 成功返回的 `data.messageId` 表示服务端已保存该消息。已开始的工具先完成，助手在下一次推理时按接收顺序使用补充内容。等待答复、停止或服务重启后，客户端可从会话详情查看已接收的消息，恢复或继续时无需重发。

若 Steer 返回 `409`，保留未接收的输入并刷新详情。会话空闲时可改用普通消息发送，等待答复时按待答项类型处理，其他窗口执行期间仅查看进度。

**停止。** 助手给出最终回答并处理完所有工具调用和补充输入时，停止和追加同时截止。执行失败时，两项操作也随即截止。此后发起窗口调用 Stop 得到 `cancelled: false`，原流保留本轮的成功或失败结果。客户端等待终止事件或刷新会话详情。

截止前停止时，服务端取消模型生成，保留已有输出。尚未开始的工作取消，已开始的工具全部完成后保留实际结果。等待停止期间客户端可以显示“正在停止”。原流仍连接时以 `RUN_ERROR` 的 `RUN_CANCELLED` 表示停止完成。等待答复或流已断开时，停止完成后刷新会话详情。

### 2.3 图文消息

新消息与 Steer 共用 [AG-UI 用户消息](https://docs.ag-ui.com/concepts/messages)格式。纯文字的 `content` 沿用字符串。有图片时，`content` 是按发送顺序排列的内容块数组，支持单独发图、图文混排和多张图片。文字块合计沿用 8,000 字限制。业务引用计入文字长度。Canvas 上下文放在 `forwardedProps` 中。

| 内容块 | 数据 |
| --- | --- |
| `text` | `text` 保存文字 |
| `image` | `source.type` 为 `data`，`source.mimeType` 表示图片实际媒体类型，`source.value` 为图片字节的 Base64 编码，省去 `data:` 前缀 |

以下为一条用户消息的编码示例。

```json
{
  "id": "msg_photo_1",
  "role": "user",
  "content": [
    {"type": "text", "text": "这张图里能看出什么？"},
    {
      "type": "image",
      "source": {
        "type": "data",
        "mimeType": "image/png",
        "value": "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
      }
    }
  ]
}
```

历史接口的 `message.content` 按原顺序返回用户发送的文字和图片块，客户端据此恢复图文消息。

### 2.4 业务图片读取回执

[业务图片读取工具](service/architecture.md#41-业务工具与领域知识)通过 `toolCallId` 关联调用与结果。实时事件 `TOOL_CALL_RESULT.content` 和历史项 `tool_result.content` 使用相同的 JSON 字符串。读取成功时，回执包含简短说明、结构化编号和图片 `uri`，图片数据留在服务端。读取失败时沿用工具错误回执。

| 图片 | 查询结果中的引用 | URI |
| --- | --- | --- |
| 用户头像 | 带头像的记录中的 `avatarUri` | `cb://user/{userId}/avatar` |
| 帖子配图 | `images[].uri` | `cb://post/{postId}/image/{fileId}` |
| 交付凭证 | `attachments[].uri` | `cb://proof/{taskId}/{proofId}/image/{fileId}` |
| 争议举证 | `images[].file.uri` | `cb://dispute/{id}/image/{fileId}` |
| 私聊图片 | `content` 中图片片段的 `uri` | `cb://message/{conversationId}/{messageId}/image/{fileId}` |

例如，读取交付凭证照片成功后，`content` 解码后的内容如下。

```json
{
  "message": "已查看交付凭证图片",
  "taskId": "01950000-0000-7000-8000-000000000045",
  "proofId": "01950000-0000-7000-8000-000000000034",
  "fileId": "01950000-0000-7000-8000-000000000011",
  "uri": "cb://proof/01950000-0000-7000-8000-000000000045/01950000-0000-7000-8000-000000000034/image/01950000-0000-7000-8000-000000000011"
}
```

客户端展示内嵌图片或用户点开图片链接时，按 URI 中的资源类型和编号调用对应的 1.0 图片接口。当前账号已失去访问权限或图片已不可用时，客户端提示原图无法查看，历史回执仍反映助手当时的操作。

### 2.5 文件工具回执

客户端按 `toolCallId` 关联文件工具的进度和结果。`ls`、`glob` 用于浏览目录和查找文件，`grep` 用于搜索内容，`read_file` 用于阅读文本或查看图片。执行中可显示“正在查找资料”或“正在检索会话历史”。

`TOOL_CALL_RESULT.content` 和历史项 `tool_result.content` 使用同一条简短文本，例如“已找到 2 处匹配内容”“已查看历史图片”。没有匹配项时说明未找到，读取失败时说明原因。目录清单、匹配原文、文件正文和图片数据留在模型的工具结果中。

## 3. 读取事件

| AG-UI 事件 | 客户端处理 |
| --- | --- |
| `RUN_STARTED` | 按 `threadId` 和 `runId` 关联本次执行的事件。`metadata.turnStartedAt` 提供本轮起点。新消息、界面操作和继续请求携带的输入已保存。客户端保留已展示的输入，断线后按会话详情核对 |
| `TEXT_MESSAGE_START`、`TEXT_MESSAGE_CONTENT`、`TEXT_MESSAGE_END` | 过程说明与最终回答分别使用独立的 `messageId`。按编号拼接 `delta`，按出现顺序展示。单条文字结束后仍可收到工具调用和后续文字 |
| `TOOL_CALL_START`、`TOOL_CALL_ARGS`、`TOOL_CALL_END`、`TOOL_CALL_RESULT` | 按 `toolCallId` 关联每次调用与结果。`TOOL_CALL_END` 表示参数已生成完毕，`TOOL_CALL_RESULT.metadata.status` 提供 `success` 或 `error`，与历史中 `tool_result.status` 一致。`content` 提供调用回执，见[业务图片读取回执](#24-业务图片读取回执)和[文件工具回执](#25-文件工具回执) |
| `ACTIVITY_SNAPSHOT` | `activityType` 为 `a2ui-surface` 时处理界面 |
| `RUN_FINISHED` | 省略 `outcome` 或 `outcome.type` 为 `success` 表示正常结束。`metadata.finalAnswerId` 对应最终回答的 `messageId`，`metadata.durationMs` 提供本轮耗时。类型为 `interrupt` 时，从 `outcome.interrupts` 读取各项的 `id`、`reason` 和 `metadata`，展示同步提问或工具确认 |
| `RUN_ERROR` | 按 `code` 和 `message` 显示结果。`RUN_CANCELLED` 表示已停止，`AUTHENTICATION_REQUIRED` 需要刷新登录态，`AGENT_RUN_FAILED` 可在核对历史后重试 |

`RUN_FINISHED` 和 `RUN_ERROR` 可携带 `usage`，汇总本轮实际收到的模型用量，包括内部调用。客户端按终态统计，未提供用量表示缺少计量数据。内部模型调用的正文、推理内容和工具片段仅供服务端使用。

收到 `RUN_ERROR` 且错误码为 `AUTHENTICATION_REQUIRED` 时，本次执行已结束，待处理的同步提问和审批已取消。刷新登录态后重新读取会话详情，同步实际工具结果及 Canvas。用户可发送新消息或点击继续。

客户端发送图文消息时立即回显，收到明确拒收响应时撤销回显。答复和审批决定在服务端接受后展示。收到正常结束事件即可按新状态操作，`canContinue` 为 `false`。SSE 断开后服务端继续执行。重新进入会话时，通过详情接口读取 `executionState`、`isInitiator`、`canContinue`、`timeline`、`pendingInterrupts`、`canvases` 和 `activeCanvas`。若仍在执行，待状态变化后刷新已保存的内容。

`RUN_FINISHED` 报告执行状态，业务写入结果以各次工具回执为准。成功时返回实际结果，明确失败时说明原因，结果不明时提示操作可能已经生效，并建议查询当前业务状态。

## 4. 提问与审批

**提问卡**由 `reason: ask_user` 的中断提供。从 `metadata` 读取 `questionId`、`questions`、`createdAt`。每题有 `id`、`prompt`，可带 `options`、`multiple` 和 `allowFreeText`。自然语言答复用字符串。结构化答复以题目 `id` 为键，单选和填写用字符串，多选用字符串数组。时间线用 `questionId` 和 `replyId` 关联原卡与答复，状态为 `pending`、`answered` 或 `cancelled`。

部分答复后按新一轮 `outcome.interrupts` 展示剩余中断。重新进入会话时，以 `pendingInterrupts` 中的 `interruptId` 定位待答项。调用[会话停止接口](#22-执行控制)结束全部等待，保留已经提交的答复、决定和实际执行结果。

**提交卡片。** 将中断的 `id` 作为 `interruptId`，在 `payload` 中提交答复。卡片中的问题均已跳过时，提交该卡的 `interruptId` 和 `status: cancelled`，省略 `payload`。历史记录将该卡标为 `cancelled`，不生成用户答复。冷启动后可从 `pendingInterrupts` 取得 `interruptId` 和 `question`。

```json
{
  "threadId": "01950000-0000-7000-8000-000000000011",
  "runId": "run_answer",
  "messages": [],
  "resume": [{"interruptId": "interrupt_site", "status": "resolved", "payload": {"site": "仙林"}}]
}
```

**工具确认**按当前会话的确认方式和操作类型触发，使用 `reason: tool_approval`。每个中断对应一次工具调用。客户端依据中断 `metadata` 中的 `actionTitle`、`summary`、`riskSummary` 和 `allowedDecisions` 渲染原生确认面板。

操作指向可定位的已有业务记录时，`target` 提供结构化引用，例如 `{"type":"task","taskId":144,"label":"带包猫粮回三组团"}`。引用使用[业务对象引用](#21-业务对象引用)中的类型和定位字段，支持任务、草稿、帖子、回复、接单申请、交付凭证和解除申请。回复的 `replyId` 取本次调用的 `parentReplyId`。客户端直接展示 `label` 并按定位字段打开记录。待确认项和历史决定沿用生成审批时的名称。

`summary` 保留实际调用参数，包括编号、版本和拟提交的标题。操作没有可定位的业务对象时，响应省略 `target`，客户端按 `summary` 展示。例如直接发布新任务时，审批标题展示拟发布的任务名称。

每次答复一个调用。将中断的 `id` 作为 `interruptId`，在 `payload.type` 中填写 `approve` 或 `reject`。重新打开会话时，可从 `pendingInterrupts` 读取对应的 `interruptId` 和确认内容。

```json
{
  "threadId": "01950000-0000-7000-8000-000000000011",
  "runId": "run_confirm",
  "messages": [],
  "resume": [{
    "interruptId": "interrupt_publish",
    "status": "resolved",
    "payload": {"type": "approve"}
  }]
}
```

同意时，客户端标记“已同意”，随后按 `toolCallId` 展示 `TOOL_CALL_RESULT` 中的实际办理结果。拒绝时，客户端标记“已拒绝”，该调用到此结束，模型收到拒绝信息。其他待确认调用各自等待答复。

## 5. 界面与编辑数据

会话和界面由服务端分配 UUIDv7，`threadId` 和 `surfaceId` 使用带连字符的小写字符串。

`a2ui-surface` 的 `content` 含 `presentation`、`surfaceId` 和 `a2ui_operations`。操作遵循 A2UI v0.9.1。每个 Surface 的组件树和绑定数据由模型按需组织。客户端依据[组件目录](../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)渲染各组件，按绑定路径读取和更新数据。

### 5.1 内嵌界面

内嵌界面使用 `presentation: inline`，`sendDataModel` 关闭。`show_ui` 生成完整快照后通过 `ACTIVITY_SNAPSHOT` 交付。客户端按 `surfaceId` 保存快照，展示位置由助手正文中的独立 Markdown 段落指定。

```markdown
我找到了两项符合条件的任务。

[附近任务](cb://surface/01950000-0000-7000-8000-000000000012)

第二项离你更近。
```

链接目标为 `cb://surface/{surfaceId}`，使用工具返回的实际标识。每个界面在本轮最终回复中引用一次，多个界面按正文顺序排列。流式解析到完整的独立引用时显示对应界面，历史正文沿用相同规则。标识指向当前会话画布时，链接打开对应画布。既无内嵌快照也无对应画布时显示链接文字。未引用的快照不单独展示。

用户提交时，`forwardedProps.userAction` 中的 `surfaceId` 和 `sourceComponentId` 分别标识来源界面和组件，可选的 `timestamp` 记录操作时间。客户端在提交时解析绑定，`context` 原样携带所选内容或填写的字段值。这条消息表达用户选择，工具确认另由执行层发起。

例如，用户查看第一条任务的第 3 版约定后，选中了其中一份申请。`userAction` 携带当时所见的版本和申请编号。

```json
{
  "name": "select",
  "surfaceId": "01950000-0000-7000-8000-000000000012",
  "sourceComponentId": "list",
  "context": {"taskId": "01950000-0000-7000-8000-000000000045", "termsVersion": 3, "applicationId": "01950000-0000-7000-8000-000000000008"}
}
```

### 5.2 Canvas 查询与保存

一个会话可保存多个 Canvas。当前画布的 `open` 为 `true`，其余为 `false`。没有当前画布时，所有画布的 `open` 均为 `false`。每个 Canvas 使用 `presentation: canvas`，在所属会话内按 `surfaceId` 定位。画布标题 `title` 和摘要 `summary` 均为非空文本，分别最多 80 和 240 个字符。

| 方法与路径 | 用法 |
| --- | --- |
| `GET /threads/{threadId}/canvases/{surfaceId}` | 读取最新快照，包含 `surfaceId`、`title`、`summary`、可重放的 `operations`、修订号 `revision` 和打开状态 `open` |
| `PATCH /threads/{threadId}/canvases/{surfaceId}` | 传所见 `revision`，提交完整绑定数据 `data`、打开状态 `open` 或两者。传 `open: true` 时返回目标画布完整快照。其余写入返回画布概要和 `open`，其中 `revision` 为写入后的修订号 |

用户输入先更新本地绑定，客户端防抖后自动保存。`data` 整体替换原有绑定数据，保留组件结构。例如，用户在第 1 版把送达地点改为北门，向 `/threads/01950000-0000-7000-8000-000000000011/canvases/01950000-0000-7000-8000-000000000013` 发送 `PATCH` 请求。

```json
{
  "revision": 1,
  "data": {"fields": {"location": "北门", "rewardAmount": 10}}
}
```

切换前先保存当前画布的修改，再向目标画布提交 `open: true`。服务端在一次事务中切换当前画布。提交 `open: false` 仅在目标仍为当前画布时将其关闭。单独切换或关闭保留原修订号。收起面板只改变本机显示。保存 Canvas 仅更新 2.0 的记录，写入个人草稿箱和发布任务分别调用对应的 1.0 业务工具。

### 5.3 随输入携带编辑上下文

Canvas 开启 [`sendDataModel`](https://a2ui.org/specification/v0.9.1-a2ui/#client-to-server-updates)。发起新一轮或点击继续前，客户端立即提交尚未保存的修改，保存成功后再发送本次输入。保存失败时保留本地编辑和待发送的输入，提示用户重试。

发送消息、Steer、提交组件动作或点击继续时，在 `forwardedProps.a2uiClientDataModel.surfaces` 中按 `surfaceId` 提供当前画布的完整绑定数据。`forwardedProps.canvasRevisions` 与 `surfaces` 使用相同的键，最多包含一份画布。没有当前画布时省略这两个字段。两者仅供模型理解本次输入，传递上下文本身不产生新修订。

例如，地点保存成功后修订号为 2，用户接着要求调整报酬。

```json
{
  "threadId": "01950000-0000-7000-8000-000000000011",
  "runId": "run_reward",
  "messages": [{"id": "msg_2", "role": "user", "content": "报酬再加五块"}],
  "forwardedProps": {
    "a2uiClientDataModel": {
      "version": "v0.9.1",
      "surfaces": {"01950000-0000-7000-8000-000000000013": {"fields": {"location": "北门", "rewardAmount": 10}}}
    },
    "canvasRevisions": {"01950000-0000-7000-8000-000000000013": 2}
  }
}
```

### 5.4 交替编辑与实时更新

会话处于 `idle` 时可以保存、关闭或重新打开 Canvas。`running` 和 `waiting` 时，本会话的所有 Canvas 对用户只读，提交修改分别返回 `409 RUN_ALREADY_ACTIVE` 和 `409 INTERRUPT_PENDING`。执行中，发起窗口可以查看实时更新、追加要求或停止执行。收到中断后保持只读，直到本轮结束或用户停止本轮。

模型通过工具修改 Canvas，服务端在事务提交后通过 AG-UI 的 `a2ui-surface` 事件推送更新。事件包含 `surfaceId`、`title`、`summary`、`revision` 和 `open`。创建、重开或切换时发送包含 `createSurface` 的完整快照。收到与本地同版本的打开事件时，直接选中该画布并展开面板。局部修改时发送 A2UI 增量操作，`baseRevision` 表示应用这些操作前的服务端版本。只修改标题或摘要时，`a2ui_operations` 为空数组。

客户端持有的版本与 `baseRevision` 一致时应用增量，并更新到 `revision`。断线或版本不匹配时通过 Canvas API 读取最新快照。提交旧修订号时，服务端返回 `409 BUSINESS_CONFLICT`。调用方保留本次输入，获取最新内容后决定如何继续。

## 6. 账号设置与记忆

| 方法与路径 | 用法 |
| --- | --- |
| `GET /settings`、`PATCH /settings` | 读取或更新账号的长期记忆开关 `memoryEnabled`，默认为 `true` |
| `DELETE /memories` | 清空当前登录账号的全部长期记忆，无请求体。保留聊天记录和开关状态，`memoryEnabled` 为 `false` 时仍可调用 |

用户通过普通对话查看、添加、纠正和删除记忆。客户端按[会话输入规则](#2-开始追加停止与继续)发送用户原话。关闭 `memoryEnabled` 后保留已有记忆，停用自动召回、记忆工具和后台提取。重新开启或清空后，自动提取从新对话开始。原会话保留已有消息和当时读入的内容。

## 7. 请求异常

普通 HTTP 请求和流建立前的错误遵循[公共错误契约](../core/api-guide.md#1-公共响应序列化与错误契约)。助手服务返回 `409` 时，客户端按下表处理。流建立后的错误通过 [`RUN_ERROR` 事件](#3-读取事件) 返回。

| 错误码 | 处理 |
| --- | --- |
| `RUN_ALREADY_ACTIVE` | 执行期间重复启动、从其他窗口控制执行或保存 Canvas 时，刷新会话详情。只有发起窗口可以追加或停止 |
| `INTERRUPT_PENDING` | 从会话详情恢复待答问题或待确认调用 |
| `BUSINESS_CONFLICT` | 当前执行已结束或已停止接收追加输入时，按[执行控制](#22-执行控制)处理未接收的消息。答复冲突时刷新问题状态。Canvas 修订号冲突时保留本地修改并读取最新快照 |
