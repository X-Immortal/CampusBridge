<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, MessageSquare, Pin, Send, ThumbsUp } from '@lucide/vue'
import {
  cancelInteraction, createInteraction, createReply, getPostDetail,
  likeReply, listReplies, unlikeReply
} from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { postStatuses } from '@/constants/community'

type PostCardData = Pick<Schema<'PostView'>, 'id' | 'authorId' | 'title' | 'authorName' | 'authorAvatarUrl' | 'createdAt' |
  'content' | 'tags' | 'status' | 'replyCount' | 'likeCount' | 'pinnedReplyId'>

const props = withDefaults(defineProps<{
  post: PostCardData
  showStatus?: boolean
  activeTag?: string
}>(), { showStatus: true })
defineEmits<{ topic: [tag: string] }>()

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const visibleAnchor = ref<HTMLElement>()
const { data: detail, load } = useRequest<Schema<'PostDetailView'>>()
const { busy: likeBusy, run: runLike } = useAction()
const { busy: replyBusy, run: runReply } = useAction()

const liked = ref(false)
const likeDelta = ref(0)
const replyDelta = ref(0)
const commentsOpen = ref(false)
const commentsLoading = ref(false)
const commentsError = ref('')
const previewReplies = ref<Schema<'ReplyView'>[]>([])
const previewTotal = ref(0)
const draftReply = ref('')
const replyLikeBusyId = ref<number>()

const postId = computed(() => props.post.id)
const authorId = computed(() => props.post.authorId ?? detail.value?.post?.authorId)
const avatarUrl = computed(() => props.post.authorAvatarUrl ?? detail.value?.post?.authorAvatarUrl)
const postStatus = computed(() => props.post.status ?? detail.value?.post?.status)
const pinnedReplyId = computed(() => detail.value?.pinnedReplyId ?? props.post.pinnedReplyId)
const allImages = computed(() => (detail.value?.images ?? []).filter(file => file.fileUrl))
const visibleImages = computed(() => allImages.value.slice(0, 3))
const extraImageCount = computed(() => Math.max(0, allImages.value.length - visibleImages.value.length))

const baseLikes = computed(() => detail.value?.post?.likeCount ?? props.post.likeCount ?? 0)
const likes = computed(() => Math.max(0, baseLikes.value + likeDelta.value))
const baseReplies = computed(() => detail.value?.post?.replyCount ?? props.post.replyCount ?? 0)
const replies = computed(() => Math.max(previewTotal.value, baseReplies.value + replyDelta.value))
const canReply = computed(() => !postStatus.value || postStatus.value === 'PUBLISHED')

watch(detail, next => {
  if (!next) return
  liked.value = Boolean(next.likedByCurrentUser)
  likeDelta.value = 0
  replyDelta.value = 0
})

watch([visibleAnchor, () => props.post.id], ([element, id], _, cleanup) => {
  detail.value = undefined
  liked.value = false
  likeDelta.value = 0
  replyDelta.value = 0
  commentsOpen.value = false
  previewReplies.value = []
  previewTotal.value = 0
  commentsError.value = ''
  draftReply.value = ''
  if (!element || !id) return
  if (typeof IntersectionObserver === 'undefined') {
    void load(() => getPostDetail(id))
    return
  }
  const observer = new IntersectionObserver(entries => {
    if (!entries.some(entry => entry.isIntersecting)) return
    observer.disconnect()
    void load(() => getPostDetail(id))
  }, { rootMargin: '160px 0px' })
  observer.observe(element)
  cleanup(() => observer.disconnect())
}, { flush: 'post' })

function requireLogin() {
  if (session.identity) return true
  if (router.hasRoute('login')) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
  }
  return false
}

async function toggleLike() {
  if (!postId.value || !requireLogin()) return
  const targetId = postId.value
  const wasLiked = liked.value
  await runLike(async () => {
    if (wasLiked) {
      await cancelInteraction(targetId, { type: 'LIKE' })
      liked.value = false
      likeDelta.value -= 1
    } else {
      await createInteraction(targetId, { type: 'LIKE' })
      liked.value = true
      likeDelta.value += 1
    }
  })
}

async function fetchPreviewReplies() {
  if (!postId.value) return
  commentsLoading.value = true
  commentsError.value = ''
  try {
    const res = await listReplies(postId.value, { page: 1, size: 4 })
    previewReplies.value = res.items ?? []
    previewTotal.value = res.total ?? previewReplies.value.length
  } catch (cause) {
    commentsError.value = cause instanceof Error ? cause.message : '评论加载失败'
  } finally {
    commentsLoading.value = false
  }
}

