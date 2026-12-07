<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Search } from '@lucide/vue'
import { listPosts, getMarkedPosts, listMyRepliedPosts } from '@/api/community'
import type { Query, Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import { postCategories } from '@/constants/community'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import PostCard from '@/components/community/PostCard.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'

type BoardTab = 'square' | 'marked' | 'replied'
const props = withDefaults(defineProps<{ initialTab?: BoardTab }>(), { initialTab: 'square' })
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const tab = ref<BoardTab>(props.initialTab)
const keyword = ref('')
const submittedKeyword = ref('')
const category = ref<Query<'listPosts'>['category']>()
const status = ref<'PUBLISHED' | 'CLOSED'>()
const page = ref(1)
const editing = ref(false)
const { data, loading, error, load } = useRequest<{
  items?: Pick<Schema<'MyReplyPostView'>, 'post' | 'replies' | 'replyTotal'>[]
  size?: number
  total?: number
}>()

function reload() {
  const filters = {
    keyword: submittedKeyword.value || undefined,
    category: category.value,
    status: status.value,
    page: page.value
  }
  return load(async () => {
    if (tab.value === 'replied') return listMyRepliedPosts(filters)
    if (tab.value === 'marked') return { items: (await getMarkedPosts()).map(post => ({ post })) }
    const result = await listPosts(filters)
    return { ...result, items: result.items?.map(post => ({ post })) }
  })
}

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
  if (page.value !== 1) page.value = 1
  else void reload()
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
  if (page.value !== 1) page.value = 1
  else void reload()
}

function selectCategory(next?: Query<'listPosts'>['category']) {
  if (category.value === next) return
  category.value = next
  if (page.value !== 1) page.value = 1
  else void reload()
}

function selectStatus(next?: 'PUBLISHED' | 'CLOSED') {
  if (status.value === next) return
  status.value = next
  if (page.value !== 1) page.value = 1
  else void reload()
}

function start() {
  if (session.identity) editing.value = true
  else if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
}

watch(page, reload, { immediate: true })
watch(() => props.initialTab, value => { tab.value = value })
watch(tab, () => {
  if (page.value !== 1) page.value = 1
  else void reload()
})
</script>

<template>
  <section class="community-layout">
    <div class="community-main stack">
      <div class="forum-bar">
        <div v-if="session.identity" class="segment-group" role="tablist" aria-label="社区视图">
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'square' }" @click="tab = 'square'">广场</button>
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'marked' }" @click="tab = 'marked'">我的收藏</button>
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'replied' }" @click="tab = 'replied'">我回复的</button>
        </div>
        <h1 v-else class="panel-heading">校园社区</h1>

        <div v-if="tab !== 'marked'" class="forum-bar__right">
          <form class="forum-search" @submit.prevent="submitSearch">
            <el-input
              v-model="keyword"
              size="small"
              clearable
              aria-label="搜索帖子"
              placeholder="搜索标题或正文，回车确认"
              @clear="clearSearch"
            >
              <template #prefix>
                <Search :size="14" aria-hidden="true" />
              </template>
            </el-input>
          </form>

          <div class="status-pills" aria-label="帖子状态">
            <button type="button" class="status-pill" :class="{ 'is-active': !status }" @click="selectStatus(undefined)">全部</button>
            <button type="button" class="status-pill" :class="{ 'is-active': status === 'PUBLISHED' }" @click="selectStatus('PUBLISHED')">进行中</button>
            <button type="button" class="status-pill" :class="{ 'is-active': status === 'CLOSED' }" @click="selectStatus('CLOSED')">已关闭</button>
          </div>
        </div>
      </div>

      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前板块暂无帖子" @retry="reload">
        <div class="forum-list">
          <template v-for="item in data?.items" :key="item.post?.id">
            <PostCard v-if="item.post" :post="item.post">
              <el-collapse v-if="item.replyTotal" class="reply-collapse">
                <el-collapse-item :title="`我的回复（${item.replyTotal} 条）`">
                  <p v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</p>
                </el-collapse-item>
              </el-collapse>
            </PostCard>
          </template>
        </div>
        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </LoadState>
    </div>

    <aside class="community-rail" aria-label="发帖与板块筛选">
      <el-card>
        <p class="rail-copy">分享校园信息、二手闲置、课程经验或找同行搭子。</p>
        <el-button type="primary" style="width: 100%" @click="start">
          <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
          发布新帖
        </el-button>
      </el-card>

      <el-card v-if="tab !== 'marked'" header="板块分类" body-class="category-body">
        <nav class="category-nav" aria-label="帖子板块">
          <button
            type="button"
            class="category-item"
            :class="{ 'is-active': !category }"
            @click="selectCategory(undefined)"
          >
            全部板块
          </button>
          <button
            v-for="(label, value) in postCategories"
            :key="value"
            type="button"
            class="category-item"
            :class="{ 'is-active': category === value }"
            @click="selectCategory(value as Query<'listPosts'>['category'])"
          >
            {{ label }}
          </button>
        </nav>
      </el-card>
    </aside>

    <PostEditorDialog v-model="editing" @saved="post => { if (post.id) router.push({ name: 'post-detail', params: { postId: post.id } }) }" />
  </section>
</template>

<style scoped>
.community-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px;
  gap: 20px;
  align-items: start;
}

.community-main {
  min-width: 0;
}

.forum-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
  padding: 10px 12px;
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
}

.segment-group {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}

.segment-btn {
  padding: 5px 12px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: all var(--transition-fast);
}

.segment-btn.is-active {
  background: var(--color-surface);
  color: var(--color-brand);
  border-color: var(--color-border-ink);
  box-shadow: 1px 1px 0 var(--color-border-ink);
}

.forum-bar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.forum-search {
  width: min(100%, 220px);
}

.status-pills {
  display: inline-flex;
  gap: 4px;
}

.status-pill {
  padding: 4px 9px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
}

.status-pill:hover {
  color: var(--color-text);
  background: var(--color-surface-hover);
}

.status-pill.is-active {
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  font-weight: 600;
}

.forum-list {
  display: grid;
  gap: 12px;
}

.reply-collapse {
  position: relative;
  z-index: 2;
}

.community-rail {
  position: sticky;
  top: 78px;
  display: grid;
  gap: 16px;
}

.rail-copy {
  margin: 0 0 12px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.55;
}

:deep(.category-body) {
  padding: 8px;
}

.category-nav {
  display: grid;
  gap: 4px;
}

.category-item {
  width: 100%;
  text-align: left;
  padding: 8px 10px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: all var(--transition-fast);
}

.category-item:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.category-item.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  font-weight: 700;
}

@media (max-width: 880px) {
  .community-layout {
    grid-template-columns: 1fr;
  }

  .community-rail {
    position: static;
    order: -1;
  }

  .category-nav {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .category-item {
    width: auto;
    padding: 5px 10px;
    font-size: var(--font-size-xs);
  }
}
</style>
