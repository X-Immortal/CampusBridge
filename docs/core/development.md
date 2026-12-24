# 开发、配置与验证

**版本：** 1.10 · **更新日期：** 2026-12-24

## 本地运行

后端使用 Java 17、Maven、MySQL 9.7.4 和 Redis 8.2。以下命令从仓库根目录执行。WSL 可用 `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64` 选择 JDK，然后用 `mvn -version` 核对 Java 版本。

1. 复制 `deploy/dev/.env.example` 为同目录的 `.env`，填写 `MYSQL_ROOT_PASSWORD` 和 `MYSQL_PASSWORD`。运行 `(cd deploy/dev && docker compose up -d --wait)`，启动空的 `campusbridge` 数据库与 Redis。MySQL、Redis 默认分别监听本机 3306、6379，修改映射时同步调整 Java 进程的连接地址。
2. 复制 `core-service/src/main/resources/application-local.example.yml` 为同目录的 `application-local.yml`。填入应用数据库密码及用 `openssl rand -hex 32` 生成的 JWT 密钥。本地模板选择日志邮件通道、演示实名加密密钥，允许 HTTP 联调接收会话 Cookie，并将 `campusbridge.demo-seed.script` 指向 `../deploy/mysql/reseed_demo_data.sql`。该覆盖文件被 Git 忽略，并排除在 JAR、镜像和 test profile 之外。
3. 复制与演示库配套的文件，并启动后端。首次在空库启动时，Flyway 自动建表并应用迁移，随后在 `users` 表为空时自动导入演示数据；库中已有数据时自动跳过，日常重启不会覆盖本地测试数据。

```bash
mkdir -p core-service/runtime/uploads/demo
cp deploy/demo-files/*.{png,jpg} core-service/runtime/uploads/demo/
(cd core-service && mvn spring-boot:run)
```

后端默认监听 8080。前端开发服务器可用 `(cd frontend && npm ci && npm run dev)` 启动。接口联调以当前后端导出的 [OpenAPI](../openapi.yaml) 为准，调用流程见 [接口使用说明](api-guide.md)。

## 容器演示环境

复制 `deploy/test/.env.example` 为同目录的 `.env`，填写两个数据库密码和 JWT 密钥。

```bash
(cd deploy/test && docker compose up -d --build --wait)
(cd deploy/test && docker compose ps)
```

默认入口为 `http://localhost:8080`，测试 Compose 默认关闭 Cookie 的 `Secure` 属性以支持本机 HTTP 联调，并只读挂载 `deploy/mysql/reseed_demo_data.sql` 供 `core-service` 在 Flyway 建表后的空库自动导入。网关将 `/api/`、通知事件流与 `/api/v1/ws/chat` 转发到后端，其他路径交给前端。MySQL 和 Redis 的宿主机调试端口分别为 3307 和 6380，仅绑定回环接口。Compose 内部使用 `mysql:3306`、`redis:6379`。

服务器演示部署见 [服务器部署说明](../../deploy/prod/README.md)。应用编排位于 `deploy/prod`，可连接独立 `deploy/database` 或与其他应用共享的 MySQL 实例（按 `campusbridge` 专属库与最小权限账号隔离）。CD 不接管数据库容器启停与全局 `my.cnf`，升级前自动对单库做 `mysqldump` 备份，服务启动时由 Flyway 自动执行结构与数据迁移；应用 `.env` 由 GitHub Secrets 自动生成，已部署镜像标签独立记录在 `.deployed-images.env`。宿主机 Nginx 终止 TLS，Cookie 固定启用 `Secure`，生产环境不开启启动期演示数据自动导入。

### 账号与数据

首次在空库启动 `core-service` 时，Flyway 先执行 [数据库迁移脚本](../../core-service/src/main/resources/db/migration/) 建表；本地开发与容器测试在配置 `campusbridge.demo-seed.script` 且 `users` 表为空时自动导入 [演示数据脚本](../../deploy/mysql/reseed_demo_data.sql)。演示密码统一为 `password`。在登录页手动输入下表中的邮箱和演示密码。

