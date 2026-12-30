# CampusBridge 2.0 上下文工程设计

**版本：** 1.5 · **更新日期：** 2026-12-31

用户能回看完整协作过程，模型每次获得与当前请求相关的内容。会话与执行控制见[总体架构](../architecture.md#43-会话交互与工具授权)。

## 1. 会话历史与模型输入

LangGraph [Checkpointer](https://docs.langchain.com/oss/python/langgraph/persistence) 保存会话中的原始消息、工具结果和执行进度。摘要和检索结果用于组织模型输入。授权参数、记录编号与版本取自对应的调用和业务记录。

| 来源 | 进入模型上下文的方式 |
| --- | --- |
| 公共指令与工具定义 | 保持前缀稳定。Anthropic 模型通过 `AnthropicPromptCachingMiddleware` 标记缓存位置，其他供应商沿用各自的缓存机制 |
| 近期对话与工具调用 | 保留完整的调用和结果配对。运行中追加的消息在下一次推理前进入上下文 |
| [业务对象引用](../api-guide.md#21-业务对象引用) | Middleware 将每条用户消息所附的引用按原顺序提供给模型，保留各对象的类型、编号、所属记录及适用的所见版本 |
| Canvas | Middleware 按 `surfaceId` 将本次输入所附的完整绑定数据和修订号提供给模型，反映用户交互时所见的内容。后续修改以工具回执为依据，模型可用 `get_canvas` 查询最新版本 |
| 领域知识 | Deep Agents [`SkillsMiddleware`](https://reference.langchain.com/python/deepagents/middleware/skills/SkillsMiddleware) 提供技能索引，模型通过 `FilesystemMiddleware` 的 `read_file` 按需读取只读的 `SKILL.md` 和参考资料 |
| 长期记忆 | 检索与当前请求相关的偏好和经历。身份凭据及授权设置留在执行层 |

## 2. 长对话的分段压缩

先为回复和工具调用预留空间。以模型可用上下文的高水位作为整理触发点，低水位作为整理后的输入目标。两次整理之间复用已确定的摘要边界，减少每轮移动历史窗口造成的缓存失效。

1. **精简旧工具结果**。LangChain [`ContextEditingMiddleware`](https://reference.langchain.com/python/langchain/agents/middleware/context_editing/ContextEditingMiddleware) 的 `ClearToolUsesEdit` 按上下文预算精简较早的工具结果。模型输入保留近期结果的正文，以及每次调用与结果的对应关系。
2. **滚动摘要**。整理后仍超预算时，由 Deep Agents [`SummarizationMiddleware`](https://reference.langchain.com/python/deepagents/middleware/summarization/create_summarization_middleware) 调用同一主模型，把上次摘要与新移出的完整对话段合并。摘要保留目标、约束、更正、已执行的动作、相关引用和未完成的请求。沿用中间件记录的覆盖位置与摘要，原消息留在会话状态中。
3. **继续推理**。后续请求使用已有摘要和边界之后的完整消息组。摘要失败时，本轮直接向客户端报告错误并结束，已保存的历史和办理结果仍可查看。

如中间件归档被压缩的原文，归档按账号和会话隔离，沿用会话的访问与删除规则。技能资料与用户会话分别存放。

例如用户先比较多条跑腿任务，后来只问“第二条现在还招人吗”。列表引用帮助定位当时排在第二位的任务，工具查询 1.0 获取当前招募状态，原列表仍可在会话中回看。

## 3. 个性化与按需检索

[Mem0 OSS 与 `pgvector`](https://docs.mem0.ai/components/vectordbs/dbs/pgvector) 管理同一组自然语言记忆。账号标识来自认证上下文，读写和检索都限定在该账号。用户可以在设置中查看、修正、删除条目。当前明确要求优先于过往记忆。

- **写入**。开启长期记忆后，服务端将用户发言交给 Mem0。提取模型按[个性化协助](../srs.md#43-个性化与多层记忆)的目标和提取指令，结合语境判断哪些信息值得跨会话保留。
- **召回**。按本次用户文字自动检索相关记忆，结果可在连续的工具循环中复用。运行中追加文字后，下一次推理按最新输入重新检索。推理中出现新线索时，模型还可主动检索。例如见到一位候选人后，再查看用户提过的合作经历。当前申请与评价由业务工具查询。
- **纠正和删除**。按条目更新或删除，并使相关召回缓存失效。后续检索使用更新后的结果。用户清除记忆时一并处理可能让旧信息再次进入召回的派生数据。

## 4. 策略验证

使用同一组长对话检查更正是否生效、原列表能否定位、工具调用与结果是否配对、已完成的写入能否准确辨认，以及冷启动后能否回看完整历史。结合输入 Token、缓存命中率和延迟调整触发阈值、保留量与旧工具结果清理范围。
