# CampusBridge 系统架构设计

**版本：** 2.18 · **更新日期：** 2026-12-13

本文依据 [SRS](srs.md) 定义 CampusBridge 1.0 的系统技术栈、运行边界、模块依赖、数据所有权、核心协作机制及并发事务控制，作为后续实现与测试的设计基线。接口细节随代码导出至 [OpenAPI](../openapi.yaml)，完整物理表结构与增量演进由 [Flyway 迁移脚本](../../core-service/src/main/resources/db/migration/) 维护。

## 1. 架构目标与技术选择

CampusBridge 采用前后端分离的模块化单体架构。任务招募、单次履约、托管支付、平台信用、内容治理与私聊等写操作具有强事务一致性要求，集中在单一 Spring Boot 应用与单一 MySQL 数据源内通过本地事务协调。Redis 承载刷新会话、登录限流、邮箱验证码与 WebSocket 握手票据。

| 层次 | 技术选择 | 职责与理由 |
| --- | --- | --- |
| Web 客户端 | Vue 3、TypeScript、Vue Router、Pinia、Element Plus、Axios | 公共浏览、任务工作台、私聊窗口与管理端页面；内存保存访问令牌 |
| 应用服务端 | Java 17、Spring Boot 3、Spring MVC | 单体进程提供 REST API、SSE 推送与原生 WebSocket 通道 |
| 安全认证 | Spring Security、JWT、BCrypt、Cookie CSRF | 访问令牌记录签发时的角色与实名资格（15 分钟），Redis 刷新会话管理续期和撤销（7 天） |
| 会话与限流存储 | Spring Data Redis | 各模块通过 Store 接口访问刷新会话、双维限流、验证码及一次性 WS 票据。实现类直接使用 `StringRedisTemplate`，多步原子操作使用独立 Lua 脚本 |
| 持久化 | MyBatis-Plus、MySQL 9.7 LTS / InnoDB、Flyway | 单表 CRUD 与分页使用 BaseMapper 与 Lambda Wrapper；行锁、原子条件更新与多表聚合使用显式 SQL；库表结构与增量迁移由 Flyway 在服务启动时自动执行 |
| 文本检查 | `sensitive-word`（自定义词库封装） | 关闭默认内置大词库，按红线直拦、联系方式、疑似待审拆分自定义词库与白名单 |
| 文件存储 | 本地文件系统持久卷 + MySQL 元数据 | 文件模块统一校验图片、生成存储路径并处理事务回滚清理 |
| 邮件投递 | `EmailSender` 通道抽象（HTTP 邮件 API / SMTP / 本地日志） | 注册、忘密、换绑邮箱验证码投递，通过配置切换具体渠道 |
| 调度与实时通道 | Spring `@Scheduled`、SSE（通知）、WebSocket（私聊） | 定时扫描招募超时、交付提醒与超时取消、协商失效和确认超时；提交后异步写入通知并 SSE 推送；私聊 HTTP 写库 + WS 实时送达 |
| 接口描述 | Springdoc OpenAPI 从 Controller、DTO 和 `config.OpenApiConfig` 生成 | 控制器声明响应与权限语义，DTO 声明字段约束，正式配置维护认证方案和统一错误响应。运行时 JSON 与仓库 YAML 来自同一契约 |

部署规模按单应用实例、单 MySQL、单 Redis 及本地上传持久卷组织。

## 2. 系统运行边界与拓扑

```mermaid
flowchart TB
    Web[浏览器] -->|HTTPS| Gateway[Nginx]
    Gateway -->|页面与资源| Front[前端静态服务]
    Gateway -->|API · SSE · WebSocket 升级| Core["core-service<br/>Spring Boot 业务服务"]
    Core --> DB[(MySQL)]
    Core --> Cache[(Redis)]
    Core --> Disk[(上传持久卷)]
    Core -.->|事务外| Mail[邮件服务]
```

Nginx 将静态页面请求转发给前端静态服务，将 `/api/` 下的请求转发给 `core-service`。Spring Boot 通过 servlet 上下文路径 `/api/v1` 提供 HTTP、SSE 和 WebSocket 入口。Nginx 对 `/api/v1/notifications/stream` 关闭代理缓冲并延长读超时，对 `/api/v1/ws/chat` 转发协议升级头。本地上传持久卷仅挂载给后端进程，不直接对外暴露静态目录，所有图片访问经过业务权限校验后由后端输出流返回。

### 2.1 后端顶层包结构

`core-service/` 的源码根包为 `com.campusbridge`。顶层包含启动类、应用配置和 13 个模块。

| 包或入口 | 职责 |
| --- | --- |
| `CampusBridgeApplication` | 启动 Spring Boot 应用 |
| `config` | 应用级 Security、JWT、Redis、WebSocket、MVC、OpenAPI、异步执行器与 MyBatis-Plus 配置 |
| `common` | 公共响应、路径、分页、异常映射、请求追踪（`X-Trace-Id`）、Redis 调用封装、事件与 SPI 契约及文本检查，按职责分子包组织 |
| 12 个业务模块 | 直接位于 `com.campusbridge` 下，模块内按 Controller、Service、Mapper、实体和 DTO 分层 |

`PackageBoundaryTest` 校验顶层包登记、Controller 与持久化层的职责边界，以及模块间的单向依赖。

## 3. 1.0 模块职责与单向依赖

