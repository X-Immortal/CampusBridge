import type { Schema } from '@/api/types'
import { campusTimestamp, formatDeadlineMoment } from '@/composables/presentation'

type Task = Schema<'TaskDetailView'>

export function deadlineInFuture(value?: string) {
  return campusTimestamp(value) > Date.now()
}

export function canEditTask(task: Task, now = Date.now()) {
  return task.myRole === 'REQUESTER' && task.status === 'OPEN' && campusTimestamp(task.deadline) > now
    && task.candidateCount === 0
}

export function taskActions(task: Task, now = Date.now()) {
  const provider = task.myRole === 'PROVIDER'
  const requester = task.myRole === 'REQUESTER'
  const participant = (provider || requester) && !!task.providerId
  const executing = participant && task.status === 'IN_PROGRESS' && campusTimestamp(task.cancellationAt) > now
  const awaiting = participant && task.status === 'PENDING_CONFIRMATION' && campusTimestamp(task.autoConfirmAt) > now
  return {
    submit: provider && executing,
    negotiate: executing,
    extend: requester && executing,
    confirm: requester && awaiting,
    dispute: executing || awaiting,
    review: participant && task.status === 'COMPLETED'
  }
}

const day = 86_400_000

export function deliveryLimit(createdAt?: string) {
  return (createdAt ? campusTimestamp(createdAt) : Date.now()) + 30 * day
}

export function deliveryTimeError(value: string | undefined, after: string | undefined, createdAt?: string) {
  const timestamp = campusTimestamp(value)
  if (!Number.isFinite(timestamp)) return '请选择交付截止时间'
  if (timestamp <= Date.now()) return '交付截止须晚于当前时间'
  if (timestamp <= campusTimestamp(after)) return '交付截止须晚于 ' + formatDeadlineMoment(after)
  if (timestamp > deliveryLimit(createdAt)) return '交付截止不能超过发单后 30 天'
}

export function resubmissionDeadline(deadline?: string, now = Date.now()) {
  return new Date(Math.max(campusTimestamp(deadline) || 0, now + day)).toISOString()
}

export function releaseEffect(task: Pick<Task, 'rewardType' | 'rewardAmount' | 'myRole'>) {
  if (task.rewardType !== 'ONLINE') return '任务将取消，双方不能互评。'
  const refund = task.rewardAmount == null ? '冻结的积分' : task.rewardAmount + ' 积分'
  const recipient = task.myRole === 'REQUESTER' ? '你' : '发布人'
  return `任务将取消，${refund}退回给${recipient}，双方不能互评。`
}

export function disputePause(task: Task) {
  const latest = task.submissions?.[0]?.proof
  const awaiting = task.status === 'PENDING_CONFIRMATION' ||
    (task.status === 'DISPUTED' && latest && !latest.rejectedAt)
  const action = awaiting ? '自动验收' : '自动取消'
  return task.rewardType === 'ONLINE'
    ? `处理期间暂停${action}和积分结算。`
    : `处理期间，任务不会${action}。`
}

export function collaborationPeer(task: Task) {
  if (!task.providerId) return
  if (task.myRole === 'REQUESTER') {
    return { id: task.providerId, name: task.providerName, role: 'PROVIDER' as const, reputation: task.providerReputation }
  }
  if (task.myRole === 'PROVIDER') {
    return { id: task.requesterId, name: task.requesterName, role: 'REQUESTER' as const, reputation: task.requesterReputation }
  }
}

export function taskRemark(task: Task) {
  if (task.myRole === 'REQUESTER') return task.routeHint
  if (task.myRole === 'PROVIDER' && task.providerId && task.status !== 'CANCELLED') return task.routeHint
}

export function settlementNote(task: Task) {
  if (task.rewardType !== 'ONLINE' || task.rewardAmount == null) return
  switch (task.escrowStatus) {
    case 'SETTLED': return task.myRole === 'PROVIDER'
      ? `已收到 ${task.rewardAmount} 积分` : `已向接单人支付 ${task.rewardAmount} 积分`
    case 'REFUNDED': return task.myRole === 'REQUESTER'
      ? `${task.rewardAmount} 积分已退回你的账户` : `${task.rewardAmount} 积分已退回发布人`
  }
}

export function pendingRelease(task: Task, now: number) {
  if (!taskActions(task, now).negotiate) return
  return task.negotiations?.find(item => item.status === 'PENDING' && campusTimestamp(item.expiresAt) > now)
}

export function collaborationStage(task: Task, viewer: number | undefined, now: number) {
  const requester = task.myRole === 'REQUESTER'
  const pending = pendingRelease(task, now)
  switch (task.status) {
    case 'IN_PROGRESS':
      if (campusTimestamp(task.cancellationAt) <= now) return '正在取消'
      if (pending) return pending.initiatorId === viewer ? '等待对方答复' : '待处理取消申请'
      if (task.submissions?.[0]?.proof?.rejectedAt) return requester ? '等对方补交' : '待我补交'
      return requester ? '等待对方提交' : '待我完成'
    case 'PENDING_CONFIRMATION':
      if (campusTimestamp(task.autoConfirmAt) <= now) return '正在自动验收'
      return requester ? '待我验收' : '等待对方确认'
    case 'DISPUTED': return '平台处理中'
    case 'COMPLETED': return '已完成'
    case 'CANCELLED': return task.cancellationReason === 'DELIVERY_TIMEOUT' ? '超时取消' : '已取消'
  }
}

export function collaborationTiming(task: Task, viewer?: number, now = Date.now()) {
  if (task.status === 'IN_PROGRESS') {
    if (campusTimestamp(task.cancellationAt) <= now) return { deadline: '交付逾期已满 24 小时' }
    const pending = pendingRelease(task, now)
    if (pending?.expiresAt) {
      const suffix = pending.initiatorId === viewer ? ' 取消申请到期' : ' 前答复'
      const due = campusTimestamp(task.cancellationAt) < campusTimestamp(pending.expiresAt) ? task.cancellationAt : pending.expiresAt
      return { deadline: formatDeadlineMoment(due) + suffix }
    }
    if (campusTimestamp(task.deliveryDeadline) < now && task.cancellationAt) {
      return { deadline: formatDeadlineMoment(task.cancellationAt) + ' 自动取消' }
    }
    const suffix = task.submissions?.[0]?.proof?.rejectedAt ? ' 前补交' : ' 前交付'
    return { deadline: task.deliveryDeadline && formatDeadlineMoment(task.deliveryDeadline) + suffix }
  }
  if (task.status === 'PENDING_CONFIRMATION') {
    const at = task.submissions?.[0]?.proof?.submittedAt
    return { time: at && formatDeadlineMoment(at) + ' 提交' }
  }
  return {}
}
