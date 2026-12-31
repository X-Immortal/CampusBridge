import type { ContentItemView, SaveTaskDraftRequest, TaskDetailView } from './api'

export type FeedItem = Pick<ContentItemView, 'sourceId' | 'itemType' | 'title'> & Partial<ContentItemView>

export const campuses = ['仙林', '鼓楼', '浦口', '苏州'] as const
export const categories = ['ERRAND', 'AGENCY', 'TUTORING'] as const
export const rewardTypes = ['ONLINE', 'OFFLINE', 'FREE'] as const
const categoryNames: Record<string, string> = { ERRAND: '跑腿取送', AGENCY: '事务代办', TUTORING: '学习辅导' }
const rewardNames: Record<string, string> = { ONLINE: '积分支付', OFFLINE: '线下协商', FREE: '无偿互助' }
const taskStates: Record<string, string> = {
  PENDING_REVIEW: '待审核', OPEN: '招募中', IN_PROGRESS: '进行中', COMPLETED: '已完成',
  CANCELLED: '已取消', PENDING_CONFIRMATION: '待验收', DISPUTED: '平台处理中', REJECTED: '审核驳回'
}

export function codePointCount(value: string): number {
  let count = 0
  for (let i = 0; i < value.length; i++) {
    if (value.codePointAt(i)! > 0xFFFF) i++
    count++
  }
  return count
}

export function taskState(value = ''): string {
  return taskStates[value] ?? ''
}

export function category(value?: string | null): string {
  return categoryNames[value ?? ''] ?? ''
}

export function reward(type?: string | null, amount?: number | null): string {
  return type === 'ONLINE' && amount != null ? '¥' + amount : rewardNames[type ?? ''] ?? ''
}

export function mode(value = ''): string {
  return value === 'DIRECT_ACCEPT' ? '直接接单' : '需申请'
}

export function place(task: FeedItem | TaskDetailView | SaveTaskDraftRequest): string {
  return [task.campus, [task.location, task.deliveryLocation].filter(Boolean).join(' → ')].filter(Boolean).join(' · ')
}

// 业务服务的 LocalDateTime 使用校园所在时区。
export function timestamp(value?: string | null): number {
  if (!value) return NaN
  return Date.parse(/[zZ]|[+-]\d\d:\d\d$/.test(value) ? value : value + '+08:00')
}

export function clock(value?: string | null): string {
  return value ? value.slice(0, 16).replace('T', ' ') : ''
}

export function relative(value?: string | null, now = Date.now()): string {
  const minutes = Math.floor((now - timestamp(value)) / 60000)
  if (!Number.isFinite(minutes)) return ''
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return minutes + ' 分钟前'
  if (minutes < 1440) return Math.floor(minutes / 60) + ' 小时前'
  if (minutes < 10080) return Math.floor(minutes / 1440) + ' 天前'
  return clock(value).slice(0, 10)
}

export function remaining(value?: string | null, now = Date.now()): string {
  const minutes = Math.ceil((timestamp(value) - now) / 60000)
  if (!Number.isFinite(minutes)) return ''
  if (minutes <= 0) return '招募已截止'
  if (minutes < 60) return '招募还剩 ' + minutes + ' 分钟'
  if (minutes < 1440) return '招募还剩 ' + Math.floor(minutes / 60) + ' 小时'
  if (minutes < 11520) return '招募还剩 ' + Math.floor(minutes / 1440) + ' 天'
  return clock(value).slice(5) + ' 招募截止'
}

export function localTime(instant: number): string {
  return new Date(instant + 8 * 3600000).toISOString().slice(0, 16) + ':00'
}

export function pickerTime(value: Date): string {
  return new Date(value.getTime() - value.getTimezoneOffset() * 60000).toISOString().slice(0, 16) + ':00'
}

export function moment(value?: string | null, now = Date.now()): string {
  if (!value) return ''
  const date = value.slice(0, 10)
  const time = value.slice(11, 16)
  if (date === localTime(now).slice(0, 10)) return '今天 ' + time
  if (date === localTime(now + 86400000).slice(0, 10)) return '明天 ' + time
  return date.slice(5).replace('-', '/') + ' ' + time
}
