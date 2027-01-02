<script setup lang="ts">
import { useRoute } from 'vue-router'
import type { Schema } from '@/api/types'
import { taskCategories } from '@/constants/task'
import { draftRecordQuery, taskRecordTime } from '@/composables/task/taskOverview'

defineProps<{ draft: Schema<'TaskDraftView'>; wide: boolean; selected: boolean }>()
const route = useRoute()
</script>

<template>
  <router-link
    v-if="draft.id"
    class="draft work-row"
    :class="{ selected }"
    :aria-current="selected ? 'true' : undefined"
    :replace="wide"
    :to="wide ? { query: draftRecordQuery(route.query, draft.id) } : { name: 'task-draft-edit', params: { draftId: draft.id } }"
  >
    <strong>{{ draft.title || '未命名草稿' }}</strong>
    <span v-if="!wide && draft.description" class="excerpt">{{ draft.description }}</span>
    <span class="meta">
      <span>{{ draft.category ? taskCategories[draft.category] : '未选品类' }}</span>
      <span v-if="draft.campus">{{ draft.campus }}</span>
      <span class="time">{{ taskRecordTime(draft.updatedAt, '编辑') }}</span>
      <span v-if="!wide" class="action-link">继续编辑</span>
    </span>
  </router-link>
</template>

<style scoped>
.draft {
  display: grid;
  gap: 6px;
  padding: 14px 15px;
  border-radius: 9px;
  overflow-wrap: anywhere;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
.draft:hover { background: var(--color-surface-hover); }
.draft.selected { background: var(--task-selection); }
.draft.selected strong { color: var(--color-brand); }
.draft:focus-visible { outline-offset: -2px; }
strong { color: var(--color-text); font-size: 1rem; line-height: 1.55; font-weight: 650; text-wrap: pretty; }
.meta { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 10px; }
.time { margin-left: auto; color: var(--color-text-muted); }
@media (max-width: 880px) {
  .draft { padding-inline: 6px; border-radius: 0; gap: 6px; }
  .draft + .draft { border-top: 1px solid var(--color-divider); }
  .excerpt { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
  .time { margin-left: 0; }
  .action-link { margin-left: auto; }
}
</style>
