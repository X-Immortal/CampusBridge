<script setup lang="ts">
import { ref, shallowRef, watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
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
const criteria = shallowRef<Query<'listMyTasks'>>({})
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultTaskListItemView'>>()

function reload() {
  const params = { ...criteria.value, page: page.value }
  return load(() => props.mine ? listMyTasks(params) : listTasks(params))
}

function search(params: Query<'listMyTasks'>) {
  criteria.value = params
  page.value = 1
}

watch([criteria, page], reload, { immediate: true })
</script>

<template>
  <section class="paper-list">
    <TaskFilters :mine="props.mine" :total="data?.total" @search="search" />

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选条件下暂无任务" @retry="reload">
      <div class="task-rows">
        <article v-for="task in data?.items ?? []" :key="task.id" class="paper-list__row task-row">
          <div class="task-row__main">
            <div class="task-row__headline">
              <router-link class="task-row__title stretched-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
                {{ task.title }}
              </router-link>
              <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
            </div>

            <p v-if="task.description" class="task-row__desc">{{ task.description }}</p>

            <div class="task-row__meta tabular">
              <span class="task-row__author">
                <UserAvatar :name="task.requesterName" size="xs" />
                <span>{{ task.requesterName || '同学' }}</span>
              </span>
              <span class="meta-sep">·</span>
              <span v-if="task.category">{{ taskCategories[task.category] }}</span>
              <span v-if="task.matchingMode" class="meta-sep">·</span>
              <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
              <span class="meta-sep">·</span>
              <span>{{ [task.campus, task.location].filter(Boolean).join(' ') || '校内' }}</span>
              <span class="meta-sep">·</span>
              <span
                :class="{ 'is-urgent': formatDeadlineStatus(task.deadline).urgent }"
                :title="`招募截止：${formatDateTime(task.deadline)}`"
              >
                {{ formatDeadlineStatus(task.deadline).text }}
              </span>
              <template v-if="task.requiresProof">
                <span class="meta-sep">·</span>
                <span>需附图</span>
              </template>
            </div>
          </div>

          <div class="task-row__side">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
            <ChevronRight :size="15" class="task-row__arrow" aria-hidden="true" />
          </div>
        </article>
      </div>
    </LoadState>
  </section>

  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.task-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px 24px;
}

.task-row__main {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.task-row__headline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.task-row__title {
  font-size: 0.98rem;
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.4;
  transition: color var(--transition-fast);
}

.task-row:hover .task-row__title {
  color: var(--color-brand);
}

.stretched-link::after {
  content: '';
  position: absolute;
  inset: 0;
}

.task-row__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-row__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-secondary);
}

.meta-sep {
  opacity: 0.55;
}

.is-urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

.task-row__side {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.task-row__arrow {
  color: var(--color-text-muted);
  transition: transform var(--transition-fast), color var(--transition-fast);
}

.task-row:hover .task-row__arrow {
  color: var(--color-brand);
  transform: translateX(2px);
}

@media (max-width: 680px) {
  .task-row {
    grid-template-columns: 1fr;
    gap: 8px;
  }

  .task-row__side {
    justify-content: space-between;
  }
}
</style>
