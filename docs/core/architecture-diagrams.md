# CampusBridge 1.0 架构图册

**版本：** 2.10 · **更新日期：** 2026-12-13

## 核心数据总 ER 图

从任务沿三条线读：未发布草稿独立存放在草稿箱；正式任务发布后不可变，托管支付单随正式任务保留；交付凭证、协商记录、履约历史、争议和互评随**当次履约**留存。履约解除并恢复招募后，同一任务可以有下一次履约，同一时刻至多有一次正在执行、待确认或处于争议中的履约。

绿色为任务域，蓝色为社区域，黄色为治理域，其余实体属于通用底座。连线表示业务关系。签到和流水按用户归入账户；送审、举报等按目标类型和编号关联，图中以帖子为例。字段、索引和外键见[Flyway 迁移脚本](../../core-service/src/main/resources/db/migration/)。

```mermaid
---
config:
  er:
    nodeSpacing: 36
    rankSpacing: 70
    minEntityHeight: 32
    entityPadding: 8
---
erDiagram
    direction LR
    users["账号"]
    user_profiles["公开资料"]
    user_follows["关注关系"]
    campus_verifications["实名申请"]
    point_accounts["积分账户"]
    point_check_ins["签到"]
    point_transactions["积分流水"]
    payment_orders["托管单"]
    user_credits["信用档案"]
    credit_records["信用流水"]
    task_drafts["任务草稿"]
    tasks["正式任务"]
    task_applications["接单申请"]
    task_fulfillments["单次履约"]
    fulfillment_histories["履约历史"]
    fulfillment_negotiations["履约协商"]
    completion_proofs["完成凭证"]
    task_disputes["履约争议"]
    reviews["履约互评"]
    completion_proof_files["凭证配图"]
    task_dispute_files["争议举证图"]
    posts["帖子"]
    post_tags["话题标签"]
    replies["回复"]
    post_interactions["互动记录"]
    post_files["帖子配图"]
    content_review_tickets["待审工单"]
    reports["举报记录"]
    moderation_decisions["治理裁决"]
    files["文件"]
    messages["私聊消息"]
    conversations["双人会话"]
    conversation_participants["会话参与者"]
    user_blocks["拉黑记录"]
    notifications["站内通知"]

    users ||--|| user_profiles : 拥有
    users ||--o{ user_follows : 关注
    users ||--o{ campus_verifications : 提交
    users ||--|| point_accounts : 拥有
    point_accounts ||--o{ point_check_ins : 记录
    point_accounts ||--o{ point_transactions : 记账
    payment_orders o|--o{ point_transactions : 关联
    users ||--|| user_credits : 拥有
    user_credits ||--o{ credit_records : 记账

    users ||--o{ task_drafts : 暂存
    users ||--o{ tasks : 发布
    tasks ||--o| payment_orders : 托管支付
    tasks ||--o{ task_applications : 招募
    tasks ||--o{ task_fulfillments : 历次接单
    task_fulfillments ||--o{ fulfillment_negotiations : 协商
    task_fulfillments ||--o{ fulfillment_histories : 履约事件
    task_fulfillments ||--o{ completion_proofs : 提交
    task_fulfillments ||--o| task_disputes : 发起
    task_fulfillments ||--o{ reviews : 评价
    completion_proofs ||--o{ completion_proof_files : 附带
    task_disputes ||--o{ task_dispute_files : 附带

    users ||--o{ posts : 发布
    posts ||--o{ post_tags : 标记
    posts ||--o{ replies : 收到
    replies o|--o{ replies : 两级楼中楼
    posts o|--o{ post_interactions : 帖子互动
    replies o|--o{ post_interactions : 回复点赞
    posts ||--o{ post_files : ""
    posts o|--o{ content_review_tickets : ""
    posts o|--o{ reports : ""
    moderation_decisions o|--o{ reports : 合并结案

    users ||--o{ files : 上传
    files ||--o{ post_files : 引用
    files ||--o{ completion_proof_files : 引用
    files ||--o{ task_dispute_files : 引用
    files o|--o{ messages : 图片消息
    conversations ||--o{ messages : 收录
    conversations ||--|{ conversation_participants : 双方已读位置
    users ||--o{ conversation_participants : 参与
    users ||--o{ user_blocks : 发起
    users ||--o{ notifications : 接收

    classDef task fill:#e5f2ed,stroke:#54836d,color:#173f30
    classDef governance fill:#fbefd8,stroke:#99762d,color:#493713
    classDef community fill:#e5eff9,stroke:#577c9d,color:#203d56
    class task_drafts,tasks,task_applications,task_fulfillments,fulfillment_negotiations,completion_proofs,completion_proof_files,task_disputes,task_dispute_files,fulfillment_histories task
    class content_review_tickets,reports,moderation_decisions governance
    class posts,post_tags,replies,post_files,post_interactions community
```

