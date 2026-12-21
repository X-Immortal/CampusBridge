<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ChevronDown, ChevronUp } from '@lucide/vue'
import {
  createReply,
  deleteReply,
  likeReply,
  pinReply,
  unlikeReply,
  unpinReply
} from '@/api/community'
import type { Schema } from '@/api/types'
import { usePostDiscussion } from '@/composables/usePostDiscussion'
import { useAction } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PostComment from './PostComment.vue'
import PostCommentComposer from './PostCommentComposer.vue'

type Reply = Schema<'ReplyView'>

const props = defineProps<{ post: Schema<'PostView'>; pinnedReply?: Reply }>()
const emit = defineEmits<{ changed: []; locate: [id?: number] }>()
const session = useSessionStore()
const inbox = useInboxStore()
const route = useRoute()
const router = useRouter()
const mainEditor = 0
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

const {
  data, loading, error, page, pageSize, threads, expanded, focusedId, missingReply, focusError, activeId,
  changePage, openDiscussion, retryDiscussion, displayedChildren, remainingChildren, loadChildren,
  collapse, refreshAfterRemoval
} = usePostDiscussion(props, () => editing.value || busy.value, id => emit('locate', id))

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
    emit('changed')
    await refreshAfterRemoval(row)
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
