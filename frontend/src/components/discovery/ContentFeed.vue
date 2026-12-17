<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Schema } from '@/api/types'
import { campusPresets } from '@/constants/campus'
import { contentSorts } from '@/constants/community'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { useSessionStore } from '@/stores/session'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'

import { followingOnly, type FeedView } from '@/composables/discovery'
import { taskCategories, rewardTypes } from '@/constants/task'
export type ContentSort = NonNullable<Query<'listContent'>['sortBy']>

const props = defineProps<{ view?: FeedView }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const view = computed<FeedView>(() => props.view ?? 'latest')
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => view.value === 'posts' && typeof route.query.tag === 'string' ? route.query.tag : undefined)
const following = computed(() => followingOnly(route.query))
const guestBlocked = computed(() => following.value && !session.identity)

function readValue<T extends string>(key: string, values: readonly T[]): T | undefined {
  const raw = route.query[key]
  return typeof raw === 'string' && (values as readonly string[]).includes(raw) ? raw as T : undefined
}

const taskScoped = computed(() => view.value === 'tasks')
const taskCategoryValues = ['ERRAND', 'AGENCY', 'TUTORING'] as const
const rewardTypeValues = ['ONLINE', 'OFFLINE', 'FREE'] as const
const sortValues = ['DEADLINE', 'CREATED_AT'] as const

const category = computed(() => taskScoped.value ? readValue<typeof taskCategoryValues[number]>('category', taskCategoryValues) : undefined)
const rewardType = computed(() => taskScoped.value ? readValue<typeof rewardTypeValues[number]>('rewardType', rewardTypeValues) : undefined)
const campus = computed(() => taskScoped.value ? readValue('campus', campusPresets) : undefined)
const sortBy = computed<ContentSort>(() => taskScoped.value
  ? readValue<ContentSort>('sort', sortValues) ?? 'DEADLINE'
  : 'CREATED_AT')

const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => JSON.stringify([
    'discovery', view.value, following.value, keyword.value, tag.value, category.value, campus.value, rewardType.value, sortBy.value
  ]),
  pageSize: 10,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({
    keyword: keyword.value,
    tag: tag.value,
    followingOnly: following.value || undefined,
    itemTypes: view.value === 'tasks' ? ['TASK'] : view.value === 'posts' ? ['POST'] : undefined,
    category: category.value,
    campus: campus.value,
    rewardType: rewardType.value,
    sortBy: sortBy.value,
    page,
    size
  })
})

watch(
  [keyword, tag, view, following, category, campus, rewardType, sortBy, () => session.identity?.id],
  () => {
    if (guestBlocked.value) return
    void feed.restore()
  },
  { immediate: true }
)

const filters = computed(() => [
  { key: 'scope', label: following.value ? '关注的人' : undefined },
  { key: 'category', label: category.value && taskCategories[category.value] },
  { key: 'rewardType', label: rewardType.value && rewardTypes[rewardType.value] },
  { key: 'campus', label: campus.value }
].filter(filter => filter.label))

const emptyText = computed(() => {
  if (following.value) return '关注的人中没有符合条件的内容'
  if (view.value === 'tasks') return '没有符合条件的求助，换个品类或校区看看'
  return '没有找到相关动态，换个话题或关键词看看'
})

const sortOptions = Object.entries(contentSorts) as [ContentSort, string][]

function chooseSort(next: ContentSort) {
  void router.replace({ query: { ...route.query, sort: next === 'DEADLINE' ? undefined : next } })
}
</script>

<template>
  <div v-if="keyword || tag || taskScoped || following" class="feed-tools" aria-label="当前筛选">
    <div class="feed-tools__tokens">
      <router-link
        v-if="keyword"
        class="filter-token"
        :aria-label="'清除搜索 ' + keyword"
        :to="{ name: 'home', query: { ...route.query, q: undefined } }"
      >
        搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
      </router-link>
      <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="emit('topic', tag)">
        #{{ tag }} <X :size="13" aria-hidden="true" />
      </button>
      <router-link v-for="filter in filters" :key="filter.key" class="filter-token"
        :to="{ name: 'home', query: { ...route.query, view, [filter.key]: undefined } }">
        {{ filter.label }} <X :size="13" />
      </router-link>
      <router-link v-if="filters.length || tag || (keyword && view !== 'latest')" class="action-link"
        :to="{ name: 'home', query: { q: keyword } }">全站搜索</router-link>
      <span v-if="feed.total.value !== undefined" class="muted tabular feed-tools__count">共 {{ feed.total.value }} 条</span>
    </div>

    <div v-if="taskScoped" class="feed-tools__sorts" role="group" aria-label="排序方式">
      <button
        v-for="[value, label] in sortOptions"
        :key="value"
        type="button"
        class="filter-chip"
        :class="{ 'is-active': sortBy === value }"
        :aria-pressed="sortBy === value"
        @click="chooseSort(value)"
      >
        {{ label }}
      </button>
    </div>
  </div>

  <LoadState
    v-if="!guestBlocked"
    :loading="feed.loading.value"
    :error="feed.error.value"
    :empty="feed.empty.value"
    :empty-text="emptyText"
    @retry="feed.reload"
  >
    <div class="feed-list">
      <FeedPostCard
        v-for="item in feed.items.value"
        :key="`${item.itemType}-${item.sourceId}`"
        :item="item"
        :active-tag="tag"
        @topic="emit('topic', $event)"
      />
    </div>

    <InfiniteFeedFooter
      :count="feed.items.value.length"
      :total="feed.total.value"
      :has-more="feed.hasMore.value"
      :loading="feed.loading.value"
      :loading-more="feed.loadingMore.value"
      :error="feed.loadMoreError.value"
      item-label="条动态"
      @load-more="feed.loadMore"
    />
  </LoadState>

  <section v-else class="guest-follow">
    <h2>关注流需要先登录</h2>
    <p>登录后这里只显示你关注的同学发布的帖子与求助，按时间从新到旧排。</p>
    <router-link class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后查看</router-link>
  </section>
</template>

<style scoped>
.feed-tools {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding-bottom: 4px;
}

.feed-tools__tokens {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.feed-tools__count {
  font-size: var(--font-size-xs);
}

.feed-tools__sorts {
  display: flex;
  gap: 6px;
  margin-left: auto;
}

.feed-list {
  display: grid;
}

.guest-follow {
  display: grid;
  justify-items: start;
  gap: 8px;
  padding: 36px 20px;
  border-top: 1px solid var(--color-border-soft);
}

.guest-follow h2 {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 700;
  color: var(--color-text);
}

.guest-follow p {
  margin: 0;
  max-width: 46ch;
  font-size: var(--font-size-sm);
  line-height: 1.7;
  color: var(--color-text-secondary);
}
</style>
