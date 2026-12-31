# CampusBridge 2.0 鸿蒙客户端总体架构与技术选型

**版本：** 1.17 · **更新日期：** 2027-01-01

[2.0 需求规格](../srs.md)定义用户能力与验收条件，[总体架构](../architecture.md)定义服务端职责和跨端契约。本文说明鸿蒙应用如何接入两个服务、组织客户端状态和呈现对话。页面与交互见[鸿蒙客户端产品设计](product-design.md)。

## 1. 客户端职责

鸿蒙应用面向游客与普通校园用户，管理后台由 Web 端承载。业务页面与助手共享登录身份、页面导航、视觉资源和业务数据访问层。

- **业务页面**沿用 [Web 产品设计](../../core/web-product-design.md) 的字段、状态和操作条件，直接调用 1.0 服务完成任务、社区、私信、通知和个人中心操作。
- **助手页面**接收图文消息和结构化输入，显示流式回复、内嵌界面、独立编辑区与提问卡片。模型推理及工具授权由 Agent Service 负责，1.0 按当前账号和业务记录裁决请求。
- **跨页面协作**通过消息附带的业务引用与原生详情衔接。客户端保留阅读位置、用户输入和未提交的编辑。

## 2. 技术选型

“已确定”表示架构基线，“推荐方案”表示优先采用的实现方式。第三方库与真机验证见[第 9.1 节](#91-客户端兼容性与设备验证)。

### 2.1 基础技术体系

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 操作系统 | HarmonyOS NEXT | 已确定 | 原生客户端目标平台 |
| 开发语言 | ArkTS 与 TypeScript 混编 | 已确定 | 界面与平台层使用 ArkTS，生成的 SDK 和平台无关协议模块保留 TypeScript |
| UI 框架 | ArkUI | 已确定 | 统一承载固定业务页面与对话界面 |
| 应用模型 | Stage 模型 | 已确定 | 鸿蒙标准应用模型 |
| 客户端架构 | MVVM | 已确定 | 分离界面、状态与数据访问 |
| 响应式状态管理 | ArkUI State Management V2 | 已确定 | 按组件订阅消息和编辑区状态 |
| 页面导航 | `Navigation` + `NavPathStack` | 已确定 | 主导航和业务详情共用路由 |
| 开发与构建工具 | DevEco Studio、ohpm、Hvigor | 已确定 | 遵循鸿蒙官方工程工具链 |

### 2.2 网络通信与接口工程

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 底层网络能力 | HarmonyOS Network Kit | 已确定 | 承载 HTTP、流式响应（`requestInStream`）与 1.0 实时通道 |
| 普通 HTTP 请求 | `@ohos/axios` | 已确定 | 用于 1.0 业务 REST 与 Agent Service 确定性 REST 端点 |
| 业务 API 契约 | 1.0 OpenAPI（`docs/openapi.yaml`） | 已确定 | 单一权威接口定义来源（OpenAPI 3.1.0） |
| 业务 SDK 生成 | OpenAPI Generator（`typescript-axios`） | 推荐方案 | 自动生成 DTO 与接口方法，经配置/模板接入 `@ohos/axios` |
| Agent 流式通信 | HTTP POST + SSE | 已确定 | 对接 `POST /api/agent/v1/threads/{threadId}/runs/stream` |
| Agent 通信协议 | AG-UI（1.0） | 已确定 | 传输会话输入、模型输出和工具执行事件 |
| Agent Client SDK | `@ag-ui/client` + `@ag-ui/core` | 推荐方案（待兼容性验证） | 优先复用官方协议处理、状态更新与事件订阅能力 |
| 鸿蒙传输层适配 | 扩展 `AbstractAgent`（`HarmonyAgent`） | 推荐方案 | 基于 Network Kit `requestInStream` 提供自定义传输层 |
| SSE 解析与事件流 | `eventsource-parser` + RxJS | 推荐方案（待兼容性验证） | 解析 SSE 分帧并转换为 SDK 要求的 `Observable<BaseEvent>` |

### 2.3 UI 与渲染体系

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 固定业务页面与聊天壳层 | ArkUI | 已确定 | 承载业务页面、消息列表、输入区与工具执行状态 |
| 流式 Markdown 渲染 | FluidMarkdown（`fluid-markdown`） | 推荐方案 | 增量呈现助手文字 |
| 生成式 UI 协议 | A2UI | 已确定 | 采用 v0.9.1 的 Surface、双向绑定、数据回传与局部更新语义 |
| 生成式 UI 渲染器 | AGenUI（`@agenui/agenui`） | 已确定 | 将声明式界面渲染为 ArkUI 原生组件 |
| A2UI 组件目录 | [共享组件目录](../../../agent-service/src/campusbridge_agent/ui/campus_catalog.json) | 已确定 | 模型组合目录中的基础控件，客户端负责原生渲染、数据绑定和动作回传 |
| 视觉与自适应布局 | 统一 Design Tokens / 主题 + ArkUI 原生布局与断点机制 | 已确定 | 业务页面和助手共用配色、字号及布局规则 |

### 2.4 数据存储与安全

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 普通配置与偏好 | ArkData Preferences | 已确定 | 保存主题、轻量偏好与本地界面配置 |
| 本地结构化数据缓存 | ArkData RelationalStore | 推荐方案（按需引入） | 仅在确有离线列表/会话摘要缓存需要时引入 |
| 敏感凭据存储 | Asset Store Kit | 已确定 | 持久化保存 `refreshToken` 等敏感凭据 |
| 用户认证与令牌管理 | 复用 1.0 `/api/v1/auth/token/*` + 统一 Token 管理 | 已确定 | `accessToken` 仅驻留内存，`refreshToken` 存于 Asset Store Kit |
| 会话、长期记忆与业务事实 | Agent Service / Business Service 分治 | 已确定 | 客户端仅按需缓存，不充当业务或记忆权威存储 |

### 2.5 测试与工程质量

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 鸿蒙单元测试 | Hypium | 已确定 | 覆盖 ViewModel、状态流转与平台适配模块 |
| UI 自动化测试 | UiTest | 推荐方案 | 覆盖核心业务路径与关键交互验收 |
| 平台无关 TS 逻辑测试 | 独立 TypeScript 测试工具 | 推荐方案 | 对 `HarmonyAgent` 解析逻辑、状态投影等纯 TS 代码快速单测 |
| 第三方库兼容性与包移植 | `js-e2e`、`ohpm convert` | 推荐方案 | 扫描 npm 依赖兼容性并按需完成包格式转换 |
| 接口契约一致性 | OpenAPI SDK 自动生成与验证 | 已确定 | 与 `docs/openapi.yaml` 变更保持同步 |

## 3. 客户端分层架构（MVVM + State Management V2）

### 3.1 View 层

ArkUI 渲染业务页面和对话外壳，接收用户操作。FluidMarkdown 显示流式文字，内嵌界面与独立编辑区共用 AGenUI 渲染器和组件目录。提问卡片和操作确认面板由 ArkUI 提供。

### 3.2 ViewModel 层

- 管理页面加载、分页、错误提示与表单临时输入态。
- 管理消息、Surface、工具进度和交互入口。运行中支持追加输入，等待同步答复或操作确认时显示对应的原生控件。
- 管理待发送消息的引用列表。业务页带入的对象和助手选择器选中的对象依次加入同一列表，用户可逐项查看和移除。
- 协调传统业务页面与 Agent 会话。查看实名、私聊或私密交付提示时，打开对应原生页面。

### 3.3 Model 与数据访问层

生成的 TypeScript 业务 SDK 和助手 REST 接口通过 `@ohos/axios` 发起请求。`HarmonyAgent` 负责助手事件流。1.0 私信和通知分别使用 WebSocket 与 SSE。各通道共用令牌管理器。

### 3.4 跨语言边界

生成的业务 SDK 与协议处理模块使用 `.ts`。`@ag-ui/client` 负责消息拼接和事件订阅。ArkTS 的 `.ets` 层通过 `@ObservedV2` 与 `@Trace` 将变化映射到受影响的消息、卡片或编辑字段。

## 4. 业务 API、确定性接口与实时通道接入

### 4.1 1.0 普通业务 REST 链路（推荐方案）

```text
Java Business Service → OpenAPI (docs/openapi.yaml) → OpenAPI Generator (typescript-axios) → TypeScript Business SDK → @ohos/axios → Network Kit
```

生成脚本在 1.0 OpenAPI 的副本中规范化中文标签和操作名，通过 `typescript-axios` 自定义模板接入 `@ohos/axios`。带图发帖、实名、完成凭证和争议举证使用 `FormData`，按契约组装 JSON 部件与文件。

业务 REST 与 Agent REST 共用 `@ohos/axios` 实例，统一配置服务地址、超时、Bearer 与 `X-Trace-Id` 注入、响应解包、错误处理和令牌刷新。传统草稿表单直接保存至 1.0，助手编辑区的保存和发布由 Agent 业务工具办理。

### 4.2 Agent Service 确定性 REST 与 1.0 实时通道

客户端按通道职责选用网络能力。

| 通信类型 | 目标端点示例 | 客户端机制 |
| --- | --- | --- |
| **1.0 业务 REST** | `/api/v1/tasks/**`、`/api/v1/task-drafts/**`、`/api/v1/points/check-ins`、`/api/v1/auth/token/*` | OpenAPI 生成 SDK + `@ohos/axios`（含草稿表单保存及图片读写） |
| **Agent Service 确定性 REST** | `/api/agent/v1` 下的会话、运行中追加、停止、助手设置和清空全部记忆 | 复用 `@ohos/axios` 统一实例（共享 Bearer 注入与 401 刷新） |
| **Agent 流式交互（AG-UI SSE）** | `POST /api/agent/v1/threads/{threadId}/runs/stream` | `@ag-ui/client` + `HarmonyAgent`（Network Kit `requestInStream`） |
| **1.0 业务实时通道** | 私聊 WebSocket（`/api/v1/ws/chat`）、站内通知 SSE（`/api/v1/notifications/stream`） | HarmonyOS Network Kit（`webSocket` / `requestInStream`） |

## 5. AG-UI Client 鸿蒙适配方案

### 5.1 扩展官方 `AbstractAgent`

`HarmonyAgent` 扩展 `@ag-ui/client` 的 `AbstractAgent`，使用 Network Kit 接入 HTTP 与 SSE。官方 SDK 处理[流式事件](../api-guide.md#3-读取事件)。`RUN_FINISHED` 省略 `outcome` 或 `outcome.type` 为 `success` 时正常结束。中断时从 `outcome.interrupts` 读取同步提问和待确认调用。

### 5.2 技术链路

```text
Python Agent Service (AG-UI 1.0 SSE)
    ↕ HTTP POST / text/event-stream
HarmonyOS Network Kit (requestInStream)
    ↕ ArrayBuffer 字节流
增量 UTF-8 解码 + eventsource-parser
    ↕ AG-UI BaseEvent / RxJS Observable
HarmonyAgent（扩展 AbstractAgent）
    ↕ @ag-ui/client 消息与事件处理
ViewModel (State Management V2) / ArkUI (FluidMarkdown + AGenUI)
```

### 5.3 `HarmonyAgent` 职责边界

- 按[会话输入契约](../api-guide.md#2-开始追加停止与继续)封装本次 `RunAgentInput`。每个窗口独立生成并持有[窗口标识](../api-guide.md#1-登录与会话)，流请求、会话详情、追加和停止请求共用该窗口的 `X-Window-Id`。身份认证和追踪沿用 `Authorization` 与 `X-Trace-Id`。
- 通过 Network Kit `requestInStream` 接收增量字节流，使用支持多字节边界续接的增量 UTF-8 解码器避免中文字符跨分片乱码。
- 使用 `eventsource-parser` 解析完整 SSE 事件帧，反序列化为 `@ag-ui/core` 定义的 `BaseEvent` 并通过 RxJS `Observable` 向上游输出。
- 根据[执行控制契约](../api-guide.md#22-执行控制)，用 `POST /threads/{threadId}/steer` 追加消息，用 `POST /threads/{threadId}/stop` 停止当前工作。发起窗口沿原流接收事件。点击继续时以新 `runId` 在原会话发起推理。
- HTTP `401` 和运行错误 `AUTHENTICATION_REQUIRED` 均由统一令牌管理器刷新身份。收到该运行错误时，本轮已终止。刷新成功后重新读取会话详情，移除已取消的待答项，恢复 Canvas 编辑、消息输入和继续入口。

### 5.4 工程依赖边界

`@ag-ui/client`、`@ag-ui/core`、RxJS 和 `eventsource-parser` 分别打包为本地 HAR，传输层和协议客户端共用同一份 RxJS。平台层管理网络和应用生命周期，协议层处理事件，ArkUI 按需订阅状态。

## 6. 对话界面、流式富文本与生成式 UI

### 6.1 展示容器与交互入口

| 内容 | 渲染与归属 | 客户端行为 |
| --- | --- | --- |
| 助手文字 | FluidMarkdown，随消息保存 | 流式追加，保留阅读位置 |
| 内嵌界面 | AGenUI，挂在对应的助手回复下 | `show_ui` 流式构建，完成后保留生成时的快照。局部操作和表单填写使用本地状态 |
| 独立编辑区 | AGenUI，以 `surfaceId` 关联同一份编辑内容 | `open_canvas` 创建或打开，`update_canvas` 局部更新。手机使用可收起面板，宽屏与对话并排 |
| 提问卡片 | ArkUI，随助手消息保存 | `ask_user` 提供问题标识、模式和题目。卡片支持单选、多选、自由填写与组合问题 |
| 操作确认 | 原生确认面板，关联服务端待授权的工具调用 | 展示已锁定的操作、对象、参数和后果，用户确认或拒绝后将决定交还执行层 |

### 6.2 A2UI 与组件复用

`HarmonyAgent` 接收 AG-UI 事件。客户端读取 `ACTIVITY_SNAPSHOT` 外层应用载荷的 `presentation` 字段，在 `inline` 和 `canvas` 中选择容器，交由 AGenUI 解析其中的 `a2ui_operations`。后续按 `surfaceId` 更新对应实例。组件结构使用 `updateComponents`，字段值使用 `updateDataModel`。

内嵌界面和 Canvas 共用同一份目录。模型用布局、文字、图片、输入和操作控件组合任务摘要、申请人对比或草稿表单。客户端按目录中的属性和绑定路径渲染，沿用业务页的主题与排版规则。提问和工具确认由应用根据对应事件绘制，授权只接受来自原生确认面板的决定。

### 6.3 输入与答复

| 来源 | 处理方式 |
| --- | --- |
| 新增或追加用户消息 | 按[图文消息契约](../api-guide.md#23-图文消息)组织文字和图片，按显示顺序将[业务对象引用](../api-guide.md#21-业务对象引用)放入 `forwardedProps.references` |
| 内嵌表单 | 默认 `sendDataModel=false`。用户提交时通过 `forwardedProps.userAction` 发送来源和值，显示为一条结构化用户消息 |
| 异步提问 | 从 `ACTIVITY_SNAPSHOT.content` 读取卡片，将问题标识和答复组成结构化用户消息。各卡可乱序回答或跳过 |
| 同步提问 | 从中断的 `metadata` 读取同一格式的卡片，使用 `resume` 按中断标识提交答复 |
| 工具审批 | 通过确认面板提交 `approve` 或 `reject`，服务端接受后显示用户决定。同意后另行展示工具执行结果 |
| 助手设置 | 按账号读写操作确认与长期记忆开关，支持[清空全部记忆](../api-guide.md#6-账号设置与记忆) |

ViewModel 按[会话状态与窗口控制权](../architecture.md#23-会话执行与窗口控制)切换输入区、停止按钮和待答项。恢复执行后，提交答复的窗口接收新事件流。

### 6.4 编辑同步与会话恢复

独立编辑区开启 `sendDataModel`。会话空闲时，用户编辑后防抖保存，发送消息或点击继续前等待保存完成。普通消息、组件动作、Steer 和 Continue 按[编辑上下文约定](../api-guide.md#53-随输入携带编辑上下文)携带已打开的 Canvas 数据和修订号。同步答复和审批通过 `resume` 关联原调用，沿用本轮上下文。

所有窗口按 `executionState` 切换编辑权限。`running` 和 `waiting` 时，编辑区只读，收到局部更新时，只有本地修订号与 `baseRevision` 一致才应用增量并记录 `revision`。断线或版本不匹配时按[实时更新约定](../api-guide.md#54-交替编辑与实时更新)读取最新快照。收到带中断的 `RUN_FINISHED` 后保持只读，回到 `idle` 时恢复编辑。版本冲突时保留本地输入并读取最新快照。

应用在前台切换栏目或打开详情时可保持订阅。关闭页面或网络断开后，服务端继续执行。返回时通过 `GET /threads/{threadId}` 读取 `executionState` 和 `isInitiator`，分页读取 `timeline`，从 `canvases` 恢复各编辑区。若仍在执行且没有事件流，停留在会话期间定期刷新详情，直到进入等待或空闲。进入等待后按 `pendingInterrupts` 恢复所有待答项。

Canvas 的 `revision` 和 1.0 草稿的 `draftVersion` 分别管理。业务页保存草稿后，客户端保留原 Canvas。用户可在业务页查看最新草稿，或委托助手读取并比较两个版本。

尚未保存的编辑按账号、会话和 `surfaceId` 暂存在本机，保存成功或明确放弃后清除。切换账号或退出登录时清理原账号的私有缓存。

### 6.5 凭证核对与图片读写

验收和退回针对具体任务与本轮 `proofId`。助手可依照委托读取本轮凭证照片，结合文字说明核对交付情况。用户可从对话打开原生履约详情。返回会话时从 `pendingInterrupts` 恢复待确认调用，按 `interruptId` 提交决定。业务服务依据提交的凭证编号和当前任务状态处理调用。

用户发送的图片作为 AG-UI 用户消息内容块提交给 Agent Service，历史页从原消息恢复图片。助手读取业务图片时，客户端从 `TOOL_CALL_RESULT` 和历史 `tool_result` 读取[简短回执与图片引用](../api-guide.md#24-业务图片读取回执)。用户点开引用时，客户端与传统页面共用 1.0 业务 SDK，按当前权限读取原图。

### 6.6 工具进度与结果恢复

客户端按 `toolCallId` 关联调用、审批决定与回执。`TOOL_CALL_END` 表示参数生成完毕。实时结果读取 `TOOL_CALL_RESULT`，重开会话后从时间线的 `decision` 和 `tool_result` 分别恢复用户决定和办理结果。[文件工具回执](../api-guide.md#25-文件工具回执)直接展示简短文本，业务图片按上节处理。

服务重启后，客户端刷新会话详情，按 `pendingInterrupts` 恢复仍待处理的事项。已经同意的调用保留决定。写入回执为 `outcome: "unknown"` 时，提示用户操作可能已生效，提供查看相关业务记录的入口。客户端不自动重发写入。

## 7. 状态边界、本地存储与统一认证

### 7.1 数据归属

| 数据 | 归属 | 客户端使用方式 |
| --- | --- | --- |
| 任务、已保存草稿、履约、积分、实名与社区 | 1.0 业务服务 | 通过业务 SDK 读取最新记录，按当前权限访问原生详情 |
| 运行状态与时间线 | Agent Service | 通过 AG-UI 和会话详情恢复 |
| 助手设置与长期记忆 | Agent Service | 设置页读写开关、清空记忆。用户通过普通对话查看、添加、纠正和删除记忆 |
| A2UI 界面 | 内嵌快照归属消息，Canvas Service 保存编辑内容和修订号 | AGenUI 维护组件绑定，客户端按会话执行状态切换编辑权限 |
| 页面导航、阅读位置、临时输入 | 客户端 | 本地交互，按需恢复尚未提交的编辑 |

### 7.2 本地存储分工

- **ArkData Preferences** 保存主题、轻量配置和上次活跃会话索引。
- **应用私有存储** 保存可恢复的编辑内容。需要结构化查询的离线缓存可用 ArkData RelationalStore。
- **Asset Store Kit** 保存 `refreshToken` 等敏感凭据。

### 7.3 原生令牌认证与并发刷新

登录、刷新与退出分别调用 `POST /api/v1/auth/token/login`、`POST /api/v1/auth/token/refresh`、`POST /api/v1/auth/token/logout`。详见[登录与身份透传](../architecture.md#21-登录与身份透传)和 [1.0 OpenAPI](../../openapi.yaml)。

- `accessToken`（15 分钟 JWT）仅驻留内存。`refreshToken` 存入 **Asset Store Kit**，每次刷新后轮换，会话从登录时算起最多有效 7 天。
- 业务 SDK 和助手请求共用令牌管理器。并发遇到 `401 AUTHENTICATION_REQUIRED` 时，只发起一次 `POST /api/v1/auth/token/refresh`，所有等待中的请求使用同一份新令牌。长时中断后的恢复请求也通过该管理器取得身份。

## 8. 总体技术链路关系

```mermaid
flowchart LR
    subgraph Client["HarmonyOS 客户端（ArkUI · MVVM · State Management V2）"]
        Pages["传统业务页面<br/>ArkUI"]
        Chat["Agent 对话界面<br/>FluidMarkdown + AGenUI"]
        VM["ViewModel<br/>状态协调与导航"]
        Auth["统一认证与 Token 管理<br/>内存 AccessToken + Asset Store Kit"]
        BizSDK["OpenAPI 生成 TS SDK<br/>+ @ohos/axios"]
        AgentSDK["@ag-ui/client + HarmonyAgent<br/>eventsource-parser + RxJS"]
        Net["HarmonyOS Network Kit<br/>HTTP · requestInStream · WebSocket"]

        Pages --> VM
        Chat --> VM
        VM --> BizSDK
        VM --> AgentSDK
        BizSDK --> Auth
        AgentSDK --> Auth
        BizSDK --> Net
        AgentSDK --> Net
    end

    Gateway["Nginx 网关"]
    Biz["Java Business Service<br/>/api/v1/*"]
    Agent["Python Agent Service<br/>/api/agent/v1/*"]

    Net -->|1.0 业务 REST / WS / 通知 SSE| Gateway
    Net -->|Agent 确定性 REST / AG-UI SSE| Gateway
    Gateway --> Biz
    Gateway --> Agent
```

## 9. 集成与验证

### 9.1 客户端兼容性与设备验证

| 范围 | 验证要求 |
| --- | --- |
| SDK 与构建 | 从 1.0 OpenAPI 生成 SDK，检查 ArkTS 与 TypeScript 混编、本地 HAR 依赖、目标架构与调试及发布包构建 |
| 认证与业务通信 | 验证凭据保管、并发续期、带图表单、受保护图片和私信与通知断线恢复 |
| AG-UI 事件 | 检查中文跨片解码、图文消息、图片工具回执、追加输入、停止与继续。验证冷启动后同步问题和审批能恢复，异步问题可乱序回答 |
| 业务对象引用 | 从业务页带入一项，再在选择器内跨类别多选、移除一项。核对普通消息和 Steer 请求中的顺序、归属编号及版本，冷启动后按原消息回看 |
| AGenUI 双向绑定 | 检查目标 SDK 的 `sendDataModel`、局部更新和数据读取。用户改地点后分别通过文字和组件操作要求增加报酬，核对两条路径的请求元数据、模型所见内容和最终字段值 |
| 工具结果恢复 | 核对文件检索的文本回执、审批决定与业务结果的关联。模拟同意后服务重启，核对结果不明的提示和其余待答项 |
| 跨窗口操作 | 验证断线后任务继续执行、其他窗口只读、跨窗口答复后控制权转移和停止后继续 |
| 交互恢复 | 核对历史内嵌快照、临时编辑、Canvas 在执行和等待期间只读、回到空闲后恢复编辑及修订号冲突处理、1.0 草稿版本冲突。检查旋转、收起、重新打开及退出登录后的数据边界 |
| 渲染与设备 | 验证共享目录中各控件的渲染和动作回传、FluidMarkdown 混排、长列表滚动与局部刷新，在签名真机上通过 HTTPS 网关验证实际模型流与工具调用 |

### 9.2 页面与服务的衔接

[业务对象选择器](product-design.md#在消息中引用业务对象)复用业务页的 ArkUI 组件，通过 1.0 业务 SDK 搜索、分页和读取详情。选择结果按[引用契约](../api-guide.md#21-业务对象引用)保留类型、定位字段和适用的所见版本。标题、昵称和摘要供本地展示。

重开会话时，从时间线各条用户消息的 `references` 恢复引用。缺少本地展示信息时，用对象类型和编号标识引用。点按引用时打开对应业务页面，由 1.0 校验访问权限。返回会话时恢复原阅读位置。

## 10. 客户端架构决策（ADR）

| 编号 | 决策 | 依据 |
| --- | --- | --- |
| **ADR-10** | HarmonyOS NEXT、ArkUI、MVVM、State Management V2 与原生导航 | 传统业务与助手共享组件、身份与导航体系 |
| **ADR-11** | 鸿蒙业务 REST 走 OpenAPI SDK，AG-UI 流优先扩展 `AbstractAgent` | 分别复用业务契约和流式事件处理，适配鸿蒙网络能力 |
