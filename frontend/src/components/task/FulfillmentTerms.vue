<script setup lang="ts">
import { Lock, MapPin } from '@lucide/vue'
import type { Schema } from '@/api/types'
import TaskExcerpt from './TaskExcerpt.vue'

defineProps<{
  task?: Schema<'TaskListItemView'>
  summary: Schema<'PublicTaskSummary'>
  hint?: string | null
  folded: boolean
}>()
</script>

<template>
  <component :is="folded ? 'details' : 'section'" class="terms">
    <summary v-if="folded">查看交付约定</summary>
    <h2 v-else>交付约定</h2>
    <TaskExcerpt v-if="task?.completionStandard" :text="task.completionStandard" label="验收要求" />
    <p v-if="summary.location || task?.deliveryLocation">
      <MapPin :size="15" /> {{ [summary.campus, summary.location].filter(Boolean).join(' · ') }}
      <template v-if="task?.deliveryLocation"> → {{ task.deliveryLocation }}</template>
    </p>
    <details v-if="hint" class="hint">
      <summary><Lock :size="14" /> 私密交付提示</summary>
      <p class="preserve-lines">{{ hint }}</p>
    </details>
  </component>
</template>

<style scoped>
.terms > * + * { margin-top: 6px; }
h2 { font-size: .875rem; margin: 0; }
p, .hint { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
p { margin-bottom: 0; line-height: 1.75; }
svg { vertical-align: -2px; }
.hint { margin-top: 14px; }
.hint p { margin-top: 6px; }
</style>
