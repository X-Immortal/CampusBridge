<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, X } from '@lucide/vue'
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
  { key: 'square', name: 'posts', label: '广场' },
  { key: 'marked', name: 'marked-posts', label: '收藏' },
  { key: 'replied', name: 'replied-posts', label: '我回复的' }
] as const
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
          <button type="button" class="paper-action paper-action--primary" @click="start">
            <Plus :size="17" aria-hidden="true" /> 发布新帖
          </button>
          <section aria-labelledby="topic-heading">
            <h2 id="topic-heading">常用话题</h2>
            <div class="browse-tags">
              <button v-for="item in topics" :key="item" type="button" class="topic-pill" :aria-pressed="tag === item" @click="topic(item)">#{{ item }}</button>
            </div>
          </section>
          <nav v-if="session.identity" class="topic-rail__nav" aria-label="社区视图">
            <router-link
              v-for="item in views" :key="item.key" :to="{ name: item.name, query: { q: keyword, tag } }"
              :aria-current="view.key === item.key ? 'page' : undefined"
            >{{ item.label }}</router-link>
          </nav>
        </div>
      </aside>
      <div class="browse-main stack">
        <section class="paper-surface">
          <div class="browse-toolbar">
            <div class="browse-toolbar__filters">
              <h2 v-if="!tag && !keyword">{{ view.label }}</h2>
              <router-link v-if="keyword" class="filter-token" :aria-label="'清除搜索 ' + keyword"
                :to="{ name: view.name, query: { ...route.query, q: undefined } }"
              >{{ keyword }} <X :size="13" aria-hidden="true" /></router-link>
              <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="topic()">
                #{{ tag }} <X :size="13" aria-hidden="true" />
              </button>
            </div>
            <el-select v-if="view.key !== 'marked'" v-model="status" class="forum-status" size="small" clearable placeholder="全部状态" aria-label="帖子状态">
              <el-option label="开放讨论" value="PUBLISHED" />
              <el-option label="已关闭" value="CLOSED" />
            </el-select>
          </div>
          <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="没有找到相关帖子" @retry="reload">
            <div class="forum-feed">
              <template v-for="item in data?.items" :key="item.post?.id">
                <PostCard v-if="item.post" :post="item.post" :active-tag="tag" @topic="topic">
                  <template v-if="item.replyTotal" #default>
                    <details class="own-replies">
                      <summary>我的回复（{{ item.replyTotal }} 条）</summary>
                      <p v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</p>
                    </details>
                  </template>
                </PostCard>
              </template>
            </div>
          </LoadState>
        </section>
        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </div>
      <aside class="browse-rail browse-rail--trailing" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>
    <PostEditorDialog v-model="editing" :suggestions="topics" @saved="onSaved" />
  </section>
</template>

<style scoped>
.topic-rail { display: grid; gap: 16px; padding: 14px; }
.topic-rail h2, .browse-toolbar h2 { margin: 0; font-size: var(--font-size-base); }
.topic-rail h2 { margin-bottom: 8px; }
.topic-rail__nav { display: flex; flex-wrap: wrap; gap: 5px; border-top: 1px solid var(--color-border-soft); padding-top: 9px; }
.topic-rail__nav a { padding: 7px 8px; font-size: var(--font-size-sm); }
.topic-rail__nav a[aria-current='page'] { color: var(--color-brand); background: var(--color-brand-soft); font-weight: 650; }
.forum-status { width: 112px; }
.forum-feed > * + * { border-top: 1px solid var(--color-border-soft); }
.own-replies { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.own-replies summary { width: fit-content; cursor: pointer; color: var(--color-brand); }
.own-replies p { margin: 8px 0 0; }
@media (max-width: 720px) {
  .topic-rail { gap: 10px; }
  .topic-rail .paper-action { justify-self: start; }
  .topic-rail .browse-tags { flex-wrap: nowrap; overflow-x: auto; padding-bottom: 4px; }
  .topic-rail .browse-tags button { flex: 0 0 auto; }
}
</style>
