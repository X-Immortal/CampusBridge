<script setup lang="ts">
import { FileEdit, Trash2 } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { taskCategories } from '@/constants/task'
import { taskRecordTime } from '@/composables/task/taskOverview'

defineProps<{ draft: Schema<'TaskDraftView'>; busy: boolean }>()
defineEmits<{ remove: [] }>()
</script>

<template>
  <article v-if="draft.id" class="draft">
    <FileEdit :size="20" />
    <router-link :to="{ name: 'task-draft-edit', params: { draftId: draft.id } }">
      <strong>{{ draft.title || '未命名草稿' }}</strong>
      <span v-if="draft.description">{{ draft.description }}</span>
      <div class="meta">
        <span>{{ draft.category ? taskCategories[draft.category] : '未选品类' }}</span>
        <span v-if="draft.campus">{{ draft.campus }}</span>
        <span>{{ taskRecordTime(draft.updatedAt, '编辑') }}</span>
        <span class="action-link">继续编辑</span>
      </div>
    </router-link>
    <el-button link type="danger" :disabled="busy" @click="$emit('remove')"><Trash2 :size="14" />删除</el-button>
  </article>
</template>

<style scoped>
.draft { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 16px; padding: 18px 0; }
.draft + .draft { border-top: 1px solid var(--color-divider); }
.draft, .draft a { color: var(--color-text-muted); font-size: var(--font-size-sm); }
.draft a { display: grid; gap: 6px; overflow-wrap: anywhere; }
.draft a > span { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
strong { color: var(--color-text); font-size: 1rem; }
a:hover strong { color: var(--color-brand); }
.meta { display: flex; flex-wrap: wrap; gap: 6px 16px; }
@media (max-width: 580px) {
  .draft { grid-template-columns: minmax(0, 1fr) auto; }
  .draft > svg { display: none; }
}
</style>
