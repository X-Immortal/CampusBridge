# CampusBridge 2.0 鸿蒙客户端总体架构与技术选型

**版本：** 1.5 · **更新日期：** 2026-12-21

**用途：** 依据 [2.0 软件需求规格](srs.md) 与 [2.0 总体架构设计](architecture.md)，定义 CampusBridge 2.0 HarmonyOS 客户端的建设目标、分层架构、核心技术选型、双后端通信适配路线、流式与生成式 UI 渲染体系以及状态与认证边界。本文明确区分**已确定的架构决策**、**推荐采用的实现方案**与**待验证的第三方库兼容性问题**；具体页面结构、生成模板与组件实现归属后续详细设计。

## 1. 客户端建设目标与边界

### 1.1 双交互形态统一承载（已确定）

CampusBridge 2.0 客户端采用 HarmonyOS 原生开发路线，在同一个应用内同时支持两类交互形态：

- **传统业务交互**：通过确定性 ArkUI 业务页面完成任务浏览、发布、草稿管理、申请与选人、履约跟踪、私聊、通知、校园社区与个人中心等操作。
- **Agent 智能交互**：通过自然语言、流式富文本、生成式 UI 与对话内混合主动交互完成校园互助协作。

两种交互形态共享同一套认证身份、业务 API 能力、领域业务组件及视觉设计体系，不拆分为两套相互独立的客户端。

### 1.2 客户端职责边界与云端优先（已确定）

- **客户端职责**：界面渲染、用户输入处理、本地交互状态管理与服务端通信。
- **服务端边界。** 业务状态、权限、资金与合作统计由 1.0 统一裁决，Agent Harness 在 Agent Service 运行。
- **云端优先**：当前以云端 `agent-service` 与 `core-service` 为服务对象，暂不考虑端侧模型推理与本地 Agent 执行。

### 1.3 既有客户端与教学 Demo 的改造原则（已确定）

既有鸿蒙客户端（`app/`）及教学 Demo 中自研的 HTTP 封装、SSE 解析器、私有交互协议、私有 UI Schema、卡片编排及手工 Renderer 仅作需求理解、业务行为核对与测试场景参考，**不作为 2.0 新架构的兼容约束**：

- 使用成熟网络库与 OpenAPI 生成 SDK 替换旧网络封装。
- 使用 AG-UI 1.0 替换私有 Agent 交互协议。
- 使用 A2UI v0.9 与 AGenUI 替换私有 UI Schema 与手工 Renderer。
- 使用 FluidMarkdown 建设流式富文本对话界面。
- 按 MVVM 与 ArkUI State Management V2 重新组织状态与交互逻辑。

已有实际价值的业务页面、领域业务组件与视觉资产可直接复用，不为保留旧协议或旧封装增加兼容包装层。

## 2. 完整技术选型与决策分级

下表按领域列出完整技术选型，并标注当前决策状态：**已确定**（架构基线，后续实现直接遵循）、**推荐方案**（优先实施路线，允许在详细设计阶段微调工程细节）、**待验证**（路线已选定，进入开发前须通过小型 PoC 验证鸿蒙兼容性）。

### 2.1 基础技术体系

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 操作系统 | HarmonyOS NEXT | 已确定 | 原生客户端目标平台 |
| 开发语言 | ArkTS，允许混合使用 TypeScript / JavaScript | 已确定 | 界面与平台层使用 ArkTS；平台无关协议与计算逻辑可保留 TS/JS |
| UI 框架 | ArkUI | 已确定 | 统一承载固定业务页面与对话界面 |
| 应用模型 | Stage 模型 | 已确定 | 鸿蒙标准应用模型 |
| 客户端架构 | MVVM | 已确定 | 总体分层风格，避免过度抽象 |
| 响应式状态管理 | ArkUI State Management V2 | 已确定 | 使用官方 V2 状态管理，不引入第三方全局状态框架 |
| 页面导航 | `Navigation` + `NavPathStack` | 已确定 | 使用官方导航能力，不引入第三方路由框架 |
| 开发与构建工具 | DevEco Studio、ohpm、Hvigor | 已确定 | 遵循鸿蒙官方工程工具链 |

优先采用鸿蒙官方技术体系，不额外引入完整的第三方客户端架构框架、路由框架或全局状态管理框架。

