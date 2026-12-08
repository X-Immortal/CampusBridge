<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { taskSorts } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskCard from './TaskCard.vue'
import TaskFilters, { type ActiveTaskFilter, type TaskFilterState } from './TaskFilters.vue'

const props = defineProps<{ mine?: boolean }>()
const route = useRoute()
const filterRef = ref<InstanceType<typeof TaskFilters>>()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const filters = shallowRef<TaskFilterState>({})
const activeTags = shallowRef<ActiveTaskFilter[]>([])
const sortBy = ref<Query<'listMyTasks'>['sortBy']>('CREATED_AT_DESC')
const page = ref(1)
const { data, loading, error, load } = useRequest<Schema<'PagedResultTaskListItemView'>>()
const tasks = computed(() => data.value?.items ?? [])

function reload() {
  const { status, ...common } = filters.value
  const params = { ...common, sortBy: sortBy.value, keyword: keyword.value, page: page.value, size: 12 }
  return load(() => props.mine ? listMyTasks({ ...params, status }) : listTasks(params))
}

function onFilterChange(next: TaskFilterState, active: ActiveTaskFilter[]) {
  filters.value = next
  activeTags.value = active
}

function removeTag(key: keyof TaskFilterState) {
  filterRef.value?.choose(key, undefined)
}

watch([filters, sortBy, keyword], () => { page.value = 1 }, { flush: 'sync' })
watch([filters, sortBy, page, keyword], reload, { immediate: true })
</script>

<template>
  <div class="browse-layout--tasks">
    <aside class="browse-rail">
      <TaskFilters ref="filterRef" :mine="props.mine" @change="onFilterChange" />
    </aside>

    <div class="browse-main">
      <div class="task-results-bar">
        <div class="task-results-bar__left">
          <span v-if="data?.total !== undefined" class="task-results-bar__total tabular">
            共 <strong>{{ data.total }}</strong> 个招募中任务
          </span>
          <router-link
            v-if="keyword"
            class="filter-token"
            :aria-label="'清除搜索 ' + keyword"
            :to="{ path: route.path, query: { ...route.query, q: undefined } }"
          >
            搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
          </router-link>
          <button
            v-for="tag in activeTags"
            :key="tag.key"
            type="button"
            class="filter-token"
            :aria-label="'移除 ' + tag.label"
            @click="removeTag(tag.key)"
          >
            {{ tag.label }} <X :size="13" aria-hidden="true" />
          </button>
        </div>

        <el-select v-model="sortBy" size="small" class="task-sort" aria-label="任务排序">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>
      </div>

      <LoadState :loading="loading" :error="error" :empty="!tasks.length" empty-text="没有找到相关任务" @retry="reload">
        <div class="task-grid">
          <TaskCard v-for="task in tasks" :key="task.id" :task="task" :show-status="props.mine" />
        </div>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </div>
  </div>
</template>

<style scoped>
.task-results-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-bottom: 14px;
  min-height: 32px;
}

.task-results-bar__left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.task-results-bar__total {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.task-results-bar__total strong {
  color: var(--color-text);
  font-weight: 700;
}

.task-sort {
  width: 118px;
}

.task-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

@media (max-width: 720px) {
  .task-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
