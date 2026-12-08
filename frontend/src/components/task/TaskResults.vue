<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight, Clock3, MapPin } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatDeadlineStatus } from '@/composables/presentation'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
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
          <div class="task-tile__reward">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
          </div>
          <div class="task-tile__tags">
            <span v-if="task.category" class="task-chip">{{ taskCategories[task.category] }}</span>
            <span v-if="task.matchingMode" class="task-chip task-chip--muted">{{ matchingModes[task.matchingMode] }}</span>
            <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
          </div>
        </div>

        <div class="task-tile__body">
          <h2>
            <router-link v-if="task.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              {{ task.title || '查看任务' }}
            </router-link>
            <template v-else>{{ task.title }}</template>
          </h2>
          <p v-if="task.description" class="task-tile__summary">{{ task.description }}</p>
        </div>

        <div class="task-tile__facts">
          <span>
            <MapPin :size="14" aria-hidden="true" />
            {{ [task.campus || '校内', task.location].filter(Boolean).join(' · ') }}
          </span>
          <span :class="{ 'is-urgent': deadline.urgent }" :title="formatDateTime(task.deadline)">
            <Clock3 :size="14" aria-hidden="true" />
            {{ deadline.text }}
          </span>
        </div>

        <div class="task-tile__foot">
          <span class="task-tile__author">
            <UserAvatar :name="task.requesterName" size="xs" />
            <span>{{ task.requesterName || '同学' }}</span>
          </span>
          <span class="task-tile__cta" aria-hidden="true">
            查看详情 <ArrowRight :size="14" />
          </span>
        </div>
      </article>
    </div>
  </LoadState>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.task-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.task-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
  padding: 18px 20px 14px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.task-tile:hover {
  border-color: var(--color-brand);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-1px);
}

:root[data-style='retro'] .task-tile:hover {
  border-color: var(--color-border-ink);
  transform: translate(-1px, -1px);
  box-shadow: var(--shadow-card);
}

.task-tile__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  min-height: 28px;
}

.task-tile__reward {
  display: inline-flex;
  align-items: baseline;
  font-size: 1.05rem;
}

.task-tile__tags {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 6px;
}

.task-chip {
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
}

.task-chip--muted {
  background: transparent;
  color: var(--color-text-muted);
}

.task-tile__body {
  display: grid;
  gap: 6px;
}

.task-tile h2 {
  margin: 0;
  font-size: 1.1rem;
  font-weight: 700;
  line-height: 1.38;
  letter-spacing: -0.01em;
  overflow-wrap: anywhere;
}

.task-tile h2 a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.task-tile:hover h2 a {
  color: var(--color-brand);
}

.task-tile__summary {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.55;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.task-tile__facts {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}

.task-tile__facts > span,
.task-tile__author {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.task-tile__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 11px;
  border-top: 1px solid var(--color-border-soft);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.task-tile__cta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
  transition: color var(--transition-fast), transform var(--transition-fast);
}

.task-tile:hover .task-tile__cta {
  color: var(--color-brand);
  transform: translateX(2px);
}

.is-urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

@media (max-width: 780px) {
  .task-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
