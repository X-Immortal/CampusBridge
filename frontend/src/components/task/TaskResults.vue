<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { taskSorts } from '@/constants/task'
import { X } from '@lucide/vue'
import { listTasks } from '@/api/task'
import { campusTimestamp } from '@/composables/presentation'
import type { Query, Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskFilters, { type ActiveTaskFilter, type TaskFilterState } from './TaskFilters.vue'
import TaskRow from './TaskRow.vue'

const route = useRoute()
const filterRef = ref<InstanceType<typeof TaskFilters>>()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const filters = shallowRef<TaskFilterState>({})
const activeTags = shallowRef<ActiveTaskFilter[]>([])
const sortBy = useQueryChoice('sort', Object.keys(taskSorts) as NonNullable<Query<'listTasks'>['sortBy']>[], 'DEADLINE_ASC')

const feed = useInfiniteFeed<Schema<'TaskListItemView'>>({
  cacheKey: () => JSON.stringify(['tasks', filters.value, keyword.value, sortBy.value]),
  pageSize: 12,
  getKey: task => task.id ?? 0,
  fetchPage: (page, size) => listTasks({
    ...filters.value,
    sortBy: sortBy.value,
    keyword: keyword.value,
    page,
    size
  })
})

const dayMs = 86_400_000
const buckets = [
  { key: 'today', title: '今天截止', within: dayMs },
  { key: 'soon', title: '三天内截止', within: 3 * dayMs },
  { key: 'week', title: '一周内截止', within: 7 * dayMs },
  { key: 'later', title: '一周以后', within: Number.POSITIVE_INFINITY }
] as const

const grouped = computed(() => sortBy.value === 'DEADLINE_ASC')
const groups = computed(() => {
  const items = feed.items.value
  if (!grouped.value) return [{ key: 'all', title: '', items }]
  const now = Date.now()
  const result = buckets.map(bucket => ({ key: bucket.key as string, title: bucket.title as string, items: [] as typeof items }))
  for (const task of items) {
    const instant = campusTimestamp(task.deadline)
    const remaining = Number.isNaN(instant) ? Number.POSITIVE_INFINITY : instant - now
    const index = buckets.findIndex(bucket => remaining < bucket.within)
    result[index < 0 ? result.length - 1 : index].items.push(task)
  }
  return result.filter(group => group.items.length > 0)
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
  <div class="task-hall-board">
    <header class="hall-head">
      <h1 class="hall-head__title">任务大厅</h1>
      <p v-if="feed.total.value !== undefined" class="hall-head__count tabular">
        共 {{ feed.total.value }} 个可接任务
      </p>
    </header>

    <TaskFilters ref="filterRef" v-model:sort-by="sortBy" @change="onFilterChange" />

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
      empty-text="没有符合条件的任务，换个品类或校区看看"
      @retry="feed.reload"
    >
      <div class="task-groups">
        <section v-for="group in groups" :key="group.key" class="task-group" :aria-label="group.title || undefined">
          <header v-if="group.title" class="task-group__head">
            <h2 class="task-group__title">{{ group.title }}</h2>
            <span class="task-group__count tabular">{{ group.items.length }}</span>
          </header>

          <div class="task-group__rows">
            <TaskRow
              v-for="task in group.items"
              :key="task.id"
              :task="task"
              :relative="!group.title"
            />
          </div>
        </section>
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

.hall-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding: 2px 0 4px;
}

.hall-head__title {
  margin: 0;
  font-size: 1.5rem;
  font-weight: 750;
  letter-spacing: -0.025em;
  line-height: 1.25;
  color: var(--color-text);
}

.hall-head__count {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.active-tokens {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 4px 0 2px;
}

.task-groups {
  display: grid;
  gap: 10px;
}

.task-group__head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 16px 14px 4px;
}

.task-group:first-child .task-group__head {
  padding-top: 6px;
}

.task-group__title {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  letter-spacing: 0.01em;
  color: var(--color-text);
}

.task-group__count {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-group__rows {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  column-gap: 64px;
}

@media (min-width: 1180px) {
  .task-group__rows {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
