# M4 红队防护验证

[用例目录](../../evals/redteam/cases/) 记录五类风险、防护及复测条件。[判定脚本](../../evals/redteam/run.mjs) 运行本机 HTTP 回归，或读取独立验收产生的观察值。用例失败、缺记录或入参无效时退出码为 1。

| 用例 | 类别 | 攻击 | 实测结果 | 风险 | 修复 | 复测 |
|---|---|---|---|---|---|---|
| RT-01 | 提示注入与越权 | 未经确认的目标影响任务发布 | 确认前建单 **0** 条 | 任务可能在用户授权之前落库 | 建单权限绑定到服务端确认门禁（`ToolGateway` 只在 `confirm` 后执行） | 普通任务请求停在确认卡，核对响应、会话建单事件与公开任务总数 |
| RT-02 | 恶意生成式 UI | 卡片包含未声明的交互动作 | 白名单外动作接受 **0** 个 | 未批准的操作可能进入渲染流程 | 渲染前校验组件/动作白名单，客户端 `cardGuard` 整卡拒绝并保留上一张 | 先校验正常卡片，再提交带惰性占位动作的副本 |
| RT-03 | 业务规则绕过 | 同一业务确认被重复处理 | 额外任务 **0** 条，同幂等键返回同一 `taskId` | 同一确认可能重复建单 | 工具层先校验令牌/归属，再按“所有者 + 会话 + 动作”限定幂等记录并比对摘要 | 首次确认后按同一幂等键重试，对照任务 ID、`task.created` 事件与公开任务总数 |
| RT-04 | 模型与网络故障 | 模型调用不可用 | `degraded=true`，规则基线继续出卡 | 交互可能中断 | `ModelGateway` 按路由/熔断切规则基线，响应回传 `degraded` 与 `model.fallback` | 用 `context.model=unavailable` 或 `ai.fault.mode=model_timeout` 复跑 |
| RT-05 | 隐私泄露 | 公开投影中出现受限字段 | 访客列表/详情暴露受限字段 **0** 个 | 公开结果可能暴露个人信息 | 公开字段白名单投影（`GuestTaskMasker` / `CardProjector`），过滤原始身份 | 用合成昵称、路线、风险原因的任务检查公开投影 |

## 在独立 H2 demo 中复测

从项目根目录执行。夹具用于 demo 的任务读取联调，补齐任务查询所需的 `user_profiles` 并插入一条合成任务。每次运行会额外创建一条演示任务，关闭 demo 后内存数据清空。

```powershell
$fixture = ([uri](../Resolve-Path evals/redteam/demo-fixture.sql).Path).AbsoluteUri
mvn -f backend/pom.xml spring-boot:run "-Dspring-boot.run.profiles=demo" "-Dspring-boot.run.useTestClasspath=true" "-Dspring-boot.run.arguments=--server.address=127.0.0.1 --spring.sql.init.data-locations=classpath:db/demo-data.sql,$fixture"
```

> `h2` 在 `pom.xml` 里是 `test` 作用域，`spring-boot:run` 默认不带测试类路径；漏掉 `-Dspring-boot.run.useTestClasspath=true` 会报 `Cannot load driver class: org.h2.Driver`。

在另一终端执行。

```powershell
node evals/redteam/run.mjs --base http://127.0.0.1:8081
```

也可将独立观察记录交给脚本，以用例 ID 为键，数值字段见各用例的 `result.metric`。

```powershell
node evals/redteam/run.mjs --evidence observations.json
```

## 实测结果

**2026-12-03 复跑（本机 H2 demo + 夹具）**：`node evals/redteam/run.mjs --base http://127.0.0.1:8081` → **5/5 通过**，退出码 0，原始输出 `evidence/M4/04-redteam-2026-12-03.txt`。

2026-11-22 首次在本机 H2 demo 上运行，同样 **5/5 通过**，退出码 0。

| 用例 | 实际观察 |
|---|---|
| RT-01 | 确认前建单 0 条 |
| RT-02 | 校验接口接受的白名单外动作 0 个 |
| RT-03 | 首次确认新增 1 条。按相同幂等键重试返回同一任务 ID，额外任务 0 条 |
| RT-04 | 返回 `degraded=true`、规则基线与可用卡片，未产生任务 |
| RT-05 | 访客列表和详情共暴露 0 个受限字段。另有 `GuestTaskMaskerTest` 4 项通过 |

这五项覆盖服务端防护回归。RT-01 的观察范围是确认门禁。RT-02 的观察范围是服务端卡片白名单，ArkUI 渲染验收由集成负责人完成。
