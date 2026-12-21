<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed } from 'vue'
import { publicTasks } from '@/api/account'
import { profileTask, useProfilePage } from '@/composables/profile'
import FeedCard from '@/components/discovery/FeedCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, reload } = useProfilePage(() => props.userId, page, publicTasks)
const tasks = computed(() => data.value?.items?.map(profileTask))

refreshOnChange(change => change.kind === 'task' &&
  (change.action === 'published' || !!data.value?.items?.some(task => task.id === change.taskId)), reload)
</script>

<template>
  <div class="profile-list">
    <LoadState skeleton="list" :loading="loading && !data" :error="error" :empty="!data?.items?.length" illustration="boat" empty-text="暂无任务" @retry="reload">
      <div class="profile-tasks">
        <FeedCard v-for="task in tasks" :key="task.sourceId" :item="task" hide-author />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.profile-tasks { margin-inline: -20px; }
.profile-tasks :deep(.feed-card__title a::after) {
  content: '';
  position: absolute;
  inset: 0;
}
.profile-tasks :deep(.feed-card__body) { position: relative; }
@media (max-width: 700px) {
  .profile-tasks { margin-inline: -4px; }
  .profile-tasks :deep(.feed-card__task-meta) { column-gap: 8px; }
}
</style>
