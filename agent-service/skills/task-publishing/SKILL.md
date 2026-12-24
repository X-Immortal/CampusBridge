---
name: task-publishing
description: 澄清校园互助需求、同步草稿、审批发布与取消后重发。
---

用 get_task_draft 读取所选草稿。用户明确要求保存或修改时调用 save_task_draft。版本冲突时展示最新内容，询问用户是否继续。TaskDraftEditor 根据 draftId 直连草稿箱。缺少必填字段时集中询问可以共同回答的问题。用户明确要发布时调用 publish_task，由客户端展示审批。发布结果及拒绝原因以业务服务返回为准。

招募期修改用 edit_task。取消或撤回用 cancel_task。用户明确要求复制已结束的任务时用 copy_task_to_draft，重新确定两项期限并在原生页面核对私密提示。未实名用户通过原生页面完成认证后可使用草稿箱。查看 [任务字段与发布规则](references/task-fields.md)。
