<script setup lang="ts">
import { computed } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { receipt } from '@/composables/agent/receipt'
import AgentImageLink from './AgentImageLink.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import AgentFields from './AgentFields.vue'

const props = defineProps<{ call?: AgentSchema<'ToolCallItem'>; result: AgentSchema<'ToolResultItem'> }>()
const info = computed(() => receipt(props.result, props.call))
</script>

<template>
  <div class="receipt" :class="{ failed: info.failed }">
    <details v-if="info.fields">
      <summary>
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
.receipt { display: flex; flex-wrap: wrap; align-items: center; gap: 5px 10px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
.summary { display: flex; align-items: center; gap: 6px; }
summary svg, .summary svg { flex: none; }
.action-link { min-width: 0; }
/* 详情独占下一行，业务链接留在摘要旁。 */
details { display: contents; }
details[open]::details-content { order: 1; flex-basis: 100%; }
.failed { color: var(--color-warning-text); }
.failed > span { width: 100%; }
</style>