| 依赖层级 | 模块（`com.campusbridge` 下包名） | 公开业务能力 | 写入归属的数据表 |
| --- | --- | --- | --- |
| 公共基础 | `common` | 公共响应、分页、异常映射、事件与 SPI 契约、文本检查 | 无 |
| 数据基础 | `credit` | 平台信用分与信用等级、记账及互刷频控 | `user_credits`、`credit_records` |
| 数据基础 | `file` | 图片校验、关联文件读写与清理 | `files` 及本地上传卷 |
| 账号 | `account` | 邮箱注册、认证会话、公开资料、单向关注与搜人、校园实名查询与审批、后台用户检索及限时/永久封禁解禁 | `users`、`user_profiles`、`user_follows`、`campus_verifications` 及 Redis 会话、限流和验证码 |
| 通用业务 | `payment` | 托管支付、站内积分、每日签到与签到状态 | `payment_orders`、`point_accounts`、`point_check_ins`、`point_transactions` |
| 通用业务 | `chat` | 私聊、只读会话详情、拉黑与实时通道 | `conversations`、`conversation_participants`、`messages`、`user_blocks` 及 Redis 握手票据 |
| 通用业务 | `community` | 帖子（含图文编辑与话题标签）、两级楼中楼回复、点赞、收藏与作者置顶 | `posts`、`post_tags`、`post_files`、`replies`、`post_interactions` |
| 通用业务 | `notification` | 通知持久化、单条删查、已读管理与 SSE 推送 | `notifications` |
| 通用业务 | `governance` | 事前审核、事后举报、合并裁决与证据快照 | `content_review_tickets`、`reports`、`moderation_decisions` |
| 履约 | `task` | 任务草稿箱、正式任务、申请、履约、协商、超时与争议 | `task_drafts`、`tasks`、`task_applications`、`task_fulfillments`、`fulfillment_negotiations`、`fulfillment_histories`、`completion_proofs`、`completion_proof_files`、`task_disputes`、`task_dispute_files` |
| 评价 | `review` | 履约互评、分角色好评率与星级查询 | `reviews` |
| 只读查询 | `discovery` | 公开主页（含发帖与发单）、公开用户检索聚合、任务大厅与工作台、任务详情与候选人画像、首页推荐与综合内容流 | 无 |
| 只读查询 | `dashboard` | 管理汇总、趋势、状态分布与待办 | 无 |

### 3.1 模块依赖与协作方向

箭头由引用模块指向可依赖的下一层，各模块可引用任意更低层的公开契约。`PackageBoundaryTest` 扫描 Java 与 Mapper XML 的模块引用，验证依赖方向与完整有向图无环。

```mermaid
flowchart TB
    Query["discovery · dashboard"] --> Review["review"]
    Review --> Task["task"]
    Task --> Business["payment · chat · community · notification · governance"]
    Business --> Account["account"]
    Account --> Data["credit · file"]
    Data --> Common["common"]
```

`discovery` 的控制器将参数交给只读聚合服务。服务复用账号公开资料、任务投影和批量评价画像，组合后按各入口返回 View。`task` 独立负责任务草稿箱、任务写入与单次履约详情（含凭证、履约历史与争议摘要），`review` 通过任务模块的只读服务校验评价资格并提供任务/履约评价列表。治理回调和提交后通知通过 `common` 定义的 SPI 与事件跨域协作。

| 协作 | 调用方与接收方 | 边界 |
| --- | --- | --- |
| 业务能力 | 任务调用账号、支付、信用、文件与文本检查；社区调用账号、文件与文本检查；账号调用信用、文件与文本检查；私聊调用账号与文件 | 各模块通过公开接口协作，各自写入所属表 |
| 履约互评 | 评价向任务查询终态和双方身份，检查评语后调用信用记账 | 任务提供只读接口，评价与信用流水同事务写入 |
| 事前审核 | 任务、社区向治理发出送审事件；治理通过审核接口回调对应模块 | 建单随送审提交，审批随业务状态迁移提交 |
| 事后举报 | 治理向任务、社区、私聊或账号取得证据并回调处分；调用信用与文件能力 | 处分与扣分同事务，证据按举报授权读取 |
| 通知与断连 | 任务、社区、治理、评价、账号向通知模块发出业务事件；账号向通知与私聊模块发出会话撤销事件 | 业务通知提交后异步写入；会话撤销按登录会话同步移除实时连接 |
| 聚合查询 | 发现模块组装账号、任务、评价与社区视图；管理看板执行汇总统计 | 查询服务维护读取模型，业务模块维护各自的数据写入 |

全站严格遵守**两类核心协作边界**（另设会话撤销同步断连）：
1. **强一致核心写动作**（状态迁移、托管资金冻结/结算/退款、信用加减分、事前待审工单生成、事后处分执行）：通过同事务同步 Service 调用、同事务 Spring 事件（`ContentReviewRequested`）或 SPI 同步接口回调（`ContentReviewHandler`、`ReportTargetHandler`）在同一个本地事务内完成。
2. **主事务提交后旁路衍生动作**（站内通知写入与 SSE 推送、私聊 WebSocket 新消息与已读回执推送、旧文件异步删除）：通过 `@TransactionalEventListener(phase = AFTER_COMMIT)` 搭配有界 `@Async` 执行器执行。主事务回滚时事件自动作废，旁路异常不破坏已提交的业务结果。
3. **会话撤销。** Redis 会话撤销完成后，`SessionRevoked` 监听器在当前请求中从实时推送和信令路由移除关联连接。账号禁用、改密和忘密重置的撤销发生在数据库事务提交后。WebSocket 关闭时隔离单连接异常，SSE 由同一发送任务在已开始的发送结束后关闭。

