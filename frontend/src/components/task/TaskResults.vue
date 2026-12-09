<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { taskSorts } from '@/constants/task'
import { X } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskCard from './TaskCard.vue'
import TaskFilters, { type ActiveTaskFilter, type TaskFilterState } from './TaskFilters.vue'

const props = defineProps<{ mine?: boolean }>()
const route = useRoute()
const filterRef = ref<InstanceType<typeof TaskFilters>>()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const filters = shallowRef<TaskFilterState>({})
const activeTags = shallowRef<ActiveTaskFilter[]>([])
const sortBy = useQueryChoice('sort', Object.keys(taskSorts) as NonNullable<Query<'listMyTasks'>['sortBy']>[], 'CREATED_AT_DESC')

const feed = useInfiniteFeed<Schema<'TaskListItemView'>>({
  cacheKey: () => JSON.stringify(['tasks', props.mine, filters.value, keyword.value, sortBy.value]),
  pageSize: 12,
  getKey: task => task.id ?? Math.random(),
  fetchPage: (page, size) => {
    const { status, ...common } = filters.value
    const params = { ...common, sortBy: sortBy.value, keyword: keyword.value, page, size }
    return props.mine ? listMyTasks({ ...params, status }) : listTasks(params)
  }
})

function onFilterChange(next: TaskFilterState, active: ActiveTaskFilter[]) {
  filters.value = next
  activeTags.value = active
}

function removeTag(key: keyof TaskFilterState) {
  filterRef.value?.choose(key, undefined)
}

watch([filters, sortBy, keyword], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <div class="task-hall-board stack">
    <TaskFilters ref="filterRef" v-model:sort-by="sortBy" :mine="props.mine" @change="onFilterChange" />

    <div v-if="keyword || activeTags.length" class="active-tokens" aria-label="已选筛选条件">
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
      <el-button v-if="activeTags.length" link type="primary" size="small" @click="filterRef?.reset()">清除全部</el-button>
    </div>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      empty-text="没有找到相关任务"
      @retry="feed.reload"
    >
      <div class="task-grid">
        <TaskCard v-for="task in feed.items.value" :key="task.id" :task="task" :show-status="props.mine" />
      </div>

      <InfiniteFeedFooter
        :count="feed.items.value.length"
        :total="feed.total.value"
        :has-more="feed.hasMore.value"
        :loading="feed.loading.value"
        :loading-more="feed.loadingMore.value"
        :error="feed.loadMoreError.value"
        item-label="个任务"
        @load-more="feed.loadMore"
      />
    </LoadState>
  </div>
</template>

<style scoped>
.task-hall-board {
  min-width: 0;
}

.active-tokens {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.task-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
}

@media (max-width: 1120px) {
  .task-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .task-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
