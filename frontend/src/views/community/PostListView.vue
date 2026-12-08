<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bookmark, Flame, Hash, MessageSquareText, PenLine, X } from '@lucide/vue'
import { listPosts, getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import PostCard from '@/components/community/PostCard.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

type BoardTab = 'square' | 'marked' | 'replied'
const props = withDefaults(defineProps<{ initialTab?: BoardTab }>(), { initialTab: 'square' })
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const views = [
  { key: 'square', name: 'posts', label: '社区广场', icon: Flame },
  { key: 'marked', name: 'marked-posts', label: '我的收藏', icon: Bookmark },
  { key: 'replied', name: 'replied-posts', label: '我回复的', icon: MessageSquareText }
] as const
const statusOptions: { label: string; value?: Query<'listPosts'>['status'] }[] = [
  { label: '全部帖子', value: undefined },
  { label: '开放讨论', value: 'PUBLISHED' },
  { label: '已关闭', value: 'CLOSED' }
]
const view = computed(() => views.find(item => item.key === props.initialTab) ?? views[0])
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const status = ref<Query<'listPosts'>['status']>()
const page = ref(1)
const editing = ref(false)
const { topics, loadTopics } = usePostTopics()
void loadTopics()
const { data, loading, error, load } = useRequest<{
  items?: Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal'>[]
  size?: number
  total?: number
}>()

function reload() {
  const filters = { keyword: keyword.value, tag: tag.value, status: status.value, page: page.value, size: 12 }
  return load(async () => {
    if (view.value.key === 'replied') return listMyRepliedPosts(filters)
    if (view.value.key === 'marked') {
      const marked = await getMarkedPosts({ tag: filters.tag })
      const query = filters.keyword?.toLocaleLowerCase()
      const matches = marked.filter(post => !query || [post.title, post.content].some(text => text?.toLocaleLowerCase().includes(query)))
      return { items: matches.map(post => ({ post })) }
    }
    const result = await listPosts(filters)
    return { ...result, items: result.items?.map(post => ({ post })) }
  })
}

function topic(next?: string) {
  void router.push({ name: view.value.name, query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

function start() {
  if (session.identity) editing.value = true
  else void router.push({ name: 'login', query: { redirect: router.resolve({ name: 'posts', query: { ...route.query, new: '1' } }).fullPath } })
}

function onSaved(post: Schema<'PostView'>) {
  if (post.id) void router.push({ name: 'post-detail', params: { postId: post.id } })
}

watch([view, keyword, tag, status], () => { page.value = 1 }, { flush: 'sync' })
watch([page, view, keyword, tag, status], reload, { immediate: true })
watch(() => route.query.new, value => {
  if (value !== '1') return
  start()
  if (session.identity) void router.replace({ name: view.value.name, query: { ...route.query, new: undefined } })
}, { immediate: true })
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">校园社区</h1>
    <div class="browse-layout browse-layout--community">
      <aside class="browse-rail" aria-label="社区视图与话题">
        <div class="paper-surface topic-rail">
          <button type="button" class="paper-action paper-action--primary post-compose-btn" @click="start">
            <PenLine :size="15" aria-hidden="true" /> 发布新帖
          </button>

          <nav v-if="session.identity" class="topic-rail__nav" aria-label="社区视图">
            <router-link
              v-for="item in views"
              :key="item.key"
              :to="{ name: item.name, query: { q: keyword, tag } }"
              class="topic-rail__link"
              :aria-current="view.key === item.key ? 'page' : undefined"
            >
              <component :is="item.icon" :size="15" aria-hidden="true" />
              <span>{{ item.label }}</span>
            </router-link>
          </nav>

          <section class="topic-rail__topics" aria-labelledby="topic-heading">
            <h2 id="topic-heading"><Hash :size="13" aria-hidden="true" /> 热门话题</h2>
            <div class="browse-tags">
              <button v-for="item in topics" :key="item" type="button" class="topic-pill" :aria-pressed="tag === item" @click="topic(item)">#{{ item }}</button>
            </div>
          </section>
        </div>
      </aside>

      <div class="browse-main stack">
        <section class="paper-surface">
          <div class="browse-toolbar">
            <div class="browse-toolbar__filters">
              <div v-if="view.key !== 'marked'" class="status-tabs" role="group" aria-label="帖子状态">
                <button
                  v-for="opt in statusOptions"
                  :key="opt.label"
                  type="button"
                  class="status-tab"
                  :aria-pressed="status === opt.value"
                  @click="status = opt.value"
                >
                  {{ opt.label }}
                </button>
              </div>
              <strong v-else class="board-title">{{ view.label }}</strong>

              <router-link v-if="keyword" class="filter-token" :aria-label="'清除搜索 ' + keyword"
                :to="{ name: view.name, query: { ...route.query, q: undefined } }"
              >搜索：{{ keyword }} <X :size="13" aria-hidden="true" /></router-link>
              <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic()">
                #{{ tag }} <X :size="13" aria-hidden="true" />
              </button>
            </div>
            <span v-if="data?.total !== undefined" class="board-total tabular">{{ data.total }} 条帖子</span>
          </div>

          <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有找到相关帖子" @retry="reload">
            <div class="forum-feed">
              <template v-for="item in data?.items" :key="item.post?.id">
                <PostCard v-if="item.post" :post="item.post" :active-tag="tag" @topic="topic">
                  <div v-if="item.replies?.length" class="reply-excerpt">
                    <span class="muted">我的回复（共 {{ item.replyTotal ?? item.replies.length }} 条）</span>
                    <div v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</div>
                  </div>
                </PostCard>
              </template>
            </div>
          </LoadState>
        </section>
        <PagePagination v-if="view.key !== 'marked'" v-model="page" :total="data?.total" :size="data?.size" />
      </div>

      <aside class="browse-rail browse-rail--trailing" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>

    <PostEditorDialog v-model="editing" @saved="onSaved" />
  </section>
</template>

<style scoped>
.topic-rail {
  display: grid;
  gap: 14px;
  padding: 15px;
}

.post-compose-btn {
  width: 100%;
}

.topic-rail__nav {
  display: grid;
  gap: 4px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border-soft);
}

.topic-rail__link {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 10px;
  border-radius: var(--radius-control);
  border: 1px solid transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.topic-rail__link:hover {
  background: var(--color-surface-subtle);
  color: var(--color-text);
}

.topic-rail__link[aria-current='page'] {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 650;
}

.topic-rail__topics {
  display: grid;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border-soft);
}

.topic-rail__topics h2 {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  font-weight: 650;
}

.status-tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.status-tab {
  padding: 5px 11px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.status-tab:hover {
  color: var(--color-text);
  background: var(--color-surface-subtle);
}

.status-tab[aria-pressed='true'] {
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  font-weight: 650;
}

.board-title {
  font-size: var(--font-size-base);
}

.board-total {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.forum-feed > * + * {
  border-top: 1px solid var(--color-border-soft);
}

.reply-excerpt {
  display: grid;
  gap: 4px;
  padding-top: 10px;
  border-top: 1px dashed var(--color-border-soft);
  font-size: var(--font-size-sm);
}

@media (max-width: 820px) {
  .topic-rail__nav {
    display: flex;
    flex-wrap: wrap;
  }
  .topic-rail__link {
    flex: 1;
    justify-content: center;
  }
}
</style>
