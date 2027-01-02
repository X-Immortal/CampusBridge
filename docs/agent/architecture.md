# CampusBridge 2.0 总体架构设计

**版本：** 1.42 · **更新日期：** 2027-01-01

Agent Service 管理会话、内嵌界面与 Canvas、账号设置和长期记忆。校园助手采用单主 Agent。模型根据用户目标决定如何查证、比较、表达和行动。Agent Harness 通过通用推理循环提供**消息与上下文、生成式 UI、工具执行**三类能力。1.0 业务服务管理校园互助记录并裁决业务请求。

业务与授权规则见[需求规格](srs.md)，请求与事件见[助手接口指南](api-guide.md)。各模块的技术方案见[助手服务架构](service/architecture.md)、[Web 助手接入架构](web/architecture.md)和[鸿蒙客户端架构](harmonyos/architecture.md)。

## 1. 系统整体架构与模块职责

### 1.1 双后端服务拓扑

业务服务（`core-service/`）和助手服务（`agent-service/`）独立构建、存储和部署，通过 HTTP API 协作。

```mermaid
flowchart TB
    subgraph Clients["客户端"]
        HM["HarmonyOS 客户端<br/>ArkTS · ArkUI · MVVM · State V2<br/>@ag-ui/client · FluidMarkdown · AGenUI"]
        Web["Web 客户端<br/>Vue 3 · TypeScript · Pinia<br/>@ag-ui/client · markstream-vue · Lit"]
    end

    Gateway["Nginx 网关"]

    subgraph Biz["Business Service（1.0，core-service/）"]
        Spring["Java 17 · Spring Boot 3 · Spring Security · MyBatis-Plus<br/>确定性业务 · 认证授权 · 事务一致性 · SSE/WS"]
        MySQL[("MySQL<br/>1.0 业务数据")]
        Redis[("Redis<br/>刷新会话 · 限流 · 验证码 · WS票据")]
        Uploads[("本地上传持久卷")]
        Spring --> MySQL
        Spring --> Redis
        Spring --> Uploads
    end

    subgraph Agent["Agent Service（2.0，agent-service/）"]
        FastAPI["Python · FastAPI · AG-UI 1.0 端点"]
        Harness["Agent Harness<br/>LangChain · LangGraph · Middleware<br/>Tools · Skills"]
        Surfaces["Surface Service"]
        Memory["Memory Service · Mem0 OSS"]
        SDK["OpenAPI 生成的 Python Business Client"]
        PG[("PostgreSQL + pgvector<br/>Checkpointer · 会话与设置 · Surface · Mem0")]
        FastAPI --> Harness
        FastAPI -->|会话详情与 Canvas API| Surfaces
        Harness -->|界面工具| Surfaces
        FastAPI -->|清空账号记忆| Memory
        Harness -->|记忆中间件、工具与运行钩子| Memory
        Memory --> PG
        Surfaces --> PG
        Harness --> PG
        Harness --> SDK
    end

    LLM["模型供应商<br/>主模型（图文推理与摘要）· 记忆提取 · 向量化"]

    HM -->|业务 API / 图片读写 / SSE / WS| Gateway
    HM -->|会话管理 / Canvas API / AG-UI 流式交互| Gateway
    Web -->|页面 / 业务 API / WS / SSE / 助手 REST 与 AG-UI| Gateway
    Gateway -->|/api/v1/*（含 /api/v1/ws/chat）| Spring
    Gateway -->|/api/agent/v1/*| FastAPI
    SDK -->|受控 HTTP REST + 用户 Bearer 透传| Spring
    Harness -->|推理与摘要| LLM
    Memory -->|提取与向量化| LLM
```

### 1.2 模块职责与数据归属