### 2.2 网络通信与接口工程

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 底层网络能力 | HarmonyOS Network Kit | 已确定 | 承载 HTTP、流式响应（`requestInStream`）与 1.0 实时通道 |
| 普通 HTTP 请求 | `@ohos/axios` | 已确定 | 用于 1.0 业务 REST 与 Agent Service 确定性 REST 端点 |
| 业务 API 契约 | 1.0 OpenAPI（`docs/openapi.yaml`） | 已确定 | 单一权威接口定义来源（OpenAPI 3.1.0） |
| 业务 SDK 生成 | OpenAPI Generator（`typescript-axios`） | 推荐方案（需验证适配） | 自动生成 DTO 与接口方法，经配置/模板接入 `@ohos/axios` |
| Agent 流式通信 | HTTP POST + SSE | 已确定 | 对接 `POST /api/agent/v1/threads/{threadId}/runs/stream` |
| Agent 通信协议 | AG-UI（1.0） | 已确定 | 与 `agent-service` 冻结线协议一致 |
| Agent Client SDK | `@ag-ui/client` + `@ag-ui/core` | 推荐方案（待兼容性验证） | 优先复用官方协议处理、状态更新与事件订阅能力 |
| 鸿蒙传输层适配 | 扩展 `AbstractAgent`（`HarmonyAgent`） | 推荐方案 | 基于 Network Kit `requestInStream` 提供自定义传输层 |
| SSE 解析与事件流 | `eventsource-parser` + RxJS | 推荐方案（待兼容性验证） | 解析 SSE 分帧并转换为 SDK 要求的 `Observable<BaseEvent>` |

### 2.3 UI 与渲染体系

| 技术领域 | 选型 | 决策级别 | 说明 |
| --- | --- | --- | --- |
| 固定业务页面与聊天壳层 | ArkUI | 已确定 | 承载业务页面、消息列表、输入区与工具执行状态 |
| 流式 Markdown 渲染 | FluidMarkdown | 推荐方案（待兼容性验证） | 面向 AI 对话的流式 Markdown 渲染库（含鸿蒙原生实现） |
| 生成式 UI 协议 | A2UI（v0.9） | 已确定 | 遵循 `campus_catalog.json` 受控组件目录 |
| 生成式 UI 渲染器 | AGenUI | 已确定（需验证目标 SDK 适配） | 解析 A2UI v0.9 载荷并渲染为 ArkUI 原生组件 |
| 通用与领域业务组件 | ArkUI 可复用组件 + AGenUI 自定义组件注册 | 已确定 | 固定页面与生成式 UI 共享同一套业务组件 |
| 视觉与自适应布局 | 统一 Design Tokens / 主题 + ArkUI 原生布局与断点机制 | 已确定 | 避免传统页面与 Agent 界面割裂为两套视觉系统 |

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

客户端采用 MVVM 风格，利用 ArkUI State Management V2 实现响应式数据驱动。三层职责如下：

### 3.1 View 层

负责界面渲染与用户事件捕获，不直接执行业务规则或底层网络编排：

- 传统确定性业务页面（任务大厅、任务详情、草稿箱、发布/履约、社区、私聊、通知、个人中心、实名认证）。
- Agent 对话界面与消息流容器（消息列表、输入框、停止生成与重试控件、会话列表）。
- FluidMarkdown 流式富文本消息视图。
- AGenUI 生成式界面容器（承载 `campus_catalog.json` 中的业务组件与通用原语）。
- 可复用通用组件与领域业务组件。

### 3.2 ViewModel 层

负责页面展示状态与交互协调：

- 管理页面加载、分页、错误提示与表单临时输入态。
- 维护 Agent 会话展示状态、消息列表、活跃 A2UI Surface、工具执行进度与挂起审批状态。
- 协调传统业务页面与 Agent 会话。用户从草稿或任务详情发起操作时，携带所见记录的编号及版本。查看实名、私聊或私密交付提示时，打开对应原生页面。

### 3.3 Model 与数据访问层

负责数据契约、服务客户端、认证凭据与必要本地存储：

- **Business API Client**：基于 OpenAPI 自动生成的 TypeScript Business SDK 及 `@ohos/axios` 适配层。
- **Agent Client**：`HarmonyAgent`（扩展 `@ag-ui/client` `AbstractAgent`）及 Agent Service 确定性 REST 封装。
- **认证与 Token 管理**：统一登录、内存 `accessToken`、Asset Store Kit `refreshToken` 及并发单飞刷新控制。
- **本地存储与实时通道**：ArkData Preferences、按需 RelationalStore，以及 1.0 私聊 WebSocket 与通知 SSE 客户端。

