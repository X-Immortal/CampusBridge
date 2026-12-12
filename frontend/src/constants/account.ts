import type { Schema } from '@/api/types'

export const accountRoles = { USER: '用户', ADMIN: '管理员' } satisfies Record<NonNullable<Schema<'UserView'>['role']>, string>
export const verificationStatuses = {
  PENDING: '待审核', VERIFIED: '已认证', REJECTED: '已驳回'
} satisfies Record<NonNullable<Schema<'VerificationDetail'>['status']>, string>
export const creditLevels = {
  EXCELLENT: '极好', GREAT: '优秀', GOOD: '良好', FAIR: '一般', POOR: '较差'
} satisfies Record<NonNullable<Schema<'PublicReputation'>['creditLevel']>, string>
export const pointTransactionTypes = {
  INITIAL_VERIFICATION: '首次实名', DAILY_CHECK_IN: '每日签到', ESCROW_FREEZE: '冻结任务报酬',
  ESCROW_SETTLE: '任务结算', ESCROW_REFUND: '任务退回'
} satisfies Record<NonNullable<Schema<'PointTransactionView'>['type']>, string>
export const pointBusinessTypes = {
  VERIFICATION: '实名认证', CHECK_IN: '签到', TASK: '任务'
} satisfies Record<NonNullable<Schema<'PointTransactionView'>['bizType']>, string>
