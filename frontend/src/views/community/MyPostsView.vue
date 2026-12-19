<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MessageSquare, Search } from '@lucide/vue'
import { profilePost, useProfileScroll } from '@/composables/profile'
import { listMyPosts } from '@/api/account'
import { getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { formatRelativeTime } from '@/composables/presentation'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import RecordRow from '@/components/shared/RecordRow.vue'

type Board = 'mine' | 'replied' | 'marked'
type MyPostStatus = NonNullable<Query<'listMyPosts'>['status']>
type PostFeedRow = Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal' | 'lastReplyAt'>

const myStatusOrder: MyPostStatus[] = ['PUBLISHED', 'PENDING_REVIEW', 'REJECTED', 'CLOSED', 'HIDDEN']

const route = useRoute()
const router = useRouter()

const props = defineProps<{ board: Board }>()
const board = computed(() => props.board)
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const myStatus = computed<MyPostStatus | undefined>(() => {
  if (board.value !== 'mine') return undefined
  const raw = route.query.status
  return typeof raw === 'string' && myStatusOrder.includes(raw as MyPostStatus) ? raw as MyPostStatus : undefined
})

const search = ref('')
watch(keyword, value => { search.value = value ?? '' }, { immediate: true })
watch(search, (value, _, onCleanup) => {
  if (value.trim() === (keyword.value ?? '')) return
  const timer = window.setTimeout(() => submitSearch(), 300)
  onCleanup(() => window.clearTimeout(timer))
})

function submitSearch(status: MyPostStatus | '' | undefined = myStatus.value) {
  void router.replace({ query: { ...route.query, q: search.value.trim() || undefined, status: status || undefined } })
}

function clearFilters() {
  search.value = ''
  void router.replace({ query: { tab: route.query.tab } })
}

const feed = useInfiniteFeed<PostFeedRow>({
  cacheKey: () => JSON.stringify([board.value, route.params.userId, keyword.value, tag.value, myStatus.value]),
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

const placeholder = computed(() => ({
  marked: '搜索收藏的帖子', replied: '搜索回复过的帖子', mine: '搜索我的帖子'
})[board.value])
const emptyText = computed(() => {
  if (keyword.value || tag.value || myStatus.value) return '没有符合条件的帖子'
  return { marked: '还没有收藏帖子', replied: '还没有回复帖子', mine: '还没有发布帖子' }[board.value]
})

const posts = computed(() => feed.items.value.flatMap(({ post }) => {
  if (!post) return []
  const card = profilePost(post)
  if (board.value === 'mine') card.images = []
  else if (board.value === 'marked') card.viewerMarked ??= true
  return [{ post, card }]
}))

function topic(next?: string) {
  void router.replace({ query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

watch([keyword, tag, board, myStatus], () => { void feed.restore() }, { immediate: true })
useProfileScroll(feed.loading)
</script>

<template>
  <section class="profile-list">
    <form class="mine-search" role="search" @submit.prevent="submitSearch()">
      <el-input v-model="search" clearable :placeholder="placeholder" :aria-label="placeholder" @clear="submitSearch()">
        <template #prefix>
          <button type="submit" class="search-submit" aria-label="搜索"><Search :size="16" aria-hidden="true" /></button>
        </template>
      </el-input>
      <el-select
        v-if="board === 'mine'" class="post-status" aria-label="帖子状态" placeholder="全部状态"
        :model-value="myStatus ?? ''" @change="submitSearch($event)"
      >
        <el-option value="" label="全部状态" />
        <el-option v-for="item in myStatusOrder" :key="item" :value="item" :label="postStatuses[item]" />
      </el-select>
      <button v-if="tag" type="button" class="filter-token" @click="topic()">#{{ tag }} ×</button>
    </form>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      :empty-text="emptyText"
      @retry="feed.reload"
    >
      <template #empty>
        <button v-if="keyword || tag || myStatus" type="button" class="quiet-control" @click="clearFilters">清除筛选</button>
      </template>
      <div v-if="board === 'mine'">
        <FeedPostCard
          v-for="{ post, card } in posts" :key="post.id" :item="card" compact hide-author
        >
          <template #footer>
            <div class="post-meta">
              <router-link
                v-if="post.id && (post.status === 'PUBLISHED' || post.status === 'CLOSED')" :to="{ name: 'post-detail', params: { postId: post.id }, hash: '#post-replies' }"
              >
                <MessageSquare :size="15" aria-hidden="true" />
                {{ post.replyCount ? post.replyCount + ' 条回复' : '查看讨论' }}
              </router-link>
              <span v-if="post.status && post.status !== 'PUBLISHED'" class="cb-badge cb-badge--neutral">
                {{ postStatuses[post.status] }}
              </span>
            </div>
          </template>
        </FeedPostCard>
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
          :to="item.post?.id ? { name: 'post-detail', params: { postId: item.post.id }, query: { reply: item.replies?.[0]?.id }, hash: '#post-replies' } : undefined"
        />
      </div>

      <!-- 我收藏的：还原成浏览卡片 -->
      <div v-else>
        <FeedPostCard
          v-for="{ card } in posts" :key="card.sourceId" :item="card"
          compact
          :active-tag="tag"
          @topic="topic"
          @unmarked="feed.reload"
        />
      </div>

      <InfiniteFeedFooter
        v-if="feed.hasMore.value || feed.items.value.length > 12"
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
  </section>
</template>

<style scoped>
.mine-search { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; padding-top: 16px; }
.mine-search .el-input { flex: 1; min-width: 130px; max-width: 370px; }
.post-status { flex: 0 0 124px; }
.search-submit {
  display: flex;
  align-items: center;
  height: 30px;
  padding: 0;
  border: 0;
  color: var(--color-text-muted);
  background: none;
  cursor: pointer;
}
.post-meta {
  display: flex;
  gap: 12px;
  align-items: center;
  font-size: 13px;
  color: var(--color-text-muted);
  padding-top: 4px;
}
.post-meta a { display: inline-flex; align-items: center; gap: 5px; }
.search-submit:hover, .post-meta a:hover { color: var(--color-brand); }
</style>