### 3.4 架构克制与跨语言边界约束

- MVVM 作为总体职责划分，不为纯展示组件机械创建 ViewModel，也不建设重型的通用 Repository 或 UseCase 框架。
- 对于 `@ag-ui/client` 已提供的消息拼接、状态补丁（`STATE_SNAPSHOT` / `STATE_DELTA`）和事件订阅能力，通过响应式桥接接入 ViewModel，不在客户端维护第二套重复的 Agent 状态机。
- 协议解析与自动生成 SDK 等平台无关代码保留为标准 `.ts` 模块，ArkTS 层（`.ets`）通过明确的类型化边界将变更投影至 State Management V2（`@ObservedV2` / `@Trace`），避免 ArkTS 静态检查与第三方 TS 库语法冲突，同时保障 ArkUI 细粒度增量刷新。

## 4. 业务 API、确定性接口与实时通道接入

### 4.1 1.0 普通业务 REST 链路（推荐方案）

```text
Java Business Service → OpenAPI (docs/openapi.yaml) → OpenAPI Generator (typescript-axios) → TypeScript Business SDK → @ohos/axios → Network Kit
```

- **单一契约源**：以 1.0 后端导出的 `docs/openapi.yaml`（OpenAPI 3.1.0，统一前缀 `/api/v1`）作为生成输入，不手写维护全量业务接口与 DTO，也不手工修改每次自动生成的 SDK 文件。
- **复用 Axios 标准能力**：通过统一 `@ohos/axios` 实例承载公共 Base URL、超时配置、`Authorization: Bearer` 与 `X-Trace-Id` 注入、`ApiResponse` 响应解包、结构化错误转换，以及 `401 AUTHENTICATION_REQUIRED` 触发的令牌刷新与安全重试。
- **Agent 确定性 REST 与 1.0 业务 REST**：`TaskDraftEditor` 表单保存与每日签到等纯确定性业务动作直接调用 1.0 业务 REST（`/api/v1/task-drafts`、`/api/v1/points/check-ins`）；Agent 会话管理、取消生成与长期记忆管理调用 `/api/agent/v1` 确定性 REST。二者共享同一 `@ohos/axios` 实例（含 Bearer 注入与并发单飞刷新）。

### 4.2 Agent Service 确定性 REST 与 1.0 实时通道

客户端与后端存在三类独立传输语义，按通道职责选用合适客户端，不强求全部通道共用同一上层封装：

| 通信类型 | 目标端点示例 | 客户端机制 |
| --- | --- | --- |
| **1.0 业务 REST** | `/api/v1/tasks/**`、`/api/v1/task-drafts/**`、`/api/v1/points/check-ins`、`/api/v1/auth/token/*` | OpenAPI 生成 SDK + `@ohos/axios`（含草稿表单保存及图片读写） |
| **Agent Service 确定性 REST** | `/api/agent/v1/threads/**`（含冷启动 `timeline` 恢复）、`POST .../runs/{runId}/cancel`、`/api/agent/v1/memories` | 复用 `@ohos/axios` 统一实例（共享 Bearer 注入与 401 刷新） |
| **Agent 流式交互（AG-UI SSE）** | `POST /api/agent/v1/threads/{threadId}/runs/stream` | `@ag-ui/client` + `HarmonyAgent`（Network Kit `requestInStream`） |
| **1.0 业务实时通道** | 私聊 WebSocket（`/api/v1/ws/chat`）、站内通知 SSE（`/api/v1/notifications/stream`） | HarmonyOS Network Kit（`webSocket` / `requestInStream`） |

`typescript-axios` 默认依赖标准 `axios` 与部分浏览器全局类型，且 1.0 契约包含 OpenAPI 3.1.0 语法、中文 Tag 及少量带图 `multipart/form-data` 端点（完成凭证、争议举证、带图发帖、实名认证材料）。生成前轻量规范化脚本、自定义模板（指向 `@ohos/axios`）及少量文件上传薄封装均在详细设计与 PoC 阶段验证落实。

## 5. AG-UI Client 鸿蒙适配方案

### 5.1 优先路线：扩展官方 `AbstractAgent`（推荐方案）

