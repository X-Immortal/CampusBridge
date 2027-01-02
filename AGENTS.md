# CampusBridge 开发约定

## 文档入口

日常 1.0 开发以 `docs/core/` 为入口。完整导航见 [docs/README.md](docs/README.md)。

- `docs/core/srs.md`：指导开发与验收的业务范围、角色权限、状态规则和验收条件。
- `docs/core/web-product-design.md`：用户目标、信息组织、核心交互与跨页面一致性。
- `docs/core/architecture.md`：系统技术选择、模块职责、数据归属、核心一致性设计与 ADR。
- `docs/core/api-guide.md`：公共响应与错误契约、认证调用顺序、文件与动态载荷约定、版本防冲突及实时通道协议。
- `docs/core/development.md`：配置、启动、数据库和验证操作。
- `docs/core/open-questions.md`：尚未由产品或部署者裁决的规则。
- `core-service/src/main/resources/db/migration/`：Flyway 数据库迁移脚本（以 `V1__init_schema.sql` 起步，后续结构与数据变更按增量版本追加）。
- `core-service/src/main/java/com/campusbridge/`：业务服务源码。Controller、DTO 与 `docs/openapi.yaml` 定义实际接口。通过 `OpenApiExportTest` 重新导出，勿手工改生成文件；更新 `docs/openapi.yaml` 后，同步执行 `(cd frontend && pnpm run gen:api && pnpm run check:api)` 与 `(cd agent-service && uv sync --locked && uv run --locked python scripts/generate_business_client.py)` 并将生成结果一并提交。
- `docs/reviews/`：实现差距、问题、修复证据和验证结果；按当前任务读取对应评审，业务待决项引用 `docs/core/open-questions.md`。
- `docs/coursework/`：2.0 设计、M1～M4 阶段交付、协作记录及答辩材料。仅在任务明确涉及这些内容时读取，不作为 1.0 开发规格。
- `docs/archive/`：只供追溯的原课程材料，不作为当前实现依据。

## 实施约束

1. 沿用 Vue 3、Spring Boot、MyBatis-Plus、MySQL 的现有架构；业务规则以 CampusBridge 的 SRS 和已确认决策为准。
2. 遵循全局工程约定及适用的 `gense-workflow`、`backend-engineering`、`naming-discipline` 技能。按阶段维护文档：SRS 写业务规则和验收；架构写方案、职责和核心机制；接口和运行说明写调用与操作；实现差距和测试事实写评审。代码用于核实基础和发现差距，不能把缺陷反写成规格。
3. 保持现有接口路径和字段。业务取舍或公共契约发生实质变化时，同步前端、后端和规格；尚未明确的产品规则先记录问题。
4. 状态变更、积分、历史和站内通知保持同一业务动作的一致性。并发写入使用条件更新、行锁与数据库约束，并检查影响行数。
5. 使用 WSL 工具链和 WSL Git；Java 编译目标为 17。在本仓库完成并验证独立逻辑单元后，可在确认当前分支（含 `main` 与工作分支）与远端同步且无未合并上游冲突后直接提交并推送（覆盖全局规范中多人协作仓库常规推送前的确认要求）。重写已推送历史（强推、变基共享分支）前须先确认。
6. 私密配置与凭据通过环境变量或已忽略的本地配置提供。测试数据使用明确的非真实账号。
7. Flyway 统一管理 `core-service/src/main/resources/db/migration/V*__*.sql`，由 `core-service` 启动时自动执行。已发布的迁移脚本保持不变，结构变更及必要的数据迁移追加新版本；`deploy/mysql/reseed_demo_data.sql` 和测试夹具与最新结构同步，演示脚本仅用于本地开发、测试环境空库初始化和显式触发的演示库重灌。
8. 按改动风险执行验证，优先定向测试；权限、事务和并发变更要覆盖拒绝路径与数据库行为。MockMvc 加 mock 服务的测试不能替代真实数据库验收。

从仓库根目录运行 `bash core-service/test-mysql.sh` 验证后端。启动、配置和其他验证命令见 `docs/core/development.md`。报告实际修改、验证结果与未解决问题，不把历史测试结果当作当前结果。

## 后端工程规范

- Controller 和跨模块调用方依赖 Service 接口，实现类放在 `service.impl`。表的读写由所属模块负责，跨模块聚合查询按架构约定处理。
- 单字段、静态可确定的约束在请求 DTO 或 Controller 参数上声明，并验证 OpenAPI 导出的限制。跨字段、资源归属、持久化数据和业务状态校验由 Service 负责。
- 普通独立查询和单条 SQL 聚合使用默认 `READ_COMMITTED`。多次查询共同表达同一业务状态，或分页总数与列表必须严格一致时，在最外层 Service 方法开启 `REPEATABLE_READ` 只读事务。写操作与实时资格校验沿用既有隔离级别和显式锁顺序。详见[事务边界](docs/core/architecture.md#6-事务边界锁顺序与并发控制)。

## Git 提交约定

- 新提交使用统一格式：类型(范围): 中文说明。例如：refactor(core-service): 拆分实体与 DTO。
- 类型按改动目的选择：feat（功能）、fix（缺陷）、refactor（重构）、docs（文档）、test（测试）、build（构建与依赖）、ci（流水线）、chore（其他维护）。
- 范围填写业务模块或工程区域，如 auth、task、core-service、frontend、config；使用稳定名称，不以阶段编号代替范围。
- 标题写明具体动作与对象，默认单行。只有需要解释原因或兼容影响时才补充正文，不附加固定摘要或测试模板。
- 一个提交围绕一个完整目的组织；同一行为变更所需的代码、测试和契约说明一并提交。
- 提交前仍检查近期完整提交信息；新提交的格式以本节为准。历史提交保持原样，修改已发布提交或重写分支历史须有当次明确授权。
