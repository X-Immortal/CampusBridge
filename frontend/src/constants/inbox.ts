import type { Schema } from '@/api/types'

export const notificationTypes = {
  ACCOUNT_DISABLED: '账号封禁', ACCOUNT_ENABLED: '账号解禁',
  APPLICATION_ACCEPTED: '申请通过', APPLICATION_CREATED: '收到申请', APPLICATION_REJECTED: '申请未入选',
  COMPLETION_CONFIRMED: '验收通过', COMPLETION_REJECTED: '退回修改',
  CONFIRMATION_TIMEOUT_COMPLETED: '自动验收', CONFIRMATION_TIMEOUT_REMINDER: '验收提醒',
  CONTENT_REVIEWED: '内容审核', DIRECT_ACCEPTED: '任务被接单', DISPUTE_OPENED: '申请平台介入',
  DISPUTE_RESOLVED: '平台处理结果', TASK_CANCELLED: '任务取消', OPEN_TIMEOUT_CANCELLED: '招募超时',
  APPLICATION_CANCELLED: '申请取消', POST_REPLY: '评论与回复', PROOF_SUBMITTED: '提交完成说明',
  NEGOTIATION_REQUESTED: '申请取消任务', NEGOTIATION_ACCEPTED: '同意取消任务', NEGOTIATION_REJECTED: '拒绝取消任务',
  NEGOTIATION_WITHDRAWN: '撤回取消申请', NEGOTIATION_EXPIRED: '取消申请失效', DELIVERY_TIMEOUT_CANCELLED: '交付超时取消',
  DELIVERY_REMINDER: '交付提醒', DELIVERY_OVERDUE: '交付逾期', DELIVERY_EXTENDED: '交付延期',
  REPLY_PINNED: '评论被置顶', REPORT_RESOLVED: '举报处理',
  REVIEW_RECEIVED: '收到评价', USER_FOLLOWED: '新增关注', VERIFICATION_REVIEWED: '实名审核', WELCOME: '欢迎加入'
} satisfies Record<NonNullable<Schema<'NotificationView'>['type']>, string>
export const notificationTargets = {
  USER: '用户', VERIFICATION: '实名认证', POST: '帖子', TASK: '任务',
  DISPUTE: '平台介入', REVIEW: '评价', REPORT: '举报', CONTENT_REVIEW: '内容审核'
} satisfies Record<NonNullable<Schema<'NotificationView'>['relatedType']>, string>
export const messageTypes = {
  TEXT: '文字', IMAGE: '图片'
} satisfies Record<NonNullable<Schema<'MessageView'>['type']>, string>
