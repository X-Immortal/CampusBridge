import type { Schema } from '@/api/types'

export const notificationTypes = {
  ACCOUNT_DISABLED: '账号封禁', ACCOUNT_ENABLED: '账号解禁',
  APPLICATION_ACCEPTED: '申请通过', APPLICATION_CREATED: '收到申请', APPLICATION_REJECTED: '申请未入选',
  COMPLETION_CONFIRMED: '交付确认', COMPLETION_REJECTED: '交付退回',
  CONFIRMATION_TIMEOUT_COMPLETED: '自动确认交付', CONFIRMATION_TIMEOUT_REMINDER: '验收提醒',
  CONTENT_REVIEWED: '内容审核', DIRECT_ACCEPTED: '任务被接单', DISPUTE_OPENED: '发起争议',
  DISPUTE_RESOLVED: '争议裁决', FULFILLMENT_COMPLETED: '履约完成', OPEN_TIMEOUT_CANCELLED: '招募超时',
  OPEN_TIMEOUT_REMINDER: '招募到期提醒', POST_REPLY: '收到回复', PROOF_SUBMITTED: '提交交付凭证',
  NEGOTIATION_REQUESTED: '协商申请', NEGOTIATION_ACCEPTED: '协商达成', NEGOTIATION_REJECTED: '协商被拒绝',
  NEGOTIATION_WITHDRAWN: '协商撤回', NEGOTIATION_EXPIRED: '协商失效', DELIVERY_TIMEOUT_CANCELLED: '交付超时取消',
  DELIVERY_REMINDER: '交付提醒', DELIVERY_OVERDUE: '交付逾期', DELIVERY_CANCELLATION_REMINDER: '超时取消提醒',
  PROVIDER_WITHDRAWN: '接单者退出', REPLY_PINNED: '回复被置顶', REPORT_RESOLVED: '举报处理',
  REVIEW_RECEIVED: '收到评价', USER_FOLLOWED: '新增关注', VERIFICATION_REVIEWED: '实名审核', WELCOME: '欢迎加入'
} satisfies Record<NonNullable<Schema<'NotificationView'>['type']>, string>
export const notificationTargets = {
  USER: '用户', VERIFICATION: '实名认证', POST: '帖子', TASK: '任务', FULFILLMENT: '履约',
  DISPUTE: '争议', REVIEW: '评价', REPORT: '举报', CONTENT_REVIEW: '内容审核'
} satisfies Record<NonNullable<Schema<'NotificationView'>['relatedType']>, string>
export const messageTypes = {
  TEXT: '文字', IMAGE: '图片'
} satisfies Record<NonNullable<Schema<'MessageView'>['type']>, string>
