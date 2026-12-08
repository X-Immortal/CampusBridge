<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Clock3, MapPin } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatDeadlineStatus } from '@/composables/presentation'
import { matchingModes, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import TaskFilters from './TaskFilters.vue'
import TaskReward from './TaskReward.vue'

const props = defineProps<{ mine?: boolean }>()
const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const criteria = shallowRef<Query<'listMyTasks'>>({ sortBy: 'CREATED_AT_DESC' })
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultTaskListItemView'>>()
const tasks = computed(() => (data.value?.items ?? []).map(task => ({ task, deadline: formatDeadlineStatus(task.deadline) })))

function reload() {
  const { status, ...common } = criteria.value
  const params = { ...common, keyword: keyword.value, page: page.value, size: 12 }
  return load(() => props.mine ? listMyTasks({ ...params, status }) : listTasks(params))
}

function search(params: Query<'listMyTasks'>) { criteria.value = params }

watch([criteria, keyword], () => { page.value = 1 }, { flush: 'sync' })
watch([criteria, page, keyword], reload, { immediate: true })
</script>

<template>
  <TaskFilters :mine="props.mine" :total="data?.total" @search="search" />
  <LoadState :loading="loading" :error="error" :empty="!tasks.length" empty-text="没有找到相关任务" @retry="reload">
    <div class="task-grid">
      <article v-for="{ task, deadline } in tasks" :key="task.id" class="paper-surface task-tile">
        <div class="task-tile__heading">
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" />
          <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
        </div>
        <h2>
          <router-link v-if="task.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
            {{ task.title || '查看任务' }}
          </router-link>
          <template v-else>{{ task.title }}</template>
        </h2>
        <p v-if="props.mine && task.description" class="task-tile__summary">{{ task.description }}</p>
        <div class="task-tile__facts">
          <span><MapPin :size="15" aria-hidden="true" /> {{ task.campus || '校内' }}</span>
          <span :class="{ 'is-urgent': deadline.urgent }" :title="formatDateTime(task.deadline)">
            <Clock3 :size="15" aria-hidden="true" /> {{ deadline.text }}
          </span>
        </div>
        <div class="task-tile__foot">
          <span class="task-tile__author"><UserAvatar :name="task.requesterName" size="xs" /> {{ task.requesterName || '同学' }}</span>
          <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
        </div>
      </article>
    </div>
  </LoadState>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.task-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.task-tile { position: relative; display: flex; flex-direction: column; gap: 11px; min-width: 0; padding: clamp(14px, 2vw, 22px); }
.task-tile:hover { border-color: var(--color-brand-border); }
.task-tile__heading, .task-tile__facts, .task-tile__foot { display: flex; align-items: center; gap: 8px 13px; flex-wrap: wrap; }
.task-tile__heading { min-height: 25px; justify-content: space-between; }
.task-tile h2 { margin: 0; font-size: clamp(1rem, 1.5vw, 1.2rem); line-height: 1.35; overflow-wrap: anywhere; }
.task-tile h2 a { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; overflow: hidden; }
.task-tile:hover h2 a { color: var(--color-brand); }
.task-tile__facts, .task-tile__foot { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.task-tile__facts > span, .task-tile__author { display: inline-flex; align-items: center; gap: 5px; }
.task-tile__foot { justify-content: space-between; border-top: 1px solid var(--color-border-soft); padding-top: 9px; margin-top: auto; }
.task-tile__summary { margin: 0; color: var(--color-text-secondary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.is-urgent { color: var(--color-warning-text); }
@media (max-width: 1070px) { .task-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 520px) { .task-grid { grid-template-columns: minmax(0, 1fr); } }
</style>
