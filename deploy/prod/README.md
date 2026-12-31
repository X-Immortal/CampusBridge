# 服务器演示部署

目标域名为 `campusbridge.trueisdui.online`。宿主机 Nginx 负责 HTTPS、API、通知 SSE 和聊天 WebSocket。三个应用仅绑定宿主机回环地址，Nginx 将 `/api/agent/` 转发到助手（18102，关闭 SSE 缓冲），其余 `/api/` 请求转发到业务服务（18100），页面请求转发到前端（18101）。服务器部署根目录为 `/home/latrommI/campusbridge`，保留仓库 `deploy/` 的相对结构。

## 服务编排与数据库边界

应用编排位于本目录（`deploy/prod/docker-compose.yml`），管理 `core-service`、`agent-service`、`frontend` 和 `redis`。Redis 数据与上传文件分别持久化到命名卷。容器日志每个服务最多保留三份 10 MB 文件。

助手通过 Compose 内网地址 `http://core-service:8080` 调用业务接口，与业务服务共用 `JWT_SECRET`。助手容器启动时先执行 `alembic upgrade head`，再启动单进程 API 服务。

MySQL 和 PostgreSQL 分别由 [MySQL 编排](../database/docker-compose.yml)和 [PostgreSQL 编排](../database/postgres.yml)管理，各有独立网络和数据卷。应用发布使用专属账号连接、备份和迁移数据库。数据库容器的启停、管理员凭据与实例配置由数据库主机维护。

助手默认通过 `campusbridge-agent-database` 网络访问 `agent-postgres:5432/campusbridge_agent`。PostgreSQL 16 使用 pgvector 镜像，数据保存在 `agent-pg-data`，不映射宿主机端口。接入已有实例时，可通过 Actions Variables 中的 `AGENT_POSTGRES_HOST`、`AGENT_POSTGRES_PORT` 和 `AGENT_POSTGRES_NETWORK` 覆盖连接配置。备份及重置使用相同配置。

MySQL 实例独立于应用编排，既可使用仓库内的 `deploy/database/docker-compose.yml` 单独运行，也可接入服务器上与其他应用共享的 MySQL 9.7 LTS 实例（按库隔离）。

- `deploy/prod/docker-compose.yml` 支持通过 `MYSQL_URL`、`MYSQL_USERNAME` 和 `MYSQL_DOCKER_NETWORK` 环境变量覆盖连接地址、账号及外部 Docker 网络（默认接入 `campusbridge-database` 网络的 `mysql:3306/campusbridge`）。
- 所有业务读写、升级前备份与演示重置操作严格限定在 `campusbridge` 专属库及仅授予 `campusbridge.*` 权限的专属账号内，不执行 `CREATE DATABASE`、`DROP DATABASE` 或依赖全局 `PROCESS` 权限的操作。
- 使用 `deploy/database` 独立运行时，其网络通过 `MYSQL_SUBNET` 指定网段（默认 `10.239.0.0/24`）；迁移前核对目标主机路由与 Docker 网络，按需在 `deploy/database/.env` 调整。

## 配置文件与部署状态分离

为避免自动同步密钥配置时覆盖未重建服务的镜像标签，生产目录将**环境配置**与**已部署镜像状态**拆分为两个文件：

- `deploy/prod/.env`（`chmod 600`）：保存应用密钥、数据库连接、模型、邮件与网络配置。日常由 CD 从 GitHub Secrets 和 Variables 整份覆盖生成，不再手工上服务器维护；废弃键（如旧 `BACKEND_IMAGE`）会随整份覆盖自然清除。
- `deploy/prod/.deployed-images.env`（`chmod 600`）：单独记录最近一次健康检查通过的 `CORE_SERVICE_IMAGE`、`AGENT_SERVICE_IMAGE` 与 `FRONTEND_IMAGE`（适配按需构建与 `sha-<commit>` 不可变标签）。仅在本次发布健康检查全部通过后更新。

所有生产 Compose 命令统一显式加载两份文件：

```bash
docker compose --env-file .env --env-file .deployed-images.env up -d --no-build --pull never --remove-orphans --wait
```

实名密钥在演示环境使用与种子数据配套的公开演示值；JWT 和数据库密码应独立使用 `openssl rand -hex 32` 生成。邮件填写 HTTP 发件服务的根地址和授权凭据；留空时预置账号可以登录，但注册、找回密码与换邮箱不能发件。

## 助手配置

首次发布助手前，在仓库 Actions Secrets 中设置 `AGENT_POSTGRES_PASSWORD`，用 `openssl rand -hex 32` 独立生成。密码直接写入数据库连接 URL，可用字符为字母、数字和 `._~-`。PostgreSQL 仅在空卷初始化时创建账号，后续轮换密码需同步修改库内账号。

