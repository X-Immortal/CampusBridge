<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { deadlineInFuture } from '@/composables/task/taskState'
import LoadState from '@/components/shared/LoadState.vue'
import TaskSummary from '@/components/task/TaskSummary.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskListItemView'>>()
const owner = computed(() => !!session.identity && task.value?.requesterId === session.identity.id)

function reload() {
  return load(() => getTaskDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <nav class="nav-links" aria-label="任务导航">
      <router-link :to="{ name: 'tasks' }">任务大厅</router-link>
      <router-link v-if="session.identity" :to="{ name: 'my-tasks' }">我的任务</router-link>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="task">
        <TaskSummary :task="task">
          <TaskMatchingActions :task="task" @updated="reload" />
        </TaskSummary>
        <TaskCandidates
          v-if="owner && task.matchingMode === 'APPLICATION'"
          :task-id="id"
          :recruiting="task.status === 'OPEN' && deadlineInFuture(task.deadline)"
          @updated="reload"
        />
        <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
      </template>
    </LoadState>
  </section>
</template>
