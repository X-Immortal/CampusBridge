---
name: task-publishing
description: 澄清校园互助需求、同步草稿、审批发布与取消后重发。
---

用现有草稿字段和最新用户输入梳理需求，先用 get_task_draft 读取所选草稿，用 save_task_draft 保存本轮修改。TaskDraftEditor 根据 draftId 直连草稿箱。缺少必填字段时集中询问可以共同回答的问题。用户明确要发布时调用 publish_task，由客户端展示审批。发布结果及拒绝原因以业务服务返回为准。

未实名用户通过原生页面完成认证后可使用草稿箱。查看 [任务字段与发布规则](references/task-fields.md)。
