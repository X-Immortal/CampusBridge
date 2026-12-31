<script setup lang="ts">
import { ShieldCheck } from '@lucide/vue'
import type { AgentSchema } from '@/api/agent'
import AgentFields from './AgentFields.vue'

defineProps<{
  approval: AgentSchema<'ApprovalDetail'>
  decision?: AgentSchema<'ApprovalDecision'>
  allowed?: AgentSchema<'ApprovalDecision'>[]
  disabled?: boolean
}>()
defineEmits<{ decide: [decision: AgentSchema<'ApprovalDecision'>] }>()
</script>

<template>
  <section class="approval">
    <strong><ShieldCheck :size="18" />{{ approval.actionTitle }}</strong>
    <AgentFields :data="approval.summary" />
    <p>{{ approval.riskSummary }}</p>
    <b v-if="decision">{{ decision === 'approve' ? '已同意' : '已拒绝' }}</b>
    <div v-else>
      <el-button v-if="!allowed || allowed.includes('reject')" :disabled="disabled" @click="$emit('decide', 'reject')">拒绝</el-button>
      <el-button v-if="!allowed || allowed.includes('approve')" type="primary" :disabled="disabled" @click="$emit('decide', 'approve')">同意</el-button>
    </div>
  </section>
</template>

<style scoped>
.approval { padding: 16px 18px; border: 1px solid var(--color-brand-border); border-radius: var(--radius-card); }
strong { display: flex; align-items: center; gap: 8px; color: var(--color-brand); }
p { margin: 12px 0; color: var(--color-warning-text); font-size: var(--font-size-sm); }
b { font-size: var(--font-size-sm); }
</style>
