<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Schema } from '@/api/types'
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
const session = useSessionStore()
const search = useDiscoverySearch()
const taskScoped = computed(() => search.view === 'tasks')
const guestBlocked = computed(() => props.filters.followingOnly && !session.identity)
const key = computed(() => JSON.stringify(['discovery', props.filters]))
const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => key.value,
  scope: () => props.filters.itemTypes?.length === 1 ? props.filters.itemTypes[0] : 'all',
  pageSize: 10,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({ ...props.filters, page, size })
})

refreshOnChange(change => {
  if (change.kind === 'follow') return !!props.filters.followingOnly
  if (change.kind === 'post') {
    if (props.filters.itemTypes && !props.filters.itemTypes.includes('POST')) return false
    return change.action === 'created' || change.action === 'edited' ||
      feed.items.value.some(item => item.itemType === 'POST' && item.sourceId === change.postId)
  }
  if (change.kind !== 'task' || change.action === 'reviewed') return false
  return (props.filters.itemTypes?.includes('TASK') ?? true) && (change.action === 'published' ||
    feed.items.value.some(item => item.itemType === 'TASK' && item.sourceId === change.taskId))
}, feed.refresh, () => feed.loading.value || feed.loadingMore.value || !!guestBlocked.value)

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
const itemLabel = computed(() => taskScoped.value ? '项任务' : search.view === 'posts' ? '条帖子' : '条动态')
</script>

<template>
  <div v-if="!search.keyword && (filters.tag || tokens.length)" class="feed-tools" role="group" aria-label="当前筛选">
    <button v-if="filters.tag" type="button" class="filter-token" :aria-label="'移除话题 ' + filters.tag" @click="emit('topic', filters.tag)">
      #{{ filters.tag }} <X :size="13" aria-hidden="true" />
    </button>
    <router-link v-for="token in tokens" :key="token.key" class="filter-token" :aria-label="'移除筛选 ' + token.label"
      :to="{ name: 'home', query: { ...route.query, view: search.view, [token.key]: undefined } }">
      {{ token.label }} <X :size="13" aria-hidden="true" />
    </router-link>
    <router-link v-if="tokens.length > 1 || (filters.tag && tokens.length)" class="action-link"
      :to="{ name: 'home', query: { view: search.view, sort: route.query.sort } }">清除筛选</router-link>
    <span v-if="feed.total.value !== undefined" class="muted tabular feed-tools__count" role="status">
      {{ feed.total.value }} {{ itemLabel }}
    </span>
  </div>

  <LoadState skeleton="feed" v-if="!guestBlocked && !onlyPeople" :loading="feed.loading.value" :error="feed.error.value"
    :empty="feed.empty.value" :empty-text="emptyText" illustration="boat" @retry="feed.reload">
    <template #empty><slot name="empty" /></template>
    <div class="feed-list">
      <FeedPostCard v-for="item in feed.items.value" :key="`${item.itemType}-${item.sourceId}`"
        :item="item" :keyword="filters.keyword" :active-tag="filters.tag" compact @topic="emit('topic', $event)" />
    </div>
    <InfiniteFeedFooter :count="feed.items.value.length" :total="feed.total.value" :has-more="feed.hasMore.value"
      :loading="feed.loading.value" :loading-more="feed.loadingMore.value" :error="feed.loadMoreError.value"
      :item-label="itemLabel" @load-more="feed.loadMore" />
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
  gap: 6px;
  margin: 0 var(--feed-inset) 5px;
  padding: 4px 0 10px;
  border-bottom: 1px solid var(--color-border-soft);
}
.feed-tools__count { margin-left: 4px; font-size: 0.8125rem; }
.feed-list { display: grid; }
</style>
