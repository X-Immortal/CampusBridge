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
  <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" @retry="reload">
    <div class="card-grid">
      <el-card v-for="task in data?.items" :key="task.id" shadow="hover" body-class="task-card-body">
        <div class="task-card">
          <div class="task-card__top">
            <div class="actions">
              <span v-if="task.id" class="mono muted">#{{ task.id }}</span>
              <DisplayLabel :value="task.category" :labels="taskCategories" />
              <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
              <DisplayLabel :value="task.matchingMode" :labels="matchingModes" />
            </div>
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
          </div>

          <router-link class="link-title task-card__title" :to="{ name: 'task-detail', params: { taskId: task.id } }">
            {{ task.title }}
          </router-link>

          <div class="task-card__footer">
            <div class="actions muted mono">
              <span>{{ task.campus }}</span>
              <span>截止 {{ formatDateTime(task.deadline) }}</span>
              <el-tag v-if="task.requiresProof" size="small" type="info" effect="plain">建议附图</el-tag>
            </div>
            <router-link class="task-card__more" :to="{ name: 'task-detail', params: { taskId: task.id } }">
              详情
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </div>
      </el-card>
    </div>
  </LoadState>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
:deep(.task-card-body) {
  height: 100%;
}

.task-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  height: 100%;
}

.task-card__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.task-card__title {
  font-size: var(--font-size-lg);
  line-height: 1.45;
}

.task-card__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.task-card__more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}
</style>
