# CampusBridge

CampusBridge 是校园互助应用，提供校园实名、互助任务、社区交流、私聊、站内通知和平台治理。任务可直接接单或从申请人中选定一人，双方围绕同一任务交付、验收和互评。报酬可选无偿、线下协商或线上积分托管。

2.0 的 Python 助手服务（`agent-service/`）通过 1.0 业务接口，协助用户起草需求、比较任务和办理履约。

## 技术栈与模块组成

- **1.0 业务服务（`core-service/`，`com.campusbridge`）**：Java 17、Spring Boot 3.5、MyBatis-Plus、MySQL 9.7 LTS 和 Redis。验证码邮件支持 HTTP、SMTP 和本地日志，图片使用本地持久卷存储。
- **2.0 Agent 服务（`agent-service/`）** 使用 Python 3.13、FastAPI、LangChain 和 LangGraph。AG-UI 1.0 通过 SSE 传输对话与 A2UI v0.9.1 界面。PostgreSQL 保存会话，Mem0 OSS 与 pgvector 管理长期记忆。
- **Web 前端（`frontend/`）**：Vue 3、Vite、Vue Router。
- **鸿蒙客户端（`app/`）**：使用 ArkTS 和 ArkUI，默认打开“发现”。普通校园用户可直接使用 1.0 业务。助手接入情况见[接口适配评审](docs/reviews/harmonyos-agent-2027-01-01.md)。

## 仓库结构

| 目录 | 说明 |
| --- | --- |
| `core-service/` | Spring Boot 1.0 业务服务，源码根包为 `com.campusbridge`，按业务模块组织 |
| `agent-service/` | Python 2.0 Agent 服务、领域技能及单元/集成/行为评测 |
| `frontend/` | Vue 3 + Vite Web 客户端 |
| `app/` | HarmonyOS 原生客户端与接口代码生成工具 |
| `deploy/` | 演示数据脚本及 Docker Compose（`dev` / `test` / `prod` / `database`）配置 |
| `docs/` | 1.0 核心文档、2.0 助手与双端接入文档、工程评审、课程材料和历史归档 |
| `evidence/` | 课程阶段联调与答辩留存证据 |
| `scripts/` | 演示数据灌入、答辩材料生成与辅助脚本 |

## 文档导航

1.0 开发从核心文档开始，完整目录见 [docs/README.md](docs/README.md)。

| 核心文档 | 用途 |
| --- | --- |
| [需求规格](docs/core/srs.md) | 业务范围、角色权限、状态规则与验收条件 |
| [Web 产品设计](docs/core/web-product-design.md) | 用户目标、信息组织、核心交互与跨页面一致性 |
| [系统架构](docs/core/architecture.md) | 技术选择、模块职责、数据归属与一致性设计 |
| [接口使用说明](docs/core/api-guide.md) | 公共响应、调用顺序与文件提交方案 |
| [开发与运行](docs/core/development.md) | 配置、启动、数据库迁移与验证命令 |
| [待决事项](docs/core/open-questions.md) | 尚需确定的业务规则与部署选择 |

[OpenAPI](docs/openapi.yaml) 与 [Flyway 迁移脚本](core-service/src/main/resources/db/migration/) 保留在现有生成和维护位置。代码与规格的差距见[工程评审](docs/reviews/README.md)，工程执行约定见 [AGENTS.md](AGENTS.md)。

2.0 业务场景与系统分工见 [2.0 需求规格](docs/agent/srs.md)和 [2.0 总体架构](docs/agent/architecture.md)。服务内部设计见[助手服务架构](docs/agent/service/architecture.md)。Web 端见[助手产品设计](docs/agent/web/product-design.md)和[助手接入架构](docs/agent/web/architecture.md)。鸿蒙端页面与交互见[鸿蒙客户端产品设计](docs/agent/harmonyos/product-design.md)，实现方案见[鸿蒙客户端架构与技术选型](docs/agent/harmonyos/architecture.md)。

M1～M4 阶段交付、协作记录与答辩材料见[课程材料](docs/coursework/README.md)。原 P0～P4 材料见[历史归档](docs/archive/README.md)。

## Docker 环境

- **dev**：Compose 启动 MySQL，前后端在本机运行，支持调试和热更新。
- **test**：Compose 构建并启动前端、后端、MySQL 与入口 Nginx，验证完整容器环境。

复制 `deploy/dev/.env.example` 或 `deploy/test/.env.example` 为同目录的 `.env`，并填写所需凭据。分别从仓库根目录启动：

```bash
(cd deploy/dev && docker compose up -d --wait)
(cd deploy/test && docker compose up -d --build --wait)
```

`test` 默认访问 `http://localhost:8080`；`dev` 的前后端启动方式见下文。两套环境使用独立数据库卷，首次空库启动 `core-service` 时由 Flyway 自动建表并自动导入演示数据。`admin`、`chenyue` 等演示账号的密码为 `password`。完整登录邮箱、角色场景和数据重建步骤见[账号与数据](docs/core/development.md#账号与数据)。

## 本地启动

### 1.0 Web 与后端

准备 JDK 17、Maven 3.9+、Node.js 24 LTS 和 MySQL 9.7 LTS。首次使用 Node.js 24 时执行 `corepack enable pnpm`，pnpm 版本由 `frontend/package.json` 指定。使用 `dev` Compose 启动数据库，或按[运行说明](docs/core/development.md)自行初始化数据库；配置数据库连接、JWT 密钥及所需外部服务。

以下命令均从仓库根目录执行，分别放在两个终端：

```bash
(cd core-service && mvn spring-boot:run)
```

```bash
(cd frontend && pnpm install --frozen-lockfile && pnpm run dev)
```

前端默认 `http://localhost:5173`，后端默认 `http://localhost:8080`；开发代理将 `/api` 转发到后端。

### 2.0 助手服务

按[助手服务开发与运行](docs/agent/service/development.md)配置 PostgreSQL、共享登录密钥和模型。服务默认监听 `127.0.0.1:8000`。会话、追加输入、提问与审批、Canvas 等调用示例见[助手接口指南](docs/agent/api-guide.md)。

### 鸿蒙客户端

用 DevEco Studio 打开 [app/](app/)，按[鸿蒙客户端开发与运行](docs/agent/harmonyos/development.md)生成业务 SDK、安装依赖并连接模拟器。单独启动 1.0 服务即可使用发现、任务、消息和个人中心。

## 验证入口

```bash
bash core-service/test-mysql.sh
bash agent-service/test-postgres.sh
(cd frontend && pnpm test && pnpm run lint && pnpm run build)
(cd app && npm ci --prefix tools && ohpm install && npm test --prefix tools && hvigorw assembleHap --no-daemon)
```

- MySQL 并发与持久化测试需要专用测试库，命令及数据清理范围见[运行说明](docs/core/development.md#构建测试和契约导出)。修改接口后重新执行 OpenAPI 导出；测试执行记录与未覆盖范围见评审。
