import type { Schema } from '@/api/types'

export const reportTargets = {
  TASK: '任务', POST: '帖子', REPLY: '评论', USER: '用户', MESSAGE: '私信'
} satisfies Record<NonNullable<Schema<'CreateReport'>['targetType']>, string>
export const reportStatuses = {
  PENDING: '待处理', DISMISSED: '举报驳回', PUNISHED: '已处分'
} satisfies Record<NonNullable<Schema<'ReportView'>['status']>, string>
export const myReportStatuses = {
  PENDING: '待处理', PUNISHED: '举报成立', DISMISSED: '举报未成立'
} satisfies Record<NonNullable<Schema<'MyReport'>['status']>, string>
export const reportSeverities = {
  MODERATE: '一般', SEVERE: '严重'
} satisfies Record<Schema<'PunishReportRequest'>['severity'], string>
export const contentReviewStatuses = {
  PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回', CANCELLED: '已撤销'
} satisfies Record<NonNullable<Schema<'ReviewTicketView'>['status']>, string>
export const disputeStatuses = {
  OPEN: '处理中', RESOLVED: '已裁决'
} satisfies Record<NonNullable<Schema<'TaskDisputeView'>['status']>, string>
export const disputeRulings = {
  NO_FAULT_RELEASE: '双方均无过错，任务已取消',
  FAVOR_PROVIDER: '接单人已完成任务', PROVIDER_BREACH: '接单人违约，任务已取消',
  REQUESTER_BREACH_SETTLED: '发布人违约，接单人已完成任务',
  REQUESTER_BREACH_REFUNDED: '发布人违约，任务已取消'
} satisfies Record<Schema<'ResolveDisputeRequest'>['ruling'], string>
export const moderationActions = {
  DISMISSED: '举报驳回', PUNISHED: '已处分'
} satisfies Record<NonNullable<Schema<'ModerationDecisionView'>['action']>, string>
export const dashboardTodos = {
  VERIFICATION: '实名审核', CONTENT_REVIEW: '内容审核', REPORT: '举报处理', DISPUTED_TASK: '履约争议'
} satisfies Record<NonNullable<Schema<'DashboardTodo'>['type']>, string>