优先复用官方 `@ag-ui/client` 与 `@ag-ui/core`，通过**扩展 `AbstractAgent` 建设独立的 `HarmonyAgent` 传输适配模块**，保留官方 SDK 的协议事件处理、消息拼接、共享状态同步（RFC 6902 JSON Patch）、事件订阅与 Middleware 能力，仅替换底层 HTTP/SSE 传输层。

### 5.2 技术链路

```text
Python Agent Service (AG-UI 1.0 SSE)
    ↕ HTTP POST / text/event-stream
HarmonyOS Network Kit (requestInStream)
    ↕ ArrayBuffer 字节流
增量 UTF-8 解码 + eventsource-parser
    ↕ AG-UI BaseEvent / RxJS Observable
HarmonyAgent（扩展 AbstractAgent）
    ↕ @ag-ui/client 消息与状态处理
ViewModel (State Management V2) / ArkUI (FluidMarkdown + AGenUI)
```

### 5.3 `HarmonyAgent` 职责边界

`HarmonyAgent` 聚焦鸿蒙平台相关的传输与生命周期控制：

- 根据 AG-UI `RunAgentInput`（单次请求严格携带末尾新增用户消息、`forwardedProps.userAction` 或 `resume[]` 三者之一）构造 POST 请求并附带 `Authorization: Bearer` 与 `X-Trace-Id`。
- 通过 Network Kit `requestInStream` 接收增量字节流，使用支持多字节边界续接的增量 UTF-8 解码器避免中文字符跨分片乱码。
- 使用 `eventsource-parser` 解析完整 SSE 事件帧，反序列化为 `@ag-ui/core` 定义的 `BaseEvent` 并通过 RxJS `Observable` 向上游输出。
- 管理单次 Run 的取消、完成与异常：用户主动停止时，同步终止本地 `requestInStream` 连接并调用 `POST /api/agent/v1/threads/{threadId}/runs/{runId}/cancel` 中止服务端生成；收到 HTTP `401` 或 `RUN_ERROR`（`AUTHENTICATION_REQUIRED`）时协同统一 Token 管理器刷新令牌后再发起恢复或重试。

消息增量拼接、协议事件分发、状态快照/增量应用及其他 SDK 内置能力均交由 `@ag-ui/client` 负责。

### 5.4 不优先采用的方案

- **不优先模拟 Web Runtime 移植 `HttpAgent`**：虽然官方 `HttpAgent` 支持自定义 `fetch`，但在鸿蒙上模拟完整的 Fetch API、`Response`、`ReadableStream` 与 `AbortController` 语义代价高于直接扩展 `AbstractAgent`。
- **不默认采用的路线**：不 Fork 整个 AG-UI SDK、不从零自研完整 AG-UI Client、不重新设计私有 Agent 交互协议，也不使用 WebView 承载整个 Agent 客户端。

### 5.5 TypeScript 生态复用与依赖处理优先级

鸿蒙支持 ArkTS、TypeScript 与 JavaScript 混合开发。与平台无关的协议定义、事件解析、补丁应用和数据结构逻辑可保留为 TS/JS 实现，不要求机械改写为 ArkTS。引入第三方 npm/TS 依赖按以下优先级处理：

1. 直接复用原始库。
2. 优先选用 OpenHarmony / 鸿蒙社区已验证的移植版本（如 RxJS、常用 Node Polyfill 等已有移植经验）。
3. 使用 `ohpm convert` 等工具进行包格式适配。
4. 仅针对缺失的具体平台 API 补充最小范围 Polyfill，不建设与项目无关的完整浏览器或 Node.js 兼容层。
5. 利用 SDK 扩展接口建设独立适配层（如 `HarmonyAgent`）。
6. 必要时对极少量不兼容代码打受控 Patch。
7. 仅当上述路径存在实质性阻塞时，才考虑局部替代实现或 Fork。

引入依赖前使用 `js-e2e` 扫描兼容性风险。

### 5.6 当前选型状态

- **已确认的前提**：AG-UI 官方提供 `AbstractAgent` 扩展机制；HarmonyOS Network Kit 支持 POST 流式请求（`requestInStream`）；`eventsource-parser` 提供独立于网络层的 SSE 解析能力；鸿蒙工程支持 TS/JS 混合开发与包格式转换。
- **性质说明**：该方案是**已确定的优先实施路线**，尚不是已完成鸿蒙移植的现成 SDK；其完整依赖树与端到端运行效果须经第 9 节定义的小型 PoC 验证确认。

## 6. 对话界面、流式富文本与生成式 UI

