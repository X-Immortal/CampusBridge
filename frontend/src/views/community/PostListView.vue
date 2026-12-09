<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bookmark, CheckCircle2, FileText, Flame, Lock, MessageSquareText, PenLine, X } from '@lucide/vue'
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
import PostCard from '@/components/community/PostCard.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'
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
  void router.push({ name: currentRouteName.value, query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

function start() {
  if (session.identity) editing.value = true
  else void router.push({ name: 'login', query: { redirect: router.resolve({ name: 'posts', query: { ...route.query, new: '1' } }).fullPath } })
}

function onSaved(post: Schema<'PostView'>) {
  if (post.id) void router.push({ name: 'post-detail', params: { postId: post.id } })
}

watch([() => props.initialTab, keyword, tag, status, myStatus], () => { void feed.restore() }, { immediate: true })
watch(() => route.query.new, value => {
  if (value !== '1') return
  start()
  if (session.identity) void router.replace({ name: currentRouteName.value, query: { ...route.query, new: undefined } })
}, { immediate: true })
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">校园社区</h1>
    <div class="browse-layout--three community-layout">
      <aside class="browse-rail community-nav" aria-label="社区视图与话题">
        <div class="side-panel-rail side-nav">
          <button type="button" class="paper-action paper-action--primary compose-btn" @click="start">
            <PenLine :size="15" aria-hidden="true" /> 发布新帖
          </button>

          <nav class="side-nav__section" aria-label="社区分类">
            <button
              type="button"
              class="side-nav__item"
              :aria-pressed="initialTab === 'square' && !status"
              @click="chooseSquareStatus(undefined)"
            >
              <Flame :size="16" aria-hidden="true" />
              <span>全部帖子</span>
            </button>
            <button
              type="button"
              class="side-nav__item"
              :aria-pressed="initialTab === 'square' && status === 'PUBLISHED'"
              @click="chooseSquareStatus('PUBLISHED')"
            >
              <CheckCircle2 :size="16" aria-hidden="true" />
              <span>开放讨论</span>
            </button>
            <button
              type="button"
              class="side-nav__item"
              :aria-pressed="initialTab === 'square' && status === 'CLOSED'"
              @click="chooseSquareStatus('CLOSED')"
            >
              <Lock :size="16" aria-hidden="true" />
              <span>已关闭</span>
            </button>
            <template v-if="session.identity">
              <router-link
                :to="{ name: 'my-posts', query: { q: keyword, tag } }"
                class="side-nav__item"
                :aria-current="initialTab === 'mine' ? 'page' : undefined"
              >
                <FileText :size="16" aria-hidden="true" />
                <span>我的发帖</span>
              </router-link>
              <router-link
                :to="{ name: 'marked-posts', query: { q: keyword, tag } }"
                class="side-nav__item"
                :aria-current="initialTab === 'marked' ? 'page' : undefined"
              >
                <Bookmark :size="16" aria-hidden="true" />
                <span>我的收藏</span>
              </router-link>
              <router-link
                :to="{ name: 'replied-posts', query: { q: keyword, tag } }"
                class="side-nav__item"
                :aria-current="initialTab === 'replied' ? 'page' : undefined"
              >
                <MessageSquareText :size="16" aria-hidden="true" />
                <span>我回复的</span>
              </router-link>
            </template>
          </nav>

          <div v-if="topics.length" class="side-nav__section">
            <h2 class="side-nav__label">热门话题</h2>
            <button
              v-for="item in topics.slice(0, 8)"
              :key="item"
              type="button"
              class="side-nav__topic"
              :aria-pressed="tag === item"
              @click="topic(item)"
            >
              <span class="side-nav__hash" aria-hidden="true">#</span>
              <span>{{ item }}</span>
            </button>
          </div>
        </div>
      </aside>

      <div class="browse-main">
        <div v-if="initialTab === 'mine'" class="my-posts-bar" role="group" aria-label="按发帖状态筛选">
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
          <span v-if="feed.total.value !== undefined" class="muted tabular strip-total">共 {{ feed.total.value }} 条</span>
        </div>

        <div v-if="keyword || tag" class="active-filter-strip" aria-label="当前筛选">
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
          <span v-if="feed.total.value !== undefined && initialTab !== 'mine'" class="muted tabular strip-total">共 {{ feed.total.value }} 条</span>
        </div>

        <LoadState
          :loading="feed.loading.value"
          :error="feed.error.value"
          :empty="feed.empty.value"
          :empty-text="initialTab === 'mine' ? '当前筛选下没有发帖记录' : '没有找到相关帖子'"
          @retry="feed.reload"
        >
          <div class="feed-stream">
            <template v-for="item in feed.items.value" :key="item.post?.id">
              <PostCard v-if="item.post" :post="item.post" :active-tag="tag" @topic="topic">
                <div v-if="item.replies?.length" class="reply-excerpt">
                  <span class="muted">我的回复（共 {{ item.replyTotal ?? item.replies.length }} 条）</span>
                  <div v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</div>
                </div>
              </PostCard>
            </template>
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

      <aside class="browse-rail browse-rail--trailing" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>

    <PostEditorDialog v-model="editing" @saved="onSaved" />
  </section>
</template>

<style scoped>
.compose-btn {
  width: 100%;
}

.my-posts-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
}

.strip-total {
  margin-left: auto;
  font-size: var(--font-size-xs);
}

.reply-excerpt {
  display: grid;
  gap: 4px;
  padding-top: 8px;
  font-size: var(--font-size-sm);
}

@media (max-width: 860px) {
  .community-nav .side-nav {
    gap: 10px;
  }
  .community-nav .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .community-nav .side-nav__label {
    width: 100%;
    margin-bottom: 2px;
    padding-inline: 2px;
  }
  .community-nav .side-nav__item,
  .community-nav .side-nav__topic {
    width: auto;
    padding: 6px 10px;
    font-size: var(--font-size-sm);
  }
}
</style>
