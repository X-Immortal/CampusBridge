<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref, shallowRef, watch } from 'vue'
import { ArrowRight } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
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
          <div class="actions">
            <span v-if="task.id" class="mono muted">#{{ task.id }}</span>
            <DisplayLabel :value="task.category" :labels="taskCategories" />
            <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
            <DisplayLabel :value="task.matchingMode" :labels="matchingModes" />
          </div>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
        </div>

        <h2 class="task-tile__title">
          <router-link class="link-title stretched-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
            {{ task.title }}
          </router-link>
        </h2>

        <div class="task-tile__footer">
          <div class="actions muted mono">
            <span>{{ task.campus }}</span>
            <span>截止 {{ formatDateTime(task.deadline) }}</span>
            <el-tag v-if="task.requiresProof" size="small" type="info" effect="plain">建议附图</el-tag>
          </div>
          <span class="task-tile__more" aria-hidden="true">
            详情
            <ArrowRight :size="13" />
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
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 360px), 1fr));
  gap: 16px;
}

.task-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), background-color var(--transition-fast);
}

.task-tile:hover {
  border-color: var(--color-brand);
  box-shadow: 3px 3px 0 var(--color-brand);
  background: var(--color-surface-elevated);
}

.task-tile__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.task-tile__title {
  margin: 0;
  font-size: var(--font-size-lg);
  line-height: 1.45;
}

.stretched-link::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: 1;
}

.task-tile__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.task-tile__more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}
</style>
