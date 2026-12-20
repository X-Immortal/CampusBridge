<script setup lang="ts">
import { watch } from 'vue'
import { listMyTasks } from '@/api/account'
import { roleRecord, type TaskRecord } from '@/composables/task/taskOverview'
import { useRequest } from '@/composables/useRequest'
import { useTaskOverviewStore } from '@/stores/task-overview'
import LoadState from '@/components/shared/LoadState.vue'
import TaskWorkRow from './TaskWorkRow.vue'

const overview = useTaskOverviewStore()
const { data, loading, error, load } = useRequest<TaskRecord[]>()
function reload() {
  return load(async () => {
    const [accepted, published] = await Promise.all([
      listMyTasks({ page: 1, size: 1, role: 'PROVIDER', sortBy: 'NEWEST' }),
      listMyTasks({ page: 1, size: 1, role: 'REQUESTER', sortBy: 'CREATED_AT_DESC' })
    ])
    return [
      ...(accepted.items ?? []).map(task => roleRecord(task, 'PROVIDER')),
      ...(published.items ?? []).map(task => roleRecord(task, 'REQUESTER'))
    ]
  })
}
watch(() => overview.revision, reload, { immediate: true })
</script>

<template>
  <div class="empty-overview">
    <section>
      <img v-if="!error && data?.length === 0" src="@/assets/illustrations/paper-boat.svg" alt="" width="180" height="100" />
      <h1>暂无待处理任务</h1>
      <LoadState :loading="loading && !data" :error="error" @retry="reload">
        <template v-if="data?.length">
          <h2>最近的接单和发布</h2>
          <TaskWorkRow v-for="record in data" :key="record.item.taskId" :record="record" recent
            :to="{ name: 'task-detail', params: { taskId: record.item.taskId } }" />
        </template>
        <router-link v-else class="action-link" :to="{ name: 'home', query: { view: 'tasks' } }">去找任务</router-link>
      </LoadState>
      <nav v-if="data?.length || error">
        <router-link class="action-link" :to="{ name: 'my-tasks', query: { board: 'accepted' } }">查看接单记录</router-link>
        <router-link class="action-link" :to="{ name: 'my-tasks', query: { board: 'published' } }">查看发布记录</router-link>
      </nav>
    </section>
  </div>
</template>

<style scoped>
.empty-overview { display: flex; padding: 28px 32px clamp(28px, 10dvh, 96px); overflow: auto; }
section { margin: auto; width: min(100%, 760px); }
section:not(:has(.recent)) { text-align: center; }
h1 { margin: 0 0 28px; font-size: var(--font-size-xl); }
h2 { margin: 0 0 14px; font-size: var(--font-size-base); font-weight: 400; color: var(--color-text-secondary); }
nav { display: flex; flex-wrap: wrap; gap: 10px 24px; justify-content: end; border-top: 1px solid var(--color-divider); padding-top: 20px; }
@media (max-width: 880px) {
  .empty-overview { overflow: visible; padding: 28px 16px min(9dvh, 75px); }
  h1 { font-size: 1.2rem; }
}
</style>
