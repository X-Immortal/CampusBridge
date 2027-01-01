<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'

type Negotiation = Schema<'NegotiationView'>
defineProps<{ item: Negotiation; taskId?: number; initiator?: string; history?: boolean }>()
const results = {
  PENDING: '待答复', REJECTED: '已拒绝', ACCEPTED: '已同意', WITHDRAWN: '已撤回', EXPIRED: '已失效'
} satisfies Record<NonNullable<Negotiation['status']>, string>
const expiry = {
  TIMEOUT: '超过答复期限', SUBMITTED: '接单人已提交完成说明', DISPUTED: '平台已介入', CANCELLED: '任务已取消'
} satisfies Record<NonNullable<Negotiation['expiryReason']>, string>
</script>

<template>
  <div class="summary">
    <strong v-if="!history">{{ initiator }}申请取消任务<template v-if="item.status && item.status !== 'PENDING'"> · {{ results[item.status] }}</template></strong>
    <AskAgent v-if="taskId" :label="item.reason" :reference="{ type: 'negotiation', taskId, negotiationId: item.id }" />
    <span class="preserve-lines">{{ item.reason }}</span>
    <span v-if="item.rejectionReason" class="preserve-lines">拒绝理由 · {{ item.rejectionReason }}</span>
    <span v-if="item.expiryReason">{{ expiry[item.expiryReason] }}</span>
    <span v-if="!history && item.status !== 'PENDING'" class="muted">{{ formatDateTime(item.handledAt) }} 结束</span>
  </div>
</template>

<style scoped>
.summary { display: grid; gap: 5px; overflow-wrap: anywhere; line-height: 1.6; }
.muted { font-size: var(--font-size-sm); }
</style>
