<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listMyPosts } from '@/api/account'
import { getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PostRow from '@/components/community/PostRow.vue'
import MyShell from '@/components/account/MyShell.vue'

type PostFeedRow = Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal'>
type MyPostStatus = Query<'listMyPosts'>['status']
type Board = 'mine' | 'marked' | 'replied'

const props = defineProps<{ initialTab: Board }>()
const route = useRoute()
const router = useRouter()

const heads: Record<Board, { title: string; empty: string }> = {
  mine: { title: '我发布的', empty: '当前筛选下没有发帖记录' },
  replied: { title: '我回复的', empty: '还没有回复过帖子' },
  marked: { title: '我收藏的', empty: '还没有收藏的帖子' }
}

const head = computed(() => heads[props.initialTab])
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const myStatus = useQueryChoice<NonNullable<MyPostStatus>>('status', ['PUBLISHED', 'PENDING_REVIEW', 'REJECTED', 'CLOSED', 'HIDDEN'])

const myStatusFilters: { value: MyPostStatus; label: string }[] = [
  { value: undefined, label: '全部状态' },
  { value: 'PUBLISHED', label: postStatuses.PUBLISHED },
  { value: 'PENDING_REVIEW', label: postStatuses.PENDING_REVIEW },
  { value: 'REJECTED', label: postStatuses.REJECTED },
  { value: 'CLOSED', label: postStatuses.CLOSED },
  { value: 'HIDDEN', label: postStatuses.HIDDEN }
]

const currentRouteName = computed(() => {
  if (props.initialTab === 'marked') return 'marked-posts'
  if (props.initialTab === 'replied') return 'replied-posts'
  return 'my-posts'
})

const feed = useInfiniteFeed<PostFeedRow>({
  cacheKey: () => JSON.stringify([currentRouteName.value, keyword.value, tag.value, myStatus.value]),
  pageSize: 12,
  getKey: item => item.post?.id ?? Math.random(),
  fetchPage: async (page, size) => {
    const filters = { keyword: keyword.value, tag: tag.value, page, size }
    if (props.initialTab === 'mine') {
      const result = await listMyPosts({ ...filters, status: myStatus.value })
      return { ...result, items: result.items?.map(post => ({ post })) }
    }
    if (props.initialTab === 'replied') return listMyRepliedPosts(filters)
    const marked = await getMarkedPosts({ tag: filters.tag })
    const query = filters.keyword?.toLocaleLowerCase()
    const matches = marked.filter(post => !query || [post.title, post.content].some(text => text?.toLocaleLowerCase().includes(query)))
    return { items: matches.map(post => ({ post })), total: matches.length }
  }
})

function topic(next?: string) {
  void router.push({ name: currentRouteName.value, query: { ...route.query, tag: next } })
}

watch([keyword, tag, myStatus, () => props.initialTab], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">{{ head.title }}</h1>

      <div v-if="keyword || tag" class="mine-chips">
        <router-link
          v-if="keyword"
          class="filter-token"
          :aria-label="'清除搜索 ' + keyword"
          :to="{ name: currentRouteName, query: { ...route.query, q: undefined } }"
        >
          搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
        </router-link>
        <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic()">
          #{{ tag }} <X :size="13" aria-hidden="true" />
        </button>
      </div>
    </header>

    <div v-if="initialTab === 'mine'" class="mine-chips" role="group" aria-label="按状态筛选">
      <button
        v-for="item in myStatusFilters"
        :key="item.label"
        type="button"
        class="filter-chip"
        :class="{ 'is-active': myStatus === item.value }"
        @click="myStatus = item.value"
      >
        {{ item.label }}
      </button>
    </div>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      :empty-text="head.empty"
      @retry="feed.reload"
    >
      <div class="post-stream paper-list">
        <div v-for="item in feed.items.value" :key="item.post?.id" class="paper-list__row">
          <PostRow
            v-if="item.post"
            :post="item.post"
            :active-tag="tag"
            :show-status="initialTab === 'mine'"
            @topic="topic"
          />
          <div v-if="item.replies?.length" class="reply-excerpt">
            <span class="muted">我的回复（共 {{ item.replyTotal ?? item.replies.length }} 条）</span>
            <div v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</div>
          </div>
        </div>
      </div>

      <InfiniteFeedFooter
        :count="feed.items.value.length"
        :total="feed.total.value"
        :has-more="feed.hasMore.value"
        :loading="feed.loading.value"
        :loading-more="feed.loadingMore.value"
        :error="feed.loadMoreError.value"
        item-label="条帖子"
        @load-more="feed.loadMore"
      />
    </LoadState>
  </MyShell>
</template>

<style scoped>
.post-stream {
  display: grid;
}

.reply-excerpt {
  display: grid;
  gap: 4px;
  padding-top: 2px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}
</style>
