<script setup lang="ts">
import { watch } from 'vue'
import { MapPin } from '@lucide/vue'
import { publicTasks } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { useProfileScroll } from '@/composables/profile'
import { formatDeadlineStatus } from '@/composables/presentation'
import { taskCategories, taskStatuses } from '@/constants/task'
import TaskReward from '@/components/task/TaskReward.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, load } = useRequest<Result<'publicTasks'>>()
const reload = () => load(() => publicTasks(props.userId, { page: page.value, size: 10 }))

watch([() => props.userId, page], reload, { immediate: true })
useProfileScroll(loading)
</script>

<template>
  <div class="profile-list">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="还没有发布公开任务" @retry="reload">
      <router-link
        v-for="task in data?.items" :key="task.id" :to="{ name: 'task-detail', params: { taskId: task.id } }"
        class="task-row"
      >
        <div class="task-title">
          <h3>{{ task.title }}</h3>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
        </div>
        <div class="task-info">
          <span v-if="task.status" class="status" :class="{ open: task.status === 'OPEN' }">{{ taskStatuses[task.status] }}</span>
          <span v-if="task.category">{{ taskCategories[task.category] }}</span>
          <span v-if="task.campus || task.location" class="place">
            <MapPin :size="14" aria-hidden="true" />{{ [task.campus, task.location].filter(Boolean).join(' · ') }}
          </span>
          <span v-if="task.status === 'OPEN' && task.deadline">{{ formatDeadlineStatus(task.deadline).text }}</span>
          <span v-if="task.rewardDescription">{{ task.rewardDescription }}</span>
        </div>
      </router-link>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.task-row { display: grid; gap: 10px; padding-block: 20px; }
.task-row + .task-row { border-top: 1px solid var(--color-border-soft); }
.task-title, .task-info, .place { display: flex; align-items: center; gap: 12px; }
.task-title { justify-content: space-between; align-items: baseline; font-size: 14px; }
.task-title h3 { margin: 0; font-size: 17px; line-height: 1.5; color: var(--color-text); }
.task-row:hover h3 { color: var(--color-brand); }
.task-info { color: var(--color-text-muted); font-size: 13px; flex-wrap: wrap; gap: 6px 16px; }
.place { gap: 4px; }
.place svg { flex: none; }
.status { border-radius: 5px; font-size: 12px; background: var(--color-surface-subtle); padding: 2px 7px; }
.status.open { background: var(--color-success-bg); color: var(--color-success-text); }
@media (max-width: 570px) {
  .task-title h3 { font-size: 16px; }
  .task-info { font-size: 12px; column-gap: 10px; }
}
</style>
