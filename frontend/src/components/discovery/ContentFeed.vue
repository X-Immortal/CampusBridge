<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result, Schema } from '@/api/types'
import { contentSorts } from '@/constants/community'
import { taskCategories } from '@/constants/task'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import PostCard from '@/components/community/PostCard.vue'
import FeedEntry from './FeedEntry.vue'

const route = useRoute()
const router = useRouter()
const page = ref(1)
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const sortBy = ref<Query<'listContent'>['sortBy']>('CREATED_AT')
const { data, loading, error, load } = useRequest<Result<'listContent'>>()
const reload = () => load(() => listContent({ keyword: keyword.value, tag: tag.value, sortBy: sortBy.value, page: page.value, size: 12 }))

watch([keyword, tag, sortBy], () => { page.value = 1 }, { flush: 'sync' })
watch([page, keyword, tag, sortBy], reload, { immediate: true })

function topic(next: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

function taskCategory(value?: string) {
  return value && Object.hasOwn(taskCategories, value) ? taskCategories[value as keyof typeof taskCategories] : '互助任务'
}

function postSummary(item: Schema<'ContentItemView'>) {
  return {
    id: item.sourceId, title: item.title, content: item.summary, authorName: item.authorName,
    createdAt: item.createdAt, tags: item.tags
  }
}
</script>

<template>
  <section class="paper-surface">
    <div class="browse-toolbar">
      <div class="browse-toolbar__filters">
        <div class="feed-sort-tabs" role="group" aria-label="动态排序">
          <button
            v-for="(label, value) in contentSorts"
            :key="value"
            type="button"
            class="feed-sort-tab"
            :aria-pressed="sortBy === value"
            @click="sortBy = value"
          >
            {{ label }}
          </button>
        </div>
        <router-link v-if="keyword" class="filter-token" :aria-label="'清除搜索 ' + keyword" :to="{ name: 'home', query: { ...route.query, q: undefined } }">
          {{ keyword }} <X :size="13" aria-hidden="true" />
        </router-link>
        <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic(tag)">
          #{{ tag }} <X :size="13" aria-hidden="true" />
        </button>
      </div>
      <span v-if="data?.total !== undefined" class="feed-total tabular">{{ data.total }} 条动态</span>
    </div>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有找到相关动态" @retry="reload">
      <div class="mixed-feed">
        <template v-for="item in data?.items ?? []" :key="`${item.itemType}-${item.sourceId}`">
          <PostCard v-if="item.itemType === 'POST'" :post="postSummary(item)" :active-tag="tag" :show-status="false" badge="社区帖子" @topic="topic" />
          <FeedEntry
            v-else-if="item.itemType === 'TASK'"
            :title="item.title" :summary="item.summary" :author="item.authorName" :created-at="item.createdAt"
            :badge="taskCategory(item.category)"
            :destination="item.sourceId ? { name: 'task-detail', params: { taskId: item.sourceId } } : undefined"
          >
            <template #footer>
              <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
              <span v-if="item.rewardType === 'OFFLINE' && item.rewardDescription" class="feed-meta">{{ item.rewardDescription }}</span>
            </template>
          </FeedEntry>
        </template>
      </div>
    </LoadState>
  </section>
  <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
</template>

<style scoped>
.feed-sort-tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.feed-sort-tab {
  padding: 5px 11px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.feed-sort-tab:hover {
  color: var(--color-text);
  background: var(--color-surface-subtle);
}

.feed-sort-tab[aria-pressed='true'] {
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  font-weight: 650;
}

.feed-total {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.feed-meta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.feed-meta.is-urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

.mixed-feed > * + * {
  border-top: 1px solid var(--color-border-soft);
}
</style>
