# CampusBridge 鸿蒙客户端

Stage 工程面向 HarmonyOS 26.0.1（API 26），应用标识为 `edu.nju.campusbridge2`。入口页使用 State Management V2 和 `Navigation`。默认由本地样例提供 AG-UI 事件，展示 Markdown、任务卡和按钮操作，可离线使用，无需登录。

## 构建和测试

在 Windows 中配置 DevEco Studio 的 `DEVECO_SDK_HOME`、`JAVA_HOME`、`ohpm`、`hvigorw` 及 Node.js 24。从 `app/` 运行以下命令。

```powershell
npm ci --prefix tools
ohpm install
npm test --prefix tools
hvigorw assembleHap --no-daemon
```

首次安装需要访问 npm、Maven Central 和 OHPM。第一步运行 `tools/package.json` 的 `prepare` 脚本，生成四个本地 HAR 和业务 SDK。随后可在 DevEco Studio 打开 `app/`。未配置签名时，产物为 `entry/build/default/outputs/default/entry-default-unsigned.hap`。

- `docs/openapi.yaml` 更新后，在 `app/` 运行 `npm run prepare --prefix tools`，再执行安装、测试和构建。
- `tools/generate.mjs` 校验 OpenAPI Generator CLI 7.28.0 的 SHA-256，通过 `typescript-axios` 和 `tools/templates/api.mustache` 生成 `entry/src/main/ets/business/api.ts`。中文 Tag 和带数字后缀的操作名只在生成输入副本中规范化。兼有 JSON 与 multipart 的操作使用可选文件的 multipart 签名。上传通过 `@ohos/axios` 的 FormData 发送 JSON 部件与文件字节。
- `tools/package-agent.mjs` 从 npm 锁文件对应的依赖生成 ESM 和类型声明，打成 OHPM 可安装的 HAR。OHPM 不接受 npm registry，直接转换整棵树会在 `@protobuf-ts/protoc` 和 `@types/uuid` 失败。使用 HAR 可让 Hvigor 在启用 `useNormalizedOHMUrl` 时解析模块。Agent 与传输层共用 RxJS 和 AG-UI Core。
- `npm test` 在 `tools/` 中执行严格类型检查和 Node 测试。其中隔离测试从 `entry/oh_modules` 读取 JS 入口，使用注入的编解码函数和 ID 生成函数。网络、令牌存储与原生渲染由测试替身或回调边界隔离。

## 对话链路

`ChatModel.open` 默认启动本地示例。联调入口接收同一 HTTPS 网关的源地址和已有的 threadId，调用方通过 `services(origin).tokens.login` 建立会话，或使用 Asset Store Kit 中的刷新令牌。访问令牌只驻留内存。REST 与 SSE 共享令牌轮换，已经收到事件的 Run 遇到认证错误时刷新凭据并报告错误，避免自动重复提交。

`HarmonyAgent` 使用官方 AbstractAgent 处理消息拼接、中断及状态补丁。每轮提交一条新增用户消息、一个 userAction 或一条 resume。挂起提问的文本答复转成 resume。冷启动按 timeline 顺序投影消息、表单回复与 Surface，并从 pendingInterrupt 恢复中断标识。传输层通过 Network Kit 接收字节，使用 ArkTS util 增量解码和生成 UUID，无需模拟 Fetch 环境。

`Timeline` 将 SDK 的消息变更定向投影到稳定 ID 对应的行。文本追加只修改行的 `@Trace content`。AGenUI 通过 SurfaceManager 接收 v0.9 操作，已创建的 Surface 跳过重复创建。示例允许 TaskCard、Column、Row、Text 和 Button。业务卡片通过 `AGenUI.registerComponent` 注册，动作回调只转发服务端接受的字段。

## 设备验证

优先使用 ARM64 设备。AGenUI 1.10.0 的 HAR 仅包含 ARM64 原生库，x86_64 模拟器需要匹配的原生构建。签名后验证 Network Kit 分片与取消顺序、Asset Store Kit 轮换、真实 multipart 上传、卡片绑定与点击，以及 Markdown 和 Surface 混排时的刷新范围、帧率与滚动稳定性。
