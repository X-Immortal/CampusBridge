<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { ref, shallowRef, watch } from 'vue'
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
      <el-card v-for="task in data?.items" :key="task.id" shadow="hover">
        <div class="stack">
          <div class="actions">
            <DisplayLabel :value="task.category" :labels="taskCategories" />
            <DisplayLabel v-if="props.mine" :value="task.status" :labels="taskStatuses" />
            <DisplayLabel :value="task.matchingMode" :labels="matchingModes" />
          </div>
          <router-link :to="{ name: 'task-detail', params: { taskId: task.id } }">
            <strong>{{ task.title }}</strong>
          </router-link>
          <div>{{ task.campus }} · {{ formatDateTime(task.deadline) }} 截止</div>
          <div class="actions">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
            <el-tag v-if="task.requiresProof" type="info" effect="plain">建议附图</el-tag>
          </div>
        </div>
      </el-card>
    </div>
  </LoadState>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>
