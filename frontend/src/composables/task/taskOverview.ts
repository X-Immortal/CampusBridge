import type { RouteLocationResolved } from 'vue-router'
import type { Schema } from '@/api/types'
import { automaticAcceptanceAt, deliveryCancellation } from './taskState'
import { fulfillmentStatuses, taskStatuses } from '@/constants/task'
import { campusTimestamp, formatDeadlineMoment, formatDeadlineStatus, formatRelativeTime } from '@/composables/presentation'

type Item = Schema<'TaskOverviewItem'>

const pendingStatuses = {
  SELECT_PROVIDER: '待我选人', SUBMIT: '待我交付', RESUBMIT: '待我补交', CONFIRM: '待我验收', RESPOND: '待我答复'
} satisfies Record<NonNullable<Item['nextAction']>, string>

export function taskPeer(item: Item) {
  if (item.peerName) return (item.myRole === 'REQUESTER' ? '接单人 ' : '发布人 ') + item.peerName
  if (item.myRole === 'APPLICANT') return '我申请的'
  return item.myRole === 'PROVIDER' ? '我接的' : '我发布的'
}

function awaitingCancellation(deadline?: string) {
  return campusTimestamp(deliveryCancellation(deadline)) <= Date.now()
}

export function taskProgress(item: Item) {
  if (item.nextAction === 'SELECT_PROVIDER' && item.candidateCount) return item.candidateCount + ' 人待选'
  if (item.nextAction) return pendingStatuses[item.nextAction]
  if (item.fulfillmentStatus === 'IN_PROGRESS') {
    if (awaitingCancellation(item.deliveryDeadline)) return '正在取消'
    return item.submittedAt ? '等待补交' : '等待交付'
  }
  if (item.fulfillmentStatus === 'PENDING_CONFIRMATION') return '等待验收'
  if (item.fulfillmentStatus === 'DISPUTED') return '等待裁决'
  if (item.fulfillmentStatus) return fulfillmentStatuses[item.fulfillmentStatus]
  if (item.taskStatus === 'OPEN' && formatDeadlineStatus(item.deadline).expired) return '招募已截止'
  if (item.myRole === 'APPLICANT') return '等待选人'
  return item.taskStatus && taskStatuses[item.taskStatus]
}

interface TaskSchedule {
  context?: string
  accent?: 'warning'
  deadline?: string
}

export function taskSchedule(item: Item): TaskSchedule {
  if (item.fulfillmentStatus === 'PENDING_CONFIRMATION') {
    const autoAt = item.dueAt ?? automaticAcceptanceAt({
      status: item.fulfillmentStatus, confirmationTimeoutRemindedAt: item.confirmationTimeoutRemindedAt
    })
    return {
      context: item.submittedAt && formatDeadlineMoment(item.submittedAt) + ' 提交',
      deadline: autoAt && formatDeadlineMoment(autoAt) + ' 起可能自动验收'
    }
  }
  if (item.fulfillmentStatus === 'IN_PROGRESS') {
    const reply = item.nextAction === 'RESPOND' && item.dueAt ? formatDeadlineMoment(item.dueAt) + ' 前答复' : undefined
    const cancelAt = deliveryCancellation(item.deliveryDeadline)
    if (cancelAt) {
      if (campusTimestamp(cancelAt) <= Date.now()) return { deadline: '交付逾期已满 7 天' }
      const cancellation = formatDeadlineMoment(cancelAt) + ' 自动取消'
      return {
        context: reply ? '已过交付时间，' + cancellation : '已过交付时间',
        accent: 'warning', deadline: reply ?? cancellation
      }
    }
    const delivery = item.deliveryDeadline && formatDeadlineMoment(item.deliveryDeadline) + (item.submittedAt ? ' 前补交' : ' 前交付')
    if (reply) return { context: delivery, deadline: reply }
    if (item.nextAction === 'RESUBMIT') return { context: '上次提交已退回', accent: 'warning', deadline: delivery }
    return { deadline: delivery }
  }
  if (item.taskStatus === 'OPEN' || item.nextAction === 'SELECT_PROVIDER') {
    const cutoff = item.deadline ?? item.dueAt
    const deadline = cutoff && !formatDeadlineStatus(cutoff).expired ? formatDeadlineMoment(cutoff) + ' 停止招募' : undefined
    return { deadline }
  }
  return {}
}

export function taskRecordTime(time?: string, event = '更新') {
  if (time) return formatRelativeTime(time) + ' ' + event
}

export function canExpandCollaboration() {
  return !window.matchMedia('(max-width: 580px)').matches
}

export function isCollaborationLocation(route: Pick<RouteLocationResolved, 'name' | 'params' | 'query'>, id?: number) {
  if (!id) return false
  if (route.name === 'my-tasks') return route.query.collaboration === String(id)
  return route.name === 'fulfillment-detail' && route.params.fulfillmentId === String(id)
}

export function taskDestination(taskId?: number, fulfillmentId?: number) {
  if (fulfillmentId) return { name: 'fulfillment-detail', params: { fulfillmentId } }
  if (taskId) return { name: 'task-detail', params: { taskId } }
}

export function taskNoticeDestination(notice: Schema<'NotificationView'>) {
  const { relatedId: id, relatedType, type } = notice
  if (!id || notice.targetUnavailable) return
  if (relatedType === 'TASK') {
    return type === 'APPLICATION_CREATED'
      ? { name: 'task-candidates', params: { taskId: id }, query: { applicant: notice.actor?.id } }
      : taskDestination(id)
  }
  if (relatedType !== 'FULFILLMENT') return
  const focus = type === 'PROOF_SUBMITTED' || type === 'CONFIRMATION_TIMEOUT_REMINDER' ? 'delivery'
    : type === 'COMPLETION_REJECTED' ? 'revision' : type === 'REVIEW_RECEIVED' ? 'reviews' : undefined
  return {
    name: 'fulfillment-detail', params: { fulfillmentId: id },
    query: { negotiation: notice.negotiationId ?? undefined, focus }
  }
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
    candidateCount: task.candidateCount, deadline: task.deadline, updatedAt: task.updatedAt, dueAt: selecting ? task.deadline : undefined,
    nextAction: selecting ? 'SELECT_PROVIDER' : task.fulfillmentStatus === 'PENDING_CONFIRMATION' ? 'CONFIRM' : undefined
  }
}

export function historyItem({ task, fulfillment, myRole, peerName, submittedAt, confirmationTimeoutRemindedAt }: Schema<'MyFulfillmentView'>): Item {
  const status = fulfillment?.status
  let nextAction: Item['nextAction']
  if (status === 'IN_PROGRESS' && myRole === 'PROVIDER' && !awaitingCancellation(fulfillment?.deliveryDeadline)) {
    nextAction = submittedAt ? 'RESUBMIT' : 'SUBMIT'
  }
  if (status === 'PENDING_CONFIRMATION' && myRole === 'REQUESTER') nextAction = 'CONFIRM'
  return {
    taskId: task?.id, title: task?.title, myRole, peerName, submittedAt, nextAction,
    deliveryDeadline: fulfillment?.deliveryDeadline,
    confirmationTimeoutRemindedAt,
    fulfillmentId: fulfillment?.id, fulfillmentStatus: status,
    peerId: myRole === 'REQUESTER' ? fulfillment?.providerId : undefined,
    rewardType: task?.rewardType, rewardAmount: task?.rewardAmount, rewardDescription: task?.rewardDescription
  }
}