### 6.1 三类界面渲染分工

| 内容类别 | 渲染方案 | 职责说明 |
| --- | --- | --- |
| 传统固定业务页面与聊天壳层 | ArkUI | 任务大厅/详情/履约/社区/个人中心页面，以及对话页消息列表、输入框、工具执行进度条与操作反馈 |
| Agent 流式文本消息 | FluidMarkdown | 面向 AI 对话的增量 Markdown 渲染，平滑展示 `TEXT_MESSAGE_CONTENT` 流式文本 |
| Agent 动态交互界面 | AGenUI + A2UI v0.9 | 解析 `ACTIVITY_SNAPSHOT` 中的 `a2ui_operations`，渲染受控业务组件与可组合表单。回调按职责交给本地状态管理、1.0 业务 SDK、AG-UI `userAction` / `resume` 或原生页面导航 |

AGenUI 专注 A2UI 声明式界面的解析、渲染、数据绑定与事件回调，不承担 AG-UI 会话通信；二者分别由 AGenUI 与 `HarmonyAgent` 协作完成。

### 6.2 生成式 UI 的两种共存形态（已确定）

- **受控业务组件**：在客户端预先实现并注册到 AGenUI 扩展组件目录（对齐服务端 `https://campusbridge.local/a2ui/v0_9/campus_catalog.json` 中的 7 个 CampusBridge 专属组件：`TaskCard`、`TaskList`、`TaskDraftEditor`、`ApplicantComparison`、`UserCreditBadge`、`FulfillmentTracker`、`ApprovalConfirmPanel`），由 Agent 选择展示组件并绑定数据。审批面板由服务端根据待确认操作生成。
- **声明式可组合界面。** Agent 基于 A2UI v0.9 基础原语与业务组件组合澄清表单。确认面板展示已锁定的操作、对象、关键约定、变化和影响。
- **安全边界**：所有生成式界面受限于客户端与服务端双重白名单组件目录，不采用任意 HTML、JavaScript 或动态可执行代码作为生成式 UI 方案。

### 6.3 统一组件与视觉设计体系（已确定）

传统业务页面与 Agent 生成式界面复用同一套 ArkUI 组件和视觉规范，统一维护：

- Design Tokens（色彩、主题、字体与字号、间距、圆角与层级）。
- 通用基础组件（按钮、输入框、选择器、标签、卡片、提示条）。
- 领域业务组件（任务卡片、候选人对比、分角色合作记录、履约进度等，直接注册至 AGenUI）。
- 统一的加载态、失败态、空状态与交互反馈规范，以及基于 ArkUI 原生布局与断点机制的自适应适配。

### 6.4 流式消息组织能力

对话界面须完整支撑以下交互能力（优先复用 AG-UI、A2UI、AGenUI 与 FluidMarkdown 既有机制，客户端聚焦集成与状态编排）：

- 文本消息增量流式渲染，无闪烁抖动。
- Markdown 文本块、工具执行状态块与 AGenUI 生成式 UI Surface 混合排列。
- 收到 `a2ui_operations`（`updateDataModel` / `updateComponents`）时对目标 Surface 局部刷新，保持表单焦点与滚屏位置稳定。
- 用户主动停止当前生成（同步终止本地流并通知服务端取消 Run）。
- 通过 `GET /api/agent/v1/threads/{threadId}` 获取按时间顺序排列的统一对话流 `timeline`（支持向上翻页），精确还原历史 Markdown 消息与生成式 UI 的混排位置，并同步恢复活跃引用（`activeDraftId` / `activeTaskContext`）、挂起中断（`pendingInterrupt`）与审批详情（`pendingApproval`）。
- 审批失效（`409 APPROVAL_STALE`）时停止使用旧卡，展示变化并引导重新核对。写入结果不明（`WRITE_ALREADY_ATTEMPTED`）时提供业务记录查询入口，避免直接重试。网络中断或令牌过期后按服务端中断状态恢复。

### 6.5 凭证核对与图片读写

客户端可在对话内使用受控业务组件展示凭证，也可打开任务详情页。两处复用相同的 1.0 业务 SDK 与登录态，执行相同的核对流程。

