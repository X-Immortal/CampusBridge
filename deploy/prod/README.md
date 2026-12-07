# 服务器演示部署

目标域名为 `campusbridge.trueisdui.online`。宿主机 Nginx 负责 HTTPS、API、通知 SSE 和聊天 WebSocket；前端、后端分别绑定 `127.0.0.1:18101`、`127.0.0.1:18100`。服务器部署根目录为 `/home/latrommI/campusbridge`，保留仓库 `deploy/` 的相对结构。

数据库由 `deploy/database/docker-compose.yml` 独立管理，运行 MySQL 9.7.4，使用专属数据卷及 `campusbridge-database` 网络，不发布宿主机端口。应用由本目录的 Compose 管理，仅后端接入数据库网络；Redis 仅在应用网络内提供服务，Redis 数据与上传文件分别持久化到命名卷。两套 Compose 的启停与升级独立。容器日志每个服务最多保留三份 10 MB 文件。

数据库网络使用 `MYSQL_SUBNET` 指定网段，默认 `10.239.0.0/24`；迁移前核对目标主机路由与 Docker 网络，按需在数据库 `.env` 调整。

## 配置与镜像

在 `deploy/database` 与 `deploy/prod` 分别复制 `.env.example` 为 `.env`，执行 `chmod 600 .env`。使用 `openssl rand -hex 32` 分别生成数据库 root 密码、应用数据库密码和 JWT 密钥。两份 `.env` 的 `MYSQL_PASSWORD` 保持一致，root 密码只放在数据库目录。镜像标签可改为发布版本标签。

实名密钥使用模板中的公开演示值，与种子数据中的虚构身份配套；JWT 和数据库密码独立随机生成。此数据集仅用于课程演示，不录入真实实名材料。邮件填写 JoyLink 所用 HTTP 服务的根地址和授权凭据；留空时预置账号可以登录，但注册、找回密码与换邮箱不能发件。

首次可在本地构建镜像，避免在服务器保留 Maven、Node 构建缓存。从已配置 `.env` 的本地 `deploy/prod` 目录执行：

```bash
docker compose config --quiet
docker compose build backend frontend
# 使用 .env.example 的默认镜像名时，可直接流式传输，无需保存镜像归档。
docker image save campusbridge-backend:demo campusbridge-frontend:demo \
  | gzip | ssh latrommI@162.251.93.244 'gunzip | docker image load'
```

服务器使用同一提交的部署文件；`.env` 在服务器单独配置。保留 `deploy/prod`、`deploy/database`、`deploy/mysql` 与 `deploy/demo-files` 的相对路径。若镜像标签已修改，传输命令同步使用对应标签。

## 初始化与启动

先在服务器部署根目录独立启动数据库：

```bash
cd deploy/database
docker compose up -d --wait
```

数据库就绪后，在 `deploy/prod` 目录启动应用：

```bash
docker compose up -d --no-build --wait
curl --fail --retry 20 --retry-all-errors --retry-delay 3 \
  'http://127.0.0.1:18100/api/v1/content?size=1'
curl --fail http://127.0.0.1:18101/
```

MySQL 官方入口仅在空数据卷上创建数据库及应用账号，依次导入 `deploy/mysql/schema.sql`、`deploy/mysql/reseed_demo_data.sql`；已有卷启动时不会重新灌入数据。应用的 `--wait` 检查 Redis 与前端健康状态；后端就绪由后续 HTTP 请求确认。

`deploy/demo-files` 只读挂载至上传卷的 `demo/` 子目录，与 SQL 中的文件引用配套；新上传文件写入上传卷。更新镜像不会重新导入演示数据，也不会清空数据库、Redis 或上传文件。

## HTTPS 入口

首次签发证书时，从服务器仓库的 `deploy/prod` 目录执行：

```bash
sudo mkdir -p /var/www/letsencrypt
sudo cp nginx/bootstrap.conf /etc/nginx/sites-available/campusbridge
sudo ln -s /etc/nginx/sites-available/campusbridge /etc/nginx/sites-enabled/campusbridge
sudo nginx -t && sudo systemctl reload nginx
sudo certbot certonly --webroot -w /var/www/letsencrypt -d campusbridge.trueisdui.online
sudo cp nginx/campusbridge.conf /etc/nginx/sites-available/campusbridge
sudo nginx -t && sudo systemctl reload nginx
```

证书续期沿用宿主机已有的 Certbot 定时任务及 Nginx reload hook。检查 `https://campusbridge.trueisdui.online/` 和 `/api/v1/content?size=1`，再通过浏览器验证登录、刷新页面保持登录、图片读取、通知与聊天连接。服务器会话 Cookie 固定启用 `Secure`。

## 演示账号与场景

预置账号密码均为 `password`，全部邮箱为虚构的 `.test` 地址。

| 账号 | 演示用途 |
| --- | --- |
| `admin@campusbridge.test` | 管理员：实名审核、内容审核、举报与纠纷处理 |
| `chenyue@campusbridge.test` | 用户：已完成任务、帖子互动、积分和私聊 |
| `liangfan@campusbridge.test` | 用户：任务履约、纠纷、交付凭证与私聊 |

数据还包含待审核实名、开放任务、申请制任务、待审核内容、已结算与冻结积分、评价和通知。任务截止日期为初始化时间后七天。演示账号可通过正常页面产生新数据。

在 `deploy/prod` 执行 `docker compose down` 只停止应用，数据库继续运行。数据库启停与备份在 `deploy/database` 单独操作；普通 `down` 保留各自的数据卷。需要重置演示时停止应用，在明确允许丢弃数据后重建数据库卷，并同步重置本项目 Redis 与上传卷。迁移时同时携带数据库、上传数据和两份私密配置，并先启动数据库再启动应用。

## 持续部署

CI 仅由 `main` 的 push 触发，按改动运行对应检查。所有相关检查成功后调用 `deploy.yml`：只构建受影响的前端或后端镜像，以 `ghcr.io/x-immortal/campusbridge-{backend,frontend}:sha-<commit>` 发布；SSH 同步部署文件后执行 `.github/scripts/deploy.sh`。发布任务排队执行，不取消进行中的部署。

脚本拉取本次镜像，执行应用 Compose 更新和 HTTPS 健康检查，随后将镜像标签保存至服务器应用 `.env`。未更新的服务保持已部署版本。GHCR 凭据仅写入本次临时 Docker 配置，结束后删除。数据库 Compose 不由 CD 启停，SQL 变更不自动执行，演示数据不会在每次发布时重置。

GitHub Actions 使用 `SERVER_HOST`、`SERVER_USER`、`SERVER_SSH_KEY`、`SERVER_KNOWN_HOSTS`、`SERVER_PROJECT_DIR` 五个仓库 Secret；SSH 使用项目专用密钥并固定服务器主机公钥。镜像发布与远端拉取使用该次工作流的 `GITHUB_TOKEN`。数据库密码、JWT、实名密钥和邮件凭据只保存在服务器 `.env` 中。
