<script setup lang="ts">
import { announceChange, refreshOnChange } from '@/composables/tabChanges'
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ChevronDown, ChevronUp } from '@lucide/vue'
import {
  createReply,
  deleteReply,
  likeReply,
  listReplies,
  listReplyChildren,
  locateReply,
  pinReply,
  unlikeReply,
  unpinReply
} from '@/api/community'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import { commentThreads, mergeReplies, previewReplies, previewSize } from '@/composables/postComments'
import { useAction, useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PostComment from './PostComment.vue'
import PostCommentComposer from './PostCommentComposer.vue'

type Reply = Schema<'ReplyView'>
interface ExpandedChildrenState {
  items: Reply[]
  firstPage: number
  page: number
  total: number
  loading: boolean
  error: boolean
}

const props = defineProps<{ post: Schema<'PostView'>; pinnedReply?: Reply }>()
const emit = defineEmits<{ changed: []; locate: [id?: number] }>()
const session = useSessionStore()
const inbox = useInboxStore()
const route = useRoute()
const router = useRouter()
const pageSize = 20
const page = ref(1)
const expanded = reactive<Record<number, ExpandedChildrenState>>({})
const mainEditor = 0
const activeId = ref<number>()
const commentDraft = ref('')
const replyDrafts = reactive(new Map<number, { rootId?: number; text: string }>())
const { busy, run } = useAction()
const editing = computed(() => !!commentDraft.value.trim() || [...replyDrafts.values()].some(draft => !!draft.text.trim()))
defineExpose({ editing })
useUnsavedChanges(
  () => editing.value,
  () => busy.value,
  { preserveOnQueryChange: true }
)
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof readPage>>>()
const threads = computed(() => commentThreads(data.value?.items ?? [], props.pinnedReply?.id, data.value?.extra))
const focusedId = ref<number>()
const missingReply = ref(false)
const focusError = ref(false)

async function readPage(current: number) {
  const postId = props.post.id!
  const result = await listReplies(postId, { page: current, size: pageSize })
  const pin = props.pinnedReply
  let extra: Reply | undefined
  // 详情只带置顶评论本身。它在其他分页时，单独补齐楼内预览。
  if (pin?.id && (result.total ?? 0) > pageSize && !result.items?.some(row => row.id === pin.id)) {
    try {
      const children = await listReplyChildren(postId, pin.id, { page: 1, size: previewSize })
      extra = { ...pin, childCount: children.total, childPreview: children.items }
    } catch (cause) {
      if (!(cause instanceof ApiError && cause.status === 404)) throw cause
    }
  }
  return reactive({ ...result, extra })
}

// 保留当前页和展开范围，不重新执行从通知进入评论区时的定位。
refreshOnChange(change => change.kind === 'comments' && change.postId === props.post.id, async () => {
  const postId = props.post.id!
  const current = page.value
  await load(() => readPage(current))
  if (error.value || current !== page.value || postId !== props.post.id) return
  for (const [key, state] of Object.entries(expanded)) {
    const rootId = Number(key)
    if (!state.page || state.loading || !threads.value.some(root => root.id === rootId)) continue
    const items: Reply[] = []
    for (let i = state.firstPage; i <= state.page; i++) {
      const result = await listReplyChildren(postId, rootId, { page: i, size: pageSize }).catch(() => undefined)
      if (!result || state !== expanded[rootId] || state.loading) return
      items.push(...(result.items ?? []))
      state.total = result.total ?? items.length
    }
    state.items = items
  }
}, () => editing.value || busy.value || loading.value || Object.values(expanded).some(state => state.loading))

function resetThreads() {
  activeId.value = undefined
  missingReply.value = false
  focusError.value = false
  for (const key of Object.keys(expanded)) delete expanded[Number(key)]
}

async function changePage(next: number) {
  resetThreads()
  focusedId.value = undefined
  page.value = next
  await load(() => readPage(next))
  await nextTick()
  emit('locate')
}

async function openDiscussion(targetId?: number, compose = false) {
  resetThreads()
  focusedId.value = targetId
  const postId = props.post.id!
  let location: Schema<'ReplyLocation'> | undefined
  await load(async () => {
    if (targetId) {
      try {
        location = await locateReply(postId, targetId)
      } catch (cause) {
        if (!(cause instanceof ApiError && cause.status === 404)) throw cause
      }
    }
    return readPage(Math.floor((location?.rootOffset ?? 0) / pageSize) + 1)
  })
  if (!data.value || error.value || targetId !== focusedId.value || postId !== props.post.id) return
  page.value = data.value.page ?? 1
  const root = threads.value.find(row => row.id === location?.rootId)
  if (root && location?.childOffset != null && location.childOffset >= previewReplies(root).length) {
    await loadChildren(root, Math.floor(location.childOffset / pageSize) + 1)
    if (root.id && expanded[root.id]?.error) focusError.value = true
  }
  if (targetId !== focusedId.value || postId !== props.post.id) return
  const target = root?.id === targetId ? root : root && displayedChildren(root).find(row => row.id === targetId)
  missingReply.value = !!targetId && !target
  if (target && compose && session.identity && props.post.status === 'PUBLISHED') activeId.value = target.id
  await nextTick()
  if (targetId || route.hash === '#post-replies') emit('locate', target?.id)
}

function openFromRoute() {
  void openDiscussion(Number(route.query.reply) || undefined, route.query.compose === '1')
}

function retryDiscussion() {
  if (!focusedId.value) return changePage(page.value)
  return openDiscussion(focusedId.value, route.query.compose === '1' && focusedId.value === Number(route.query.reply))
}

watch([() => route.query.reply, () => route.query.compose], openFromRoute, { immediate: true })

function displayedChildren(root: Reply) {
  return expanded[root.id!]?.items ?? previewReplies(root)
}

function remainingChildren(root: Reply) {
  const state = expanded[root.id!]
  if (state?.page) return Math.max(0, state.total - state.page * pageSize)
  return Math.max(0, (root.childCount ?? 0) - previewReplies(root).length)
}

async function loadChildren(root: Reply, targetPage?: number) {
  if (!props.post.id || !root.id) return
  const id = root.id
  expanded[id] ??= {
    items: previewReplies(root), firstPage: 1, page: 0, total: root.childCount ?? 0, loading: false, error: false
  }
  const state = expanded[id]
  if (state.loading) return
  const nextPage = targetPage ?? state.page + 1
  state.loading = true
  state.error = false
  try {
    const res = await listReplyChildren(props.post.id, id, { page: nextPage, size: pageSize })
    const fetched = res.items ?? []
    state.items = state.page ? mergeReplies(state.items, fetched, nextPage < state.firstPage) : fetched
    state.firstPage = state.page === 0 ? nextPage : Math.min(state.firstPage, nextPage)
    state.page = Math.max(state.page, nextPage)
    state.total = res.total ?? state.items.length
    if (nextPage === 1) {
      root.childPreview = state.items.slice(0, previewSize)
      root.childCount = state.total
    }
  } catch {
    state.error = true
  } finally {
    state.loading = false
  }
}

function collapse(root: Reply) {
  const id = root.id!
  const editingChild = expanded[id]?.items.find(row => row.id === activeId.value)
  if (editingChild && !previewReplies(root).some(row => row.id === editingChild.id)) activeId.value = undefined
  delete expanded[id]
}

function editReply(parent: Reply, text: string) {
  if (!parent.id) return
  if (text) replyDrafts.set(parent.id, { rootId: parent.rootReplyId, text })
  else replyDrafts.delete(parent.id)
}

async function saveReply(parent?: Reply) {
  const id = parent?.id ?? mainEditor
  const content = parent ? replyDrafts.get(id)?.text.trim() : commentDraft.value.trim()
  if (!props.post.id || !content || id !== activeId.value) return
  await run(async () => {
    const created = await createReply(props.post.id!, { content, parentReplyId: parent?.id })
    announceChange({ kind: 'comments', postId: props.post.id!, action: 'created' })
    if (parent) replyDrafts.delete(id)
    else commentDraft.value = ''
    emit('changed')
    await openDiscussion(created.id)
  }, parent ? '回复已发布' : '评论已发布')
}

async function togglePin(root: Reply) {
  if (!root.id || !props.post.id) return
  const isPinned = root.id === props.pinnedReply?.id
  await run(async () => {
    if (isPinned) await unpinReply(props.post.id!)
    else await pinReply(props.post.id!, root.id!)
    announceChange({ kind: 'comments', postId: props.post.id!, action: 'pin' })
    emit('changed')
  }, isPinned ? '已取消置顶' : '已置顶该评论')
}

async function toggleLike(row: Reply) {
  if (!props.post.id || !row.id) return
  if (!session.identity) {
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const liked = Boolean(row.likedByCurrentUser)
  await run(async () => {
    if (liked) await unlikeReply(props.post.id!, row.id!)
    else await likeReply(props.post.id!, row.id!)
    announceChange({ kind: 'comments', postId: props.post.id!, action: 'like' })
    row.likedByCurrentUser = !liked
    row.likeCount = Math.max(0, (row.likeCount ?? 0) + (liked ? -1 : 1))
  })
}

async function removeReply(row: Reply) {
  if (!props.post.id || !row.id) return
  const label = row.rootReplyId ? '回复' : '评论'
  const confirmed = await ElMessageBox.confirm(
    row.childCount ? '删除后，这条评论和下方的回复将一并隐藏。' : `删除后，这条${label}将不再显示。`,
    `删除${label}`,
    { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
  ).then(() => true, () => false)
  if (!confirmed) return
  const id = row.id
  await run(async () => {
    await deleteReply(props.post.id!, id)
    announceChange({ kind: 'comments', postId: props.post.id!, action: 'deleted' })
    for (const [target, draft] of replyDrafts) {
      if (target === id || draft.rootId === id) replyDrafts.delete(target)
    }
    delete expanded[id]
    if (activeId.value === id) activeId.value = undefined
    if (focusedId.value === id) focusedId.value = undefined
    emit('changed')
    if (!row.rootReplyId && data.value?.items?.length === 1 && page.value > 1) page.value--
    await load(() => readPage(page.value))
    const root = threads.value.find(item => item.id === row.rootReplyId)
    if (root?.id && expanded[root.id]) {
      const current = Math.min(expanded[root.id].page, Math.ceil((root.childCount ?? 0) / pageSize))
      delete expanded[root.id]
      if (current > 0) await loadChildren(root, current)
    }
  }, `${label}已删除`)
}
</script>

<template>
  <section id="post-replies" class="replies" aria-labelledby="replies-heading">
    <header class="replies-head">
      <h2 id="replies-heading">评论</h2>
      <span class="muted tabular">{{ post.replyCount ?? data?.total ?? 0 }}</span>
      <span v-if="post.status === 'CLOSED'" class="closed muted">
        <slot name="closed">作者已关闭评论</slot>
      </span>
    </header>
    <template v-if="post.status === 'PUBLISHED'">
      <div v-if="session.identity" class="top-entry">
        <UserAvatar :src="inbox.profile?.avatarUrl" :name="inbox.profile?.nickname" size="sm" />
        <PostCommentComposer
          v-model="commentDraft" :expanded="activeId === mainEditor" :busy="busy"
          @expand="activeId = mainEditor" @close="activeId = undefined" @submit="saveReply()"
        />
      </div>
      <router-link v-else class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">
        登录后评论
      </router-link>
    </template>

    <p v-if="focusError" class="muted">
      这条回复加载失败。<el-button link type="primary" @click="retryDiscussion">重试</el-button>
    </p>
    <p v-else-if="missingReply" class="muted">这条评论已不可见。</p>
    <LoadState skeleton="people" :loading="loading && !data" :error="error" @retry="retryDiscussion">
      <div v-for="row in threads" :key="row.id" class="thread">
        <PostComment
          v-model:active-id="activeId" :draft="replyDrafts.get(row.id!)?.text"
          :class="{ 'focused-reply': row.id === focusedId }"
          :row="row" :post="post" :busy="busy" :pinned="row.id === pinnedReply?.id"
          @like="toggleLike" @pin="togglePin" @remove="removeReply" @edit="editReply" @submit="saveReply"
        />
        <div v-if="row.id && (row.childCount || displayedChildren(row).length)" class="children">
          <button
            v-if="expanded[row.id]?.firstPage > 1"
            type="button" class="more" :disabled="expanded[row.id].loading"
            @click="loadChildren(row, expanded[row.id].firstPage - 1)"
          >{{ expanded[row.id].error ? '加载失败，点击重试' : '查看之前的回复' }}</button>
          <PostComment
            v-for="child in displayedChildren(row)" :key="child.id"
            v-model:active-id="activeId" :draft="replyDrafts.get(child.id!)?.text"
            :class="{ 'focused-reply': child.id === focusedId }"
            :row="child" :post="post" :busy="busy"
            @like="toggleLike" @remove="removeReply" @edit="editReply" @submit="saveReply"
          />
          <div v-if="remainingChildren(row) || expanded[row.id]?.page" class="thread-actions">
            <button
              v-if="remainingChildren(row)" type="button" class="more" :disabled="expanded[row.id]?.loading"
              @click="loadChildren(row)"
            >
              <ChevronDown :size="14" aria-hidden="true" />
              <span v-if="expanded[row.id]?.loading">加载中…</span>
              <span v-else-if="expanded[row.id]?.error">加载失败，点击重试</span>
              <span v-else>展开剩余 {{ remainingChildren(row) }} 条回复</span>
            </button>
            <button
              v-if="expanded[row.id]?.page" type="button" class="more" :disabled="expanded[row.id].loading"
              @click="collapse(row)"
            >
              <ChevronUp :size="14" aria-hidden="true" />收起
            </button>
          </div>
        </div>
      </div>
      <PagePagination :model-value="page" :total="data?.total" :size="pageSize" @update:model-value="changePage" />
    </LoadState>
  </section>
</template>

<style scoped>
.replies {
  min-width: 0;
  padding: 22px var(--reading-pad, 28px) 18px;
  scroll-margin-top: calc(var(--header-offset) + 16px);
}

.replies-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 15px;
  font-size: 0.875rem;
}

.closed { margin-left: auto; }

.replies-head h2 {
  margin: 0;
  font-size: 1.125rem;
  line-height: 1.5;
}

.top-entry {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 12px;
}

.top-entry .user-avatar {
  width: 34px;
  height: 34px;
  margin-top: 4px;
  font-size: var(--font-size-base);
}

.top-entry :deep(.user-avatar__fallback) {
  border: none;
  color: var(--color-brand);
  background: var(--color-brand-soft);
}

.thread {
  margin-top: 22px;
}

.replies-head + .thread {
  margin-top: 0;
}

.thread + .thread {
  margin-top: 17px;
  padding-top: 19px;
  border-top: 1px solid var(--color-border-soft);
}

.focused-reply {
  background: var(--color-brand-soft);
  border-radius: var(--radius-sm);
  box-shadow: 0 0 0 6px var(--color-brand-soft);
}

.children {
  margin: 10px 0 0 32px;
  padding: 12px 15px 10px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
}

.children > article + article {
  margin-top: 11px;
}

.thread-actions {
  display: flex;
  gap: 12px;
  margin-top: 6px;
}

.more {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 6px;
  border: 0;
  background: transparent;
  color: var(--color-brand);
  font-size: 0.8125rem;
  font-weight: 600;
}

.more:hover {
  text-decoration: underline;
}

@media (max-width: 600px) {
  .replies {
    padding-block: 15px;
  }

  .top-entry {
    gap: 8px;
  }

  .children {
    margin-inline-start: 0;
    padding-inline: 10px;
  }
}

@media (pointer: coarse) {
  .more {
    min-height: 44px;
  }
}
</style>