async function toggleComments() {
  commentsOpen.value = !commentsOpen.value
  if (commentsOpen.value && !previewReplies.value.length && !commentsLoading.value) {
    await fetchPreviewReplies()
  }
}

async function submitQuickReply() {
  const content = draftReply.value.trim()
  if (!postId.value || !content || !requireLogin()) return
  const targetId = postId.value
  const ok = await runReply(async () => {
    await createReply(targetId, { content })
    draftReply.value = ''
    replyDelta.value += 1
    await fetchPreviewReplies()
  }, '回复已发布')
  if (ok && detail.value?.post) {
    detail.value = {
      ...detail.value,
      post: { ...detail.value.post, replyCount: Math.max(previewTotal.value, (detail.value.post.replyCount ?? 0) + 1) }
    }
    replyDelta.value = 0
  }
}

async function toggleReplyLike(reply: Schema<'ReplyView'>) {
  if (!postId.value || !reply.id || !requireLogin()) return
  const targetPostId = postId.value
  const targetReplyId = reply.id
  const wasLiked = Boolean(reply.likedByCurrentUser)
  replyLikeBusyId.value = targetReplyId
  try {
    if (wasLiked) {
      await unlikeReply(targetPostId, targetReplyId)
      reply.likedByCurrentUser = false
      reply.likeCount = Math.max(0, (reply.likeCount ?? 1) - 1)
    } else {
      await likeReply(targetPostId, targetReplyId)
      reply.likedByCurrentUser = true
      reply.likeCount = (reply.likeCount ?? 0) + 1
    }
  } finally {
    replyLikeBusyId.value = undefined
  }
}
</script>