1. 根据 `taskId` 和 `proofId` 定位本轮完成说明与附件。客户端直接向 1.0 读取图片或提交带图业务请求。1.0 每次校验当前身份及资源归属。历史卡片只提供定位信息。
2. 发布者核对后，客户端将实际核对的任务编号和凭证编号随操作带回。通过 Agent 验收或退回时，审批必须绑定这组编号。图片内容不进入 AG-UI 消息、A2UI 数据模型或 Agent 会话历史。
3. 若凭证已更换，提示用户核对新一轮，原决定作废。若访问被拒绝，停止展示受限材料。

## 7. 状态边界、本地存储与统一认证

### 7.1 四类状态权威边界（已确定）

| 状态类别 | 权威来源 | 客户端职责 |
| --- | --- | --- |
| 实际业务数据与业务状态（任务、草稿箱 `task_drafts`、履约、积分、合作评价、实名、社区） | Business Service（1.0 MySQL / Redis） | 实时拉取与直调写入（含草稿保存、图片读写与 `routeHint` 原生详情查看），不在本地替代服务端做权限或状态裁决 |
| Agent 执行状态、完整对话时间线与长期记忆 | Agent Service（PostgreSQL Checkpointer / Store） | 通过 AG-UI 流与 `GET /threads/{id}` 统一 `timeline` 快照恢复展示，按需轻量缓存 |
| 生成式 UI 数据模型（A2UI Surface Data Model） | 服务端 A2UI 描述与客户端运行时实例协同 | 由 AGenUI 绑定渲染，并响应 `updateDataModel` 增量更新 |
| 页面状态、滚动位置、未提交表单输入、折叠态 | 客户端（ArkUI / ViewModel） | 本地直接处理，不频繁发起无意义的网络请求或模型推理 |

草稿表单保存直连 1.0，更新时提交用户开始此次编辑时所见的 `draftVersion`。保存成功后使用返回的新版本。发生冲突时保留本地输入，展示最新草稿与差异，供用户选择重新应用修改或另存。

