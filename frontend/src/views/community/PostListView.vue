<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus } from '@lucide/vue'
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
  const filters = { keyword: keyword.value.trim() || undefined, category: category.value, status: status.value, page: page.value }
  return load(async () => {
    if (tab.value === 'replied') return listMyRepliedPosts(filters)
    if (tab.value === 'marked') return { items: (await getMarkedPosts()).map(post => ({ post })) }
    const result = await listPosts(filters)
    return { ...result, items: result.items?.map(post => ({ post })) }
  })
}

function search() {
  if (page.value !== 1) page.value = 1
  else void reload()
}

function start() {
  if (session.identity) editing.value = true
  else if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
}

watch(page, reload, { immediate: true })
watch(() => props.initialTab, value => { tab.value = value })
watch(tab, search)
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">校园社区</h1>
        <p class="page-subtitle">二手闲置、课程问答、组队搭子与校园日常交流</p>
      </div>
      <el-button type="primary" @click="start">
        <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
        发布帖子
      </el-button>
    </header>

    <el-card v-if="session.identity || tab !== 'marked'">
      <el-tabs v-if="session.identity" v-model="tab" class="community-tabs">
        <el-tab-pane label="广场" name="square" />
        <el-tab-pane label="我的收藏" name="marked" />
        <el-tab-pane label="我回复的帖子" name="replied" />
      </el-tabs>
      <el-form v-if="tab !== 'marked'" class="actions" @submit.prevent="search">
        <el-input v-model="keyword" aria-label="搜索帖子" placeholder="搜索帖子标题或正文" clearable style="width: min(100%, 240px)" />
        <el-select v-model="category" aria-label="帖子类别" placeholder="全部类别" clearable style="width: 150px">
          <el-option v-for="(label, value) in postCategories" :key="value" :label="label" :value="value" />
        </el-select>
        <el-select v-model="status" aria-label="帖子状态" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-button type="primary" native-type="submit">搜索</el-button>
      </el-form>
    </el-card>

    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" @retry="reload">
      <div class="card-grid">
        <template v-for="item in data?.items" :key="item.post?.id">
          <PostCard v-if="item.post" :post="item.post">
            <el-collapse v-if="item.replyTotal">
              <el-collapse-item :title="`我的回复（${item.replyTotal} 条）`">
                <p v-for="reply in item.replies" :key="reply.id" class="preserve-lines">{{ reply.content }}</p>
              </el-collapse-item>
            </el-collapse>
          </PostCard>
        </template>
      </div>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </LoadState>
    <PostEditorDialog v-model="editing" @saved="post => { if (post.id) router.push({ name: 'post-detail', params: { postId: post.id } }) }" />
  </section>
</template>

<style scoped>
.community-tabs {
  margin-bottom: 12px;
}
</style>
