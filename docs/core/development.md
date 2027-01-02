# 开发、配置与验证

**版本：** 1.14 · **更新日期：** 2027-01-02

## 本地运行

后端使用 Java 17、Maven、MySQL 9.7.4 和 Redis 8.2。以下命令从仓库根目录执行。WSL 可用 `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64` 选择 JDK，并用 `mvn -version` 核对版本。

1. 复制 `deploy/dev/.env.example` 为同目录 `.env`，填写 `MYSQL_ROOT_PASSWORD` 和 `MYSQL_PASSWORD`。运行 `(cd deploy/dev && docker compose up -d --wait)` 启动本地 `campusbridge` 数据库与 Redis（默认监听 `3306`、`6379`）。
2. 复制 `core-service/src/main/resources/application-local.example.yml` 为同目录 `application-local.yml`，填入应用数据库密码及 `openssl rand -hex 32` 生成的 JWT 密钥。本地模板默认启用日志邮件通道、演示实名加密密钥、HTTP 联调 Cookie 模式，并将 `campusbridge.demo-seed.script` 指向 `../deploy/mysql/reseed_demo_data.sql`。该文件被 Git 忽略，并排除在 JAR、镜像和 `test` profile 之外。
3. 复制配套演示图片并启动后端。首次在空库启动时，Flyway 自动建表并执行迁移，随后在 `users` 表为空时自动导入演示数据；库中已有数据时自动跳过，日常重启不覆盖本地数据。

```bash
mkdir -p core-service/runtime/uploads/demo
cp deploy/demo-files/* core-service/runtime/uploads/demo/
(cd core-service && mvn spring-boot:run)
```

后端默认监听 `8080`。使用 Node.js 24，首次运行前执行 `corepack enable pnpm`。前端开发服务器通过 `(cd frontend && pnpm install --frozen-lockfile && pnpm run dev)` 启动。联调以 [OpenAPI](../openapi.yaml) 和 [接口使用说明](api-guide.md) 为准。

## 容器演示环境

复制 `deploy/test/.env.example` 为同目录 `.env`，填写数据库密码与 JWT 密钥后启动：

```bash
(cd deploy/test && docker compose up -d --build --wait)
(cd deploy/test && docker compose ps)
```

默认入口为 `http://localhost:8080`，测试 Compose 关闭 Cookie 的 `Secure` 属性以支持本机 HTTP 联调，并只读挂载 `deploy/mysql/reseed_demo_data.sql` 供空库启动时自动导入，同时只读挂载 `deploy/demo-files` 至上传卷的 `demo/` 子目录。网关将 `/api/`、通知 SSE 与 `/api/v1/ws/chat` 转发到后端，其余路径交给前端。MySQL 与 Redis 的宿主机调试端口为 `3307` 与 `6380`（仅绑定回环），容器内网使用 `mysql:3306` 与 `redis:6379`。

服务器演示部署见 [服务器部署说明](../../deploy/prod/README.md)。生产编排位于 `deploy/prod`，可接入独立或共享 MySQL（按 `campusbridge` 专属库与最小权限账号隔离）；升级前自动执行单库 `mysqldump` 备份，启动时由 Flyway 执行迁移，宿主机 Nginx 终止 TLS 且 Cookie 固定启用 `Secure`，不开启启动期演示数据自动导入。

### 账号与数据

UUID 版以 `V1__init_schema.sql` 为建库基线。使用自增主键的开发库需重建，演示数据重灌只替换数据。

首次空库启动 `core-service` 时，Flyway 执行 [数据库迁移脚本](../../core-service/src/main/resources/db/migration/) 建表；本地开发与容器测试在配置 `campusbridge.demo-seed.script` 且 `users` 表为空时自动导入 [演示数据脚本](../../deploy/mysql/reseed_demo_data.sql)。所有演示账号均为虚构测试数据，统一登录密码为 `password`，发布时间与任务期限随导入时间动态偏移。

