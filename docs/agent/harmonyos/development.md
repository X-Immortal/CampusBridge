# CampusBridge 2.0 鸿蒙客户端开发与运行

在 DevEco Studio 中打开 [app/](../../../app/)。应用标识为 `edu.nju.campusbridge2`，采用 Stage 模型、ArkTS、ArkUI 和 State Management V2，目标 SDK 与兼容 SDK 均为 HarmonyOS 26.0.1（API 26），支持手机和平板。

## 准备工程

安装 DevEco Studio 和目标 SDK，配置 `DEVECO_SDK_HOME`、`JAVA_HOME`，确认 `java`、Node.js 24、`npm`、`ohpm`、`hvigorw` 和 `hdc` 在终端可用。模拟器选用 ARM64 系统镜像，AGenUI 1.10.0 的 HAR 只包含 ARM64 原生库。

以下命令均从 `app/` 执行。首次安装需要访问 npm、Maven Central 和 OHPM。先生成本地依赖，再让 DevEco Studio 同步工程。

```sh
npm ci --prefix tools
ohpm install
npm test --prefix tools
hvigorw assembleHap --no-daemon
```

`npm ci` 自动执行 `tools/package.json` 中的 `prepare`。修改网关地址、更新 [1.0 OpenAPI](../../openapi.yaml) 或生成模板后，用 `npm run prepare --prefix tools` 重新生成，再执行安装、测试和构建。更新 `tools/package-lock.json` 后从 `npm ci` 开始。

## 连接服务

| 需要验证的功能 | 服务和通道 |
| --- | --- |
| 发现、任务、社区、账号与积分 | [1.0 业务服务](../../core/development.md)提供 `/api/v1/` 下的 REST 接口 |
| 私信、通知与角标更新 | 同一业务服务的 `/api/v1/ws/chat` 支持 WebSocket 升级，`/api/v1/notifications/stream` 使用 SSE |
| 助手会话、执行控制、编辑区与账号设置 | 同一网关将 `/api/agent/` 转发至[助手服务](../service/development.md)，保留 `X-Window-Id` 和流式响应。代理规则见[演示环境配置](../../../deploy/test/nginx/default.conf) |

助手请求与事件格式见[助手接口指南](../api-guide.md)。验证跨窗口操作时，用两个窗口登录同一测试账号，打开同一会话。每个窗口独立生成标识。发起窗口可以追加要求或停止执行，等待答复时可在另一窗口处理其中一项。

调试包未指定网关时使用 `http://127.0.0.1:8080`。本机服务或网关监听 8080 时，在模拟器启动后执行以下命令。若宿主机监听其他端口，只替换 `rport` 末尾的端口号。连接多台设备时，在 `hdc` 后加 `-t <设备标识>`。

```sh
hdc list targets
hdc rport tcp:8080 tcp:8080
hdc fport ls
hdc install -r entry/build/default/outputs/default/entry-default-unsigned.hap
hdc shell aa start -a EntryAbility -b edu.nju.campusbridge2
```

可用 `hdc fport rm tcp:8080 tcp:8080` 移除上例的映射。设备重新连接后用 `hdc fport ls` 确认端口。只运行 1.0 服务即可独立验证传统业务。助手连接失败时保留未发出的问题，重新连接后由用户发起发送。调试包登录后可从“助手 → 历史会话 → 本地示例”查看本地事件生成的文本、卡片及按钮回调。

## 指定 HTTPS 网关与发布构建

`CAMPUSBRIDGE_API_ORIGIN` 在生成阶段读取。填写 HTTPS 源地址，省略路径和末尾斜杠。下例中的域名需要换成实际网关。

```sh
CAMPUSBRIDGE_API_ORIGIN=https://campus.example.org npm run prepare --prefix tools
ohpm install
hvigorw assembleHap -p buildMode=release --no-daemon
```

发布包缺少地址时显示配置提示。未配置签名时产物为 `entry/build/default/outputs/default/entry-default-unsigned.hap`。真机安装前在 DevEco Studio 配置签名。切回本机联调时清除该环境变量，重新执行生成、安装和调试构建。

## 工程入口与验证

- [页面与导航](../../../app/entry/src/main/ets/pages/Index.ets)管理五个主入口、详情栈和宽窗分栏。[业务会话](../../../app/entry/src/main/ets/business/session.ts)统一处理 REST 和流式请求的凭据轮换。访问令牌驻留内存，刷新令牌按网关源地址存入 Asset Store Kit。
- [业务 SDK 生成脚本](../../../app/tools/generate.mjs)校验 OpenAPI Generator CLI 7.28.0 的 SHA-256，在输入副本中规范化中文标签与操作名，通过[模板](../../../app/tools/templates/api.mustache)生成 `business/api.ts`，同时写入 `business/origin.ts`。带图表单使用 `@ohos/axios` 的 FormData 提交 JSON 部件和文件字节。
- [依赖打包脚本](../../../app/tools/package-agent.mjs)将 AG-UI Client、AG-UI Core、RxJS 和 `eventsource-parser` 打成四个本地 HAR。[HarmonyAgent](../../../app/entry/src/main/ets/agent/HarmonyAgent.ts)接入 Network Kit 流式传输，[ChatModel](../../../app/entry/src/main/ets/ui/ChatModel.ets)将消息、工具状态与 A2UI 操作交给 FluidMarkdown、AGenUI 和原生业务组件展示。
- `npm test --prefix tools` 执行严格类型检查和 Node 测试，需先安装 OHPM 依赖。测试直接读取[助手 OpenAPI](../openapi.yaml) 和[共享组件目录](../../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)，核对请求路径、方法、窗口参数、业务引用和组件适配。更新这两份文件后重新执行测试。
- 模拟器联调范围和设备限制见[鸿蒙助手接口适配评审](../../reviews/harmonyos-agent-2027-01-01.md)与[鸿蒙客户端验证记录](../../reviews/harmonyos-2026-12-26.md)。
