<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Bookmark, MessageSquare, Pin, PinOff, ThumbsUp, UserRound } from '@lucide/vue'
import { cancelInteraction, closePost, createInteraction, deletePost, getPostDetail, reopenPost, unpinReply } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'
import PostReplies from '@/components/community/PostReplies.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { postStatuses } from '@/constants/community'
import { useSessionStore } from '@/stores/session'

const router = useRouter()
const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.postId))
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof getPostDetail>>>()
const editing = ref(false)
const { busy, run } = useAction()
const post = computed(() => data.value?.post)
const owner = computed(() => !!session.identity && session.identity.id === post.value?.authorId)
const publicPost = computed(() => post.value?.status === 'PUBLISHED' || post.value?.status === 'CLOSED')
const canEdit = computed(() => owner.value && (publicPost.value || post.value?.status === 'REJECTED'))
const reload = () => load(() => getPostDetail(id.value))

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  switch (post.value?.status) {
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: '该帖子正在等待管理员内容审核，审核通过后将在校园社区公开展示。' }
    case 'REJECTED':
      return { tone: 'danger', text: '该帖子未通过内容审核，可编辑修改后重新提交。' }
    case 'CLOSED':
      return { tone: 'info', text: '作者已关闭本帖讨论，当前仅支持浏览已有回复。' }
    default:
      return undefined
  }
})

watch([id, () => session.sessionVersion], () => {
  data.value = undefined
  editing.value = false
  void reload()
}, { immediate: true })

watch([() => post.value?.id, () => route.hash], async () => {
  if (!post.value?.id || !route.hash) return
  await nextTick()
  document.getElementById(route.hash.slice(1))?.scrollIntoView({ block: 'start' })
})

const chatContext = computed<Schema<'MessageContext'>>(() => ({ type: 'POST', id: id.value }))

