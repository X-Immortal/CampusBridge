import type { Query, Schema } from '@/api/types'

export const taskCategories = {
  ERRAND: '跑腿代办', AGENCY: '委托代理', TUTORING: '学习辅导'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['category']>, string>
export const matchingModes = {
  DIRECT_ACCEPT: '直接接单', APPLICATION: '申请选人'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['matchingMode']>, string>
export const rewardTypes = {
  ONLINE: '线上支付', OFFLINE: '线下协商', FREE: '无偿互助'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['rewardType']>, string>
export const taskStatuses = {
  PENDING_REVIEW: '待审核', OPEN: '招募中', IN_PROGRESS: '进行中', COMPLETED: '已完成',
  CANCELLED: '已取消', PENDING_CONFIRMATION: '待验收', DISPUTED: '争议中', REJECTED: '审核驳回'
} satisfies Record<NonNullable<Schema<'TaskView'>['status']>, string>
export const applicationStatuses = {
  PENDING: '等待选人', ACCEPTED: '已选中', REJECTED: '未入选', WITHDRAWN: '已撤回', CANCELLED: '已取消'
} satisfies Record<NonNullable<Schema<'TaskApplicationView'>['status']>, string>
export const cancellationReasons = {
  REQUESTER_CANCELLED: '发布者取消招募', REVIEW_WITHDRAWN: '发布者撤回待审任务', RECRUITMENT_TIMEOUT: '招募超时',
  DELIVERY_TIMEOUT: '交付超时', MUTUAL_RELEASE: '双方同意解除合作', NO_FAULT_RELEASE: '平台裁决无责解除',
  BREACH_REFUND: '平台裁决违约退款', REPORT: '举报处理'
} satisfies Record<NonNullable<Schema<'TaskView'>['cancellationReason']>, string>
export const taskEvents = {
  CREATED: '提交任务', EDITED: '修改约定', APPROVED: '审核通过', REJECTED: '审核驳回', CANCELLED: '任务取消',
  EXTENDED: '延长交付期限',
  DIRECT_ACCEPTED: '直接接单', APPLICATION_ACCEPTED: '确认接单者', PROOF_SUBMITTED: '提交交付凭证',
  COMPLETION_REJECTED: '退回交付', COMPLETION_CONFIRMED: '确认交付', CONFIRMATION_TIMEOUT_COMPLETED: '超时自动确认',
  NEGOTIATION_REQUESTED: '申请解除合作', NEGOTIATION_ACCEPTED: '同意解除合作', NEGOTIATION_REJECTED: '拒绝解除合作',
  NEGOTIATION_WITHDRAWN: '撤回解除合作申请', NEGOTIATION_EXPIRED: '解除合作申请失效',
  DISPUTE_OPENED: '发起争议',
  DISPUTE_EVIDENCE_ADDED: '补充争议证据', DISPUTE_RESOLVED: '裁决争议'
} satisfies Record<NonNullable<Schema<'TaskHistoryView'>['eventType']>, string>
export const taskSorts = {
  CREATED_AT_DESC: '最新发布', OLDEST: '最早发布', DEADLINE_ASC: '截止时间最近', DEADLINE_DESC: '截止时间最远'
} satisfies Partial<Record<NonNullable<Query<'listMyTasks'>['sortBy']>, string>>
export const taskRoles = {
  REQUESTER: '发布者', PROVIDER: '接单者'
} satisfies Record<NonNullable<Query<'listMyTasks'>['role']>, string>
