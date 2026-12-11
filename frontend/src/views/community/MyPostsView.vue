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
import WorkspacePostNav from '@/components/community/WorkspacePostNav.vue'

type PostFeedRow = Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal'>
type MyPostStatus = Query<'listMyPosts'>['status']
type Board = 'mine' | 'marked' | 'replied'

const props = defineProps<{ initialTab: Board }>()
const route = useRoute()
const router = useRouter()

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

const emptyText = computed(() => {
  if (props.initialTab === 'marked') return '还没有收藏帖子，看到有用的内容点一下收藏就会出现在这里'
  if (props.initialTab === 'replied') return '还没有回复过帖子'
  return '当前筛选下没有发帖记录'
})

watch([keyword, tag, myStatus, () => props.initialTab], () => { void feed.restore() }, { immediate: true })
</script>

<template>
  <WorkspacePostNav>
    <header class="ws-head">
      <h1 class="sr-only">我的帖子</h1>
      <div v-if="initialTab === 'mine'" class="ws-chips" role="group" aria-label="按状态筛选">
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

      <div v-if="keyword || tag" class="ws-chips">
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
        <span v-if="feed.total.value !== undefined" class="muted tabular">共 {{ feed.total.value }} 条</span>
      </div>
    </header>

    <LoadState
      :loading="feed.loading.value"
      :error="feed.error.value"
      :empty="feed.empty.value"
      :empty-text="emptyText"
      @retry="feed.reload"
    >
      <div class="post-stream">
        <div v-for="item in feed.items.value" :key="item.post?.id" class="post-item">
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
  </WorkspacePostNav>
</template>

<style scoped>
.ws-head {
  display: grid;
  gap: 10px;
}

.ws-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.post-stream {
  display: grid;
}

.post-item + .post-item {
  box-shadow: inset 0 1px 0 var(--list-divider);
}

.reply-excerpt {
  display: grid;
  gap: 4px;
  padding: 0 12px 12px;
  font-size: var(--font-size-sm);
}
</style>