[查看送审、通知与会话撤销的订阅时序](architecture-diagrams.md#事件订阅与事务边界)。

## 4. 核心业务与模块解耦设计

### 4.1 支付托管策略模式（`payment`）

- `payment` 对业务域仅暴露统一的托管接口：`freeze`（冻结）、`settle`（结算给接单者）、`refund`（退回发布者），维护 `payment_orders` 托管状态机（`FROZEN` → `SETTLED` / `REFUNDED`）。上层任务模块仅声明 `ONLINE` 报酬类型与整数元金额（`rewardAmount`），不感知具体支付渠道。
- 内部按支付渠道接口（`PaymentChannel`）采用策略模式隔离资金账务实现；1.0 唯一启用渠道为 `POINT`（基于 `point_accounts`、`point_check_ins` 与 `point_transactions` 维护可用与冻结余额非负约束及完整流水，固定换算关系为 `1 积分 = ¥1`）。后续接入独立外部钱包或第三方支付服务时，仅需新增渠道策略实现并在支付边界对接，无需修改上层 `task` 契约与业务流程。

**一笔托管支付单的去向。** 每条 `ONLINE` 正式任务至多对应一笔托管支付单。履约解除后重开招募时维持原单冻结；最终接单者在履约完成时确定收款归属。

```mermaid
flowchart TB
    Submit[ONLINE 任务正式提交] -->|渠道余额足额| Hold["冻结 FROZEN<br/>发布者可用 → 冻结"]
    Hold --- Carry["履约解除后续招<br/>维持原单冻结"]
    Hold -->|确认、自动验收或裁决完成| Paid["结算 SETTLED<br/>发布者冻结 → 接单者可用"]
    Hold -->|撤回、拒绝、取消<br/>或裁决退款| Back["退款 REFUNDED<br/>发布者冻结 → 本人可用"]
    classDef pending fill:#fff3da,stroke:#9b783b,color:#483814
    classDef settled fill:#e4f2ec,stroke:#507f68,color:#172f26
    class Hold,Carry pending
    class Paid settled
```

### 4.2 任务三层实体与双接单模式（`task`）

- **三层独立实体**：
  1. **个人草稿箱（`task_drafts`）**：承载未发布草稿，业务字段全可空，纯作者私有，与招募、审核、托管支付、申请和履约完全隔离。发布草稿时校验完整正式字段，在同一事务内生成正式任务并删除草稿。
  2. **正式任务主表（`tasks`）**：承载发布后不可变的需求定义、品类（`ERRAND` / `AGENCY` / `TUTORING`）、接单模式（`DIRECT_ACCEPT` / `APPLICATION`）、原定交付期限、招募状态与招募超时提醒时间（`open_timeout_reminded_at`）。核心必填列均为 `NOT NULL`，`REJECTED` 为终态，审核状态仅单向流转。
  3. **单次履约（`task_fulfillments`）**：作为一等受保护读资源，承载每一次确定接单后的独立执行生命周期，关联强类型履约历史（`fulfillment_histories`）、完成凭证与附件（批量查询元数据）、待确认超时提醒时间（`confirmation_timeout_reminded_at`）及内嵌争议。任何时刻同一任务至多存在一条处于活跃执行期（`IN_PROGRESS` / `PENDING_CONFIRMATION` / `DISPUTED`）的履约记录（由数据库生成列唯一约束强制保证）。
- **横向统一与双模式入口**：三类任务共用同一套状态机与表结构，仅在品类层施加少量可选字段校验策略（如跑腿代取建议填写 `deliveryLocation`）和默认 `matchingMode`。`DIRECT_ACCEPT` 锁定未过期 `OPEN` 任务后直接创建履约并进入 `IN_PROGRESS`；`APPLICATION` 在选定一条 `PENDING` 申请后同事务创建履约并进入 `IN_PROGRESS`。
- **交付期限**由发布者指定。直接发布与发布草稿共用时间校验，招募截止和交付截止均必填。交付截止须晚于招募截止，发单和协商延期的上限均为任务正式提交时刻加 30 天。新履约复制任务的原定交付期限，延期和退回补交只更新本次履约的有效期限。每次提交凭证保存当轮期限快照。退回时按 SRS FR-FULFIL-04 取原有效期限与退回后 24 小时中较晚者。
- **协商记录（`fulfillment_negotiations`）** 归属单次履约，记录申请类型、发起人、申请原因、申请时间、处理状态、处理人和处理时间。延期申请另存原期限和提议期限。对方拒绝申请时可附拒绝理由。申请类型区分延期和解除，状态区分待答复、同意、拒绝、撤回和失效。履约历史仅引用申请编号和事件，原因与处理详情从协商记录读取。协商通知凭履约编号定位协作、凭申请编号定位该条协商。协商沿用该次履约的读取权限，公开任务只展示发布时的约定。
- **履约状态**分为执行中（`IN_PROGRESS`）、待确认（`PENDING_CONFIRMATION`）、争议中（`DISPUTED`）和三个终态。正常验收与裁决结算归入已完成（`COMPLETED`），协商解除与裁决无责解除归入已解除（`WITHDRAWN`），交付超时与裁决违约退款归入已终止（`TERMINATED`）。履约历史记录结束原因，违约责任以裁决记录为准。历史记录保留原操作事实和已记账结果。
- **内嵌争议（`task_disputes`）**绑定单次履约，每次履约至多一条，记录发起人的用户编号与参与角色。进入争议后清空待确认提醒时间，暂停自动取消、自动验收和结算。裁决前双方可提交文字或截图举证，任务模块不读取私聊库。每条争议仅允许一次终局裁决。无责解除与双方同意解除共用履约解除逻辑。

**两种接单方式如何汇入同一次履约流程。** 抢单和选人都须在任务锁内复核招募状态与截止时间。只有确定接单者才创建履约，申请与履约分别留档。

[查看抢单与选人的流程图](architecture-diagrams.md#抢单与选人)。

### 4.3 内容检查与内容治理双通道解耦（`common.contentcheck` + `governance`）

- **轻量内容检查工具**：`common.contentcheck` 位于公共基础层，不持数据库表、不依赖业务实体。对外接收纯文本列表与检查模式（三档检测或即时拦截），内部封装 `sensitive-word`（关闭内置大词库，按绝对红线词、联系方式词与手机号、疑似待审词拆分自定义词库实例与白名单），全站所有公开文本区域（任务、帖子、回复、用户昵称与简介、评价评语）统一强制拦截绝对红线词与联系方式，输出 `PASS` / `REVIEW` / `REJECT` 及命中原因。业务模块自主决定送检字段与状态推进。
- **事前人工审核工单**：业务模块提交命中 `REVIEW` 保存为 `PENDING_REVIEW` 时，同事务发布 `ContentReviewRequested` 事件，由 `governance` 同步写入 `content_review_tickets`（固化标题正文文本快照、图片 `file_id` 列表与命中词原因）。`governance` 通过 `ContentReviewHandler` SPI 接口按目标类型路由回调 `community` 或 `task` 完成审批公开（`approve`）或拒绝退单（`reject`，如 `task` 同步调用 `payment` 退款）；任务审核文本包括私密路线提示，由管理端工单提供给审核员。发布者撤回或举报处置取消待审任务时，同事务关闭工单。
- **事后全站举报与合并结案**：全站举报统一写入 `reports`。管理员按目标处置时，将指向同一目标的多条 `PENDING` 举报合并关联至同一条 `moderation_decisions`，杜绝重复处罚。`governance` 通过 `ReportTargetHandler` SPI 接口委托各业务模块（`community`、`task`、`chat`、`account`）完成：
  1. 举报前合法性校验、默认责任人确定及即时不可变证据快照提取（其中 `chat` 在举报私聊消息时一并截取目标消息前后 3～5 条同会话消息打包固化，不开全局查私聊库权限）；
  2. 裁决处罚时同事务执行对应处分（帖子/回复设为 `HIDDEN`、招募中或待审任务转为 `CANCELLED` 并退款、私聊消息留档）；处分说明留存于 `moderation_decisions`。
  - 治理服务调用 `account` 执行账号封禁：选择 `SEVERE` 且勾选封禁时支持透传可选封禁天数（留空为永久封禁）与原因，禁止封禁管理员账号；管理端亦可直接经 `account` 检索用户并执行手动限时/永久封禁与解禁。
  - 履约进行中或待确认时，举报处置仅影响信用与账号，履约状态与资金结算由任务模块管理。
- **隐私分级上下文查看**：工单列表零跨表直接读取 `governance` 自身快照；需要查看更多业务上下文时，公开或半公开对象（帖子、回复、任务、用户）由管理员经各业务模块受权详情接口查看（对 `ADMIN` 放行非公开状态），私聊消息仅依赖建单时固化的结构化上下文快照与图片授权读取入口。

**事前审核与事后举报。** 两种入口采用不同的证据和决定。任务执行中的交付纠纷走任务域的履约争议流程。

```mermaid
flowchart TB
    Edit[发帖、编辑帖子或提交任务] -->|文本命中待审| Ticket[待审工单与送审快照]
    Ticket -->|管理员审批| Callback[回调帖子或任务]
    Callback --> Pub[公开或拒绝发布]
    Report[用户举报] -->|目标模块提取证据| Snapshot[举报与证据快照]
    Snapshot -->|同一目标的待处理举报| Decision[治理裁决]
    Decision --> Dismiss[驳回结案]
    Decision --> Act[处分目标并统一扣分]
```

[查看治理 SPI 的接口与实现关系](architecture-diagrams.md#治理-spi-与业务模块)。

### 4.4 信用与评价解耦（`credit` + `review`）

- `credit` 为纯单向记账底座，不反向读取任务、帖子或评价表。任务和治理模块将裁决结论或处分等级映射到固定信用事件，管理接口不接受分值参数。信用模块根据事件、记账用户、关联对方与来源对象记账，按 `[0, 100]` 夹逼分数并计算五档位（`EXCELLENT` / `GREAT` / `GOOD` / `FAIR` / `POOR`）。履约完成加分按无序用户对限制每日一次，好评加分按被评价人与评价人的方向分别限制每日一次。
- `review` 在提交互评前仅通过 `task` 的只读查询接口校验当前用户为已完成履约（`COMPLETED`）的参与方及对方身份，对评语执行即时文本检查，写入 `reviews` 后同步调用 `credit` 执行评分奖惩，并通过提交后事件通知对方。公开主页评价列表（含评价者昵称与头像、被评价角色、评分、评语、时间与任务标题概要）与分角色好评率由 `review` 聚合查询提供，不写回用户主表。

### 4.5 共享私聊与双实时通道（`chat` + `notification`）

- **私聊三表模型**：`conversations` 按 `user_a_id < user_b_id` 唯一标识一对用户的共享会话；`messages` 保存唯一真实消息，按 `(conversation_id, id)` 严格定序，支持游标分页与前后上下文截取；`conversation_participants` 固定维护双方各自的 `last_read_message_id` 已读水位线，标已读与未读统计均只查该水位线。
- **HTTP 写库 + WebSocket 实时推送**：所有消息发送（含图片上传）、标记已读与历史分页统一走 HTTP REST 接口，直接复用 Spring Security 鉴权、拉黑拦截、本地文件事务清理与公共错误契约。登录用户先调用认证 HTTP 接口换取短效一次性 Redis WS Ticket 建连；主事务提交后，异步向接收方在线 `WebSocketSession` 集合推送新消息与已读回执，同时支持不落库的在线状态判断与正在输入（typing）瞬态信令转发。断线重连后通过 HTTP 游标增量补拉对齐。
- **站内通知与 SSE**：业务提交后发布 `NotificationRequested`，由 `notification` 异步独立事务写入 `notifications`，入库及已读变更随后推送至该用户关联登录会话的 `SseEmitter`（配单连接有界队列与 20 秒心跳）。登录会话退出、改密踢出、忘密重置或账号禁用时发布 `SessionRevoked`，`notification` 与 `chat` 在当前请求流程内同步关闭对应会话的 SSE 与 WebSocket 连接。

[查看实时通道建连、消息送达与断线补拉时序](architecture-diagrams.md#实时通道与私聊重连)。

通知写入复用业务动作持有的任务标题和操作人编号，回复与置顶事件同时记录目标回复编号。通知列表按接收人分页，通过一对一关联查询按当前可见性投影用户、关注关系、任务、原帖和回复摘要。系统自动操作及治理裁决不展示操作人。未读数按通知类型聚合，再按分类汇总。全部已读在同一事务中按编号顺序锁定接收人的未读通知，只更新这批记录并核对影响行数。发起请求的页面获得本批编号，提交后向各会话推送更新条数。回复定位与讨论列表采用相同的可见性规则和创建时间、编号顺序。

### 4.6 列表、详情与公开主页查询边界（`task` + `community` + `discovery` + `review`）

- **列表防 N+1 与详情精瘦原则**：
  - 列表视图与状态接口直接附带前端渲染必需且单次查表即可得到的轻量字段：`PostView` / `ReplyView` / `ConversationView` 附可空头像 URL；`UserBlockView` 附 `blockedNickname` 与可空 `blockedAvatarUrl`；`ReplyView` 附 `parentAuthorName` 与 `likedByCurrentUser`；`MyReport` 附单行 `targetSummary`（不塞完整证据快照）；`PointAccountView` 附 `checkedInToday`；`TaskFulfillmentView` 附该次履约对应的 `requesterName` 与 `providerName`（不从父任务借用当前接单者姓名，避免换人后错配历史记录）。
  - 单条详情接口保持边界精瘦，不为了单页便利塞胖无关嵌套：`FulfillmentDetailView.task` 保持基础 `PublicTaskSummary`（任务报酬、地点与完成标准由前端按 `taskId` 组合读取）；`PostDetailView` 不内嵌回复列表，仅返回帖子本体、附件、点赞收藏态与 `pinnedReply`。
- 任务概览按当前履约关联唯一待答复申请，先按本人责任归组，再排序、计数和分页。答复与交付并存时同一任务只计一次。选人按招募截止、交付按当前交付或补交期限、验收按提醒后可自动确认时间排序。已到失效时点的协商申请即使尚未扫描也不计为待办。
- 任务大厅与统一内容流在数据库查询层限定任务条件为 `status = 'OPEN' AND deadline > NOW()`，已接单、已结束或过期任务不进入可接大厅。个人任务工作台支持按参与角色（发布者 / 接单者）筛选，个人履约列表支持按角色与履约状态（如 `DISPUTED`）筛选。
- 用户公开主页查询返回该用户的关注数、粉丝数、当前用户关注态与互关标记、公开发布的帖子（`PUBLISHED`、`CLOSED`）、公开发布的任务记录（`OPEN`、`IN_PROGRESS`、`COMPLETED`）与收到的评价列表，并提供关注与粉丝分页列表；公开视图与公开用户搜索均省略登录邮箱、实名材料、任务交付提示及履约凭证；本人发帖列表覆盖除 `DELETED` 外的全部状态。
- 任务详情接口只返回任务本体、发布者与当前接单者公开信息、评价画像及按当前权限投影的 `routeHint`；单次履约列表与履约详情由独立受保护接口按履约参与关系授权，与父任务当前状态解耦；互评由评价模块接口按任务与可选履约编号提供。
- 社区回复采用**两级楼中楼分页**：公开主列表按一级回复（`root_reply_id IS NULL` 且 `status = 'PUBLISHED'`）升序分页，每条附带子回复总数及前 2～3 条已发布子回复预览，另提供按 `root_reply_id` 分页展开剩余楼中楼的接口；一级回复被删除或隐藏后，公开端整楼折叠不展示。管理留档端保留独立只读入口查阅已删除帖子的回复。

## 5. 关键数据关系

[查看核心数据总 ER 图](architecture-diagrams.md#核心数据总-er-图)，按业务关系查阅账号、任务与单次履约、社区与治理、私聊及文件的关联。

关键数据库约束与物理不变量：

| 对象 | 核心约束与设计目的 |
| --- | --- |
| `users`、`user_profiles` & `user_follows` | `users.email` 全局唯一且严格私有；`password_hash` 存 BCrypt；`enabled`、`disabled_until`（可空，非空表示限时封禁到期时间）与 `disabled_reason` 记录账号启用与封禁信息；`user_profiles` 维护昵称、简介、日常活动校区、院系、头像与标签，不存手机号或公开联系方式；`user_follows` 以 `(follower_id, followee_id)` 联合主键防重并约束 `follower_id <> followee_id`，归属 `account` 模块，支持 `chat` 拉黑时单向调用同步双向解除关注 |
| `campus_verifications` | 生成列 `verified_student_number_hash` 与 `verified_user_id` 分别建唯一索引，确保已认证学号全局唯一且每人仅一次有效认证 |
| `point_accounts` & `payment_orders` | 积分账户 `balance >= 0`、`frozen_balance >= 0` 检查约束（1.0 按 `1 积分 = ¥1` 承载站内支付渠道）；支付单 `(biz_type, biz_id)` 唯一索引确保每条 `ONLINE` 任务至多一笔托管单 |
| `posts`、`post_tags`、`replies` & `post_interactions` | `posts` 维护 `pinned_reply_id`（每帖至多置顶一条已发布一级回复）与可见回复计数；`post_tags` 独立存储每帖 0～5 个去重话题标签并参与三档文本检查与筛选；`replies` 通过 `root_reply_id`（一级回复为 `NULL`）与 `parent_reply_id` 表达两级楼中楼并维护 `like_count`；`post_interactions` 的 `target_type` 覆盖 `POST`（`LIKE` / `MARK`）与 `REPLY`（仅 `LIKE`） |
| `point_check_ins` | `(user_id, check_in_date)` 联合主键保证同一北京时间自然日仅签到一次 |
| `user_credits` & `credit_records` | `score` 限制 `0～100`；流水含 `counterparty_id` 与 `(user_id, counterparty_id, event_type, created_at)` 索引支撑同对用户每日正向加分频控 |
| `task_drafts` & `tasks` | `task_drafts` 独立保存个人可空草稿；`tasks` 仅存已提交的不可变正式任务（核心必填列均为 `NOT NULL`），记录 `open_timeout_reminded_at` 支撑招募超时调度 |
| `task_applications` | `(task_id, applicant_id)` 唯一索引约束每人每任务一条申请。任务结束招募时用任务行锁串行化状态迁移与申请取消 |
| `task_fulfillments` & `fulfillment_histories` | 生成列 `active_task_id` 仅在活跃状态取 `task_id` 并建唯一索引，保证一条任务至多有一条在途履约；`confirmation_timeout_reminded_at` 记录待确认超时提醒；`fulfillment_histories` 记录履约流转、协商与争议举证事件 |
| `fulfillment_negotiations` | 仅待答复记录的生成列取履约编号，其余为 `NULL`。唯一索引约束同一履约至多一条待答复申请 |
| `task_disputes` | `fulfillment_id` 唯一索引确保单次履约至多一条争议单 |
| `reviews` | `(fulfillment_id, reviewer_id)` 唯一索引确保单次履约每人至多互评一次；`rating` 限制 `1～5` |
| `conversations` & `conversation_participants` | `user_a_id < user_b_id` 检查约束与联合唯一索引杜绝并发双向建聊；参与者表主键 `(conversation_id, user_id)` |
| `content_review_tickets` & `reports` | 待审工单保存不可变文本快照与图片 JSON 引用；举报可多条共享同一 `moderation_decision_id` 实现合并结案 |

## 6. 事务边界、锁顺序与并发控制

### 6.1 核心业务动作一致性范围

| 业务动作 | 同一本地事务内的强一致写入 | 事务提交后异步动作 |
| --- | --- | --- |
| 邮箱注册 | 用户、公开资料、0 余额积分账户、70 分信用档案 | 欢迎站内通知 |
| 实名审核通过 | 条件更新认证记录为 `VERIFIED`（学号唯一约束）、赠送 100 初始积分与流水、信用 `+5` | 审核结果通知 |
| 每日签到 | 插入当日签到主键、积分可用余额 `+5` 与流水 | 无 |
| 发布任务或发布草稿 | 文本检查通过；写正式任务（发布草稿同时删除该草稿）；命中 `REVIEW` 同步建待审工单；`ONLINE` 按当前支付渠道冻结托管资金并建支付单 | 若直接进入 `OPEN` 发通知 |
| 事前审核通过/拒绝 | 锁定工单并条件更新；回调任务/帖子公开（转 `OPEN` / `PUBLISHED`），或置 `REJECTED`（任务退回原托管资金） | 审核结论通知（直接关联对应 `POST` / `TASK`） |
| 帖子编辑（含改图） | 锁定帖子并重新三档检查；更新标题、正文、`post_tags` 与 `post_files`（命中 `REVIEW` 同事务建工单） | 异步清理不再被业务表或治理快照引用的旧图 |
| 回复删除、隐藏与作者置顶 | 校验归属或一级回复约束；删除/隐藏一级回复时同事务清空关联 `pinned_reply_id` 并扣减该楼公开可见回复数 | 回复被置顶时发送站内通知 |
| 账号封禁与解禁 | 校验非管理员目标；更新 `users.enabled`、`disabled_until` 与 `disabled_reason` | 封禁后撤销全部刷新会话并同步断连 SSE/WS；异步发送封禁/解禁通知 |
| 关注与拉黑联动 | 关注校验非本人且目标启用并幂等写入 `user_follows`；拉黑时由 `chat` 单向调用 `account` 同事务双向解除双方 `user_follows` | 首次关注提交后异步发送新增关注通知（关联关注者主页） |
| 招募结束 | 在任务行锁下迁移至 `CANCELLED`，批量取消 `PENDING` 申请并设置处理时间（待审撤回或下架同步关闭待审工单） | 按状态迁移发送通知 |
| 抢单或申请选人 | 锁定任务校验未到期 `OPEN`、更新申请状态、新建 `IN_PROGRESS` 履约、更新任务当前履约指向、写履约历史 | 接单/选人通知 |
| 提交完成凭证 | 锁定任务与履约，校验接单者与执行状态，写入凭证、当轮期限快照和文件元数据，履约转为 `PENDING_CONFIRMATION`，清空待确认提醒时间并写履约历史 | 待确认通知（失败清理新文件） |
| 退回补交 | 锁定任务、当前履约和待验凭证，核对发布者与凭证编号。按该履约已退回的凭证统计次数，达到两次则拒绝。否则记录退回原因和时间，更新补交期限和提醒标记，转回执行中并写履约历史 | 退回通知 |
| 确认或超时完成 | 锁定任务与履约、更新双终态 `COMPLETED`、托管资金结算给接单者、信用加分（含每日防刷检查）、写履约历史 | 完成与到账通知 |
| 发起、撤回或答复协商 | 依次锁定任务、当前履约和申请，复核参与人、执行状态、申请编号和有效期。先关闭已到期申请，再接受新申请。按待答复状态条件更新并核对影响行数。发起与同意延期时校验提议时间和上限，生效时重算提醒和取消时间。同意解除时执行统一的履约解除逻辑 | 申请与处理结果通知对方 |
| 协商解除或裁决无责解除 | 与答复或裁决同事务，将本次履约置为 `WITHDRAWN`，清除当前履约指向，保留历史。锁内按生效时间判断，早于招募截止则恢复 `OPEN` 并维持原单冻结，否则转为 `CANCELLED`，线上任务原路退款。双方信用不变 | 在协商结果或裁决通知中说明续招或取消及托管结果 |
| 交付超时取消 | 锁内复核本轮交付超时条件。履约转为 `TERMINATED`，记录交付超时原因和履约历史，关闭未决协商，清除任务当前履约指向。任务转为 `CANCELLED`，支付模块将线上托管单从 `FROZEN` 转为 `REFUNDED` 并原路退回托管资金，双方信用不变 | 通知双方取消原因与报酬处理结果，关联本次履约 |
| 争议发起、补证与裁决 | 校验发起人的履约参与关系，建唯一争议单、清空待确认提醒时间、履约置 `DISPUTED` 并写履约历史。补证写 `DISPUTE_EVIDENCE_ADDED` 履约历史。裁决按 SRS 第 6.3 节处理履约、任务、托管和信用，记录裁决与履约历史 | 发起时通知对方，裁决时通知双方，均关联争议单 |
| 举报合并结案 | 锁定目标待处理举报并批量关联同一决定、调用目标模块处分（隐藏内容/下架退款/禁账号）、统一扣减一次信用分 | 举报结果通知 |
| 发送私聊消息 | 按 `conversations` 锁行校验非拉黑，写消息及文件元数据，更新会话最新消息与发送者已读位置 | WebSocket 推送新消息和读完此前来信的回执。事务回滚时清理本次新图片 |

### 6.2 完成确认时序

提交凭证、发起争议、裁决、协商答复与超时取消采用相同的加锁顺序。履约离开执行中时，同事务关闭仍待答复的申请并记录失效原因。旧申请不能作用于补交或换人后的履约。发布者确认与调度器超时确认复用同一完成逻辑。任务、履约、协商、资金、信用和历史的关联变更在同一事务内提交，通知在提交后独立入库。

```mermaid
sequenceDiagram
    participant Task as 任务与履约
    participant Pay as 托管支付
    participant Credit as 平台信用
    participant Notice as 站内通知
    Task->>Task: 锁任务与履约，核验确认条件
    Task->>Task: 待确认 → 任务与履约均完成
    opt ONLINE 报酬
        Task->>Pay: 锁托管单与双方支付账户
        Pay->>Pay: 扣发布者冻结额，给接单者入账
    end
    Task->>Credit: 锁双方信用档案
    Credit->>Credit: 按每日履约频控加分并记账
    Task->>Task: 追加历史、发布通知事件并提交
    Task--)Notice: 提交后异步处理
    Notice->>Notice: 独立事务入库，随后 SSE 推送
```

### 6.3 锁顺序与防死锁规则

跨表或同表多行加锁一律遵循固定顺序：
1. **任务域**依次锁定任务（`tasks`）、当前履约（`task_fulfillments`）、协商申请（`fulfillment_negotiations`）、完成凭证（`completion_proofs`）、争议（`task_disputes`）和托管单（`payment_orders`）。每个操作只锁定涉及的记录，超时处理遵循相同顺序。
2. **多用户账户锁顺序**：当积分账户（`point_accounts`）或信用账户（`user_credits`）需在同一事务内锁定双方（如结算或完成加分）时，严格按 `user_id` **升序**依次加 `FOR UPDATE` 行锁；
3. **私聊会话**：按 `user_a_id < user_b_id` 唯一键复用并锁定同一 `conversations` 行，串行处理会话创建、拉黑和消息发送。会话列表从 `conversation_participants` 查询，首次建立实际会话时添加双方参与记录。标已读更新当前用户的参与记录。
4. **并发状态迁移与金额更新**：状态切换必须带预期旧状态条件更新并检查影响行数；所有外部邮件发送（`EmailSender`）与文件异步清理均在数据库事务和锁持有期之外执行。

## 7. 超时调度与恢复

Spring `@Scheduled` 仅作为触发器调用 `task` 超时服务，不直接操作数据表。候选查询与处理分离，单条超时在独立短事务内重新锁定行并复核状态与时间戳：
- **招募超时（`OPEN`）**：达到 `deadline` 且 `open_timeout_reminded_at` 为空时，写入提醒时间并发送提醒通知；`open_timeout_reminded_at` 满 24 小时且仍为 `OPEN` 时，条件迁移为 `CANCELLED`、批量关闭待处理申请并调用 `payment` 原路退回托管资金。抢单与申请选人入口在锁内同步校验当前时间未超过 `deadline`，超时直接拒绝。
- **交付提醒与取消**只扫描当前执行中的履约。按本轮有效期限计算临期、逾期、取消前提醒和自动取消时间，具体间隔见 SRS FR-FULFIL-03、FR-FULFIL-04。锁内复核履约编号、执行状态、轮次与期限。延期生效或退回补交后，旧扫描结果失效。
  - 提醒按轮次、期限和种类分别标记。接单或延期时已进入临期窗口则同事务标记并随操作提示。服务恢复后只处理当前时段的提醒，条件更新成功后才发布通知事件。
  - 到达取消时点，直接执行交付超时取消事务。仅当履约仍在执行且本轮未提交时才允许取消。任务和履约均按预期状态更新，核对影响行数。重复扫描或并发提交、发起争议、协商生效后，条件不符即跳过，避免重复退款或误取消。
- **协商申请**在发起满 24 小时时失效。延期申请若提议时间更早，取该时间。扫描、待办查询与答复入口使用同一失效时点。到期后按待答复状态条件更新并关联履约历史，失效不改变履约、托管或信用。
- **待确认超时（`PENDING_CONFIRMATION`）**从最近提交凭证时间（`submitted_at`）起满 24 小时且 `confirmation_timeout_reminded_at` 为空时，发送一次提醒并写入提醒时间。提醒满 24 小时仍待确认时，复用人工确认逻辑完成结算与信用加分。退回补交或进入争议时清空提醒时间，重新提交后按新提交时间起算。
- **限时封禁到期恢复**：除登录、续期与用户查询路径在检测到 `enabled = 0 AND disabled_until <= NOW()` 时即时自动恢复外，定时任务定期扫描已到期的限时封禁账号并批量刷回 `enabled = 1`、清空 `disabled_until` 与 `disabled_reason`，保证管理后台列表状态及时准确。

## 8. 安全会话、实时通道与外部服务边界

### 8.1 访问令牌、刷新会话、限流与验证码

- **密码登录与访问身份**。账号服务负责登录限流、会话建立和令牌签发。登录与续期前若发现目标账号处于限时封禁且已过 `disabled_until`，先自动恢复启用状态并清空封禁到期时间与原因。邮箱、密码经 `AuthenticationManager` 交给 `DaoAuthenticationProvider` 校验账号启用状态和 BCrypt 密码。登录与续期均签入用户编号 `sub`、会话编号 `sid`、角色 `role`、校园实名资格 `verified` 和到期时间 `exp`。普通 HTTP 请求通过 Spring Security 验签后直接从 JWT 建立请求身份。
- **请求授权**。过滤器链按方法和路径开放匿名入口，其余业务请求要求登录。管理控制器通过类上的 `@PreAuthorize` 校验管理员角色，要求调用者已实名的业务入口通过方法注解校验 `verified`。资源归属、参与关系和业务状态由业务服务判定。
- **刷新与撤销**。刷新凭据经 `HttpOnly; SameSite=Strict` Cookie 传输，默认启用 `Secure`。登录、续期与退出校验 Cookie CSRF 凭据。续期校验刷新凭据和账号状态，按最新身份准备好新访问令牌，再用 Lua 原子轮换 Redis 中的刷新凭据，成功后返回两项凭据。轮换保留会话初始的 7 天期限。旧凭据重放时撤销整条会话并发布 `SessionRevoked`。账号禁用时撤销其全部刷新会话，已签发的 JWT 在普通 HTTP 接口按原到期时间失效。
- **登录双限流**：来源 IP 60 秒固定窗口限流（120 次）在 MVC 拦截器层执行；账号维度在 10 分钟内累计 5 次失败触发 60 秒冷却。失败计数与冷却设置由 Redis 脚本原子完成，冷却剩余时间直接读取键的 TTL。
- **验证码与发信抽象**：注册、忘记密码、换绑邮箱三类验证码按用途前缀隔离存放在 Redis（10 分钟过期、单次消费、60 秒冷却、单邮箱与单 IP 每日上限）。`EmailSender` 抽象屏蔽底层渠道差异：生产默认对接 HTTP 邮件 API（`RestClient`），配置支持切换 SMTP，自动化测试与本地调试使用日志输出实现。

[查看登录、续期和会话撤销范围](architecture-diagrams.md#登录会话与凭据轮换)。

### 8.2 WebSocket、SSE 与本地文件生命周期

- **WebSocket（私聊实时通道）**：客户端凭有效访问令牌向 `POST /api/v1/chat/ws-ticket` 申请短效一次性票据（存 Redis，单次消费即删），携带票据建立 `/api/v1/ws/chat` 连接。单实例内存维护 `userId -> Set<SessionWrapper>`（记录 `sid`、连接与会话到期时间），支持多标签页与 `SessionRevoked` 按 `sid` 同步精准断连。建连时核验刷新会话一次。20 秒心跳按内存中的到期时间关闭连接。主事务提交后推送新消息与已读回执。在线状态查询内存表，typing 瞬态信令经服务端鉴权转发。
- **SSE（站内通知实时通道）**：客户端建立 `/api/v1/notifications/stream` 连接，登记 `userId` 与 `sid`，建连时核验刷新会话一次，以会话剩余时间设置 `SseEmitter` 超时。单连接使用有界异步发送队列，20 秒心跳仅发送注释。`NotificationRequested` 提交后异步入库并同步推向在线接收人；收到 `SessionRevoked` 时在当前请求流程内同步关闭对应连接。
- **本地文件事务协调**：文件服务按业务用途与日期生成服务端相对路径并校验真实图像内容。单张失败或外层数据库事务回滚时，通过 Spring 事务同步回调立即删除本次新增的磁盘文件。头像替换或帖子改图解除旧文件引用后，在事务提交后由有界异步执行器核对是否仍被业务表或治理快照（`content_review_tickets` / `reports`）引用，无引用时删除旧元数据与磁盘内容；每日定时任务扫描清理超过 24 小时无业务引用的孤立元数据及磁盘残留文件。

[查看文件写入、回滚与清理流程](architecture-diagrams.md#本地文件与业务事务)。