## 抢单与选人

```mermaid
flowchart TB
    Direct[先到先得] --> Claim[已实名用户抢单]
    Apply[申请挑人] --> Pending[已实名用户提交申请]
    Pending --> Select[发布者选定待处理申请]
    Claim --> Lock{锁定任务并复核}
    Select --> Lock
    Lock -->|已到期或已被接单| Deny[拒绝本次抢单或选人]
    Lock -->|未到期且仍在招募| Create["创建履约，任务进入执行<br/>选人时同步更新入选及其余待处理申请"]
```

## 治理 SPI 与业务模块

治理模块按目标类型选择处理器。任务和社区同时实现两类接口；私聊和账号实现举报目标接口。拒绝 `ONLINE` 任务时，由任务模块调用支付退款；举报私聊消息时，由私聊模块提取授权范围内的证据快照。

```mermaid
flowchart TB
    Gov["治理模块"]
    Review["事前审核接口<br/>ContentReviewHandler"]
    Report["举报目标接口<br/>ReportTargetHandler"]
    ReviewImpl["任务 · 社区"]
    ReportImpl["任务 · 社区 · 私聊 · 账号"]

    Gov -->|调用：批准或拒绝发布| Review
    Gov -->|调用：取证与执行处分| Report
    Review -.-|实现方| ReviewImpl
    Report -.-|实现方| ReportImpl

    classDef contract fill:#e5eff9,stroke:#577c9d,color:#203d56
    classDef implementation fill:#e5f2ed,stroke:#54836d,color:#173f30
    class Review,Report contract
    class ReviewImpl,ReportImpl implementation
```

## 事件订阅与事务边界

前两段以 `ONLINE` 任务送审和审核拒绝为例，分别发生在提交任务和管理员审批两个请求中。最后一段展示退出登录时的独立事件。

```mermaid
sequenceDiagram
    participant T as 任务
    participant G as 治理
    participant P as 支付
    participant N as 通知
    participant A as 账号
    participant C as 私聊
    Note over T,G: 送审事务
    T->>T: 保存为待审任务
    T->>G: ContentReviewRequested<br/>同步建单
    G->>G: 写入工单与送审快照
    Note over T,G: 待审状态与工单一同提交或回滚
    Note over T,P: 审批事务
    G->>T: 经审核接口拒绝发布
    T->>P: 退回原托管单的冻结资金
    Note over T,P: 工单结论、任务状态与退款一起提交
    G--)N: NotificationRequested<br/>提交后异步处理
    N->>N: 独立事务写通知<br/>入库后经 SSE 推送
    Note over N,C: 退出当前登录会话
    A->>A: 撤销该 sid 的刷新会话
    Note over N,C: 通知与私聊分别同步订阅 SessionRevoked
    A->>N: 移除并关闭该 sid 的 SSE
    A->>C: 移除并关闭该 sid 的 WebSocket
    Note over N,C: 退出请求返回前，旧连接失去收发资格
```

## 登录会话与凭据轮换

