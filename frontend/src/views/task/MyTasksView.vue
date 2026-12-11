<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import type { Query, Schema } from '@/api/types'
import { taskSorts, taskStatuses } from '@/constants/task'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskCard from '@/components/task/TaskCard.vue'
import { useQueryChoice } from '@/composables/useQueryChoice'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'

type MyRole = Query<'listMyTasks'>['role']
type MyStatus = Query<'listMyTasks'>['status']

const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const role = useQueryChoice<NonNullable<MyRole>>('role', ['REQUESTER', 'PROVIDER'])
const status = useQueryChoice<NonNullable<MyStatus>>('status', Object.keys(taskStatuses) as NonNullable<MyStatus>[])
const sortBy = useQueryChoice('sort', Object.keys(taskSorts) as NonNullable<Query<'listMyTasks'>['sortBy']>[], 'CREATED_AT_DESC')

const roleTabs: { value: MyRole; label: string }[] = [
  { value: undefined, label: '全部参与' },
  { value: 'REQUESTER', label: '我发布的' },
  { value: 'PROVIDER', label: '我接单的' }
]

const statusEntries = Object.entries(taskStatuses) as [NonNullable<MyStatus>, string][]

const feed = useInfiniteFeed<Schema<'TaskListItemView'>>({
  cacheKey: () => JSON.stringify(['my-tasks', role.value, status.value, sortBy.value, keyword.value]),
  pageSize: 12,
  getKey: task => task.id ?? Math.random(),
  fetchPage: (page, size) => listMyTasks({
    role: role.value,
    status: status.value,
    sortBy: sortBy.value,
    keyword: keyword.value,
    page,
    size
  })
})

watch([role, status, sortBy, keyword], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <WorkspaceTaskNav>
    <header class="ws-head">
      <h1 class="sr-only">任务记录</h1>
      <div class="ws-head__top">
        <div class="segment-group" role="group" aria-label="按参与角色筛选">
          <button
            v-for="tab in roleTabs"
            :key="tab.label"
            type="button"
            class="segment-btn"
            :class="{ 'is-active': role === tab.value }"
            @click="role = tab.value"
          >
            {{ tab.label }}
          </button>
        </div>

        <el-select v-model="sortBy" size="small" aria-label="排序方式" class="ws-sort control-select">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>
      </div>

      <div class="ws-chips" role="group" aria-label="按任务状态筛选">
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': !status }"
          @click="status = undefined"
        >
          全部状态
        </button>
        <button
          v-for="[value, label] in statusEntries"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': status === value }"
          @click="status = value"
        >
          {{ label }}
        </button>
        <router-link
          v-if="keyword"
          class="filter-token"
          :aria-label="'清除搜索 ' + keyword"
          :to="{ path: route.path, query: { ...route.query, q: undefined } }"
        >
          搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
        </router-link>
      </div>
    </header>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      empty-text="当前筛选下还没有任务记录"
      @retry="feed.reload"
    >
      <div class="ws-task-grid">
        <TaskCard v-for="task in feed.items.value" :key="task.id" :task="task" show-status />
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
  </WorkspaceTaskNav>
</template>

<style scoped>
.ws-head {
  display: grid;
  gap: 10px;
}

.ws-head__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.ws-sort {
  width: 132px;
}

.ws-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.ws-task-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

@media (max-width: 720px) {
  .ws-task-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
