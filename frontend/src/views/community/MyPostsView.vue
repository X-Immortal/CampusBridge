<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listMyPosts } from '@/api/account'
import { getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { formatRelativeTime } from '@/composables/presentation'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import MyShell from '@/components/account/MyShell.vue'
import RecordRow from '@/components/shared/RecordRow.vue'

type Board = 'mine' | 'replied' | 'marked'
type MyPostStatus = NonNullable<Query<'listMyPosts'>['status']>
type PostFeedRow = Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal' | 'lastReplyAt'>

/**
 * 三种帖子记录关注点不同，形态也不同：
 * 我发布的在意「它现在怎么了」，用记录行；我回复的在意「我说了什么」，回复正文当主体；
 * 我收藏的是要回头再看的内容，直接用发现页的浏览卡片。
 */
const boards: { key: Board; label: string }[] = [
  { key: 'mine', label: '我发布的' },
  { key: 'replied', label: '我回复的' },
  { key: 'marked', label: '我收藏的' }
]

const myStatusOrder: MyPostStatus[] = ['PUBLISHED', 'PENDING_REVIEW', 'REJECTED', 'CLOSED', 'HIDDEN']

const route = useRoute()
const router = useRouter()

const board = computed<Board>(() => {
  const raw = route.query.board
  return raw === 'replied' || raw === 'marked' ? raw : 'mine'
})
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const myStatus = computed<MyPostStatus | undefined>(() => {
  const raw = route.query.status
  return typeof raw === 'string' && myStatusOrder.includes(raw as MyPostStatus) ? raw as MyPostStatus : undefined
})

const routeName = computed(() => (board.value === 'mine' ? 'my-posts' : board.value === 'replied' ? 'replied-posts' : 'marked-posts'))

function selectBoard(next: Board) {
  if (board.value === next) return
  void router.replace({ query: { ...route.query, board: next === 'mine' ? undefined : next, status: undefined } })
}

function selectStatus(next?: MyPostStatus) {
  void router.replace({ query: { ...route.query, status: next } })
}

const feed = useInfiniteFeed<PostFeedRow>({
  cacheKey: () => JSON.stringify([routeName.value, keyword.value, tag.value, myStatus.value]),
  pageSize: 12,
  getKey: item => item.post?.id ?? Math.random(),
  fetchPage: async (page, size) => {
    const filters = { keyword: keyword.value, tag: tag.value, page, size }
    if (board.value === 'mine') {
      const result = await listMyPosts({ ...filters, status: myStatus.value })
      return { ...result, items: result.items?.map(post => ({ post })) }
    }
    if (board.value === 'replied') return listMyRepliedPosts(filters)
    const marked = await getMarkedPosts({ tag: filters.tag })
    const query = filters.keyword?.toLocaleLowerCase()
    const matches = marked.filter(post => !query || [post.title, post.content].some(text => text?.toLocaleLowerCase().includes(query)))
    return { items: matches.map(post => ({ post })), total: matches.length }
  }
})

/** 收藏的内容还原成发现页卡片，只带帖子本身需要的字段。 */
function markedCard(post: Schema<'PostView'>): Schema<'ContentItemView'> {
  return {
    itemType: 'POST',
    sourceId: post.id,
    title: post.title,
    summary: post.content,
    tags: post.tags,
    authorId: post.authorId,
    authorName: post.authorName,
    authorAvatarUrl: post.authorAvatarUrl,
    createdAt: post.createdAt,
    likeCount: post.likeCount,
    replyCount: post.replyCount,
    imageCount: post.imageCount,
    images: post.coverUrl ? [post.coverUrl] : []
  }
}

function topic(next?: string) {
  void router.replace({ query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

watch([keyword, tag, board, myStatus], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">我的帖子</h1>

      <div v-if="keyword || tag" class="mine-chips">
        <router-link
          v-if="keyword"
          class="filter-token"
          :aria-label="'清除搜索 ' + keyword"
          :to="{ name: routeName, query: { ...route.query, q: undefined } }"
        >
          搜索：{{ keyword }}
        </router-link>
        <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic()">
          #{{ tag }}
        </button>
      </div>
    </header>

    <div class="mine-tabs" role="tablist" aria-label="帖子记录类型">
      <button
        v-for="item in boards"
        :key="item.key"
        type="button"
        role="tab"
        class="mine-tab"
        :class="{ 'is-active': board === item.key }"
        :aria-selected="board === item.key"
        @click="selectBoard(item.key)"
      >
        {{ item.label }}
      </button>
    </div>

    <div v-if="board === 'mine'" class="mine-chips" role="group" aria-label="按状态筛选">
      <button type="button" class="filter-chip" :class="{ 'is-active': !myStatus }" @click="selectStatus()">全部状态</button>
      <button
        v-for="item in myStatusOrder"
        :key="item"
        type="button"
        class="filter-chip"
        :class="{ 'is-active': myStatus === item }"
        @click="selectStatus(item)"
      >
        {{ postStatuses[item] }}
      </button>
    </div>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      empty-text="这里还没有记录"
      @retry="feed.reload"
    >
      <!-- 我发布的：状态在前，标题与摘要说明它是什么 -->
      <div v-if="board === 'mine'">
        <RecordRow
          v-for="item in feed.items.value"
          :key="item.post?.id"
          :title="item.post?.title || '无标题帖子'"
          :description="item.post?.content"
          :meta="[
            item.post?.replyCount ? `${item.post.replyCount} 条回复` : undefined,
            item.post?.createdAt ? formatRelativeTime(item.post.createdAt) : undefined
          ]"
          :to="item.post?.id ? { name: 'post-detail', params: { postId: item.post.id } } : undefined"
        >
          <template #status>
            <span v-if="item.post?.status && item.post.status !== 'PUBLISHED'" class="cb-badge cb-badge--neutral">
              {{ postStatuses[item.post.status] }}
            </span>
          </template>
        </RecordRow>
      </div>

      <!-- 我回复的：以我说过的话为主体，帖子标题只作上下文 -->
      <div v-else-if="board === 'replied'">
        <RecordRow
          v-for="item in feed.items.value"
          :key="item.post?.id"
          :title="item.replies?.[0]?.content || '回复已删除'"
          :meta="[
            item.post?.title ? `回复《${item.post.title}》` : undefined,
            item.replies?.[0]?.createdAt ? formatRelativeTime(item.replies[0].createdAt) : undefined,
            (item.replyTotal ?? 1) > 1 ? `另有 ${(item.replyTotal ?? 1) - 1} 条回复` : undefined
          ]"
          :to="item.post?.id ? { name: 'post-detail', params: { postId: item.post.id } } : undefined"
        />
      </div>

      <!-- 我收藏的：还原成浏览卡片 -->
      <div v-else class="marked-stream">
        <FeedPostCard
          v-for="item in feed.items.value"
          :key="item.post?.id"
          :item="markedCard(item.post!)"
          :active-tag="tag"
          @topic="topic"
        />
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
.marked-stream {
  display: grid;
}

.marked-stream > :deep(.feed-card:first-child) {
  border-top: 0;
  padding-top: 4px;
}
</style>