<template>
  <article ref="visibleAnchor" class="paper-surface post-card">
    <div class="post-card__main">
      <header class="post-card__head">
        <router-link
          v-if="authorId"
          class="post-card__avatar-link"
          :to="{ name: 'user-profile', params: { userId: authorId } }"
          :aria-label="`查看 ${post.authorName || '同学'} 的个人主页`"
        >
          <UserAvatar :src="avatarUrl" :name="post.authorName" size="md" />
        </router-link>
        <UserAvatar v-else :src="avatarUrl" :name="post.authorName" size="md" />

        <div class="post-card__author">
          <div class="post-card__name-row">
            <router-link
              v-if="authorId"
              class="post-card__author-name"
              :to="{ name: 'user-profile', params: { userId: authorId } }"
            >
              {{ post.authorName || '同学' }}
            </router-link>
            <strong v-else class="post-card__author-name">{{ post.authorName || '同学' }}</strong>
            <DisplayLabel v-if="showStatus && postStatus && postStatus !== 'PUBLISHED'" :value="postStatus" :labels="postStatuses" />
          </div>
          <time v-if="post.createdAt" :datetime="post.createdAt" :title="formatDateTime(post.createdAt)">
            {{ formatRelativeTime(post.createdAt) }}
          </time>
        </div>
      </header>

      <div class="post-card__body">
        <h2 class="post-card__title">
          <router-link v-if="postId" class="post-card__title-link" :to="{ name: 'post-detail', params: { postId } }">
            {{ post.title || '查看帖子' }}
          </router-link>
          <template v-else>{{ post.title }}</template>
        </h2>

        <div v-if="post.tags?.length" class="post-card__topics">
          <button
            v-for="tag in post.tags"
            :key="tag"
            type="button"
            class="topic-link"
            :aria-pressed="activeTag === tag"
            @click="$emit('topic', tag)"
          >
            #{{ tag }}#
          </button>
        </div>

        <p v-if="post.content" class="post-card__content">{{ post.content }}</p>

        <div v-if="visibleImages.length" class="post-card__media" :class="`post-card__media--${visibleImages.length}`">
          <div v-for="(image, idx) in visibleImages" :key="image.id" class="post-card__img-wrap">
            <BusinessImage
              :src="image.fileUrl"
              :alt="image.fileName || '帖子配图'"
              :preview="true"
              :fit="visibleImages.length === 1 ? 'contain' : 'cover'"
              class="post-card__img"
              :class="{ 'post-card__img--single': visibleImages.length === 1 }"
            />
            <span v-if="idx === visibleImages.length - 1 && extraImageCount > 0" class="post-card__img-more tabular">
              +{{ extraImageCount }}
            </span>
          </div>
        </div>

        <div v-if="$slots.default" class="post-card__extra">
          <slot />
        </div>

        <footer class="post-card__foot">
          <button
            type="button"
            class="post-card__action tabular"
            :class="{ 'is-active': commentsOpen }"
            :aria-expanded="commentsOpen"
            @click="toggleComments"
          >
            <MessageSquare :size="15" aria-hidden="true" />
            <span>{{ replies > 0 ? replies : '评论' }}</span>
          </button>

          <button
            type="button"
            class="post-card__action tabular"
            :class="{ 'is-active': liked }"
            :aria-pressed="liked"
            :disabled="likeBusy"
            @click="toggleLike"
          >
            <ThumbsUp :size="15" aria-hidden="true" />
            <span>{{ likes > 0 ? likes : '赞' }}</span>
          </button>

          <router-link
            v-if="postId"
            class="post-card__detail-link"
            :to="{ name: 'post-detail', params: { postId } }"
          >
            <span>查看详情</span>
            <ArrowRight :size="14" aria-hidden="true" />
          </router-link>
        </footer>

        <section v-if="commentsOpen" class="inline-comments" aria-label="快捷评论">
          <form v-if="canReply && session.identity" class="inline-composer" @submit.prevent="submitQuickReply">
            <el-input
              v-model="draftReply"
              size="small"
              maxlength="1000"
              placeholder="写下你的想法或补充…"
              :disabled="replyBusy"
            />
            <el-button
              type="primary"
              size="small"
              native-type="submit"
              :loading="replyBusy"
              :disabled="!draftReply.trim()"
            >
              <Send :size="13" style="margin-right: 4px" aria-hidden="true" />
              发布
            </el-button>
          </form>

          <div v-else-if="canReply && !session.identity" class="inline-comments__guest">
            <span class="muted">登录后可以直接参与评论和点赞</span>
            <router-link class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">去登录</router-link>
          </div>

          <div v-else class="inline-comments__guest muted">该帖子已关闭评论</div>

          <div v-if="commentsLoading" class="inline-comments__state muted">正在加载评论…</div>
          <div v-else-if="commentsError" class="inline-comments__state">
            <span class="muted">{{ commentsError }}</span>
            <el-button link type="primary" size="small" @click="fetchPreviewReplies">重试</el-button>
          </div>
          <div v-else-if="!previewReplies.length" class="inline-comments__state muted">还没有评论，来发表第一条吧</div>

          <div v-else class="inline-reply-list">
            <article v-for="reply in previewReplies" :key="reply.id" class="inline-reply">
              <router-link
                v-if="reply.authorId"
                :to="{ name: 'user-profile', params: { userId: reply.authorId } }"
                class="inline-reply__avatar"
              >
                <UserAvatar :src="reply.authorAvatarUrl" :name="reply.authorName" size="xs" />
              </router-link>
              <UserAvatar v-else :src="reply.authorAvatarUrl" :name="reply.authorName" size="xs" />

              <div class="inline-reply__body">
                <div class="inline-reply__head">
                  <router-link
                    v-if="reply.authorId"
                    class="inline-reply__author"
                    :to="{ name: 'user-profile', params: { userId: reply.authorId } }"
                  >
                    {{ reply.authorName || '同学' }}
                  </router-link>
                  <strong v-else class="inline-reply__author">{{ reply.authorName || '同学' }}</strong>
                  <span v-if="pinnedReplyId && reply.id === pinnedReplyId" class="cb-badge cb-badge--brand inline-reply__pin">
                    <Pin :size="10" aria-hidden="true" /> 置顶
                  </span>
                  <time v-if="reply.createdAt" :datetime="reply.createdAt" class="muted inline-reply__time">
                    {{ formatRelativeTime(reply.createdAt) }}
                  </time>
                </div>

                <p class="preserve-lines inline-reply__text">{{ reply.content }}</p>

                <div class="inline-reply__meta tabular">
                  <button
                    type="button"
                    class="inline-reply__like"
                    :class="{ 'is-active': reply.likedByCurrentUser }"
                    :disabled="replyLikeBusyId === reply.id"
                    @click="toggleReplyLike(reply)"
                  >
                    <ThumbsUp :size="12" aria-hidden="true" />
                    <span>{{ reply.likeCount || '赞' }}</span>
                  </button>
                  <router-link
                    v-if="(reply.childCount ?? 0) > 0 && postId"
                    class="inline-reply__more-children"
                    :to="{ name: 'post-detail', params: { postId } }"
                  >
                    {{ reply.childCount }} 条楼中楼回复
                  </router-link>
                </div>
              </div>
            </article>
          </div>

          <div v-if="postId && previewTotal > 0" class="inline-comments__foot">
            <router-link class="action-link" :to="{ name: 'post-detail', params: { postId } }">
              {{ previewTotal > previewReplies.length ? `查看全部 ${previewTotal} 条评论` : '进入详情页参与楼中楼讨论' }}
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </section>
      </div>
    </div>
  </article>
</template>

