<script setup lang="ts">
import { computed, ref, watch } from 'vue'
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
  const raw = route.query.status
  return typeof raw === 'string' && myStatusOrder.includes(raw as MyPostStatus) ? raw as MyPostStatus : undefined
})

const search = ref('')
watch(keyword, value => { search.value = value ?? '' }, { immediate: true })
function submitSearch() {
  void router.replace({ query: { ...route.query, q: search.value.trim() || undefined } })
}

function selectStatus(next?: MyPostStatus) {
  void router.replace({ query: { ...route.query, status: next } })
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
    viewerLiked: post.viewerLiked,
    viewerMarked: post.viewerMarked ?? true,
    images: post.coverUrl ? [post.coverUrl] : []
  }
}

function topic(next?: string) {
  void router.replace({ query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

watch([keyword, tag, board, myStatus], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <section class="stack">
    <form class="mine-search" role="search" @submit.prevent="submitSearch">
      <el-input v-model="search" clearable :placeholder="board === 'marked' ? '搜索收藏的帖子' : '搜索帖子'" @clear="submitSearch" />
      <el-button native-type="submit">搜索</el-button>
      <el-select
        v-if="board === 'mine'" class="mobile-status" aria-label="帖子状态" placeholder="全部状态"
        :model-value="myStatus ?? ''" @change="selectStatus($event || undefined)"
      >
        <el-option value="" label="全部状态" />
        <el-option v-for="item in myStatusOrder" :key="item" :value="item" :label="postStatuses[item]" />
      </el-select>
      <button v-if="tag" type="button" class="filter-token" @click="topic()">#{{ tag }} ×</button>
    </form>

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
          :to="item.post?.id ? { name: 'post-detail', params: { postId: item.post.id }, query: { reply: item.replies?.[0]?.id }, hash: '#post-replies' } : undefined"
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
          @unmarked="feed.reload"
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
  </section>
</template>

<style scoped>
.mine-search { display: flex; align-items: center; gap: 8px; }
.mine-search .el-input { max-width: 350px; }
.marked-stream {
  display: grid;
}

.marked-stream > :deep(.feed-card:first-child) {
  border-top: 0;
  padding-top: 4px;
}
.mobile-status { display: none; }
@media (max-width: 600px) {
  .mobile-status { display: inline-block; flex: 0 0 110px; }
  .mine-search { flex-wrap: wrap; }
  .mine-search .el-input { flex: 1; min-width: 104px; }
  .mine-chips { display: none; }
}
</style>