| 角色 / 状态 | 演示账号 | 典型验证场景 |
| --- | --- | --- |
| 管理员 | `admin@campusbridge.test` | 实名审核、事前内容审核、合并举报处分、履约争议裁决与运营看板 |
| 已实名普通用户（主演示） | `chenyue@campusbridge.test`、`liangfan@campusbridge.test` | 任务待办（选人、验收、答复协商、补交）、私聊、互评与积分流水 |
| 已实名普通用户（社区与多场景） | `renke@campusbridge.test`、`duzhe@campusbridge.test`、`yexin@campusbridge.test`、`jiangnan@campusbridge.test`、`sunqi@campusbridge.test`、`jiangzhixia@campusbridge.test`、`xuchang@campusbridge.test` | 话题标签筛选、两级楼中楼与置顶回复、关闭评论、延期、无责解除退款与争议举证 |
| 实名待审用户 | `yiran@campusbridge.test` | 待审状态查看、撤回及实名通过前后权限差异 |
| 实名驳回用户 | `caixi@campusbridge.test` | 实名驳回原因查看、重新提交及内容审核结果查看 |

完整预设记录与配套图片见 `deploy/mysql/reseed_demo_data.sql` 与 `deploy/demo-files/`。

- 空库初始化依次执行 Flyway 全量迁移与演示数据导入；已有库仅执行增量迁移。重灌演示数据会清空目标库业务数据，但不重建迁移历史。
- `docker compose down` 保留数据卷。重建可丢弃的本地演示环境时，核对当前 Compose 项目名后执行 `docker compose down -v && docker compose up -d --build --wait`（将清空该项目的 MySQL、Redis 与容器上传卷）。

## 运行配置

| 配置 | 用途 |
| --- | --- |
| `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` | JDBC 地址、应用账号与密码（默认库 `campusbridge`，北京时间运行，HikariCP 使用 `READ_COMMITTED`） |
| `CAMPUSBRIDGE_DEMO_SEED_SCRIPT` | 空库启动自动导入脚本路径，默认空（关闭）；生产环境不开启 |
| `SPRING_DATA_REDIS_HOST`、`SPRING_DATA_REDIS_PORT` | Redis 地址与端口（默认本机 `6379`），承载会话、限流、验证码与 WS 票据；Compose 使用 `noeviction` 策略 |
| `CAMPUSBRIDGE_SESSION_COOKIE_SECURE` | 控制 `CB-REFRESH` 与 `XSRF-TOKEN` 的 `Secure` 属性，默认 `true`，仅本地 HTTP 联调或测试设为 `false` |
| `JWT_SECRET` | 至少 32 字节的 JWT 签名密钥（访问令牌 15 分钟，刷新会话 7 天） |
| `CAMPUSBRIDGE_IDENTITY_SECRET` | 实名材料加密与学号查重派生密钥，须持久保存；演示库须使用配套演示密钥，独立数据集使用独立密钥 |
| `CAMPUSBRIDGE_MAIL_CHANNEL` | 邮件通道：`http`（默认）、`smtp` 或 `log`（本地与测试环境默认 `log`） |
| `CAMPUSBRIDGE_MAIL_API_BASE`、`CAMPUSBRIDGE_MAIL_API_KEY` | HTTP 邮件投递服务根地址与 Bearer 凭据（调用 `POST /mail/send`） |
| `SMTP_HOST`、`SMTP_PORT`、`SMTP_USERNAME`、`SMTP_PASSWORD` | SMTP 主机、SSL 端口（默认 `465`）、发件账号与授权密码 |
| `FILE_STORAGE_ROOT` | 本地上传根目录，本机默认 `./runtime/uploads`，容器内为 `/app/uploads` |
| `SERVER_PORT`、`FORWARD_HEADERS_STRATEGY` | 监听端口与代理转发头策略（直连 `none`，反代网关 `framework`） |

备份数据库与上传目录时须保持同一恢复点并妥善保存实名密钥；恢复后核对文件引用、磁盘字节与权限校验。

## 构建、测试和契约导出

### Web 前端

在 `frontend/` 下执行 `pnpm install --frozen-lockfile`，首次运行浏览器相关测试前执行 `pnpm exec playwright install --with-deps --only-shell chromium`。已具备系统依赖时可省略 `--with-deps`。

| 验证范围 | 命令 | 覆盖内容 |
| --- | --- | --- |
| 静态检查 | `pnpm run lint && pnpm run typecheck && pnpm run check:api` | 代码规范、Vue 和 TypeScript 类型、前端生成类型与 OpenAPI 的一致性 |
| 单元与模块测试 | `pnpm test` | 业务规则、请求参数、会话续期和状态同步 |
| 组件测试 | `pnpm run test:components` | 通过 Vite 单独挂载 Vue 组件，在 Chromium 中验证属性变化、用户输入和组件事件 |
| 前端集成测试 | `pnpm run test:browser` | 先构建生产包，再用 Chromium 验证页面交互、路由与状态管理。HTTP、WebSocket 和通知流使用模拟响应 |

