<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search } from '@lucide/vue'
import { profilePost, useProfileScroll, type ProfileItem } from '@/composables/profile'
import { listMyPosts } from '@/api/account'
import { getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import ReplyHistoryItem from '@/components/community/ReplyHistoryItem.vue'
import FeedPostCard from '@/components/discovery/FeedPostCard.vue'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'

type Board = 'mine' | 'replied' | 'marked'
type MyPostStatus = NonNullable<Query<'listMyPosts'>['status']>
type PostFeedRow = Schema<'MyReplyPostView'> & { card?: ProfileItem }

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
  scope: () => 'POST',
  pageSize: 12,
  getKey: item => item.card?.sourceId ?? item.post?.id ?? Math.random(),
  fetchPage: async (page, size) => {
    const filters = { keyword: keyword.value, tag: tag.value, page, size }
    if (board.value === 'mine') {
      const result = await listMyPosts({ ...filters, status: myStatus.value })
      return { ...result, items: result.items?.map(post => ({ card: profilePost(post) })) }
    }
    if (board.value === 'replied') return listMyRepliedPosts(filters)
    const marked = await getMarkedPosts({ tag: filters.tag })
    const query = filters.keyword?.toLocaleLowerCase()
    const matches = marked.filter(post => !query || [post.title, post.content].some(text => text?.toLocaleLowerCase().includes(query)))
    return { items: matches.map(post => ({ card: profilePost({ ...post, viewerMarked: post.viewerMarked ?? true }) })), total: matches.length }
  }
})

refreshOnChange(change => {
  if (change.kind === 'reaction') return board.value === 'marked' && change.type === 'MARK'
  if (change.kind === 'comments') return board.value === 'replied' && (change.action === 'created' || change.action === 'deleted')
  return change.kind === 'post' && (board.value === 'mine' || feed.items.value.some(row => (row.card?.sourceId ?? row.post?.id) === change.postId))
}, feed.refresh, () => feed.loading.value || feed.loadingMore.value)

const placeholder = computed(() => ({
  marked: '搜索收藏的帖子', replied: '搜索评论或原帖', mine: '搜索我的帖子'
})[board.value])
const emptyText = computed(() => {
  if (keyword.value || tag.value || myStatus.value) return board.value === 'replied' ? '没有找到相关评论' : '没有符合条件的帖子'
  return { marked: '还没有收藏帖子', replied: '还没有发表过评论', mine: '还没有发布帖子' }[board.value]
})

// 追加分页时复用已加载的卡片，只有重新读取该页才替换互动状态。
const posts = computed(() => feed.items.value.flatMap(row => row.card ?? []))

function topic(next?: string) {
  if (board.value === 'mine' && next) {
    void router.push({ name: 'home', query: { view: 'posts', tag: next } })
    return
  }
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

    <LoadState skeleton="list"
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      :empty-text="emptyText"
      :illustration="board === 'replied' ? 'letter' : 'notebook'"
      @retry="feed.reload"
    >
      <template #empty>
        <button v-if="keyword || tag || myStatus" type="button" class="quiet-control" @click="clearFilters">清除筛选</button>
      </template>
      <div v-if="board === 'replied'">
        <ReplyHistoryItem v-for="item in feed.items.value" :key="item.post?.id" :item="item" :keyword="keyword" />
      </div>

      <div v-else>
        <FeedPostCard
          v-for="card in posts" :key="card.sourceId" :item="card"
          compact
          :hide-author="board === 'mine'"
          :active-tag="tag"
          @topic="topic"
          @unmarked="board === 'marked' && feed.refresh()"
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
.search-submit:hover { color: var(--color-brand); }
</style>
