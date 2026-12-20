<script setup lang="ts">
import { computed } from 'vue'
import { LockKeyhole } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { taskRemark } from '@/composables/task/taskState'
import TaskExcerpt from './TaskExcerpt.vue'

const props = defineProps<{ task: Schema<'TaskDetailView'> }>()
const remark = computed(() => taskRemark(props.task))
</script>

<template>
  <dl v-if="remark || task.rewardDescription" class="task-notes">
    <template v-if="remark">
      <dt>任务备注<LockKeyhole :size="13" aria-hidden="true" /></dt>
      <dd><TaskExcerpt :text="remark" label="任务备注" :lines="3" /></dd>
    </template>
    <template v-if="task.rewardDescription">
      <dt>报酬约定</dt>
      <dd><TaskExcerpt :text="task.rewardDescription" label="报酬约定" :lines="3" /></dd>
    </template>
  </dl>
</template>

<style scoped>
.task-notes {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 8px 14px;
  margin: 0;
  line-height: 1.75;
}
dt { display: flex; align-items: center; gap: 5px; align-self: start; color: var(--color-text-secondary); }
dd { margin: 0; }
@container (max-width: 360px) {
  .task-notes { grid-template-columns: minmax(0, 1fr); gap: 2px; }
  dd + dt { margin-top: 6px; }
}
</style>
