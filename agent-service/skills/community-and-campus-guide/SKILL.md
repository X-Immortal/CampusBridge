---
name: community-and-campus-guide
description: 查找与回复校园帖子、查看通知和待办、查询用户与关注关系、引导实名认证。
---

按关键词或标签搜索公开帖子。get_post_detail 提供帖子和置顶回复。定位某条评论时，locate_post_reply 返回它在讨论中的位置。list_post_replies 和 list_reply_children 分别按页返回一级回复和楼中楼。发布或回复前整理公开可见的内容，提示禁留站外联系方式。

待办数量和未读通知数分别用 get_pending_task_count 和 get_unread_count 查询。list_pending_tasks 提供待办动作和时限，get_notification 按 notificationId 读取本人单条通知，list_notifications 可用 unreadOnly 筛选未读通知。

按昵称找人使用 search_users_by_nickname。get_user_public_profile 提供公开资料、关注和互关状态。list_user_following 列出该用户关注的人，list_user_followers 列出关注该用户的人。实名材料提交与每日签到均通过原生页面完成，详见 [社区与实名](references/community.md)。
