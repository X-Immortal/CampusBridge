import type { Query, Schema } from '@/api/types'

export const taskCategories = {
  ERRAND: '跑腿取送', AGENCY: '事务代办', TUTORING: '学习辅导'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['category']>, string>
export const matchingModes = {
  DIRECT_ACCEPT: '直接接单', APPLICATION: '需申请'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['matchingMode']>, string>
export const rewardTypes = {
  ONLINE: '积分支付', OFFLINE: '线下协商', FREE: '无偿互助'
} satisfies Record<NonNullable<Schema<'CreateTaskRequest'>['rewardType']>, string>
export const taskStatuses = {
  PENDING_REVIEW: '待审核', OPEN: '招募中', IN_PROGRESS: '进行中', COMPLETED: '已完成',
  CANCELLED: '已取消', PENDING_CONFIRMATION: '待验收', DISPUTED: '平台处理中', REJECTED: '审核驳回'
} satisfies Record<NonNullable<Schema<'TaskView'>['status']>, string>
export const applicationStatuses = {
  PENDING: '等待选人', ACCEPTED: '已选中', REJECTED: '未入选', WITHDRAWN: '已撤回', CANCELLED: '已取消'
} satisfies Record<NonNullable<Schema<'TaskApplicationView'>['status']>, string>
export const cancellationReasons = {
  REQUESTER_CANCELLED: '发布人取消招募', REVIEW_WITHDRAWN: '发布人撤回待审任务', RECRUITMENT_TIMEOUT: '招募超时',
  DELIVERY_TIMEOUT: '交付超时', MUTUAL_RELEASE: '双方同意取消任务', NO_FAULT_RELEASE: '双方均无过错，平台已取消任务',
  BREACH_REFUND: '平台认定违约，任务已取消', REPORT: '举报处理'
} satisfies Record<NonNullable<Schema<'TaskView'>['cancellationReason']>, string>
export const taskEvents = {
  CREATED: '发布任务', EDITED: '修改约定', APPROVED: '审核通过', REJECTED: '审核驳回', CANCELLED: '任务取消',
  EXTENDED: '延长交付期限',
  DIRECT_ACCEPTED: '直接接单', APPLICATION_ACCEPTED: '确认接单人', PROOF_SUBMITTED: '提交完成说明',
  COMPLETION_REJECTED: '退回修改', COMPLETION_CONFIRMED: '确认验收', CONFIRMATION_TIMEOUT_COMPLETED: '系统自动验收',
  NEGOTIATION_REQUESTED: '申请取消任务', NEGOTIATION_ACCEPTED: '同意取消任务', NEGOTIATION_REJECTED: '拒绝取消任务',
  NEGOTIATION_WITHDRAWN: '撤回取消申请', NEGOTIATION_EXPIRED: '取消申请已失效',
  DISPUTE_OPENED: '申请平台介入',
  DISPUTE_EVIDENCE_ADDED: '补充材料', DISPUTE_RESOLVED: '平台已处理'
} satisfies Record<NonNullable<Schema<'TaskHistoryView'>['eventType']>, string>
export const taskSorts = {
  CREATED_AT_DESC: '最新发布', OLDEST: '最早发布', DEADLINE_ASC: '截止时间最近', DEADLINE_DESC: '截止时间最远'
} satisfies Partial<Record<NonNullable<Query<'listMyTasks'>['sortBy']>, string>>
export const taskRoles = {
  REQUESTER: '发布人', PROVIDER: '接单人'
} satisfies Record<NonNullable<Query<'listMyTasks'>['role']>, string>
