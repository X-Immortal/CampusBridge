<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { X } from '@lucide/vue'
import { listMyPosts } from '@/api/account'
import { listPosts, getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { postStatuses } from '@/constants/community'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { usePostTopics } from '@/composables/postTopics'
import { useSessionStore } from '@/stores/session'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CommunityScopeRail from '@/components/community/CommunityScopeRail.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'
import PostRow from '@/components/community/PostRow.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

type BoardTab = 'square' | 'mine' | 'marked' | 'replied'
type PostFeedRow = Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal'>
type MyPostStatus = Query<'listMyPosts'>['status']

const props = withDefaults(defineProps<{ initialTab?: BoardTab }>(), { initialTab: 'square' })
const session = useSessionStore()
const route = useRoute()
const router = useRouter()

const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const status = useQueryChoice<NonNullable<Query<'listPosts'>['status']>>('status', ['PUBLISHED', 'CLOSED'])
const myStatus = useQueryChoice<NonNullable<MyPostStatus>>('status', ['PUBLISHED', 'PENDING_REVIEW', 'REJECTED', 'CLOSED', 'HIDDEN'])
const editing = ref(false)
const { topics, loadTopics } = usePostTopics()
void loadTopics()

const myStatusFilters: { value: MyPostStatus; label: string }[] = [
  { value: undefined, label: '全部状态' },
  { value: 'PUBLISHED', label: postStatuses.PUBLISHED },
  { value: 'PENDING_REVIEW', label: postStatuses.PENDING_REVIEW },
  { value: 'REJECTED', label: postStatuses.REJECTED },
  { value: 'CLOSED', label: postStatuses.CLOSED },
  { value: 'HIDDEN', label: postStatuses.HIDDEN }
]

const currentRouteName = computed(() => {
  if (props.initialTab === 'mine') return 'my-posts'
  if (props.initialTab === 'marked') return 'marked-posts'
  if (props.initialTab === 'replied') return 'replied-posts'
  return 'posts'
})

const feed = useInfiniteFeed<PostFeedRow>({
  cacheKey: () => JSON.stringify(['posts', props.initialTab, keyword.value, tag.value, status.value, myStatus.value]),
  pageSize: 12,
  getKey: item => item.post?.id ?? Math.random(),
  fetchPage: async (page, size) => {
    if (props.initialTab === 'mine') {
      const result = await listMyPosts({ keyword: keyword.value, tag: tag.value, status: myStatus.value, page, size })
      return { ...result, items: result.items?.map(post => ({ post })) }
    }
    const filters = { keyword: keyword.value, tag: tag.value, status: status.value, page, size }
    if (props.initialTab === 'replied') return listMyRepliedPosts(filters)
    if (props.initialTab === 'marked') {
      const marked = await getMarkedPosts({ tag: filters.tag })
      const query = filters.keyword?.toLocaleLowerCase()
      const matches = marked.filter(post => !query || [post.title, post.content].some(text => text?.toLocaleLowerCase().includes(query)))
      return { items: matches.map(post => ({ post })), total: matches.length }
    }
    const result = await listPosts(filters)
    return { ...result, items: result.items?.map(post => ({ post })) }
  }
})

function chooseSquareStatus(next?: Query<'listPosts'>['status']) {
  if (props.initialTab !== 'square') {
    void router.push({ name: 'posts', query: { q: keyword.value, tag: tag.value, status: next } })
  } else status.value = next
}

function topic(next?: string) {
  void router.push({ name: currentRouteName.value, query: { ...route.query, tag: next } })
}

function start() {
  if (session.identity) editing.value = true
  else void router.push({ name: 'login', query: { redirect: router.resolve({ name: 'posts', query: { ...route.query, new: '1' } }).fullPath } })
}

/** 登录后被带回 ?new=1 时补开编辑框；打开后立即消掉标记，关掉编辑框不会再被拉起来。 */
function consumeNewQuery(value: unknown) {
  if (value !== '1' || !session.identity) return
  void router.replace({ name: currentRouteName.value, query: { ...route.query, new: undefined } })
  editing.value = true
}

function onSaved(post: Schema<'PostView'>) {
  if (post.id) void router.push({ name: 'post-detail', params: { postId: post.id } })
}

watch([() => props.initialTab, keyword, tag, status, myStatus], () => { void feed.restore() }, { immediate: true })
watch(() => route.query.new, consumeNewQuery, { immediate: true })
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">校园社区</h1>

    <div class="focus-shell">
      <CommunityScopeRail
        :status="status"
        :keyword="keyword"
        :tag="tag"
        :topics="topics"
        :signed-in="Boolean(session.identity)"
        :square-active="initialTab === 'square'"
        :mine-active="initialTab === 'mine'"
        :marked-active="initialTab === 'marked'"
        :replied-active="initialTab === 'replied'"
        @status="chooseSquareStatus"
        @topic="topic"
        @compose="start"
      />

      <div class="focus-main">
        <div v-if="initialTab === 'mine' || keyword || tag" class="board-strip">
          <template v-if="initialTab === 'mine'">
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
          </template>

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

          <span v-if="feed.total.value !== undefined" class="board-strip__count muted tabular">共 {{ feed.total.value }} 条</span>
        </div>

        <LoadState
          :loading="feed.loading.value"
          :error="feed.error.value"
          :empty="feed.empty.value"
          :empty-text="initialTab === 'mine' ? '当前筛选下没有发帖记录' : '没有找到相关帖子'"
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
      </div>

      <aside class="focus-rail" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>

    <PostEditorDialog v-model="editing" @saved="onSaved" />
  </section>
</template>

<style scoped>
.board-strip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}

.board-strip__count {
  margin-left: auto;
  font-size: var(--font-size-xs);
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

@media (max-width: 900px) {
  .board-strip {
    margin-top: 2px;
  }
}
</style>
