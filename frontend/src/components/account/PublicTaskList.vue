<script setup lang="ts">
import { ref, watch } from 'vue'
import { publicTasks } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import TaskCard from '@/components/task/TaskCard.vue'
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
</script>

<template>
  <div class="stack">
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无任务" @retry="reload">
      <div class="pub-task-grid">
        <TaskCard v-for="item in data?.items" :key="item.id" :task="item" show-status />
      </div>
    </LoadState>
    <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
  </div>
</template>

<style scoped>
.pub-task-grid { display: grid; gap: 20px; }
</style>
