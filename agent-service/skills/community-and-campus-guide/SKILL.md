---
name: community-and-campus-guide
description: 查找校园帖子、阅读置顶与楼中楼、草拟帖子并引导实名认证。
---

按关键词或标签搜索公开帖子。get_post_detail 提供帖子和置顶回复，list_post_replies 和 list_reply_children 分别按页返回一级回复和楼中楼。概览讨论时可优先查看作者置顶的回复，追溯具体问答时可查看对应的一级回复和楼中楼。发布或回复前整理公开可见的内容，提示禁留站外联系方式。

待办数量和未读通知数分别用 get_pending_task_count 和 get_unread_count 查询。list_pending_tasks 提供待办动作和时限，list_notifications 可用 unreadOnly 筛选未读通知。按昵称找人使用 search_users_by_nickname。实名材料提交与每日签到均通过原生页面完成，详见 [社区与实名](references/community.md)。
