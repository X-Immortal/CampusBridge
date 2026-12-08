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
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">校园社区</h1>
        <p class="page-subtitle">求助问答、校园交流、找搭子与闲置信息，同校同学自由讨论</p>
      </div>
      <el-button type="primary" @click="start">
        <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
        发布新帖
      </el-button>
    </header>

    <div class="community-layout">
      <div class="community-main stack">
        <div class="surface-bar">
          <div v-if="session.identity" class="segment-group" role="tablist" aria-label="社区视图">
            <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'square' }" @click="tab = 'square'">广场</button>
            <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'marked' }" @click="tab = 'marked'">我的收藏</button>
            <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'replied' }" @click="tab = 'replied'">我回复的</button>
          </div>
          <span v-else class="muted">全部公开讨论</span>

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

            <div class="actions" aria-label="帖子状态">
              <button type="button" class="filter-chip" :class="{ 'is-active': !status }" @click="selectStatus(undefined)">全部</button>
              <button type="button" class="filter-chip" :class="{ 'is-active': status === 'PUBLISHED' }" @click="selectStatus('PUBLISHED')">进行中</button>
              <button type="button" class="filter-chip" :class="{ 'is-active': status === 'CLOSED' }" @click="selectStatus('CLOSED')">已关闭</button>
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

      <aside class="community-rail" aria-label="板块筛选与社区贴士">
        <el-card v-if="tab !== 'marked'" header="讨论板块" body-class="category-body">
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

        <el-card header="发帖说明">
          <p class="rail-copy">
            找搭子与闲置信息发布后，同学间可直接通过站内私聊对接，达成后由作者手动关闭帖子。请勿在正文中留下微信号或手机号。
          </p>
        </el-card>
      </aside>
    </div>

    <PostEditorDialog v-model="editing" @saved="post => { if (post.id) router.push({ name: 'post-detail', params: { postId: post.id } }) }" />
  </section>
</template>

<style scoped>
.community-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 268px;
  gap: 20px;
  align-items: start;
}

.community-main {
  min-width: 0;
}

.forum-bar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.forum-search {
  width: 210px;
  max-width: 100%;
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
  top: calc(var(--header-height) + 20px);
  display: grid;
  gap: 16px;
}

.rail-copy {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  line-height: 1.65;
}

:deep(.category-body) {
  padding: 10px;
}

.category-nav {
  display: grid;
  gap: 4px;
}

.category-item {
  width: 100%;
  text-align: left;
  padding: 9px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  background: transparent;
  border: none;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.category-item:hover {
  background: var(--color-surface-subtle);
  color: var(--color-text);
}

.category-item.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 600;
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
    padding: 6px 12px;
    font-size: var(--font-size-xs);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-pill);
  }
}
</style>
