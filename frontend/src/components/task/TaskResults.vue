<script setup lang="ts">
import { ref, shallowRef, watch } from 'vue'
import { ArrowRight, Camera, Clock, MapPin } from '@lucide/vue'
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
  <el-card>
    <TaskFilters :mine="props.mine" @search="search" />
  </el-card>
  <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前筛选条件下暂无任务" @retry="reload">
    <div class="task-grid">
      <article v-for="task in data?.items" :key="task.id" class="task-tile">
        <div class="task-tile__top">
          <div class="task-tile__tags">
            <DisplayLabel :value="task.category" :labels="taskCategories" :dot="false" />
            <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
            <DisplayLabel :value="task.matchingMode" :labels="matchingModes" tone="neutral" :dot="false" />
          </div>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
        </div>

        <div class="task-tile__body">
          <h2 class="task-tile__title">
            <router-link class="link-title stretched-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              {{ task.title }}
            </router-link>
          </h2>
          <p v-if="task.description" class="task-tile__desc preserve-lines">{{ task.description }}</p>
        </div>

        <div class="task-tile__meta tabular">
          <span class="meta-chip">
            <MapPin :size="13" aria-hidden="true" />
            {{ [task.campus, task.location].filter(Boolean).join(' · ') || '校内' }}
          </span>
          <span
            class="meta-chip"
            :class="{ 'meta-chip--urgent': formatDeadlineStatus(task.deadline).urgent }"
            :title="`招募截止：${formatDateTime(task.deadline)}`"
          >
            <Clock :size="13" aria-hidden="true" />
            {{ formatDeadlineStatus(task.deadline).text }}
          </span>
          <span v-if="task.requiresProof" class="meta-chip">
            <Camera :size="13" aria-hidden="true" />
            建议附图
          </span>
        </div>

        <div class="task-tile__footer">
          <div class="task-tile__requester">
            <UserAvatar :name="task.requesterName" size="xs" />
            <span>{{ task.requesterName || '同学' }}</span>
          </div>
          <span class="task-tile__more" aria-hidden="true">
            查看详情
            <ArrowRight :size="14" />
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
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 360px), 1fr));
  gap: 16px;
}

.task-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px 20px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.task-tile:hover {
  border-color: var(--color-brand);
  box-shadow: var(--shadow-card-hover);
}

.task-tile__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.task-tile__tags {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.task-tile__body {
  display: grid;
  gap: 6px;
  flex: 1;
}

.task-tile__title {
  margin: 0;
  font-size: var(--font-size-lg);
  line-height: 1.4;
}

.task-tile__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.stretched-link::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: 1;
}

.task-tile__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 14px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.meta-chip--urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

.task-tile__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border-soft);
}

.task-tile__requester {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.task-tile__more {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}
</style>