<style scoped>
.post-card {
  position: relative;
  overflow: hidden;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.post-card:hover {
  border-color: var(--color-brand-border);
  box-shadow: var(--shadow-card-hover);
}

.post-card__main {
  padding: 16px 20px 14px;
}

.post-card__head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.post-card__avatar-link {
  display: inline-flex;
  flex-shrink: 0;
  border-radius: var(--radius-avatar);
  transition: opacity var(--transition-fast);
}

.post-card__avatar-link:hover {
  opacity: 0.85;
}

.post-card__author {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.post-card__name-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.post-card__author-name {
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
  line-height: 1.3;
  transition: color var(--transition-fast);
}

a.post-card__author-name:hover {
  color: var(--color-brand);
}

.post-card__author time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.2;
}

.post-card__body {
  margin-top: 10px;
  padding-left: 52px;
  display: grid;
  gap: 8px;
}

.post-card__title {
  margin: 0;
  font-size: 1.0625rem;
  font-weight: 700;
  line-height: 1.42;
  letter-spacing: -0.01em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.post-card__title-link {
  color: inherit;
  transition: color var(--transition-fast);
}

.post-card__title-link:hover {
  color: var(--color-brand);
}

.post-card__topics {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 10px;
}

.post-card__content {
  margin: 0;
  font-size: var(--font-size-base);
  line-height: 1.65;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 4;
  overflow: hidden;
  overflow-wrap: anywhere;
  user-select: text;
}

.post-card__media {
  display: grid;
  gap: 8px;
  margin-top: 4px;
}

.post-card__media--1 {
  grid-template-columns: minmax(0, 420px);
}

.post-card__media--2 {
  grid-template-columns: repeat(2, minmax(0, 210px));
}

.post-card__media--3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.post-card__img-wrap {
  position: relative;
  min-width: 0;
}

.post-card__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
  cursor: zoom-in;
}

.post-card__img--single {
  aspect-ratio: auto;
  max-height: 268px;
}

.post-card__img-more {
  position: absolute;
  right: 8px;
  bottom: 8px;
  padding: 2px 8px;
  border-radius: var(--radius-badge);
  background: color-mix(in srgb, var(--color-text) 76%, transparent);
  color: var(--color-text-on-primary);
  font-size: var(--font-size-xs);
  font-weight: 600;
  pointer-events: none;
}

.post-card__extra {
  margin-top: 4px;
}

.post-card__foot {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-top: 6px;
}

.post-card__action {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  transition: color var(--transition-fast), background-color var(--transition-fast), border-color var(--transition-fast);
}

.post-card__action:hover:not(:disabled) {
  background: var(--color-surface-hover);
  color: var(--color-brand);
}

.post-card__action.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 600;
}

.post-card__detail-link {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 8px;
  border-radius: var(--radius-control);
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.post-card__detail-link:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
}

.inline-comments {
  display: grid;
  gap: 10px;
  margin-top: 6px;
  padding: 12px 14px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
}

.inline-composer {
  display: flex;
  align-items: center;
  gap: 8px;
}

.inline-comments__guest {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: var(--font-size-xs);
}

.inline-comments__state {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-xs);
  padding: 4px 0;
}

.inline-reply-list {
  display: grid;
  gap: 10px;
}

.inline-reply {
  display: flex;
  align-items: flex-start;
  gap: 9px;
}

.inline-reply__avatar {
  flex-shrink: 0;
  margin-top: 2px;
}

.inline-reply__body {
  display: grid;
  gap: 3px;
  min-width: 0;
  flex: 1;
}

.inline-reply__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
}

.inline-reply__author {
  font-weight: 600;
  color: var(--color-text);
}

a.inline-reply__author:hover {
  color: var(--color-brand);
}

.inline-reply__pin {
  padding: 0 5px;
  font-size: 0.68rem;
}

.inline-reply__time {
  font-size: var(--font-size-xs);
}

.inline-reply__text {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-text-secondary);
  user-select: text;
  overflow-wrap: anywhere;
}

.inline-reply__meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: var(--font-size-xs);
}

.inline-reply__like {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.inline-reply__like:hover,
.inline-reply__like.is-active {
  color: var(--color-brand);
  background: var(--color-brand-soft);
}

.inline-reply__more-children {
  color: var(--color-brand);
  font-weight: 500;
}

.inline-reply__more-children:hover {
  text-decoration: underline;
}

.inline-comments__foot {
  display: flex;
  justify-content: flex-end;
  padding-top: 6px;
  border-top: 1px solid var(--color-divider);
  font-size: var(--font-size-xs);
}

@media (max-width: 600px) {
  .post-card__main {
    padding: 14px 15px 12px;
  }
  .post-card__body {
    padding-left: 0;
  }
}
</style>
