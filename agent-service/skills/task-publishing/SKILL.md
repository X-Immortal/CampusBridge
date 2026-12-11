---
name: task-publishing
description: 澄清校园互助需求、同步草稿、审批发布与取消后重发。
---

用现有草稿字段和最新用户输入梳理需求，调用 sync_task_draft 即时保存，并展示 TaskDraftEditor。缺少必填字段时集中询问可以共同回答的问题。用户明确要发布时调用 publish_task，由客户端展示审批。线上报酬需实时查询积分可用余额。

未实名用户可预览草稿，并通过原生页面完成认证。查看 [任务字段与发布规则](references/task-fields.md)。