访问令牌有效期为 15 分钟，客户端只在内存中保存，刷新凭据通过 HttpOnly Cookie 传输。每次续期使用同一登录会话标识 `sid`，7 天绝对期限从登录时起算。登录和续期读取当前账号状态与实名资格。普通 HTTP 请求直接使用访问令牌中的用户编号、角色和实名资格。

```mermaid
sequenceDiagram
    participant B as 浏览器
    participant A as 后端
    participant R as Redis
    participant D as MySQL
    B->>A: 邮箱和密码登录
    A->>D: 读取账号凭据、状态和签发所需身份
    A->>R: 建立刷新会话
    A-->>B: 返回访问令牌与有效时长，设置刷新 Cookie
    B->>A: 使用访问令牌调用普通接口
    A->>A: 验签并校验有效期，按角色、实名资格及业务规则授权
    B->>A: 携刷新 Cookie 续期
    A->>R: 校验当前刷新凭据
    alt 当前凭据有效且账号启用
        A->>D: 读取账号状态、角色和实名资格
        A->>A: 签发新访问令牌
        A->>R: 再次校验并原子轮换刷新凭据
        R-->>A: 轮换成功
        A-->>B: 返回新访问令牌与有效时长，设置新刷新 Cookie
    else 检测到已用凭据重放
        R-->>A: 整条会话已撤销
        A->>A: 发布 SessionRevoked
        A-->>B: 拒绝续期，要求重新登录
    end
```

| 撤销原因 | 受影响的登录会话 |
| --- | --- |
| 主动退出或旧刷新凭据重放 | 当前或被重放凭据所属的会话 |
| 已登录修改密码 | 该账号除当前会话外的其他会话 |
| 忘记密码重置、账号封禁（举报重罚或后台封禁） | 该账号全部旧会话 |

## 实时通道与私聊重连

通知通过 SSE 推送。私聊通过 HTTP 写入和查询，通过 WebSocket 送达在线事件。两个通道在建连时读取一次刷新会话的到期时间。SSE 以剩余时长设置超时，20 秒心跳仅发送注释。WebSocket 的 20 秒心跳按连接内存中的到期时间关闭连接。撤销时的断连时机见[事件订阅与事务边界](#事件订阅与事务边界)。

```mermaid
sequenceDiagram
    participant S as 发送方
    participant C as 私聊
    participant R as 接收方
    participant N as 通知
    R->>C: 以访问令牌申请一次性 WS 票据
    R->>C: 凭票据建立 WebSocket，核验会话并缓存到期时间
    R->>N: 建立 SSE，按会话剩余时长设置超时
    N-->>R: SSE 推送新通知或已读变更
    S->>C: HTTP 发送消息
    C->>C: 校验双方关系，写消息并推进发送方已读位置
    opt 接收方在线
        C-->>R: WebSocket 推送新消息
    end
    opt 发送方还有未读的对方消息
        C-->>R: WebSocket 推送发送方已读回执
    end
    Note over C,R: 私聊断线后
    R->>C: 申请新票据，重新连接
    R->>C: HTTP 按消息游标补拉
    C-->>R: 返回游标之后的已存消息
    R->>C: HTTP 标记已读，更新本人的已读位置
    C-->>S: 提交后向在线发送方推送已读回执
```

## 本地文件与业务事务

以替换头像为例（帖子改图移除旧图遵循同一原则，但仅当旧图不再被待审工单或举报快照引用时才清理）。业务引用决定读取权限，也决定旧文件可以在何时清理。

```mermaid
flowchart TB
    New[校验并写入新图片] --> Ref[事务内写文件元数据并替换头像引用]
    Ref -->|回滚| Undo[保留旧头像引用，删除本次新文件]
    Ref -->|提交成功| Use[新头像生效]
    Use -->|旧引用已解除| Clean[异步清理旧文件元数据与磁盘内容]
    Scan[每日扫描] --> Orphan[清理超过 24 小时的无引用孤立文件]
    Request[请求业务图片] --> Auth{当前身份能否访问所属对象}
    Auth -->|允许| Read[后端读取并输出图片]
    Auth -->|拒绝| Deny[拒绝读取]
```
