import type { Schema } from '@/api/types'
import { campusTimestamp, formatDeadlineMoment } from '@/composables/presentation'

type Fulfillment = Schema<'TaskFulfillmentView'>

export function deadlineInFuture(value?: string) {
  return campusTimestamp(value) > Date.now()
}

export function isFulfillmentParticipant(fulfillment: Fulfillment, userId?: number) {
  return userId !== undefined && (fulfillment.requesterId === userId || fulfillment.providerId === userId)
}

export function fulfillmentActions(fulfillment: Fulfillment, userId?: number) {
  const participant = isFulfillmentParticipant(fulfillment, userId)
  const provider = participant && fulfillment.providerId === userId
  const requester = participant && fulfillment.requesterId === userId
  const executing = fulfillment.status === 'IN_PROGRESS'
  const awaiting = fulfillment.status === 'PENDING_CONFIRMATION'
  return {
    submit: provider && executing,
    negotiate: participant && executing,
    confirm: requester && awaiting,
    reject: requester && awaiting,
    dispute: participant && (executing || awaiting),
    review: participant && fulfillment.status === 'COMPLETED'
  }
}

const day = 86_400_000

export function deliveryLimit(createdAt?: string) {
  return (createdAt ? campusTimestamp(createdAt) : Date.now()) + 30 * day
}

export function deliveryTimeError(value: string | undefined, after: string | undefined, createdAt?: string) {
  const timestamp = campusTimestamp(value)
  if (!Number.isFinite(timestamp)) return '请选择交付截止时间'
  if (timestamp <= Date.now() || timestamp <= campusTimestamp(after)) {
    return createdAt ? '请选择晚于当前时间和原交付期限的时间' : '交付截止须晚于当前时间和招募截止'
  }
  if (timestamp > deliveryLimit(createdAt)) return '交付截止不能超过发单后 30 天'
}

export function resubmissionDeadline(deadline?: string) {
  return new Date(Math.max(campusTimestamp(deadline) || 0, Date.now() + day)).toISOString()
}

export function deliveryCancellation(deadline?: string, now = Date.now()) {
  const due = campusTimestamp(deadline)
  if (Math.floor(now / 1000) * 1000 > due) return new Date(due + 7 * day).toISOString()
}

export function releaseEffect(task: Schema<'PublicTaskSummary'>, at = Date.now()) {
  const online = task.rewardType === 'ONLINE'
  if (campusTimestamp(task.deadline) > at) return online ? '恢复招募，线上报酬继续冻结' : '恢复招募'
  return online ? '取消任务，线上报酬原路退回' : '取消任务'
}

export function automaticAcceptanceAt(fulfillment: Fulfillment) {
  if (fulfillment.status !== 'PENDING_CONFIRMATION') return undefined
  const reminded = campusTimestamp(fulfillment.confirmationTimeoutRemindedAt)
  return Number.isFinite(reminded) ? new Date(reminded + 24 * 3_600_000).toISOString() : undefined
}

export function fulfillmentPeer(record: Fulfillment, task: Schema<'TaskListItemView'> | undefined, viewer?: number) {
  if (!isFulfillmentParticipant(record, viewer)) return
  if (record.requesterId === viewer) {
    return {
      id: record.providerId, name: record.providerName, role: 'PROVIDER' as const,
      reputation: record.providerId === task?.providerId ? task?.providerReputation : undefined
    }
  }
  return { id: record.requesterId, name: record.requesterName ?? task?.requesterName, role: 'REQUESTER' as const, reputation: task?.requesterReputation }
}

export function settlementNote(task?: Schema<'PublicTaskSummary'>, status?: Fulfillment['status']) {
  if (task?.rewardType !== 'ONLINE' || task.rewardAmount == null || !status || status === 'WITHDRAWN') return
  if (status === 'COMPLETED') return '已结算给接单者 ' + task.rewardAmount + ' 积分'
  if (status === 'TERMINATED') return '已退回发布者 ' + task.rewardAmount + ' 积分'
  return '已托管 ' + task.rewardAmount + ' 积分'
}

export function settlementCredits(entries: Schema<'CreditHistoryView'>[], id: number, disputeId?: number) {
  return entries.filter(entry => entry.changeValue != null && (
    (entry.sourceType === 'FULFILLMENT' && entry.sourceId === id)
    || (entry.sourceType === 'DISPUTE' && disputeId != null && entry.sourceId === disputeId)
  ))
}

export function collaborationStage(detail: Schema<'FulfillmentDetailView'>, viewer: number | undefined, now: number) {
  const record = detail.fulfillment
  const requester = viewer === record?.requesterId
  const pending = detail.negotiations?.find(item => item.status === 'PENDING')
  const revision = !!detail.submissions?.[0]?.proof?.rejectedAt
  const cancellation = deliveryCancellation(record?.deliveryDeadline, now)
  switch (record?.status) {
    case 'IN_PROGRESS':
      if (cancellation && campusTimestamp(cancellation) <= now) return '正在取消'
      if (pending) return pending.initiatorId === viewer ? '等对方答复' : '待我答复'
      if (revision) return requester ? '等对方补交' : '待我补交'
      return requester ? '等待交付' : '待我交付'
    case 'PENDING_CONFIRMATION': return requester ? '待我验收' : '等对方验收'
    case 'DISPUTED': return '等待裁决'
    case 'COMPLETED': return '已完成'
    case 'WITHDRAWN': return '已解除'
    case 'TERMINATED': return detail.history?.some(item => item.eventType === 'DELIVERY_TIMEOUT_CANCELLED') ? '超时取消' : '已终止'
  }
}

export function collaborationTiming(detail: Schema<'FulfillmentDetailView'>, viewer?: number, now = Date.now()) {
  const record = detail.fulfillment
  if (record?.status === 'IN_PROGRESS') {
    const cancellation = deliveryCancellation(record.deliveryDeadline, now)
    if (cancellation && campusTimestamp(cancellation) <= now) return { deadline: '交付逾期已满 7 天' }
    const pending = detail.negotiations?.find(item => item.status === 'PENDING')
    if (pending?.expiresAt) {
      const suffix = pending.initiatorId === viewer ? ' 申请到期' : ' 前答复'
      return { deadline: formatDeadlineMoment(pending.expiresAt) + suffix }
    }
    if (cancellation) return { deadline: formatDeadlineMoment(cancellation) + ' 自动取消' }
    const suffix = detail.submissions?.[0]?.proof?.rejectedAt ? ' 前补交' : ' 前交付'
    return { deadline: record.deliveryDeadline && formatDeadlineMoment(record.deliveryDeadline) + suffix }
  }
  if (record?.status === 'PENDING_CONFIRMATION') {
    const at = detail.submissions?.[0]?.proof?.submittedAt ?? record.submittedAt
    return { time: at && formatDeadlineMoment(at) + ' 提交' }
  }
  return {}
}