| 账号 | 登录后可演示的场景 |
| --- | --- |
| 陈月 · `chenyue@campusbridge.test` | 在待办中挑选帮忙排版开卷笔记的同学、确认三本书送达、答复归还露营车的取消申请，或补交试投影的教室号 |
| 梁帆 · `liangfan@campusbridge.test` | 在和陈月的会话里回看数据库答疑、送书和试投影的消息，对照已完成任务的评价与积分到账记录 |
| rk · `renke@campusbridge.test` | 搜索“表征王”，对照 I-JEPA 论文图 3 查看楼中楼，到待办里挑选帮忙搬宿舍的同学 |
| ker · `duzhe@campusbridge.test` | 查看 Claude 数学证明核验帖中的置顶回复，跟进 Lean 读书会的申请和投影安排 |
| 叶欣 · `yexin@campusbridge.test` | 查看蜂鸟猜想的讨论和校报催稿私信，在待办中挑选帮忙校对的同学 |
| 楠 · `jiangnan@campusbridge.test` | 查看“本质哥”帖的楼中楼、小车电机线补焊申请和电子楼见面的私信 |
| 77不早八 · `sunqi@campusbridge.test` | 在显示器转让帖查看议价和候补，切到私信确认面交约定，查看南园搬运任务 |
| 江知夏 · `jiangzhixia@campusbridge.test` | 核对话筒编号补交记录，查看分轨录音争议和浦口排练私信 |
| 徐畅 · `xuchang@campusbridge.test` | 查看 Skydive 讨论和借电脑试答辩的申请，也可查看学术人格比赛原型试用延期和试车任务无责解除后的积分退款 |
| 依然 · `yiran@campusbridge.test` | 查看待审核的校园认证，体验认证前后的权限差异 |
| cy · `caixi@campusbridge.test` | 核对认证驳回原因，再查看讲座代签帖的审核结果 |
| 管理员 · `admin@campusbridge.test` | 核对教室回执和录音争议，查看同一拼单帖的两份举报，处理志愿者签到相关的帖子和任务审核 |

首页按发布时间混排公开帖子和招募中任务。演示内容取材于 2026 年 12 月下旬的校园生活，发布时间和任务期限随导入时间推移。搜索 `408`、`NotebookLM`、`冬至` 或 `学术人格` 可查看考研结束、期末复习、活动筹备和参赛讨论。可按“闲置转让”“树洞”“期末周”等标签找帖子，或按校区和品类筛选任务。发帖人可在个人记录中查看已关闭评论的手套寻物、座椅转让等帖子。

空库初始化时由 Flyway 依次执行全部迁移脚本，再导入配套演示数据；已有库按增量迁移版本升级。仅重灌演示数据不会重建表结构或迁移历史，如需重建表结构应先确认数据保留需求再从空库执行迁移。

用空库验证 Flyway 建表、演示数据和测试夹具采用同一任务结构。`bash core-service/test-mysql.sh` 连续两次导入演示数据，检查任务参与者的实名资格、约定版本与变更历史、任务和帖子审核快照。核对接单、交付、争议、评价和积分流水时按任务编号追溯，验证多次送审只冻结一次，并核对审核驳回或协商解除后复制另发的任务和账目。

演示身份、邮箱与业务记录均为虚构数据。部分帖子和回复取材于匿名化的截图与公开讨论，外链指向话题原文或参考资料。配图来源如下。

