import type { Schema } from '@/api/types'
import { fulfillmentStatuses, taskStatuses } from '@/constants/task'
import { formatDeadlineStatus, formatShortDateTime } from '@/composables/presentation'

type Item = Schema<'TaskOverviewItem'>

export const taskActions = {
  SELECT_PROVIDER: '选人', SUBMIT: '提交完成说明', RESUBMIT: '重新提交', CONFIRM: '验收'
} satisfies Record<NonNullable<Item['nextAction']>, string>

export const taskRoles = {
  REQUESTER: '我发布的', PROVIDER: '我接的', APPLICANT: '我申请的'
} satisfies Record<NonNullable<Item['myRole']>, string>

export function taskProgress(item: Item) {
  if (item.nextAction === 'SELECT_PROVIDER') return (item.candidateCount ?? 0) + ' 人待选'
  if (item.nextAction === 'CONFIRM') return '对方已提交'
  if (item.nextAction === 'SUBMIT') return '待交付'
  if (item.nextAction === 'RESUBMIT') return '已退回'
  if (item.fulfillmentStatus === 'IN_PROGRESS') return item.submittedAt ? '等对方补交' : '等对方交付'
  if (item.fulfillmentStatus === 'PENDING_CONFIRMATION') return '等发布者验收'
  if (item.fulfillmentStatus) return fulfillmentStatuses[item.fulfillmentStatus]
  if (item.taskStatus === 'OPEN' && formatDeadlineStatus(item.deadline).expired) return '招募已截止'
  if (item.myRole === 'APPLICANT') return '等待选人'
  return item.taskStatus && taskStatuses[item.taskStatus]
}

export function taskTimeLimit(item: Item) {
  if (!item.dueAt) return
  if (item.nextAction === 'SELECT_PROVIDER') return formatDeadlineStatus(item.dueAt).text
  if (item.nextAction === 'CONFIRM') return formatShortDateTime(item.dueAt) + ' 起可能自动验收'
}

export function taskDestination(taskId?: number, fulfillmentId?: number) {
  if (fulfillmentId) return { name: 'fulfillment-detail', params: { fulfillmentId } }
  if (taskId) return { name: 'task-detail', params: { taskId } }
}

export function applicationDestination(item: Schema<'MyTaskApplicationView'>) {
  const { task, application } = item
  const selected = application?.status === 'ACCEPTED' && task?.providerId && task.providerId === application.applicantId
  return taskDestination(task?.id, selected ? task.currentFulfillmentId : undefined)
}

export function historyAction(item: Schema<'MyFulfillmentView'>) {
  const status = item.fulfillment?.status
  if (status === 'IN_PROGRESS' && item.myRole === 'PROVIDER') return item.submittedAt ? '重新提交' : '去交付'
  if (status === 'PENDING_CONFIRMATION' && item.myRole === 'REQUESTER') return '去验收'
  if (status === 'DISPUTED') return '查看争议'
  return '查看记录'
}
