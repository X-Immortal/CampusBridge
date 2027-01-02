<script setup lang="ts">
import { computed } from 'vue'
import { Hand } from '@lucide/vue'
import BusinessReference from '@/components/references/BusinessReference.vue'
import type { AgentSchema } from '@/api/agent'
import { receipt } from '@/composables/agent/receipt'
import AgentImageLink from './AgentImageLink.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import AgentFields from './AgentFields.vue'

const props = defineProps<{
  item: AgentSchema<'ToolResultItem'> | AgentSchema<'DecisionItem'>
  call?: AgentSchema<'ToolCallItem'>
  expanded: boolean
}>()
defineEmits<{ toggle: [] }>()
const info = computed(() => props.item.kind === 'tool_result' ? receipt(props.item, props.call) : undefined)
</script>

<template>
  <details v-if="item.kind === 'decision'" class="decision tool-step" :open="expanded">
    <summary @click.prevent="$emit('toggle')">
      <Hand :size="15" aria-hidden="true" />
      <span>{{ item.decision === 'approve' ? '已同意' : '已拒绝' }}</span>
      {{ item.approval.actionTitle }}
    </summary>
    <BusinessReference v-if="item.approval.target" :item="item.approval.target" wrap />
    <AgentFields v-if="Object.keys(item.approval.summary).length" :data="item.approval.summary" />
    <small class="muted">{{ item.approval.riskSummary }}</small>
  </details>
  <div v-else-if="info" class="receipt tool-step" :class="{ failed: info.failed }">
    <details v-if="info.fields" :open="expanded">
      <summary @click.prevent="$emit('toggle')">
        <component :is="info.icon" :size="15" aria-hidden="true" />
        {{ info.title }}
      </summary>
      <AgentFields :data="info.fields" />
    </details>
    <div v-else class="summary">
      <component :is="info.icon" :size="15" aria-hidden="true" />
      <span>{{ info.title }}</span>
      <AgentImageLink v-if="info.image" :src="info.image" label="查看原图" />
    </div>
    <template v-if="info.failed">
      <span v-if="info.text">{{ info.text }}</span>
      <span v-for="(error, index) in info.errors" :key="index">{{ error }}</span>
      <span v-if="info.unknown && !info.text.includes('可能已生效')">操作可能已生效，请先核对记录。</span>
      <BrowseLink v-if="info.route" class="action-link" :to="info.route">查看业务记录</BrowseLink>
    </template>
    <BrowseLink v-if="info.record" class="action-link" :to="info.record.to">{{ info.record.label }}</BrowseLink>
  </div>
</template>

<style scoped>
summary::before { order: 1; }
@media (prefers-reduced-motion: no-preference) {
  summary::before { transition: transform 180ms ease-out; }
  details[open]::details-content { animation: reveal 180ms cubic-bezier(.2,.75,.25,1); }
  @keyframes reveal { 0%, 50% { opacity: 0; } }
}
.decision summary:not(:hover) { color: var(--color-text-muted); }
.receipt { display: flex; flex-wrap: wrap; align-items: center; gap: 5px 10px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
.summary { display: flex; align-items: center; gap: 6px; }
summary svg, .summary svg { flex: none; }
.action-link { min-width: 0; }
/* 详情独占下一行，业务链接留在摘要旁。 */
.receipt details { display: contents; }
.receipt details[open]::details-content { order: 1; flex-basis: 100%; }
.failed { color: var(--color-warning-text); }
.failed > span { width: 100%; }
</style>
