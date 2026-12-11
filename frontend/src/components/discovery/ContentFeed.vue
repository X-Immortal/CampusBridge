<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { useSessionStore } from '@/stores/session'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'

export type FeedView = 'latest' | 'following' | 'tasks' | 'posts'

const props = defineProps<{ view?: FeedView }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const session = useSessionStore()

const view = computed<FeedView>(() => props.view ?? 'latest')
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const guestBlocked = computed(() => view.value === 'following' && !session.identity)

const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => JSON.stringify(['discovery', view.value, keyword.value, tag.value]),
  pageSize: 10,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({
    keyword: keyword.value,
    tag: tag.value,
    followingOnly: view.value === 'following' || undefined,
    itemTypes: view.value === 'tasks' ? ['TASK'] : view.value === 'posts' ? ['POST'] : undefined,
    page,
    size
  })
})

watch([keyword, tag, view, () => session.identity?.id], () => {
  if (guestBlocked.value) return
  void feed.restore()
}, { immediate: true })
</script>

<template>
  <div v-if="keyword || tag" class="active-filter-strip" aria-label="当前筛选">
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
    <span v-if="feed.total.value !== undefined" class="muted tabular feed-strip-count">共 {{ feed.total.value }} 条</span>
  </div>

  <LoadState
    v-if="!guestBlocked"
    :loading="feed.loading.value"
    :error="feed.error.value"
    :empty="feed.empty.value"
    :empty-text="view === 'following' ? '你关注的人还没有发布内容，去社区逛逛，遇到聊得来的同学点一下关注' : '没有找到相关动态，换个话题或关键词看看'"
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
.active-filter-strip {
  padding-bottom: 4px;
}

.feed-strip-count {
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