| 组件 | 职责 | 管理的数据 |
| --- | --- | --- |
| Business Service（1.0） | 提供业务 API，按账号、角色、资源归属及当前状态处理请求，在写事务内核对版本与目标记录 | MySQL 中的业务记录、Redis 中的会话与实时通道数据、受控文件 |
| Agent Service（2.0） | 提供助手对话与协同编辑，向模型提供上下文、领域知识和工具，按用户设置检查授权 | PostgreSQL 中的会话与检查点、Surface、账号设置和长期记忆 |
| 客户端 | Web 用户端与鸿蒙端通过 1.0 办理业务和读写业务附件，通过 2.0 进行助手对话与协作编辑。管理后台由 Web 承载 | 页面导航、阅读位置、本地输入和渲染状态 |

### 1.3 部署范围

首阶段采用云端单实例 Agent Service 和单 PostgreSQL（`pgvector`）。两套后端通过 HTTP API 协作。1.0 业务页面在助手离线时仍可独立使用。

## 2. 跨端协作

Web 与鸿蒙使用同一份[组件目录](../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)和相同的消息、中断与工具回执格式。用户在任一端重新打开会话时，客户端从助手服务读取已保存的时间线、内嵌快照、待答项和 Canvas。登录凭据、阅读位置与未提交的输入由各端管理。

