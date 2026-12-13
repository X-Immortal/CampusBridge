import type { Schema } from '@/api/types'
import { fulfillmentStatuses, taskStatuses } from '@/constants/task'
import { formatDeadlineMoment, formatDeadlineStatus } from '@/composables/presentation'

type Item = Schema<'TaskOverviewItem'>

export const taskActions = {
  SELECT_PROVIDER: '去选人', SUBMIT: '去交付', RESUBMIT: '重新提交', CONFIRM: '去验收'
} satisfies Record<NonNullable<Item['nextAction']>, string>

export const taskRoles = {
  REQUESTER: '我发布的', PROVIDER: '我接的', APPLICANT: '我申请的'
} satisfies Record<NonNullable<Item['myRole']>, string>

export function taskProgress(item: Item) {
  if (item.nextAction === 'SELECT_PROVIDER') return (item.candidateCount ?? 0) + ' 人待选'
  if (item.nextAction === 'CONFIRM') return '对方已提交'
  if (item.nextAction === 'SUBMIT') return '待交付'
  if (item.nextAction === 'RESUBMIT') return '已退回'
  if (item.fulfillmentStatus === 'IN_PROGRESS') return '等' + (item.peerName || '对方') + (item.submittedAt ? '补交' : '交付')
  if (item.fulfillmentStatus === 'PENDING_CONFIRMATION') return '等发布者验收'
  if (item.fulfillmentStatus) return fulfillmentStatuses[item.fulfillmentStatus]
  if (item.taskStatus === 'OPEN' && formatDeadlineStatus(item.deadline).expired) return '招募已截止'
  if (item.myRole === 'APPLICANT') return '等待选人'
  return item.taskStatus && taskStatuses[item.taskStatus]
}

export function taskTimeLimit(item: Item) {
  if (!item.dueAt) return
  if (item.nextAction === 'SELECT_PROVIDER') return formatDeadlineMoment(item.dueAt) + ' 停止招募'
  if (item.nextAction === 'CONFIRM') return formatDeadlineMoment(item.dueAt) + ' 起可能自动验收'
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

export function publishedItem(task: Schema<'TaskListItemView'>): Item {
  const selecting = !!task.candidateCount && !formatDeadlineStatus(task.deadline).expired
  return {
    taskId: task.id, title: task.title, taskStatus: task.status, myRole: 'REQUESTER',
    fulfillmentId: task.currentFulfillmentId, fulfillmentStatus: task.fulfillmentStatus,
    peerId: task.providerId, peerName: task.providerName,
    rewardType: task.rewardType, rewardAmount: task.rewardAmount, rewardDescription: task.rewardDescription,
    candidateCount: task.candidateCount, deadline: task.deadline, dueAt: selecting ? task.deadline : undefined,
    nextAction: selecting ? 'SELECT_PROVIDER' : task.fulfillmentStatus === 'PENDING_CONFIRMATION' ? 'CONFIRM' : undefined
  }
}

export function historyItem({ task, fulfillment, myRole, peerName, submittedAt }: Schema<'MyFulfillmentView'>): Item {
  const status = fulfillment?.status
  let nextAction: Item['nextAction']
  if (status === 'IN_PROGRESS' && myRole === 'PROVIDER') nextAction = submittedAt ? 'RESUBMIT' : 'SUBMIT'
  if (status === 'PENDING_CONFIRMATION' && myRole === 'REQUESTER') nextAction = 'CONFIRM'
  return {
    taskId: task?.id, title: task?.title, myRole, peerName, submittedAt, nextAction,
    fulfillmentId: fulfillment?.id, fulfillmentStatus: status,
    peerId: myRole === 'REQUESTER' ? fulfillment?.providerId : undefined,
    rewardType: task?.rewardType, rewardAmount: task?.rewardAmount, rewardDescription: task?.rewardDescription
  }
}
