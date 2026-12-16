# CampusBridge

CampusBridge 是校园互助应用，提供校园实名、互助任务、社区交流、私聊、站内通知和平台治理。任务可直接接单或从申请人中选定一人，双方围绕同一任务交付、验收和互评。报酬可选无偿、线下协商或线上积分托管。

2.0 设计采用独立的 Python 助手服务（`agent-service/`），通过 1.0 业务接口为鸿蒙客户端提供辅助建单与履约能力。

## 技术栈与模块组成

- **1.0 业务服务（`core-service/`，`com.campusbridge`）**：Java 17、Spring Boot 3.5、MyBatis-Plus、MySQL 9.7 LTS 和 Redis。验证码邮件支持 HTTP、SMTP 和本地日志，图片使用本地持久卷存储。
- **Web 前端（`frontend/`）**：Vue 3、Vite、Vue Router。
- **鸿蒙客户端（`app/`）**：HarmonyOS（Target SDK 6.0.2 / API 22）ArkTS 应用，包含助手对话页、任务列表与详情页及平板断点适配。
- **共享契约（`contract/`）**：TypeScript 定义的 SSE `StreamEvent` 信封、声明式 UI Schema 与白名单校验，以及本地 Mock SSE 服务。
- **评测与验证（`evals/`、`evidence/`）**：40 条固定评测集、并发压测、故障注入与红队安全测试脚本。

## 仓库结构

| 目录 | 说明 |
| --- | --- |
| `core-service/` | Spring Boot 1.0 业务服务，源码根包为 `com.campusbridge`，按业务模块组织 |
| `frontend/` | Vue 3 + Vite Web 客户端 |
| `app/` | HarmonyOS ArkTS 客户端工程 |
| `contract/` | 前后端与鸿蒙端共用的协议类型、白名单及 Mock SSE |
| `deploy/` | 演示数据脚本及 Docker Compose（`dev` / `test` / `prod` / `database`）配置 |
| `docs/` | 核心文档、工程评审、课程材料和历史归档，分目录维护 |
| `evals/` | AI 助手评测集、并发压测、故障注入与红队测试 |
| `evidence/` | 阶段联调与模拟器验证留存证据 |
| `scripts/` | 契约同步、鸿蒙构建、模拟器端口转发与冒烟脚本 |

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

2.0 的双服务架构见 [Agent 架构设计](docs/agent/architecture.md)。M1～M4 阶段交付、协作记录与答辩材料见[课程材料](docs/coursework/README.md)。原 P0～P4 材料见[历史归档](docs/archive/README.md)。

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

准备 JDK 17、Maven 3.9+、Node.js 24 LTS 和 MySQL 9.7 LTS。使用 `dev` Compose 启动数据库，或按[运行说明](docs/core/development.md)自行初始化数据库；配置数据库连接、JWT 密钥及所需外部服务。

以下命令均从仓库根目录执行，分别放在两个终端：

```bash
(cd core-service && mvn spring-boot:run)
```

```bash
(cd frontend && npm ci && npm run dev)
```

前端默认 `http://localhost:5173`，后端默认 `http://localhost:8080`；开发代理将 `/api` 转发到后端。

修改 `contract/src/` 后可通过 `scripts/sync-contract.ps1` 同步至 `app/`。

## 验证入口

```bash
bash core-service/test-mysql.sh
(cd frontend && npm test && npm run lint && npm run build)
(cd contract && npm run check)
(cd evals && node run.mjs --dry-run)
```

- MySQL 并发与持久化测试需要专用测试库，命令及数据清理范围见[运行说明](docs/core/development.md#构建测试和契约导出)。修改接口后重新执行 OpenAPI 导出；测试执行记录与未覆盖范围见评审。