| 分工 | Agent Service | 鸿蒙客户端 | Web 用户端 |
| --- | --- | --- | --- |
| AG-UI 事件传输 | [`ag-ui-protocol`](https://pypi.org/project/ag-ui-protocol/) 提供消息、事件类型与编码，[`ag-ui-langgraph`](https://pypi.org/project/ag-ui-langgraph/) 将图执行转换为事件流 | `@ag-ui/client` 与 `@ag-ui/core` 处理协议，`HarmonyAgent` 适配鸿蒙网络 | `@ag-ui/client` 与 `@ag-ui/core` 处理浏览器端 HTTP 事件流及消息 |
| A2UI 声明与渲染 | 官方 [`a2ui-agent-sdk`](https://pypi.org/project/a2ui-agent-sdk/) 负责组件目录、协议解析、校验与 Surface 操作 | AGenUI（`@agenui/agenui`）负责原生渲染、双向绑定与局部更新 | `@a2ui/web_core` 管理 Surface 与绑定，`@a2ui/lit` 渲染 Web Components |
| 对话与应用控件 | 输出流式文字、问题和工具审批请求 | FluidMarkdown 渲染文字，ArkUI 承载会话、提问卡片和可信确认面板 | `markstream-vue` 渲染文字，Vue 承载会话、提问卡片和可信确认面板 |

组件目录提供可独立组合的布局、文字、输入和操作控件。优先复用 A2UI SDK 的基础组件，按两端实际支持的控件扩展。目录描述单个组件的属性、绑定和交互能力，各端负责渲染与交互。

助手服务将 A2UI 消息装入 AG-UI 事件并标明展示位置。客户端按 [A2UI v0.9.1](https://a2ui.org/specification/v0.9.1-a2ui/) 的数据绑定与回传约定传递交互和编辑数据。

### 2.1 登录与身份透传

- **客户端登录**。Web 通过 1.0 登录，使用 HttpOnly Cookie 与 CSRF 凭据刷新会话。鸿蒙端调用 `/api/v1/auth/token/{login,refresh,logout}`。两端复用 Redis 刷新会话、原子轮换与重放撤销。鸿蒙端将刷新令牌存入 Asset Store Kit。两端的访问令牌仅驻留内存，并发续期共用一次刷新。
- **身份透传**。Agent Service 用共享的 `JWT_SECRET` 本地校验 HS256 JWT，从 `sub` 解析账号 UUID，将 `user_id`、`session_id`、`role`、`verified` 与 Bearer 令牌注入运行时。会话与账号设置使用 PostgreSQL 的 `uuid` 列记录归属，长期记忆按同一 UUID 的标准字符串隔离。调用 1.0 时透传原令牌。令牌仅供当前请求及其发起的执行任务使用，排除在检查点、记忆和日志之外。

### 2.2 从用户委托到业务结果

用户消息进入会话后，模型结合上下文决定下一步。一次执行可以直接答复，也可以多次调用工具，依据返回结果调整判断。业务任务在 1.0 中持续存在，用户可以从任意会话继续处理，也可以在同一会话里比较多项任务。

用户从任务详情问“我六点下课，来得及吗？”时，任务引用说明用户指的是哪条记录。模型可以结合约定和个人待办判断时间冲突，选择用一句话说明原因或列出时间对比。用户接着说“那看看别的”，模型可以沿用空闲时间查找其他任务。

用户从业务页带入的引用标明对象及适用的所见版本。助手通过 1.0 业务接口读取当前记录，按操作类型与当前会话的确认方式逐次检查工具调用是否需要确认。同步问题用于补齐信息，操作确认只授权面板展示的那次调用。1.0 在业务事务内核对权限、状态和版本。

客户端按工具调用标识分别展示用户决定和业务回执。审批通过后，写入仍可能失败或结果不明。服务异常退出时，已经保存的决定与结果继续保留，缺少结果的写入按[结果不明](api-guide.md#3-读取事件)处理。

### 2.3 会话执行与窗口控制

同一会话一次只运行一项工作，不同会话独立执行。服务端按登录会话和窗口标识区分发起方。执行中只有发起窗口可以追加或停止，其他窗口可读已保存的进度。新消息和运行中追加的输入共用持久化队列。助手给出最终回答并处理完工具调用和追加输入时，追加和停止同时截止。执行失败时，两项操作也随即截止。服务端完成内部收尾后释放会话。事件流断开后服务端继续执行，客户端返回时按[会话详情](api-guide.md#1-登录与会话)恢复可用操作。

等待同步答复或审批时，同一账号的任一窗口都可按中断标识逐项答复或停止全部等待。直接发送消息会跳过待答问题、拒绝所有待确认操作并继续本轮。恢复执行的窗口取得控制权。停止后保留已收到的输入和已开始工具的实际结果，点击继续时根据已有记录重新推理。具体请求见[执行控制](api-guide.md#22-执行控制)。

### 2.4 界面与编辑数据

内嵌界面和 Canvas 以会话内唯一的 Surface 标识保存。助手正文引用固定的内嵌快照，用户提交的选择和填写内容形成新的消息。Canvas 支持持续修改，用户在空闲时编辑，助手执行和等待答复期间各端只读。客户端在发送或继续前完成保存，随输入携带打开的 Canvas 及所见修订号。

保存 Canvas 只更新协作内容。用户委托存入个人草稿箱时，助手通过 1.0 业务工具写入草稿。两者各自管理版本，冲突时保留用户输入并读取最新内容。界面更新与恢复见[助手接口指南](api-guide.md#5-界面与编辑数据)。

## 3. 系统架构决策（ADR）

| 编号 | 决策 | 依据 |
| --- | --- | --- |
| **ADR-01** | 1.0 Java 模块化单体与 Python Agent Service 独立部署 | 业务事务与模型运行各自独立，助手故障时传统页面仍可用 |
| **ADR-06** | 两端共用 AG-UI 和 A2UI，分别选择界面与 Markdown 渲染器 | 流式事件、组件渲染和富文本各自独立，表单答复与文字共用消息语义 |
| **ADR-08** | 2.0 统一保存内嵌界面和 Canvas，个人草稿箱归 1.0 | 用户和模型可以在不同时间修改同一份内容，保存与恢复独立于推理和中断 |
| **ADR-09** | 两端复用 1.0 访问令牌，Agent Service 本地验签并透传，客户端单飞刷新 | 两种入口共用账号权限，避免并发轮换刷新令牌 |
| **ADR-12** | 同一会话串行推理，同步答复恢复原调用，点击继续发起新推理 | 追加要求可沿用当前执行，停止后由模型根据实际进度重新判断 |

服务内部选型见[助手服务架构决策](service/architecture.md#5-服务架构决策adr)，鸿蒙平台选型见[鸿蒙架构决策](harmonyos/architecture.md#10-客户端架构决策adr)。
