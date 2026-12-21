<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed, watch } from 'vue'
import { publicTasks } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { profileTask, useProfileScroll } from '@/composables/profile'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const page = defineModel<number>('page', { required: true })
const { data, loading, error, load } = useRequest<Result<'publicTasks'>>()
const tasks = computed(() => data.value?.items?.map(profileTask))
const reload = () => load(() => publicTasks(props.userId, { page: page.value, size: 10 }))

watch([() => props.userId, page], reload, { immediate: true })
useProfileScroll(loading)
refreshOnChange(change => change.kind === 'task' &&
  (change.action === 'published' || !!data.value?.items?.some(task => task.id === change.taskId)), reload)
</script>

<template>
  <div class="profile-list">
    <LoadState skeleton="list" :loading="loading && !data" :error="error" :empty="!data?.items?.length" illustration="boat" empty-text="暂无任务" @retry="reload">
      <div class="profile-tasks">
        <FeedPostCard v-for="task in tasks" :key="task.sourceId" :item="task" compact hide-author />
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
