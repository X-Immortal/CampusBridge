<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Schema } from '@/api/types'
import { contentSorts } from '@/constants/community'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { useSessionStore } from '@/stores/session'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import { taskCategories, rewardTypes } from '@/constants/task'

const props = defineProps<{ filters: Query<'listContent'>; hasPeople?: boolean }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const taskScoped = computed(() => search.view === 'tasks')
const guestBlocked = computed(() => props.filters.followingOnly && !session.identity)
const key = computed(() => JSON.stringify(['discovery', props.filters]))
const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => key.value,
  pageSize: 10,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({ ...props.filters, page, size })
})

watch([key, guestBlocked], () => {
  if (!guestBlocked.value) void feed.restore()
}, { immediate: true })

defineExpose({ items: feed.items, empty: feed.empty })

const tokens = computed(() => {
  const { followingOnly, category, rewardType, campus } = props.filters
  return [
    { key: 'scope', label: followingOnly ? '关注的人' : undefined },
    { key: 'category', label: category && taskCategories[category] },
    { key: 'rewardType', label: rewardType && rewardTypes[rewardType] },
    { key: 'campus', label: campus }
  ].filter(filter => filter.label)
})
const emptyText = computed(() => {
  if (search.keyword) {
    const kind = taskScoped.value ? '任务' : search.view === 'posts' ? '帖子' : '内容'
    const source = props.filters.followingOnly ? '关注的人中' : ''
    return source + '没找到与「' + search.keywordLabel + '」相关的' + kind
  }
  if (props.filters.followingOnly) return '关注的人中没有符合条件的内容'
  if (taskScoped.value) return '没有符合条件的任务'
  return search.view === 'posts' ? '没有符合条件的帖子' : '没有找到相关内容'
})
const onlyPeople = computed(() => props.hasPeople && feed.empty.value)
const sortOptions = Object.entries(contentSorts) as [keyof typeof contentSorts, string][]

function chooseSort(next: keyof typeof contentSorts) {
  void router.replace({ query: { ...route.query, sort: next === 'DEADLINE' ? undefined : next } })
}
</script>

<template>
  <div v-if="!search.keyword && (filters.tag || taskScoped || filters.followingOnly)" class="feed-tools" aria-label="当前筛选">
    <div class="feed-tools__tokens">
      <button v-if="filters.tag" type="button" class="filter-token" :aria-label="'移除话题 ' + filters.tag" @click="emit('topic', filters.tag)">
        #{{ filters.tag }} <X :size="13" aria-hidden="true" />
      </button>
      <router-link v-for="token in tokens" :key="token.key" class="filter-token"
        :to="{ name: 'home', query: { ...route.query, view: search.view, [token.key]: undefined } }">
        {{ token.label }} <X :size="13" />
      </router-link>
      <router-link v-if="tokens.length > 1" class="action-link"
        :to="{ name: 'home', query: { q: search.keyword || undefined, view: search.view, sort: route.query.sort } }">重置筛选</router-link>
      <span v-if="feed.total.value !== undefined" class="muted tabular feed-tools__count">
        共 {{ feed.total.value }} 条
      </span>
    </div>
    <div v-if="taskScoped" class="feed-tools__sorts" role="group" aria-label="排序方式">
      <button v-for="[value, label] in sortOptions" :key="value" type="button" class="filter-chip"
        :class="{ 'is-active': filters.sortBy === value }" :aria-pressed="filters.sortBy === value" @click="chooseSort(value)">
        {{ label }}
      </button>
    </div>
  </div>

  <LoadState v-if="!guestBlocked && !onlyPeople" :loading="feed.loading.value" :error="feed.error.value"
    :empty="feed.empty.value" :empty-text="emptyText" @retry="feed.reload">
    <template #empty><slot name="empty" /></template>
    <div class="feed-list">
      <FeedPostCard v-for="item in feed.items.value" :key="`${item.itemType}-${item.sourceId}`"
        :item="item" :keyword="filters.keyword" :active-tag="filters.tag" compact @topic="emit('topic', $event)" />
    </div>
    <InfiniteFeedFooter :count="feed.items.value.length" :total="feed.total.value" :has-more="feed.hasMore.value"
      :loading="feed.loading.value" :loading-more="feed.loadingMore.value" :error="feed.loadMoreError.value"
      item-label="条动态" @load-more="feed.loadMore" />
  </LoadState>
  <router-link v-else-if="guestBlocked" class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">
    登录后查看关注的人
  </router-link>
</template>

<style scoped>
.feed-tools {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 0 var(--feed-inset) 4px;
}
.feed-tools__tokens { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; min-width: 0; }
.feed-tools__count { font-size: var(--font-size-xs); }
.feed-tools__sorts { display: flex; gap: 6px; margin-left: auto; }
.feed-list { display: grid; }
</style>
