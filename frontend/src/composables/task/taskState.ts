import type { Schema } from '@/api/types'
import { campusTimestamp } from '@/composables/presentation'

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
    withdraw: provider && executing,
    confirm: requester && awaiting,
    reject: requester && awaiting,
    dispute: participant && (executing || awaiting),
    review: participant && (fulfillment.status === 'COMPLETED' || fulfillment.status === 'DISPUTE_COMPLETED')
  }
}

export function withdrawalCostsCredit(acceptedAt?: string, now = Date.now()) {
  return Math.floor(now / 1000) * 1000 > campusTimestamp(acceptedAt) + 5 * 60_000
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
  if (status === 'COMPLETED' || status === 'DISPUTE_COMPLETED') return '已结算给接单者 ' + task.rewardAmount + ' 积分'
  if (status === 'TERMINATED_PROVIDER_BREACH' || status === 'TERMINATED_REQUESTER_BREACH') return '已退回发布者 ' + task.rewardAmount + ' 积分'
  return '已托管 ' + task.rewardAmount + ' 积分'
}
