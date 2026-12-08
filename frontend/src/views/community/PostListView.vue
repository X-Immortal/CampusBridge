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

function onStatusChange() {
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
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">校园社区</h1>
        <div v-if="session.identity" class="segment-group" role="tablist" aria-label="社区视图">
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'square' }" @click="tab = 'square'">广场</button>
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'marked' }" @click="tab = 'marked'">收藏</button>
          <button type="button" role="tab" class="segment-btn" :class="{ 'is-active': tab === 'replied' }" @click="tab = 'replied'">我回复的</button>
        </div>
      </div>

      <el-button type="primary" size="small" @click="start">
        <Plus :size="14" style="margin-right: 4px" aria-hidden="true" />
        发布新帖
      </el-button>
    </div>

    <section class="paper-list">
      <div v-if="tab !== 'marked'" class="paper-list__head">
        <div class="tab-strip" role="tablist" aria-label="帖子板块">
          <button
            type="button"
            role="tab"
            class="tab-strip__btn"
            :class="{ 'is-active': !category }"
            @click="selectCategory(undefined)"
          >
            全部
          </button>
          <button
            v-for="(label, value) in postCategories"
            :key="value"
            type="button"
            role="tab"
            class="tab-strip__btn"
            :class="{ 'is-active': category === value }"
            @click="selectCategory(value as Query<'listPosts'>['category'])"
          >
            {{ label }}
          </button>
        </div>

        <div class="forum-controls">
          <form class="forum-search" @submit.prevent="submitSearch">
            <el-input
              v-model="keyword"
              size="small"
              clearable
              aria-label="搜索帖子"
              placeholder="搜索帖子…"
              @clear="clearSearch"
            >
              <template #prefix>
                <Search :size="14" aria-hidden="true" />
              </template>
            </el-input>
          </form>

          <el-select
            v-model="status"
            size="small"
            clearable
            placeholder="全部状态"
            style="width: 108px"
            aria-label="帖子状态"
            @change="onStatusChange"
          >
            <el-option label="进行中" value="PUBLISHED" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </div>
      </div>

      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="当前板块暂无帖子" @retry="reload">
        <div class="forum-rows">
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
      </LoadState>
    </section>

    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    <PostEditorDialog v-model="editing" @saved="post => { if (post.id) router.push({ name: 'post-detail', params: { postId: post.id } }) }" />
  </section>
</template>

<style scoped>
.forum-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.forum-search {
  width: 186px;
  max-width: 100%;
}

.reply-collapse {
  position: relative;
  z-index: 2;
}

@media (max-width: 680px) {
  .forum-search {
    width: 100%;
    flex: 1 1 160px;
  }
}
</style>
