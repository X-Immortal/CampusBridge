<script setup lang="ts">
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules, InputInstance } from 'element-plus'
import { ChevronDown, CornerUpLeft, Pin, PinOff, ThumbsUp, Trash2 } from '@lucide/vue'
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
import { formatDateTime, formatShortDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ReportButton from '@/components/report/ReportButton.vue'

type Reply = Schema<'ReplyView'>
interface ExpandedChildrenState {
  items: Reply[]
  firstPage: number
  page: number
  total: number
  loading: boolean
  error: boolean
}

const props = defineProps<{ post: Schema<'PostView'>; pinnedReplyId?: number }>()
const emit = defineEmits<{ changed: [] }>()
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const owner = computed(() => !!session.identity && session.identity.id === props.post.authorId)
const publicPost = computed(() => props.post.status === 'PUBLISHED' || props.post.status === 'CLOSED')
const page = ref(1)
const pageSize = 20
const form = ref<FormInstance>()
const replyInput = ref<InputInstance>()
const reply = reactive<Schema<'CreateReplyRequest'>>({ content: '' })
const parentAuthor = ref('')
const parentContent = ref('')
const replyTargetRootId = ref<number | undefined>()
const expanded = reactive<Record<number, ExpandedChildrenState>>({})
const rules: FormRules<typeof reply> = { content: [{ required: true, whitespace: true, max: 2000, message: '请填写回复，最多 2000 字' }] }
const { busy, run } = useAction()
useUnsavedChanges(() => !!reply.content.trim(), () => busy.value)
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof listReplies>>>()

async function reload() {
  await load(() => listReplies(props.post.id!, { page: page.value, size: pageSize }))
}

const focusedReply = computed(() => Number(route.query.reply) || undefined)
const missingReply = ref(false)
const focusError = ref(false)

function changePage(next: number) {
  page.value = next
  missingReply.value = false
  focusError.value = false
  for (const key of Object.keys(expanded)) delete expanded[Number(key)]
  void reload()
}

async function openDiscussion() {
  const targetId = focusedReply.value
  const postId = props.post.id!
  missingReply.value = false
  focusError.value = false
  for (const key of Object.keys(expanded)) delete expanded[Number(key)]
  let location: Schema<'ReplyLocation'> | undefined
  await load(async () => {
    if (targetId) {
      try {
        location = await locateReply(postId, targetId)
      } catch (cause) {
        if (!(cause instanceof ApiError && cause.status === 404)) throw cause
      }
    }
    const current = Math.floor((location?.rootOffset ?? 0) / pageSize) + 1
    return listReplies(postId, { page: current, size: pageSize })
  })
  if (!data.value || error.value || targetId !== focusedReply.value || postId !== props.post.id) return
  page.value = data.value.page ?? 1
  const root = data.value.items?.find(row => row.id === location?.rootId)
  if (root && location?.childOffset != null && location.childOffset >= (root.childPreview?.length ?? 0)) {
    await loadChildren(root, Math.floor(location.childOffset / pageSize) + 1)
    if (root.id && expanded[root.id]?.error) {
      focusError.value = true
      return
    }
  }
  await nextTick()
  if (targetId !== focusedReply.value || postId !== props.post.id) return
  const target = root?.id === targetId ? root : root && displayedChildren(root).find(row => row.id === targetId)
  missingReply.value = !!targetId && !target
  if (target && route.query.compose === '1' && session.identity && props.post.status === 'PUBLISHED' && !reply.content) {
    await selectParent(target)
  } else if (target) {
    document.getElementById('reply-' + target.id)?.scrollIntoView({ block: 'center' })
  } else if (targetId || route.hash === '#post-replies') {
    document.getElementById('post-replies')?.scrollIntoView()
  }
}

watch([focusedReply, () => props.post.id, () => route.query.compose], openDiscussion, { immediate: true })

function displayedChildren(root: Reply): Reply[] {
  if (root.id && expanded[root.id]) return expanded[root.id].items
  return root.childPreview ?? []
}

function remainingChildren(root: Reply): number {
  const state = root.id && expanded[root.id]
  if (!state) return (root.childCount ?? 0) - (root.childPreview?.length ?? 0)
  return Math.max(0, state.total - state.page * pageSize)
}

async function loadChildren(root: Reply, targetPage?: number) {
  if (!props.post.id || !root.id) return
  const id = root.id
  expanded[id] ??= {
    items: root.childPreview ?? [], firstPage: 1, page: 0, total: root.childCount ?? 0, loading: false, error: false
  }
  const state = expanded[id]
  const nextPage = targetPage ?? state.page + 1
  state.loading = true
  state.error = false
  try {
    const res = await listReplyChildren(props.post.id, id, { page: nextPage, size: pageSize })
    const fetched = res.items ?? []
    const previous = state.page === 0 ? [] : state.items
    const seen = new Set(previous.map(i => i.id))
    const fresh = fetched.filter(i => !i.id || !seen.has(i.id))
    state.items = nextPage < state.firstPage ? [...fresh, ...previous] : [...previous, ...fresh]
    state.firstPage = state.page === 0 ? nextPage : Math.min(state.firstPage, nextPage)
    state.page = Math.max(state.page, nextPage)
    state.total = res.total ?? state.items.length
  } catch {
    state.error = true
  } finally {
    state.loading = false
  }
}

async function refreshExpandedRoot(rootId?: number) {
  const root = data.value?.items?.find(row => row.id === rootId)
  if (!rootId || !root || !expanded[rootId]) return
  const current = Math.min(expanded[rootId].page, Math.ceil((root.childCount ?? 0) / pageSize))
  delete expanded[rootId]
  if (current > 0) await loadChildren(root, current)
}

async function selectParent(row: Reply, rootId?: number) {
  if (busy.value) return
  reply.parentReplyId = row.id
  replyTargetRootId.value = rootId ?? row.rootReplyId ?? row.id
  parentContent.value = row.content ?? ''
  parentAuthor.value = row.authorName || `楼层 #${row.id}`
  await nextTick()
  replyInput.value?.focus()
  form.value?.$el.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

async function saveReply() {
  if (!props.post.id || !await form.value?.validate().catch(() => false)) return
  const targetRoot = replyTargetRootId.value
  const isChild = Boolean(reply.parentReplyId)
  await run(async () => {
    await createReply(props.post.id!, { content: reply.content.trim(), parentReplyId: reply.parentReplyId })
    form.value?.resetFields()
    reply.parentReplyId = undefined
    replyTargetRootId.value = undefined
    emit('changed')
    if (isChild) {
      await reload()
      await refreshExpandedRoot(targetRoot)
    } else {
      const lastPage = Math.ceil(((data.value?.total ?? 0) + 1) / pageSize)
      if (lastPage === page.value) await reload()
      else changePage(lastPage)
    }
  }, '回复已发布')
}

async function togglePin(root: Reply) {
  if (!root.id || !props.post.id) return
  const isPinned = root.id === props.pinnedReplyId
  await run(async () => {
    if (isPinned) await unpinReply(props.post.id!)
    else await pinReply(props.post.id!, root.id!)
    emit('changed')
  }, isPinned ? '已取消置顶' : '已置顶该回复')
}

async function toggleLike(row: Reply) {
  if (!props.post.id || !row.id) return
  if (!session.identity) {
    if (router.hasRoute('login')) await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const liked = Boolean(row.likedByCurrentUser)
  await run(async () => {
    if (liked) await unlikeReply(props.post.id!, row.id!)
    else await likeReply(props.post.id!, row.id!)
    row.likedByCurrentUser = !liked
    row.likeCount = Math.max(0, (row.likeCount ?? 0) + (liked ? -1 : 1))
  })
}

async function removeReply(row: Reply, rootId?: number) {
  if (!props.post.id || !row.id) return
  const isRoot = !row.rootReplyId
  const confirmed = await ElMessageBox.confirm(
    isRoot && (row.childCount ?? 0) > 0
      ? '删除后，该条回复及下方的回复将一并隐藏。'
      : '删除后该条回复将不再显示。',
    '删除回复',
    { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
  ).then(() => true, () => false)
  if (!confirmed) return
  const id = row.id
  await run(async () => {
    await deleteReply(props.post.id!, id)
    emit('changed')
    await reload()
    if (!isRoot) await refreshExpandedRoot(rootId)
  }, '回复已删除')
}
</script>

<template>
  <section id="post-replies" class="paper-surface replies" aria-labelledby="replies-heading">
    <p v-if="focusError" class="muted">
      暂时无法加载这条回复。<el-button link type="primary" @click="openDiscussion">重试</el-button>
    </p>
    <p v-else-if="focusedReply && missingReply" class="muted">这条回复已不可见，可继续查看其他讨论。</p>
    <header class="replies-head">
      <h2 id="replies-heading">全部回复</h2>
      <span class="muted tabular">{{ post.replyCount ?? data?.total ?? 0 }} 条</span>
    </header>
    <p v-if="post.status === 'PUBLISHED' && !session.identity" class="reply-login-prompt">
      想参与讨论？
      <router-link class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后回复</router-link>
    </p>

    <div class="stack">
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" :empty-text="post.status === 'PUBLISHED' ? '还没有回复，来写第一条讨论吧' : '还没有回复'" @retry="focusedReply ? openDiscussion() : reload()">
        <div class="reply-list">
          <article
            v-for="row in data?.items"
            :id="row.id ? `reply-${row.id}` : undefined"
            :key="row.id"
            class="reply-item"
            :class="{ 'reply-item--pinned': row.id === pinnedReplyId, 'focused-reply': !!focusedReply && row.id === focusedReply }"
          >
            <div class="reply-item__top">
              <div class="reply-item__author">
                <UserAvatar :src="row.authorAvatarUrl" :name="row.authorName" size="xs" />
                <router-link
                  v-if="row.authorId && router.hasRoute('user-profile')"
                  class="link-title"
                  :to="{ name: 'user-profile', params: { userId: row.authorId } }"
                >
                  {{ row.authorName || '同学' }}
                </router-link>
                <strong v-else>{{ row.authorName || '同学' }}</strong>
                <span v-if="row.authorId === post.authorId" class="cb-badge cb-badge--neutral">楼主</span>
                <span v-if="row.id === pinnedReplyId" class="cb-badge cb-badge--brand">
                  <Pin :size="11" aria-hidden="true" />
                  已置顶
                </span>
              </div>
            </div>

            <div class="preserve-lines reply-item__content">{{ row.content }}</div>

            <div class="reply-item__actions">
              <time v-if="row.createdAt" :datetime="row.createdAt" :title="formatDateTime(row.createdAt)" class="muted tabular">
                {{ formatShortDateTime(row.createdAt) }}
              </time>
              <template v-if="publicPost">
                <button
                  type="button"
                  class="reply-action-btn tabular"
                  :class="{ 'is-active': row.likedByCurrentUser }"
                  :disabled="busy"
                  @click="toggleLike(row)"
                >
                  <ThumbsUp :size="13" :fill="row.likedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                  <span>赞<span v-if="row.likeCount"> {{ row.likeCount }}</span></span>
                </button>
                <button
                  v-if="session.identity && post.status === 'PUBLISHED'"
                  type="button"
                  class="reply-action-btn"
                  @click="selectParent(row, row.id)"
                >
                  回复
                </button>
                <button
                  v-if="owner"
                  type="button"
                  class="reply-action-btn"
                  :disabled="busy"
                  @click="togglePin(row)"
                >
                  <PinOff v-if="row.id === pinnedReplyId" :size="13" aria-hidden="true" />
                  <Pin v-else :size="13" aria-hidden="true" />
                  <span>{{ row.id === pinnedReplyId ? '取消置顶' : '置顶' }}</span>
                </button>
                <button
                  v-if="session.identity?.id === row.authorId"
                  type="button"
                  class="reply-action-btn reply-action-btn--danger"
                  :disabled="busy"
                  @click="removeReply(row)"
                >
                  <Trash2 :size="13" aria-hidden="true" />
                  <span>删除</span>
                </button>
                <ReportButton v-if="session.identity?.id !== row.authorId" target-type="REPLY" :target-id="row.id" />
              </template>
            </div>

            <div v-if="displayedChildren(row).length || remainingChildren(row) > 0" class="reply-children">
              <button
                v-if="row.id && expanded[row.id]?.firstPage > 1"
                type="button" class="reply-children__more" :disabled="expanded[row.id].loading"
                @click="loadChildren(row, expanded[row.id].firstPage - 1)"
              >{{ expanded[row.id].error ? '加载失败，点击重试' : '查看之前的回复' }}</button>
              <div
                v-for="child in displayedChildren(row)"
                :id="child.id ? `reply-${child.id}` : undefined"
                :key="child.id"
                class="reply-child"
                :class="{ 'focused-reply': !!focusedReply && child.id === focusedReply }"
              >
                <div class="reply-child__head">
                  <UserAvatar :src="child.authorAvatarUrl" :name="child.authorName" size="xs" />
                  <router-link
                    v-if="child.authorId && router.hasRoute('user-profile')"
                    class="link-title"
                    :to="{ name: 'user-profile', params: { userId: child.authorId } }"
                  >
                    {{ child.authorName || '同学' }}
                  </router-link>
                  <strong v-else>{{ child.authorName || '同学' }}</strong>
                  <span v-if="child.authorId === post.authorId" class="cb-badge cb-badge--neutral">楼主</span>
                  <span v-if="child.parentAuthorName && child.parentReplyId !== row.id" class="reply-quote">
                    <CornerUpLeft :size="11" aria-hidden="true" />
                    回复 @{{ child.parentAuthorName }}
                  </span>
                </div>

                <div class="preserve-lines reply-child__content">{{ child.content }}</div>

                <div class="reply-child__actions">
                  <time v-if="child.createdAt" :datetime="child.createdAt" :title="formatDateTime(child.createdAt)" class="muted tabular">
                    {{ formatShortDateTime(child.createdAt) }}
                  </time>
                  <template v-if="publicPost">
                    <button
                      type="button"
                      class="reply-action-btn tabular"
                      :class="{ 'is-active': child.likedByCurrentUser }"
                      :disabled="busy"
                      @click="toggleLike(child)"
                    >
                      <ThumbsUp :size="12" :fill="child.likedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                      <span>赞<span v-if="child.likeCount"> {{ child.likeCount }}</span></span>
                    </button>
                    <button
                      v-if="session.identity && post.status === 'PUBLISHED'"
                      type="button"
                      class="reply-action-btn"
                      @click="selectParent(child, row.id)"
                    >
                      回复
                    </button>
                    <button
                      v-if="session.identity?.id === child.authorId"
                      type="button"
                      class="reply-action-btn reply-action-btn--danger"
                      :disabled="busy"
                      @click="removeReply(child, row.id)"
                    >
                      <Trash2 :size="12" aria-hidden="true" />
                      <span>删除</span>
                    </button>
                    <ReportButton v-if="session.identity?.id !== child.authorId" target-type="REPLY" :target-id="child.id" />
                  </template>
                </div>
              </div>

              <button
                v-if="remainingChildren(row) > 0"
                type="button"
                class="reply-children__more"
                :disabled="Boolean(row.id && expanded[row.id]?.loading)"
                @click="loadChildren(row)"
              >
                <ChevronDown :size="13" aria-hidden="true" />
                <span v-if="row.id && expanded[row.id]?.loading">加载中…</span>
                <span v-else-if="row.id && expanded[row.id]?.error">加载失败，点击重试</span>
                <span v-else-if="row.id && expanded[row.id]">
                  继续展开剩余 {{ remainingChildren(row) }} 条回复
                </span>
                <span v-else>展开全部 {{ row.childCount }} 条回复</span>
              </button>
            </div>
          </article>
        </div>
        <PagePagination :model-value="page" @update:model-value="changePage" :total="data?.total" :size="pageSize" />
      </LoadState>

      <div v-if="post.status === 'PUBLISHED' && session.identity" class="reply-composer">
        <el-form ref="form" :model="reply" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="saveReply">
          <div v-if="reply.parentReplyId" class="reply-composer__quote">
            <el-tag closable @close="reply.parentReplyId = undefined; replyTargetRootId = undefined">
              正在回复 @{{ parentAuthor }}
            </el-tag>
            <p>{{ parentContent }}</p>
          </div>
          <el-form-item label="发表回复" prop="content">
            <el-input
              ref="replyInput"
              v-model="reply.content"
              type="textarea"
              maxlength="2000"
              :rows="3"
              show-word-limit
              placeholder="写下你的回复，请通过站内私信联系，不留联系方式"
            />
          </el-form-item>
          <div class="reply-composer__foot">
            <el-button native-type="submit" type="primary" :loading="busy">发布回复</el-button>
          </div>
        </el-form>
      </div>
    </div>
  </section>
</template>

<style scoped>
.focused-reply {
  background: var(--color-brand-soft);
  border-radius: 5px;
  padding-inline: 12px;
  scroll-margin-top: var(--header-offset);
}
.replies {
  padding: 16px var(--reading-pad, 28px) 18px;
  scroll-margin-top: 100px;
}

.replies-head {
  display: flex;
  align-items: baseline;
  gap: 9px;
  padding-bottom: 10px;
}

.replies-head h2 {
  margin: 0;
  font-size: var(--font-size-lg);
}

.reply-list {
  display: grid;
}

.reply-item {
  display: grid;
  gap: 7px;
  padding-block: 14px;
  scroll-margin-top: 84px;
}

.reply-item + .reply-item {
  margin-top: 12px;
}

.reply-item__author,
.reply-item__actions,
.reply-child__head,
.reply-child__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.reply-item__actions,
.reply-child__actions {
  font-size: var(--font-size-xs);
}

.reply-item__actions time,
.reply-child__actions time {
  white-space: nowrap;
}

.reply-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.reply-action-btn:hover {
  color: var(--color-brand);
  background: var(--color-surface-hover);
}

.reply-action-btn.is-active {
  color: var(--color-brand);
  font-weight: 600;
}

.reply-action-btn--danger:hover {
  color: var(--color-danger-text);
  background: var(--color-danger-bg);
}

.reply-quote {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.reply-item__content {
  font-size: var(--font-size-base);
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.reply-item__content,
.reply-item__actions,
.reply-children {
  padding-inline-start: 30px;
}

.reply-children {
  margin-top: 4px;
  padding: 10px 14px;
  margin-inline-start: 30px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  display: grid;
  gap: 10px;
}

.reply-child {
  display: grid;
  gap: 4px;
}

.reply-child__content {
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
  padding-inline-start: 28px;
  overflow-wrap: anywhere;
}

.reply-child__actions {
  padding-inline-start: 28px;
}

.reply-children__more {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 0;
  background: transparent;
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.reply-children__more:hover {
  text-decoration: underline;
}

.reply-composer {
  padding-top: 16px;
  border-top: 1px solid var(--color-border-soft);
}

.reply-composer__quote {
  margin-bottom: 8px;
}

.reply-composer__quote p {
  margin: 6px 0;
  color: var(--color-text-muted);
  font-size: .86rem;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.reply-composer__foot {
  display: flex;
  justify-content: flex-end;
}

.reply-login-prompt {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px;
  margin: 10px 0 4px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

@media (max-width: 600px) {
  .reply-item__content,
  .reply-item__actions {
    padding-inline-start: 0;
  }

  .reply-children {
    margin-inline-start: 0;
  }
}
</style>
