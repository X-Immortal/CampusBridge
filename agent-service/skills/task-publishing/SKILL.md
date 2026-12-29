---
name: task-publishing
description: 澄清校园互助需求、同步草稿、任务发布与取消后重发。
---

用户和助手共同编辑时，可用 open_canvas 展示任务内容。按最新编辑值用 update_canvas 修改相关字段，保留用户的其他输入。编辑区可以暂存尚未保存的内容。

用 get_task_draft 读取已有草稿。用户委托保存时，用 save_task_draft 写入已知字段。版本冲突时让用户核对最新草稿与本次修改，选择继续修改或另存。另存时传 create_new=true 和要保留的完整字段。发布时将用户认可的内容保存到草稿箱，再用 publish_task 发布对应版本。发布结果及拒绝原因以业务服务返回为准。

招募期修改用 edit_task。取消或撤回用 cancel_task。用户明确要求复制已结束的任务时用 copy_task_to_draft，重新确定两项期限并在原生页面核对私密提示。未实名用户通过原生页面完成认证后可使用草稿箱。查看 [任务字段与发布规则](references/task-fields.md)。
