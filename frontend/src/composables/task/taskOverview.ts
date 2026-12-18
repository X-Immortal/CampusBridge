import type { RouteLocationResolved } from 'vue-router'
import type { Schema } from '@/api/types'
import { taskStatuses } from '@/constants/task'
import { campusTimestamp, formatDeadlineMoment, formatDeadlineStatus, formatRelativeTime } from '@/composables/presentation'

type Item = Schema<'TaskOverviewItem'>

const pendingStatuses = {
  SELECT_PROVIDER: '待我选人', SUBMIT: '待我交付', RESUBMIT: '待我补交', CONFIRM: '待我验收', RESPOND: '待我答复'
} satisfies Record<NonNullable<Item['nextAction']>, string>

export function taskPeer(item: Item) {
  if (item.peerName) return (item.myRole === 'REQUESTER' ? '接单人 ' : '发布人 ') + item.peerName
  return item.myRole === 'PROVIDER' ? '我接的' : '我发布的'
}

export function taskProgress(item: Item) {
  if (item.nextAction === 'SELECT_PROVIDER' && item.candidateCount) return item.candidateCount + ' 人待选'
  if (item.nextAction) return pendingStatuses[item.nextAction]
  if (item.taskStatus === 'OPEN' && formatDeadlineStatus(item.deadline).expired) return '招募已截止'
  return item.taskStatus && taskStatuses[item.taskStatus]
}

interface TaskSchedule {
  context?: string
  accent?: 'warning'
  deadline?: string
}

export function taskSchedule(item: Item): TaskSchedule {
  if (item.nextAction === 'CONFIRM') {
    return {
      context: item.submittedAt && formatDeadlineMoment(item.submittedAt) + ' 提交',
      deadline: item.dueAt && formatDeadlineMoment(item.dueAt) + ' 自动验收'
    }
  }
  if (item.taskStatus === 'IN_PROGRESS') {
    const reply = item.nextAction === 'RESPOND' && item.dueAt ? formatDeadlineMoment(item.dueAt) + ' 前答复' : undefined
    const cancelAt = campusTimestamp(item.deliveryDeadline) < Date.now() && item.cancellationAt
    if (cancelAt) {
      if (campusTimestamp(cancelAt) <= Date.now()) return { deadline: '交付逾期已满 24 小时' }
      const cancellation = formatDeadlineMoment(cancelAt) + ' 自动取消'
      return {
        context: reply ? '已过交付时间，' + cancellation : '已过交付时间',
        accent: 'warning', deadline: reply ?? cancellation
      }
    }
    const delivery = item.deliveryDeadline && formatDeadlineMoment(item.deliveryDeadline) + (item.nextAction === 'RESUBMIT' ? ' 前补交' : ' 前交付')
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
  if (route.name === 'my-tasks') return route.query.expandedTask === String(id)
  return route.name === 'task-detail' && route.params.taskId === String(id)
}

export function taskDestination(taskId?: number) {
  if (taskId) return { name: 'task-detail', params: { taskId } }
}

export function taskNoticeDestination(notice: Schema<'NotificationView'>) {
  const { relatedId: taskId, type, applicationId, negotiationId, proofId } = notice
  if (!taskId || notice.targetUnavailable || notice.relatedType !== 'TASK') return
  if (type === 'APPLICATION_CREATED') {
    return { name: 'task-candidates', params: { taskId }, query: { application: applicationId ?? undefined } }
  }
  if (negotiationId || proofId || type === 'REVIEW_RECEIVED') {
    return {
      name: 'task-detail', params: { taskId },
      query: { negotiation: negotiationId ?? undefined, proof: proofId ?? undefined, focus: type === 'REVIEW_RECEIVED' ? 'reviews' : undefined }
    }
  }
  return taskDestination(taskId)
}

export function recordItem(task: Schema<'TaskListItemView'>, role: NonNullable<Item['myRole']>): Item {
  const owner = role === 'REQUESTER'
  return {
    taskId: task.id, title: task.title, taskStatus: task.status, myRole: role,
    peerId: owner ? task.providerId : task.requesterId, peerName: owner ? task.providerName : task.requesterName,
    rewardType: task.rewardType, rewardAmount: task.rewardAmount, rewardDescription: task.rewardDescription,
    candidateCount: task.candidateCount, deadline: task.deadline, deliveryDeadline: task.deliveryDeadline, updatedAt: task.updatedAt
  }
}