async function toggle(type: Schema<'CreatePostInteractionRequest'>['type']) {
  if (!session.identity) {
    if (router.hasRoute('login')) await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const active = type === 'LIKE' ? data.value?.likedByCurrentUser : data.value?.markedByCurrentUser
  await run(async () => {
    if (active) await cancelInteraction(id.value, { type })
    else await createInteraction(id.value, { type })
    await reload()
  })
}

async function changeOpenStatus() {
  await run(async () => {
    if (post.value?.status === 'CLOSED') await reopenPost(id.value)
    else await closePost(id.value)
    await reload()
  })
}

async function cancelPin() {
  await run(async () => {
    await unpinReply(id.value)
    await reload()
  }, '已取消置顶')
}

async function remove() {
  const confirmed = await ElMessageBox.confirm('删除后帖子将从社区广场移除，且普通用户不可再查看。', '删除帖子', {
    type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (confirmed && await run(() => deletePost(id.value), '帖子已删除')) await router.replace({ name: 'posts' })
}
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="帖子导航">
      <BackLink :fallback="{ name: 'posts' }" label="校园社区" />
    </nav>

    <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
      <div v-if="post" class="stack">
        <div v-if="statusNotice" class="status-banner" :class="`status-banner--${statusNotice.tone}`">
          <span>{{ statusNotice.text }}</span>
        </div>

        <div class="detail-columns">
          <article class="paper-surface post-article detail-reading">
            <header class="post-article__head">
              <div class="post-article__title-row">
                <h1>{{ post.title }}</h1>
                <DisplayLabel v-if="post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
              </div>
              <div class="post-article__byline">
                <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="sm" />
                <router-link v-if="post.authorId" class="link-title" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                  {{ post.authorName || '同学' }}
                </router-link>
                <strong v-else>{{ post.authorName || '同学' }}</strong>
                <time v-if="post.createdAt" :datetime="post.createdAt" class="muted tabular">{{ formatDateTime(post.createdAt) }}</time>
              </div>
            </header>

            <div class="post-article__body">
              <div class="preserve-lines prose-text">{{ post.content }}</div>
              <div v-if="data?.images?.length" class="post-gallery" :class="{ 'post-gallery--single': data.images.length === 1 }">
                <BusinessImage
                  v-for="image in data.images"
                  :key="image.id"
                  :src="image.fileUrl"
                  :alt="image.fileName || '帖子图片'"
                  :fit="data.images.length === 1 ? 'contain' : 'cover'"
                  direct
                  class="post-gallery__img"
                  :class="{ 'post-gallery__img--single': data.images.length === 1 }"
                />
              </div>
              <div v-if="post.tags?.length" class="browse-tags" aria-label="帖子话题">
                <router-link v-for="tag in post.tags" :key="tag" class="topic-link" :to="{ name: 'posts', query: { tag } }">#{{ tag }}#</router-link>
              </div>
            </div>

            <footer v-if="publicPost" class="post-article__foot">
              <div class="actions">
                <button type="button" class="post-foot-action" :class="{ 'is-active': data?.likedByCurrentUser }" :aria-pressed="Boolean(data?.likedByCurrentUser)" :disabled="busy" @click="toggle('LIKE')">
                  <ThumbsUp :size="15" :fill="data?.likedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                  <span>{{ data?.likedByCurrentUser ? '已赞' : '点赞' }}</span>
                  <span class="tabular">{{ post.likeCount ?? 0 }}</span>
                </button>
                <button type="button" class="post-foot-action" :class="{ 'is-active': data?.markedByCurrentUser }" :aria-pressed="Boolean(data?.markedByCurrentUser)" :disabled="busy" @click="toggle('MARK')">
                  <Bookmark :size="15" :fill="data?.markedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                  <span>{{ data?.markedByCurrentUser ? '已收藏' : '收藏' }}</span>
                  <span class="tabular">{{ post.markCount ?? 0 }}</span>
                </button>
                <a class="post-foot-action" href="#post-replies">
                  <MessageSquare :size="15" aria-hidden="true" />
                  <span>评论</span>
                  <span class="tabular">{{ post.replyCount ?? 0 }}</span>
                </a>
              </div>
              <ReportButton v-if="!owner" target-type="POST" :target-id="post.id" />
            </footer>
          </article>

          <aside class="browse-rail detail-operations" aria-label="作者与讨论信息">
            <section class="paper-surface post-author-card">
              <div class="post-author-card__head">
                <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="md" />
                <div class="post-author-card__meta">
                  <router-link v-if="post.authorId" class="link-title" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                    {{ post.authorName || '同学' }}
                  </router-link>
                  <strong v-else>{{ post.authorName || '同学' }}</strong>
                  <div class="post-author-card__sub">
                    <DisplayLabel v-if="post.status" :value="post.status" :labels="postStatuses" />
                    <span class="muted tabular">{{ post.replyCount ?? 0 }} 条回复</span>
                  </div>
                </div>
              </div>

              <div v-if="owner || publicPost" class="post-author-card__actions">
                <template v-if="owner">
                  <button v-if="canEdit" type="button" class="quiet-control" @click="editing = true">编辑帖子</button>
                  <button v-if="publicPost" type="button" class="quiet-control" :disabled="busy" @click="changeOpenStatus">
                    {{ post.status === 'CLOSED' ? '重新开放' : '关闭讨论' }}
                  </button>
                  <button type="button" class="quiet-control danger-control" :disabled="busy" @click="remove">删除</button>
                </template>
                <template v-else>
                  <router-link v-if="post.authorId" class="quiet-control" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                    <UserRound :size="14" aria-hidden="true" /> 主页
                  </router-link>
                  <ChatStartButton :peer-id="post.authorId" :context="chatContext" size="small" />
                </template>
              </div>
            </section>

            <RecommendationsPanel posts-only />
          </aside>

          <div class="detail-follow stack">
            <section v-if="data?.pinnedReply" class="paper-surface pinned-box">
              <header class="pinned-box__head">
                <h2><Pin :size="15" aria-hidden="true" /> 作者置顶回复</h2>
                <div class="actions">
                  <UserAvatar :src="data.pinnedReply.authorAvatarUrl" :name="data.pinnedReply.authorName" size="xs" />
                  <router-link
                    v-if="data.pinnedReply.authorId"
                    class="link-title"
                    :to="{ name: 'user-profile', params: { userId: data.pinnedReply.authorId } }"
                  >
                    {{ data.pinnedReply.authorName || '同学' }}
                  </router-link>
                  <strong v-else>{{ data.pinnedReply.authorName || '同学' }}</strong>
                  <time v-if="data.pinnedReply.createdAt" :datetime="data.pinnedReply.createdAt" class="muted tabular">
                    {{ formatDateTime(data.pinnedReply.createdAt) }}
                  </time>
                  <el-button v-if="owner && publicPost" link size="small" :loading="busy" @click="cancelPin">
                    <PinOff :size="13" style="margin-right: 3px" aria-hidden="true" />
                    取消置顶
                  </el-button>
                  <ReportButton
                    v-if="publicPost && session.identity?.id !== data.pinnedReply.authorId"
                    target-type="REPLY"
                    :target-id="data.pinnedReply.id"
                  />
                </div>
              </header>
              <div class="preserve-lines prose-text">{{ data.pinnedReply.content }}</div>
            </section>

            <PostReplies v-if="post.id" :key="post.id" :post="post" :pinned-reply-id="data?.pinnedReplyId" @changed="reload" />
          </div>
        </div>
      </div>
      <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" :existing-images="data?.images" @saved="reload" />
    </LoadState>
  </section>
</template>

<style scoped>
.post-article__head,
.post-article__body,
.post-article__foot {
  padding-inline: clamp(18px, 2.8vw, 32px);
}

.post-article__head {
  display: grid;
  gap: 12px;
  padding-top: 24px;
}

.post-article__title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.post-article h1 {
  margin: 0;
  font-size: clamp(1.35rem, 2.4vw, 1.85rem);
  line-height: 1.3;
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}

.post-article__byline {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.post-article__byline time {
  font-size: var(--font-size-xs);
}

.post-article__body {
  display: grid;
  gap: 18px;
  padding-block: 20px;
}

.post-gallery {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 10px;
}

.post-gallery--single {
  grid-template-columns: minmax(0, 560px);
}

.post-gallery__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}

.post-gallery__img--single {
  aspect-ratio: auto;
  max-height: 420px;
}

.post-article__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding-block: 14px;
  border-top: 1px solid var(--color-border-soft);
}

.post-foot-action {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 8px;
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.post-foot-action:hover:not(:disabled) {
  color: var(--color-brand);
  background: var(--color-surface-hover);
}

.post-foot-action.is-active {
  color: var(--color-brand);
  font-weight: 600;
}

.post-author-card {
  display: grid;
  gap: 12px;
  padding: 16px;
}

.post-author-card__head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.post-author-card__meta {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.post-author-card__sub {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-xs);
}

.post-author-card__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.danger-control {
  color: var(--color-danger-text);
  border-color: var(--color-danger-border);
}

.danger-control:hover {
  background: var(--color-danger-bg);
  border-color: var(--color-danger);
  color: var(--color-danger-text);
}

.pinned-box {
  display: grid;
  gap: 10px;
  padding: 16px 20px;
  border-color: var(--color-brand-border);
}

.pinned-box__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 12px;
}

.pinned-box h2 {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-brand);
}
</style>
