<script setup lang="ts">
import { computed } from 'vue'

export type BadgeTone = 'brand' | 'success' | 'info' | 'warning' | 'danger' | 'neutral'

const props = withDefaults(defineProps<{
  value?: string
  labels: Record<string, string>
  tone?: BadgeTone
  dot?: boolean | null
}>(), {
  dot: null
})

// 仅对需要区分生命周期或风控结果的“状态”赋语义色点，普通分类/类型保持素雅中性
const statusToneMap: Record<string, BadgeTone> = {
  OPEN: 'success',
  PUBLISHED: 'success',
  COMPLETED: 'success',
  DISPUTE_COMPLETED: 'success',
  VERIFIED: 'success',
  APPROVED: 'success',
  ACCEPTED: 'success',
  RESOLVED: 'success',
  EXCELLENT: 'success',
  GREAT: 'success',
  INITIAL_VERIFICATION: 'success',
  DAILY_CHECK_IN: 'success',
  ESCROW_SETTLE: 'success',
  FAVOR_PROVIDER: 'success',

  IN_PROGRESS: 'info',
  GOOD: 'info',
  ESCROW_REFUND: 'info',

  PENDING: 'warning',
  PENDING_REVIEW: 'warning',
  PENDING_CONFIRMATION: 'warning',
  FAIR: 'warning',
  MINOR: 'warning',
  MODERATE: 'warning',
  ESCROW_FREEZE: 'warning',
  REQUESTER_BREACH_SETTLED: 'warning',

  DISPUTED: 'danger',
  REJECTED: 'danger',
  TERMINATED: 'danger',
  TERMINATED_PROVIDER_BREACH: 'danger',
  TERMINATED_REQUESTER_BREACH: 'danger',
  PROVIDER_BREACH: 'danger',
  REQUESTER_BREACH_REFUNDED: 'danger',
  POOR: 'danger',
  SEVERE: 'danger',
  PUNISHED: 'danger'
}

const resolvedTone = computed<BadgeTone>(() => {
  if (props.tone) return props.tone
  return (props.value && statusToneMap[props.value]) || 'neutral'
})

const showDot = computed(() => {
  if (props.dot !== null) return props.dot
  return Boolean(props.value && resolvedTone.value !== 'neutral')
})
</script>

<template>
  <span v-if="value" class="cb-badge" :class="`cb-badge--${resolvedTone}`">
    <span v-if="showDot" class="cb-badge__dot" aria-hidden="true" />
    {{ labels[value] ?? value }}
  </span>
</template>