- 选课、评教、比赛和交通管制配图分别取自南京大学[教务处](https://jw.nju.edu.cn/00/2d/c26263a852013/page.htm)、[前沿科学学院](https://frontier.nju.edu.cn/ff/28/c59226a851752/page.htm)和[保卫处](https://bwc.nju.edu.cn/01/31/c64525a852273/page.htm)的通知。热学试卷文件名来自[中科大评课社区](https://icourse.club/course/23764/)。
- I-JEPA 结构图来自[原论文图 3](https://arxiv.org/pdf/2301.08243#page=3)。GPT-Ada 机械臂和处理器配图来自 [OpenAI Voyager](https://openai.com/zh-Hans-CN/index/voyager/)。
- 文件名为 `pexels-<编号>.jpg` 的头像和场景照片来自 [Pexels](https://www.pexels.com/license/)，原图页面为 `https://www.pexels.com/photo/<编号>/`。物品照片仅作款式或场景参考。练习题、实验记录和复习笔记为演示样例。

测试 Compose 只读挂载 `deploy/demo-files` 至上传卷的 `demo/` 子目录。帖子配图、交接清单和聊天签收存根与演示库配套。

`docker compose down` 保留数据卷。需要重建可丢弃的本地演示环境时，先核对当前 Compose 项目名及数据卷，再在对应目录执行 `docker compose down -v` 和 `docker compose up -d --build --wait`。此操作清空该项目的 MySQL、Redis 和容器上传卷。单独执行演示数据脚本也会清空目标库原有业务数据。

## 运行配置

| 配置 | 用途 |
| --- | --- |
| `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` | JDBC 地址、应用账号与密码。默认库为 `campusbridge`，服务按北京时间运行，HikariCP 连接使用 READ COMMITTED，支持在共享 MySQL 实例场景按环境变量覆盖 |
| `CAMPUSBRIDGE_DEMO_SEED_SCRIPT` | 控制 `campusbridge.demo-seed.script`，默认空（关闭）。配置脚本路径后，`core-service` 在 Flyway 迁移完成且 `users` 表为空时自动导入演示数据；已有数据时跳过，生产环境不开启 |
| `SPRING_DATA_REDIS_HOST`、`SPRING_DATA_REDIS_PORT` | Redis 主机和端口，默认本机 6379。邮箱验证码、限流、刷新会话与聊天握手票据依赖 Redis。各套 Compose 使用 `noeviction` 策略 |
| `CAMPUSBRIDGE_SESSION_COOKIE_SECURE` | 控制 `campusbridge.session.cookie-secure`。默认 `true`，为 `CB-REFRESH` 和 `XSRF-TOKEN` 设置 `Secure`。仅本地 HTTP 联调或测试设为 `false`，测试 Compose 从同名环境变量传入后端 |
| `JWT_SECRET` | 至少 32 字节的签名密钥。访问令牌有效 15 分钟，刷新会话绝对有效期 7 天 |
| `CAMPUSBRIDGE_IDENTITY_SECRET` | 实名材料加密和学号查重密钥，须持久保存。使用仓库虚构演示数据时必须使用配套演示密钥；使用真实材料的独立数据集需使用独立密钥 |
| `CAMPUSBRIDGE_MAIL_CHANNEL` | `http`（默认）、`smtp` 或 `log`。开发模板及测试 Compose 使用 `log`，从后端日志读取本地验证邮件 |
| `CAMPUSBRIDGE_MAIL_API_BASE`、`CAMPUSBRIDGE_MAIL_API_KEY` | HTTP 投递服务的根地址与 Bearer 凭据，客户端请求 `POST /mail/send` |
| `SMTP_HOST`、`SMTP_PORT`、`SMTP_USERNAME`、`SMTP_PASSWORD` | SMTP 主机、SSL 端口（默认 465）、发件账号及授权密码 |
| `FILE_STORAGE_ROOT` | 本机默认 `./runtime/uploads`，相对于后端工作目录。容器内为 `/app/uploads` |
| `SERVER_PORT`、`FORWARD_HEADERS_STRATEGY` | 监听端口及可信代理转发头处理策略。直连默认 `none`，测试网关使用 `framework` |

Compose 的 `.env` 只影响该 Compose 项目。本机 Java 进程通过自身环境或本地覆盖文件读取配置。单文件上限 5 MB，请求上限 50 MB。读取图片需通过所属业务入口。备份数据库和上传目录时使用同一恢复点，并保留实名密钥。恢复后核对文件引用、实际字节和读取权限。

## 构建、测试和契约导出

```bash
(cd core-service && mvn checkstyle:check test)
bash core-service/test-mysql.sh
(cd core-service && mvn -B -ntp checkstyle:check -Dtest=OpenApiExportTest -DexportOpenApi=true test)
```

第一条运行常规门禁。第二条需要 Docker、OpenSSL、JDK 17 和 Maven，临时启动 MySQL 与 Redis，通过 Flyway 执行迁移、导入演示数据并验证一致性，为事务、权限和并发测试建立隔离库，然后运行 `mvn -B -ntp clean checkstyle:check verify`。端口由 Docker 自动分配，结束时删除本次容器及临时数据。第三条核对后端 `GET /api/v1/v3/api-docs` 与 `GET /api/v1/v3/api-docs.yaml` 描述的契约一致，并逐字节比对 YAML 与 [仓库契约](../openapi.yaml)。公共契约变更后，给第三条命令追加 Maven 参数 `-DupdateOpenApi=true` 重新导出，再运行原命令核对结果。

更新 `docs/openapi.yaml` 后，在仓库根目录重新生成 Web 类型和 Agent 业务客户端。将生成结果与契约一起提交。

```bash
(cd frontend && npm run gen:api && npm run check:api)
(cd agent-service && uv sync --locked && uv run --locked python scripts/generate_business_client.py)
```

手动定向验证时仅使用可重建的专用数据库。部分用例会重建整个测试库。

| 环境变量 | 值或约束 |
| --- | --- |
| `CAMPUSBRIDGE_TEST_MYSQL_URL`、`CAMPUSBRIDGE_TEST_MYSQL_USER`、`CAMPUSBRIDGE_TEST_MYSQL_PASSWORD` | 已完成 Flyway 迁移的独立数据库，库名以 `_test` 结尾 |
| `CAMPUSBRIDGE_MYSQL_TEST_URL`、`CAMPUSBRIDGE_MYSQL_TEST_USER`、`CAMPUSBRIDGE_MYSQL_TEST_PASSWORD` | 内容持久化测试专用库 `campusbridge_content_test` |
| `SPRING_DATA_REDIS_PORT`、`CAMPUSBRIDGE_TEST_REDIS_PORT` | 本机独立测试 Redis 的映射端口 |

按环境变量启用的 MySQL 和 Redis 测试在依赖缺失时会跳过；查看 Surefire 的具体用例及跳过数。
