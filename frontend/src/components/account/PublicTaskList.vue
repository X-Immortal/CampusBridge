<script setup lang="ts">
import { ref, watch } from 'vue'
import { publicTasks } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import FeedPostCard, { type ProfileTaskCard } from '@/components/discovery/FeedPostCard.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const props = defineProps<{ userId: number }>()
const page = ref(1)
const { data, loading, error, load } = useRequest<Result<'publicTasks'>>()
const reload = () => load(() => publicTasks(props.userId, { page: page.value, size: 10 }))

watch(() => props.userId, () => {
  page.value = 1
  void reload()
}, { immediate: true })
watch(page, reload)

/** 个人主页的任务与发现页同一种卡片。 */
function card(task: Schema<'PublicTaskSummary'>): ProfileTaskCard {
  return {
    itemType: 'TASK',
    sourceId: task.id,
    title: task.title,
    tags: [],
    category: task.category,
    campus: task.campus,
    location: task.location,
    deadline: task.deadline,
    rewardType: task.rewardType,
    rewardAmount: task.rewardAmount,
    rewardDescription: task.rewardDescription,
    status: task.status
  }
}
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无任务" @retry="reload">
      <div class="profile-stream">
        <FeedPostCard v-for="item in data?.items ?? []" :key="item.id" :item="card(item)" />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.profile-stream {
  display: grid;
}
</style>
