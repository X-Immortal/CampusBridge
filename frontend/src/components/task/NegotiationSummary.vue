<script setup lang="ts">
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineMoment } from '@/composables/presentation'

type Negotiation = Schema<'NegotiationView'>
defineProps<{ item: Negotiation; initiator?: string; history?: boolean }>()
const results = {
  PENDING: '待答复', REJECTED: '已拒绝', ACCEPTED: '已同意', WITHDRAWN: '已撤回', EXPIRED: '已失效'
} satisfies Record<NonNullable<Negotiation['status']>, string>
const expiry = {
  TIMEOUT: '超过答复期限', SUBMITTED: '已提交交付凭证', DISPUTED: '已进入争议', CANCELLED: '任务已取消'
} satisfies Record<NonNullable<Negotiation['expiryReason']>, string>
</script>

<template>
  <div class="summary">
    <strong v-if="!history">{{ initiator }}申请{{ item.kind === 'EXTEND' ? '延期交付' : '解除合作' }} · {{ item.status && results[item.status] }}</strong>
    <div v-if="item.proposedDeadline" class="dates">
      <span>原定 {{ formatDateTime(item.originalDeadline) }}</span>
      <span>提议 {{ formatDateTime(item.proposedDeadline) }}</span>
    </div>
    <span class="preserve-lines">{{ item.reason }}</span>
    <span v-if="item.rejectionReason" class="preserve-lines">拒绝理由 · {{ item.rejectionReason }}</span>
    <span v-if="item.expiryReason">{{ expiry[item.expiryReason] }}</span>
    <span v-if="!history" class="muted">{{ item.status === 'PENDING' ? formatDeadlineMoment(item.expiresAt) + ' 前答复' : formatDateTime(item.handledAt) + ' 结束' }}</span>
  </div>
</template>

<style scoped>
.dates { display: flex; flex-wrap: wrap; gap: 0 18px; }
.summary { display: grid; gap: 5px; overflow-wrap: anywhere; line-height: 1.6; }
.muted { font-size: var(--font-size-sm); }
</style>
