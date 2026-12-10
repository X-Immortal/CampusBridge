<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { taskSorts } from '@/constants/task'
import { X } from '@lucide/vue'
import { listTasks } from '@/api/task'
import { campusTimestamp } from '@/composables/presentation'
import type { Query, Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { useTaskFilters } from '@/composables/task/useTaskFilters'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskFilters from './TaskFilters.vue'
import TaskScopeRail from './TaskScopeRail.vue'
import TaskRow from './TaskRow.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const sortBy = useQueryChoice('sort', Object.keys(taskSorts) as NonNullable<Query<'listTasks'>['sortBy']>[], 'DEADLINE_ASC')
const { form, choose, activeTags, reset } = useTaskFilters()

const feed = useInfiniteFeed<Schema<'TaskListItemView'>>({
  cacheKey: () => JSON.stringify(['tasks', { ...form }, keyword.value, sortBy.value]),
  pageSize: 12,
  getKey: task => task.id ?? 0,
  fetchPage: (page, size) => listTasks({
    ...form,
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

watch(
  () => [form.category, form.rewardType, form.campus, form.requiresProof, sortBy.value, keyword.value],
  () => { void feed.restore() },
  { immediate: true }
)
</script>

<template>
  <div class="hall-shell">
    <TaskScopeRail
      :form="form"
      @category="choose('category', $event)"
      @campus="choose('campus', $event)"
    />

    <div class="hall-main">
      <TaskFilters :form="form" v-model:sort-by="sortBy" @update="choose">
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
            @click="choose(tag.key, undefined)"
          >
            {{ tag.label }} <X :size="13" aria-hidden="true" />
          </button>
          <el-button v-if="activeTags.length" link type="primary" size="small" @click="reset">清除全部</el-button>
        </div>
      </TaskFilters>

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

    <aside class="hall-rail" aria-label="社区热议">
      <RecommendationsPanel posts-only />
    </aside>
  </div>
</template>

<style scoped>
.hall-shell {
  display: grid;
  grid-template-columns: 200px minmax(0, 760px) minmax(0, 260px);
  column-gap: 24px;
  align-items: start;
  max-width: 1268px;
  margin-inline: auto;
}

.hall-main {
  min-width: 0;
}

.hall-rail {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  min-width: 0;
}

.active-tokens {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.task-groups {
  display: grid;
  gap: 10px;
}

.task-group__head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 16px 12px 4px;
}

.task-group:first-child .task-group__head {
  padding-top: 4px;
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
}

@media (max-width: 1180px) {
  .hall-shell {
    grid-template-columns: 200px minmax(0, 760px);
    justify-content: center;
  }

  .hall-rail {
    display: none;
  }
}

@media (max-width: 900px) {
  .hall-shell {
    display: block;
    max-width: none;
  }

  .hall-main {
    margin-top: 12px;
  }
}
</style>