前端 CI 按表中顺序执行检查。单独运行任务页面用例时，先执行 `pnpm run build`，再执行 `pnpm exec tsx --test verification/browser/tasks.test.ts`。修改应用源码后需重新构建。

### 核心服务

测试按业务模块放在 [core-service/src/test/java/com/campusbridge](../../core-service/src/test/java/com/campusbridge/) 下。跨模块的访问控制、附件数量和 OpenAPI 契约测试放在 `integration/`，共用测试环境和数据准备放在 `support/`。Spring 集成测试中，定时任务由用例显式调用，避免后台任务修改其他用例的数据。

| 验证范围 | 在仓库根目录执行 |
| --- | --- |
| 静态检查和常规测试 | `(cd core-service && mvn checkstyle:check test)` |
| 指定测试类，使用临时 MySQL 和 Redis | `bash core-service/test-mysql.sh -Dtest=TaskMatchingMySqlTest,TaskDisputeMySqlTest` |
| 完整集成、并发、OpenAPI 契约、覆盖率及演示数据验证 | `bash core-service/test-mysql.sh` |
| 单独核对 OpenAPI 契约 | `(cd core-service && mvn -B -ntp checkstyle:check -Dtest=OpenApiExportTest -DexportOpenApi=true test)` |

`test-mysql.sh` 需要 Docker、OpenSSL、JDK 17 和 Maven。脚本启动独立的 MySQL、Redis 容器，执行 Flyway 迁移，退出时自动清理容器和数据。传入一个 Maven Surefire 的 `-Dtest` 参数时，只运行选中的测试。无参数时执行 Maven 全量验证，启用 OpenAPI 契约核对和 JaCoCo 覆盖率统计，随后连续两次导入演示数据并核对一致性。

本地打开 `core-service/target/site/jacoco/index.html` 查看覆盖率。CI 在运行摘要中展示行覆盖率和分支覆盖率，完整报告可从 `core-service-jacoco` 构件下载。

业务响应 DTO 放在标有 `@NullMarked` 的 `dto.view` 包中。允许空值的字段标注 `@Nullable`，默认仍会出现在 JSON 中。需要在值为 `null` 时省略的字段使用 `@JsonInclude(NON_NULL)`。请求字段的必填性和取值范围优先由 Jakarta Validation 声明。请求和响应中的可空枚举使用 `@Schema(enumAsRef = true)`，使 OpenAPI 用 `oneOf` 分别表达枚举值与 `null`。

OpenAPI 测试核对运行时 JSON 与 YAML 契约，并与 [docs/openapi.yaml](../openapi.yaml) 逐字节比对。公共契约变更后，在核对命令中追加 `-DupdateOpenApi=true` 重新导出，再运行原命令核对。同步更新 Web 前端类型定义时执行 `(cd frontend && pnpm run gen:api && pnpm run check:api)`。跨服务客户端的同步生成要求见仓库根目录 [AGENTS.md](../../AGENTS.md)。

自行提供测试环境时，仅使用可重建的专用库。内容持久化测试会清空并重建专用库的表结构。

| 环境变量 | 用途与约束 |
| --- | --- |
| `CAMPUSBRIDGE_TEST_MYSQL_URL`、`CAMPUSBRIDGE_TEST_MYSQL_USER`、`CAMPUSBRIDGE_TEST_MYSQL_PASSWORD` | 已完成 Flyway 迁移的独立测试库（库名以 `_test` 结尾） |
| `CAMPUSBRIDGE_MYSQL_TEST_URL`、`CAMPUSBRIDGE_MYSQL_TEST_USER`、`CAMPUSBRIDGE_MYSQL_TEST_PASSWORD` | 内容持久化测试专用库 `campusbridge_content_test` |
| `SPRING_DATA_REDIS_PORT`、`CAMPUSBRIDGE_TEST_REDIS_PORT` | 本机独立测试 Redis 端口 |

未配置主测试库时，账号更新和内容查询的 Mapper 测试改用 H2。要求真实 MySQL 或 Redis 的用例在缺少相应环境变量时跳过。验收时核对 Surefire 的实际执行与跳过计数。
