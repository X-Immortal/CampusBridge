<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import { listTasks } from '@/api/task'
import type { Query, Schema } from '@/api/types'
import { taskSorts } from '@/constants/task'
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
const sortBy = ref<Query<'listMyTasks'>['sortBy']>('CREATED_AT_DESC')

const feed = useInfiniteFeed<Schema<'TaskListItemView'>>({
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

watch([filters, sortBy, keyword], () => { void feed.reload() }, { immediate: true })
</script>

<template>
  <div class="browse-layout--tasks">
    <aside class="browse-rail">
      <TaskFilters ref="filterRef" :mine="props.mine" @change="onFilterChange" />
    </aside>

    <div class="browse-main">
      <div class="task-results-bar">
        <div class="task-results-bar__left">
          <div class="sort-strip" role="group" aria-label="任务排序">
            <button
              v-for="(label, value) in taskSorts"
              :key="value"
              type="button"
              class="sort-strip__btn"
              :aria-pressed="sortBy === value"
              @click="sortBy = value"
            >
              {{ label }}
            </button>
          </div>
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

        <span v-if="feed.total.value !== undefined" class="task-results-bar__total tabular">
          共 <strong>{{ feed.total.value }}</strong> 个任务
        </span>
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
  padding: 6px 12px;
  border-radius: var(--radius-card);
  background: rgba(255, 255, 255, 0.76);
  border: 1px solid var(--color-border-soft);
}

:root[data-style='retro'] .task-results-bar {
  background: #f5efe3;
  border-color: #dfd6c5;
}

.task-results-bar__left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.sort-strip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.sort-strip__btn {
  padding: 5px 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.sort-strip__btn:hover {
  color: var(--color-text);
  background: rgba(255, 254, 251, 0.72);
}

.sort-strip__btn[aria-pressed='true'] {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 700;
}

:root[data-style='retro'] .sort-strip__btn[aria-pressed='true'] {
  background: var(--color-surface);
  border-color: #dcd1be;
  color: var(--color-brand);
}

.task-results-bar__total {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-results-bar__total strong {
  color: var(--color-text);
  font-weight: 700;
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
