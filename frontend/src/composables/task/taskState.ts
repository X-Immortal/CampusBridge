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