任务编辑、接单、提交申请和选人保留用户所见的 `termsVersion`。用户从旧卡发起操作时，按[用户核对与操作确认](architecture.md#用户核对与操作确认)处理。冷启动恢复审批时，最新业务数据与原确认内容分别展示，不能用新值覆盖原确认参数。

### 7.2 本地存储分工

- **ArkData Preferences**：轻量应用配置、主题偏好、上次活跃会话索引等键值对数据。
- **ArkData RelationalStore（按需引入）**：仅当后续存在明确的结构化离线缓存需求（如大量会话摘要或业务列表缓存）时引入，首阶段不预建冗余本地数据库。
- **Asset Store Kit**：安全存储 `refreshToken` 等敏感认证凭据，禁止明文写入 Preferences 或普通本地文件。

### 7.3 复用 1.0 原生令牌认证与并发单飞刷新（已确定）

客户端直接对接 1.0 Business Service 已冻结的原生客户端认证端点（详见 [2.0 总体架构第 4.4 节](architecture.md#44-跨服务认证与并发控制已确定) 与 [1.0 OpenAPI 契约](../openapi.yaml)）：

- `POST /api/v1/auth/token/login`、`POST /api/v1/auth/token/refresh`、`POST /api/v1/auth/token/logout`。
- `accessToken`（15 分钟 JWT）仅驻留内存。`refreshToken` 存入 **Asset Store Kit**，每次刷新后轮换，会话从登录时算起最多有效 7 天。
- **共享单飞刷新锁（Single-Flight Refresh）**：1.0 后端对 `refreshToken` 实施**原子轮换与旧凭据重放撤销**——若同一时刻业务 API（`@ohos/axios`）与 Agent 流式/确定性请求（`HarmonyAgent` / `@ohos/axios`）同时遇到 `401 AUTHENTICATION_REQUIRED` 并各自发起刷新，第二次携带旧 `refreshToken` 的请求会被服务端判定为重放攻击并撤销整条登录会话。因此客户端必须维护全局唯一的 Token 管理器，将并发的刷新触发收敛为**单次 `POST /api/v1/auth/token/refresh` 请求**，刷新成功后将新 `accessToken` 分发给所有等待中的业务请求和 Agent 请求（含长时中断暂停超过 15 分钟后的 `RunAgentInput.resume` 恢复请求）。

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

三条核心链路职责清晰、互不耦合：

1. **普通业务与确定性 REST 链路**：`ArkUI → ViewModel → OpenAPI 生成 TS SDK / 确定性封装 → @ohos/axios → Network Kit → Java Business Service / Agent Service 确定性端点`。
2. **Agent 流式交互链路**：`ArkUI → ViewModel → @ag-ui/client → HarmonyAgent（扩展 AbstractAgent） → Network Kit (requestInStream) → Python Agent Service`。
3. **Agent 响应渲染链路**：`AG-UI Events → @ag-ui/client 消息与状态处理 → ViewModel 响应式投影 → FluidMarkdown / AGenUI（A2UI v0.9） → ArkUI`。

客户端与双后端共享 1.0 用户认证体系，但分别采用适合普通请求和流式事件的上层客户端机制，不为了形式统一而强制合并。

## 9. 待验证的第三方库兼容性问题与后续详细设计

### 9.1 进入正式实现前须验证的兼容性事项（小型 PoC）

以下事项均属于已选定实现路线上的兼容性核实项，须在投入全量页面开发前通过最小可行验证工程（PoC）给出实测结论（同步登记于 [2.0 待决与后续演进事项](open-questions.md)）：

| 验证项 | 核心验证内容 | 预期产出 |
| --- | --- | --- |
| **验证 1：`@ag-ui/client` 与 `@ag-ui/core` 鸿蒙依赖树兼容性** | 使用 `js-e2e` 与 Hvigor 编译验证 `@ag-ui/client`、`@ag-ui/core`、`rxjs`、`eventsource-parser` 及内部依赖（如 Schema 校验与 JSON Patch）在开启 `useNormalizedOHMUrl` 下的打包、运行时 Polyfill 需求（如 `TextDecoder`、`crypto.randomUUID` 等） | 明确需补充的最小 Polyfill 清单或 `ohpm convert` / Patch 范围；确认 `HarmonyAgent` 端到端流式接收、增量 UTF-8 解码、取消请求、状态补丁与消息拼接可正常运行 |
| **验证 2：OpenAPI Generator（`typescript-axios`）接入 `@ohos/axios`** | 基于当前 `docs/openapi.yaml`（OpenAPI 3.1.0）生成 TS SDK，验证自定义模板替换 `axios → @ohos/axios`、中文 Tag 规范化、TS 与 ArkTS 混编边界及 `multipart/form-data` 文件上传薄封装 | 产出可复现的 SDK 生成脚本与模板配置，验证典型 GET/POST 与 401 刷新重试链路 |
| **验证 3：FluidMarkdown 与 AGenUI 目标 SDK 兼容性与性能** | 在项目当前目标 SDK 环境下集成 `FluidMarkdown` 与 `AGenUI`，核实 A2UI v0.9 `createSurface` / `updateComponents` / `updateDataModel` / `userAction` 行为、自定义业务组件注册方式，以及多条 Markdown 与生成式 UI 混排时的流式帧率与列表滚动流畅度 | 确认两类库在目标 SDK 上可用，明确自定义组件注册约定与长列表性能优化策略 |
| **验证 4：TS/RxJS 到 ArkUI State Management V2 的响应式桥接** | 验证 `@ag-ui/client` 状态/消息变更投影到 ArkTS `@ObservedV2` / `@Trace` ViewModel 时的增量更新粒度 | 形成稳定的状态桥接模式，避免流式输出期间触发整列表重绘 |

### 9.2 后续详细设计事项

鸿蒙客户端的宏观架构与核心技术选型已收敛完毕，后续进入详细设计与工程实现阶段，不再重新开展总体选型。后续详细设计覆盖：

1. AG-UI SDK 鸿蒙移植验证结论与 `HarmonyAgent` 详细实现设计。
2. OpenAPI TypeScript SDK 生成流水线、规范化脚本及 `@ohos/axios` 适配。
3. FluidMarkdown 与 AGenUI 混合消息列表组织与增量渲染策略。
4. 客户端页面导航树（`Navigation` / `NavPathStack`）、ViewModel 划分与模块目录组织。
5. 统一认证、Token 并发单飞刷新、401 队列重试与长时中断恢复机制。
6. Agent 会话时间线恢复、1.0 业务/草稿直调状态与 A2UI 视图状态的协同细节。
7. 流式通信取消、弱网断连恢复与结构化错误处理（含 `409 APPROVAL_STALE` 与写超时核对提示）。
8. 7 个 CampusBridge 受控业务组件目录、Design Tokens、主题与响应式断点设计体系。
9. 本地缓存策略（Preferences / 按需 RelationalStore）及 Hypium / UiTest / 纯 TS 分层测试体系。
