<script setup lang="ts">
import { computed } from 'vue'

export type BadgeTone = 'brand' | 'success' | 'info' | 'warning' | 'danger' | 'neutral'

const props = defineProps<{
  value?: string
  labels: Record<string, string>
  tone?: BadgeTone
  dot?: boolean
}>()

const toneMap: Record<string, BadgeTone> = {
  // 正向 / 活跃 / 已通过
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
  DIRECT_ACCEPT: 'success',

  // 进行中 / 信息 / 常规
  IN_PROGRESS: 'info',
  GOOD: 'info',
  POST: 'info',
  INQUIRY_HELP: 'info',
  CAMPUS_SOCIAL: 'info',
  ESCROW_REFUND: 'info',
  APPLICATION: 'info',
  SECOND_HAND: 'info',

  // 品牌 / 任务主色
  TASK: 'brand',
  ERRAND: 'brand',
  AGENCY: 'brand',
  TUTORING: 'brand',
  TEAM_FRIEND: 'brand',
  POINTS: 'brand',

  // 待处理 / 警告
  PENDING: 'warning',
  PENDING_REVIEW: 'warning',
  PENDING_CONFIRMATION: 'warning',
  FAIR: 'warning',
  MINOR: 'warning',
  MODERATE: 'warning',
  ESCROW_FREEZE: 'warning',
  REQUESTER_BREACH_SETTLED: 'warning',

  // 危险 / 争议 / 驳回 / 违约
  DISPUTED: 'danger',
  REJECTED: 'danger',
  TERMINATED: 'danger',
  TERMINATED_PROVIDER_BREACH: 'danger',
  TERMINATED_REQUESTER_BREACH: 'danger',
  PROVIDER_BREACH: 'danger',
  REQUESTER_BREACH_REFUNDED: 'danger',
  POOR: 'danger',
  SEVERE: 'danger',
  PUNISHED: 'danger',

  // 中性 / 结束 / 取消
  CANCELLED: 'neutral',
  CLOSED: 'neutral',
  WITHDRAWN: 'neutral',
  HIDDEN: 'neutral',
  DELETED: 'neutral',
  DISMISSED: 'neutral',
  OFFLINE: 'neutral',
  FREE: 'neutral'
}

const resolvedTone = computed<BadgeTone>(() => {
  if (props.tone) return props.tone
  return (props.value && toneMap[props.value]) || 'neutral'
})

const showDot = computed(() => {
  if (props.dot !== undefined) return props.dot
  return Boolean(props.value && [
    'OPEN', 'IN_PROGRESS', 'PENDING', 'PENDING_REVIEW', 'PENDING_CONFIRMATION',
    'DISPUTED', 'COMPLETED', 'DISPUTE_COMPLETED', 'VERIFIED', 'REJECTED',
    'CANCELLED', 'TERMINATED', 'CLOSED', 'PUBLISHED'
  ].includes(props.value))
})
</script>

<template>
  <span v-if="value" class="cb-badge" :class="`cb-badge--${resolvedTone}`">
    <span v-if="showDot" class="cb-badge__dot" aria-hidden="true" />
    {{ labels[value] ?? value }}
  </span>
</template>
