import type { Schema } from '@/api/types'

type Fulfillment = Schema<'TaskFulfillmentView'>

export function deadlineInFuture(value?: string) {
  if (!value) return false
  const hasOffset = /(?:Z|[+-]\d\d:\d\d)$/.test(value)
  return Date.parse(hasOffset ? value : `${value}+08:00`) > Date.now()
}

export function taskTime(value?: string) {
  return value?.replace('T', ' ').slice(0, 16) ?? '—'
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
