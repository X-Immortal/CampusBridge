# 1.0 后端业务分包与分层验证

日期：2026-12-04。基线：`900c36b`。范围为 `com.campusbridge.core` 的业务分包、相关职责归位、测试与 Mapper 资源迁移。

## 已完成调整

- 按 account、community、task、credit、review、chat、notification、report、moderation、discovery、dashboard、file 划分业务模块；模块内部组织 controller、service、mapper、entity、dto 与 enums。公共响应、错误结构和共享载荷保留在 common。
- 管理审核入口拆为账号认证、任务和举报三个 Controller，分别归所属模块。HTTP 路径、方法、请求字段、响应结构和 operationId 保持原样；OpenAPI 的管理接口标签随 Controller 更新。
- 拉黑规则、收藏帖子查询、首页聚合查询和管理任务查询移入服务层，Controller 通过服务调用业务与数据访问能力。
- 举报触发的任务争议状态、历史和通知由 TaskModerationService 维护。ReportService 负责举报与裁决记录，并在同一事务中调用任务服务；不再直接更新 tasks。
- 单模块测试随业务包归档，跨模块集成测试保留在 core.integration。Mapper XML 的目录、namespace、结果类型、扫描配置与新包名一致。
- CorePackageBoundaryTest 检查业务包归属、模块内分层、Controller 不引用 Mapper 或 service.impl，以及持久化和数据类型不依赖上层。AgentBoundaryTest 继续约束 1.0 与 2.0 边界。

## 验证结果

使用 WSL 工具链与 JDK 17 执行：

| 验证 | 结果 |
| --- | --- |
| 包边界、拉黑、举报和首页定向测试 | 14 项通过 |
| `bash backend/test-mysql.sh` | 468 项中 467 项通过，OpenAPI 导出项按配置跳过；Checkstyle 与 JAR 打包通过 |
| `OpenApiExportTest`，开启 `exportOpenApi` | 单独执行通过；语义比对仅管理接口标签变化 |
| 举报与任务一致性 MySQL 测试 | 参与者举报写入争议状态、历史和通知；非参与者举报不改变任务状态；通知失败共同回滚举报、任务状态和历史 |
| 拉黑服务单测 | 拒绝拉黑自己与不存在的用户；验证记录归属；唯一约束冲突返回已拉黑结果 |

临时 MySQL 由测试脚本创建并清理。未执行浏览器端到端测试。

## 尚存的模块依赖

分包后的数据写入归属已集中，但下列既有依赖仍需区分于完整的模块隔离：

| 位置 | 当前依赖 | 后续可收敛的边界 |
| --- | --- | --- |
| 任务申请、发布与通知 | 直接读取账户、认证、资料或积分 Mapper | 账户资格与积分查询服务 |
| 账户资料、私聊和举报 | 直接读取其他模块 Mapper | 账户、积分及举报目标查询能力 |
| 首页推荐与内容聚合 | 组合社区、任务及互动数据 | 各业务模块的只读查询契约 |
| 任务详情与评价 | 任务详情读取评价；评价读取任务并调用任务通知 | 查询组合与评价通知职责 |
| 内容检查服务 | 接收社区和任务的请求 DTO | 内容检查专用输入，减少对调用方 DTO 的依赖 |
| 积分奖励 | CreditService 接收 Task 实体并判断任务奖励类型 | 由任务模块确定奖励，积分模块接收结算参数 |
| 全局异常处理 | 为保留认证接口错误码，识别账户认证请求 DTO | 声明式校验错误分类 |

这些是实现层依赖，业务范围与规则仍以核心规格为准。