`MAIN_AGENT` 缺省时，健康检查仍可通过，对话执行返回 HTTP 503。启用对话时将下列格式的单行 JSON 填入同名 Secret，替换模型名、密钥和端点。使用提供方默认端点时可省略 `base_url`。

```json
{"provider":"openai","name":"example-model","api_key":"example-key","base_url":"https://example.com/v1"}
```

首次部署成功后，修改 Secrets 或 Variables 可手动运行 `Deploy`（`reset_demo_db=false`）生效，无需重新构建镜像。

## 数据库迁移与演示数据

- **表结构与增量迁移**：完整建表与后续结构/数据变更由 Flyway（`core-service/src/main/resources/db/migration/V*__*.sql`）管理，`core-service` 启动时自动执行，无需手工登录 MySQL 执行 DDL。
- **不自动重灌演示数据**：生产环境默认关闭 `campusbridge.demo-seed.script`，普通版本发布不会清空或覆盖线上数据，也不会清空 Redis 或上传文件。
- **配套静态图**：`deploy/demo-files` 只读挂载至上传卷的 `demo/` 子目录，与 `deploy/mysql/reseed_demo_data.sql` 中的文件引用配套；用户新上传文件写入 `uploads` 命名卷。
- **账号与场景**：预置账号与演示场景见[开发说明的账号与数据](../../docs/core/development.md#账号与数据)。

## 首次手工准备（数据库与 HTTPS）

1. **准备数据库与应用账号**。在服务器保留 `deploy/database`、`deploy/mysql` 和 `deploy/postgres` 的相对路径。在 `deploy/database` 复制 `.env.example` 为 `.env`（`chmod 600`）。已有配置只需补齐新增变量。

   - MySQL 独立实例运行 `docker compose up -d --wait`。接入共享 MySQL 时提前创建空库 `campusbridge` 及仅授予 `campusbridge.*` 权限的应用账号。
   - PostgreSQL 独立实例填写独立生成的 `POSTGRES_ADMIN_PASSWORD` 和与 Actions Secret 一致的 `AGENT_POSTGRES_PASSWORD`，执行 `docker compose -f postgres.yml up -d --wait`。管理员密码仅保存在数据库主机。首次启动空卷时，[初始化脚本](../postgres/init.sql)创建普通登录角色 `campusbridge_agent`、启用 vector 扩展并授予目标库 public 模式的使用和建表权限。
   - 接入已有 PostgreSQL 16 实例时，管理员先安装 pgvector、创建专用库 `campusbridge_agent`，再以管理员身份连接该库，使用设置了 `AGENT_POSTGRES_PASSWORD` 的 psql 环境执行初始化脚本。已有同名角色时复用其凭据，跳过建角色语句。

2. **首次签发 HTTPS 证书**（从服务器 `deploy/prod` 目录执行）：

```bash
sudo mkdir -p /var/www/letsencrypt
sudo cp nginx/bootstrap.conf /etc/nginx/sites-available/campusbridge
sudo ln -s /etc/nginx/sites-available/campusbridge /etc/nginx/sites-enabled/campusbridge
sudo nginx -t && sudo systemctl reload nginx
sudo certbot certonly --webroot -w /var/www/letsencrypt -d campusbridge.trueisdui.online
sudo cp nginx/campusbridge.conf /etc/nginx/sites-available/campusbridge
sudo nginx -t && sudo systemctl reload nginx
```

证书续期沿用宿主机已有的 Certbot 定时任务及 Nginx reload hook。会话 Cookie 在生产环境固定启用 `Secure`。

## 持续部署与演示重置自动化

CI 仅由 `main` 的 push 触发，按改动运行对应检查。所有相关检查成功后调用 `.github/workflows/deploy.yml`，按改动为 `core-service`、`agent-service` 和 `frontend` 发布 `ghcr.io/x-immortal/campusbridge-<服务名>:sha-<commit>` 镜像，随后通过 SSH 同步部署文件并执行 `.github/scripts/deploy.sh`。发布任务排队执行，不取消进行中的部署。

### 日常发布流程（`push` 到 `main`）

1. 同步 `deploy/prod`、`deploy/mysql`、`deploy/postgres/reset_demo.sql`、`deploy/demo-files` 到服务器部署目录。
2. 按 GitHub Secrets 和 Variables 整份生成并覆盖 `deploy/prod/.env`（`chmod 600`）；首次部署若缺少 `.deployed-images.env` 则先初始化为空文件。
3. 使用专属最小权限账号对目标单库执行 `mysqldump --no-tablespaces --single-transaction` 备份，压缩保存至 `$PROJECT_DIR/backups/`（`chmod 600`），自动保留最近 5 份。
4. 登录 GHCR（临时配置结束后删除），拉取本次更新的镜像。通过独立客户端容器执行 `pg_dump -Fc`，在同一备份目录单独保留最近 5 份 `.dump` 文件。使用 `--env-file .env --env-file .deployed-images.env` 执行 `docker compose up -d --no-build --pull never --remove-orphans --wait`；`core-service` 启动时由 Flyway 自动应用新增迁移。
5. 检查本机业务服务、助手和前端就绪后，同步宿主机 Nginx 配置，执行 `nginx -t` 并重载。通过 HTTPS 检查 `/api/v1/content?size=1` 和 `/api/agent/v1/health`。
6. 全部检查通过后，将本次发布的镜像标签原子写入 `deploy/prod/.deployed-images.env`。

### 手动部署与重置演示数据（`workflow_dispatch`）

在 GitHub Actions 中针对 `main` 分支可手动触发部署工作流。日常发布与手动部署共用同一个部署队列。

- **`reset_demo_db=false`**：使用已部署镜像更新应用容器，同步最新仓库配置、GitHub Secrets 和 Variables（`.env`）与 Nginx 配置。
- **`reset_demo_db=true`**：发布当前 `main` 提交的三个应用镜像，重置 MySQL 演示库、助手 PostgreSQL 数据和 Redis。重建用户时可能复用用户 ID，因此同时清除原有会话、记忆和账号设置。
  1. 备份两个专用库，各保留最近 5 份备份。拉取应用镜像后停止助手和业务服务。
  2. [助手重置脚本](../postgres/reset_demo.sql)删除专用库 public 模式中归应用账号所有的表，保留数据库、账号和 vector 扩展。随后清空 MySQL 目标库内的表（含 `flyway_schema_history`）。
  3. 启动应用，由 Flyway、Alembic 和助手框架初始化各自的表。
  4. 向 MySQL 导入 `deploy/mysql/reseed_demo_data.sql`，清空本应用 Redis，重启业务服务并完成 HTTPS 健康检查。

任务与履约合并版本采用新的 Flyway 基线。已有演示库首次切换时，先确认目标库和重建范围，安排一次 `reset_demo_db=true` 的手动部署。日常发布只执行增量迁移，无法将旧迁移历史切换到新基线。完成重建后恢复日常发布。

从旧版非 Flyway 数据库首次切换时，配齐下方 GitHub Secrets 后在 `main` 分支执行一次 `reset_demo_db=true` 的手动部署即可完成切换与演示数据对齐。

### GitHub Secrets 清单

| Secret | 是否必填 | 用途 |
| --- | --- | --- |
| `SERVER_HOST`、`SERVER_USER`、`SERVER_SSH_KEY`、`SERVER_KNOWN_HOSTS`、`SERVER_PROJECT_DIR` | 必填 | SSH 连接与服务器部署根目录，使用项目专用密钥并固定主机公钥 |
| `MYSQL_PASSWORD` | 必填 | `campusbridge` 专属数据库账号密码 |
| `AGENT_POSTGRES_PASSWORD` | 必填 | 助手专用 PostgreSQL 密码 |
| `MAIN_AGENT`、`MEMORY_EXTRACTION` | 可选 | 主模型和记忆提取模型，各自使用单行 JSON |
| `EMBEDDING` | 可选 | 向量模型 JSON，填写 `name`、`api_key` 和可选的 `base_url` |
| `LANGFUSE_PUBLIC_KEY`、`LANGFUSE_SECRET_KEY` | 可选 | Langfuse 项目密钥 |
| `JWT_SECRET` | 必填 | 至少 32 字节的 JWT 签名密钥 |
| `CAMPUSBRIDGE_IDENTITY_SECRET` | 必填 | 实名材料加密与查重密钥（演示数据集使用配套演示密钥） |
| `MYSQL_URL` | 可选 | 覆盖默认 JDBC 地址（格式为 `jdbc:mysql://host[:port]/database[?options]`，端口省略时为 3306） |
| `MYSQL_USERNAME` | 可选 | 覆盖默认应用数据库用户名（默认 `campusbridge`） |
| `MYSQL_DOCKER_NETWORK` | 可选 | 覆盖默认外部 Docker 数据库网络名（默认 `campusbridge-database`） |
| `CAMPUSBRIDGE_MAIL_API_BASE`、`CAMPUSBRIDGE_MAIL_API_KEY` | 可选 | HTTP 邮件服务根地址与授权凭据 |

镜像发布与远端拉取继续使用该次工作流的 `GITHUB_TOKEN`。

### GitHub Actions Variables

可选变量包括 `BUSINESS_HEALTH_CHECK`（默认 `false`）、`MEMORY_EXTRACTION_TURNS`（默认 5）、`MEMORY_IDLE_SECONDS`（默认 1800）、`EMBEDDING_DIMS`（默认 1536）和 `LANGFUSE_BASE_URL`。向量维度应与所选模型的输出一致。
