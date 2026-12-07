# 服务器演示部署

目标域名为 `campusbridge.trueisdui.online`。宿主机 Nginx 负责 HTTPS、API、通知 SSE 和聊天 WebSocket；前端、后端分别绑定 `127.0.0.1:18101`、`127.0.0.1:18100`。沿用服务器的 `shared-mysql` 容器与同名网络，使用独立的 `campusbridge` 数据库和账号。Redis 仅在项目网络内提供服务，数据与上传文件分别持久化到命名卷。容器日志每个服务最多保留三份 10 MB 文件。

## 配置与镜像

在仓库的 `deploy/prod` 目录复制 `.env.example` 为 `.env`，执行 `chmod 600 .env`。分别使用 `openssl rand -hex 32` 生成 `MYSQL_PASSWORD` 和 `JWT_SECRET`。镜像标签可改为发布版本标签，前后端必须来自同一份代码。

实名密钥使用模板中的公开演示值，与种子数据中的虚构身份配套；JWT 和数据库密码独立随机生成。此数据集仅用于课程演示，不录入真实实名材料。邮件填写 JoyLink 所用 HTTP 服务的根地址和授权凭据；留空时预置账号可以登录，但注册、找回密码与换邮箱不能发件。

首次可在本地构建镜像，避免在服务器保留 Maven、Node 构建缓存。从已配置 `.env` 的本地 `deploy/prod` 目录执行：

```bash
docker compose config --quiet
docker compose build backend frontend
# 使用 .env.example 的默认镜像名时，可直接流式传输，无需保存镜像归档。
docker image save campusbridge-backend:demo campusbridge-frontend:demo \
  | gzip | ssh latrommI@162.251.93.244 'gunzip | docker image load'
```

服务器使用同一提交的仓库副本；`.env` 在服务器单独配置。保留 `deploy/prod`、`deploy/mysql` 与 `deploy/demo-files` 的相对路径。若镜像标签已修改，传输命令同步使用对应标签。

## 初始化与启动

在服务器仓库的 `deploy/prod` 目录执行：

```bash
bash init-database.sh
docker compose up -d --no-build --wait
curl --fail --retry 20 --retry-all-errors --retry-delay 3 \
  'http://127.0.0.1:18100/api/v1/content?size=1'
curl --fail http://127.0.0.1:18101/
```

初始化脚本只接受全新的数据库和账号，依次导入 `deploy/mysql/schema.sql`、`deploy/mysql/reseed_demo_data.sql`；重复执行会停止，不覆盖已有数据。SQL 执行失败时先检查错误和已创建的库，不重复盲目执行。`--wait` 检查 Redis 与前端健康状态；后端就绪由后续 HTTP 请求确认。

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

`docker compose down` 保留数据卷。共享 MySQL 不属于本 Compose 项目；不要为重建本项目删除共享数据库容器。需要重置演示时停止本项目后端，单独处理 `campusbridge` 库，并同步重置本项目 Redis 与上传卷；种子脚本会删除目标库的原有业务数据。
