<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange, onTabChange, refreshOnChange } from '@/composables/tabChanges'
import { useBrowsing } from '@/stores/browsing'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import ReviewReason from '@/components/shared/ReviewReason.vue'
import BackLink from '@/components/shared/BackLink.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { BadgeCheck, MessageSquare, MoreHorizontal, Star, ThumbsUp } from '@lucide/vue'
import { cancelInteraction, closePost, createInteraction, deletePost, getPostDetail, reopenPost } from '@/api/community'
import { followUser, getUserHomepage, unfollowUser } from '@/api/account'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import PostGallery from '@/components/community/PostGallery.vue'
import UnavailableContent from '@/components/shared/UnavailableContent.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PostReplies from '@/components/community/PostReplies.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { usePageTitle } from '@/composables/usePageTitle'
import { useSessionStore } from '@/stores/session'

const router = useRouter()
const browsing = useBrowsing()
const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.postId))
const { data, loading, error, notFound, load } = useRequest<Awaited<ReturnType<typeof getPostDetail>>>()
const { busy, run } = useAction()
const post = computed(() => data.value?.post)
usePageTitle(() => post.value?.title)
const owner = computed(() => !!session.identity && session.identity.id === post.value?.authorId)
const publicPost = computed(() => post.value?.status === 'PUBLISHED' || post.value?.status === 'CLOSED')
const canEdit = computed(() => owner.value && (publicPost.value || post.value?.status === 'REJECTED'))
const reload = () => load(() => getPostDetail(id.value))

const authorId = computed(() => post.value?.authorId)
const { data: authorProfile, loading: loadingAuthor, load: loadAuthor } = useRequest<Awaited<ReturnType<typeof getUserHomepage>>>()
const { busy: followBusy, run: runFollow } = useAction()
const replies = ref<InstanceType<typeof PostReplies>>()
onTabChange(change => {
  if (change.kind !== 'reaction' || change.postId !== id.value || !data.value?.post) return
  const { active, count } = change
  data.value = change.type === 'LIKE'
    ? { ...data.value, likedByCurrentUser: active, post: { ...data.value.post, likeCount: count } }
    : { ...data.value, markedByCurrentUser: active, post: { ...data.value.post, markCount: count } }
})

refreshOnChange(change => (change.kind === 'post' || (change.kind === 'comments' && change.action !== 'like'))
  && change.postId === id.value, reload, () => busy.value || !!replies.value?.editing)

refreshOnChange(change => change.kind === 'follow' && change.userId === authorId.value, () => {
  const current = authorId.value
  if (current) void loadAuthor(() => getUserHomepage(current))
}, () => followBusy.value)

const authorRoute = computed(() => (authorId.value ? { name: 'user-profile', params: { userId: authorId.value } } : undefined))

async function toggleFollow() {
  if (!session.identity) {
    if (router.hasRoute('login')) await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const target = authorId.value
  if (!target || owner.value) return
  const following = Boolean(authorProfile.value?.followedByCurrentUser)
  const ok = await runFollow(async () => {
    if (following) await unfollowUser(target)
    else await followUser(target)
    announceChange({ kind: 'follow', userId: target, following: !following })
  })
  if (ok && target === authorId.value) await loadAuthor(() => getUserHomepage(target))
}

async function handlePostCommand(command: string) {
  if (command === 'edit') await router.push({ name: 'post-edit', params: { postId: id.value } })
  else if (command === 'toggle-open') await changeOpenStatus()
  else if (command === 'delete') await remove()
}

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  switch (post.value?.status) {
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: '帖子审核中，暂未公开。' }
    case 'REJECTED':
      return { tone: 'danger', text: '帖子未通过审核，可修改后重新提交。' }
    case 'HIDDEN':
      return { tone: 'warning', text: '帖子已隐藏，其他人无法查看。' }
    default:
      return undefined
  }
})

watch([id, () => session.sessionVersion], () => {
  data.value = undefined
  void reload()
}, { immediate: true })

watch([authorId, () => session.sessionVersion], ([current]) => {
  if (!current) {
    authorProfile.value = undefined
    return
  }
  void loadAuthor(() => getUserHomepage(current))
}, { immediate: true })

const gallery = ref<HTMLElement>()
const images = computed(() => data.value?.images?.flatMap(image => image.fileUrl || []) ?? [])
const chatContext = computed<Schema<'MessageContext'>>(() => ({ type: 'POST', id: id.value }))

async function locateComment(replyId?: number) {
  const target = document.getElementById(replyId ? `reply-${replyId}` : 'post-replies')
  // 单图的实际高度在图片载入后才确定。
  const image = gallery.value?.querySelector('img')
  if (images.value.length === 1 && image && !image.complete) await image.decode().catch(() => {})
  target?.scrollIntoView({ block: replyId ? 'center' : 'start' })
}

async function toggle(type: Schema<'CreatePostInteractionRequest'>['type']) {
  if (!session.identity) {
    if (router.hasRoute('login')) await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const active = type === 'LIKE' ? data.value?.likedByCurrentUser : data.value?.markedByCurrentUser
  const postId = id.value
  const previous = type === 'LIKE' ? post.value?.likeCount : post.value?.markCount
  await run(async () => {
    if (active) await cancelInteraction(postId, { type })
    else await createInteraction(postId, { type })
    const count = Math.max(0, (previous ?? 0) + (active ? -1 : 1))
    announceChange({ kind: 'reaction', postId, type, active: !active, count })
    if (id.value !== postId) return
    await reload()
    if (id.value !== postId || error.value) return
    const total = type === 'LIKE' ? post.value?.likeCount : post.value?.markCount
    if (total != null && total !== count) announceChange({ kind: 'reaction', postId, type, active: !active, count: total })
  })
}

async function changeOpenStatus() {
  const postId = id.value
  await run(async () => {
    if (post.value?.status === 'CLOSED') await reopenPost(postId)
    else await closePost(postId)
    announceChange({ kind: 'post', postId, action: 'status' })
    await reload()
  })
}

async function remove() {
  const postId = id.value
  const confirmed = await ElMessageBox.confirm('删除后，其他同学将看不到这篇帖子。', '删除帖子', {
    type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (confirmed && await run(() => deletePost(postId), '帖子已删除')) {
    announceChange({ kind: 'post', postId, action: 'deleted' })
    await router.replace({ name: 'home', query: { view: 'posts' } })
  }
}
</script>

<template>
  <UnavailableContent v-if="notFound" heading="这篇帖子已不可见" />
  <section v-else class="browse-page">
    <h1 class="sr-only">{{ post?.title || '帖子详情' }}</h1>

    <div class="focus-shell">
      <nav v-if="!browsing.wide" class="detail-crumb" aria-label="帖子导航">
        <BackLink :fallback="{ name: 'home', query: { view: 'posts' } }" label="帖子" />
      </nav>

      <div class="focus-main">
        <LoadState skeleton="article" :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
          <div v-if="post" class="detail-stack">
            <StatusBanner v-if="statusNotice" :tone="statusNotice.tone">
              <div>
                {{ statusNotice.text }}
                <ReviewReason v-if="owner && post.status === 'REJECTED'" type="POST" :id="id" />
              </div>
              <router-link v-if="owner && post.status === 'REJECTED'" class="action-link" :to="{ name: 'post-edit', params: { postId: id } }">修改帖子</router-link>
              <router-link v-else-if="owner" class="action-link" :to="{ name: 'my-posts' }">查看我的帖子</router-link>
            </StatusBanner>

            <article class="post-article">
              <header class="post-article__head">
                <div class="post-byline">
                  <BrowseLink
                    v-if="authorRoute"
                    class="post-byline__avatar"
                    :to="authorRoute"
                    :aria-label="`查看 ${post.authorName || '同学'} 的主页`"
                  >
                    <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="md" />
                  </BrowseLink>
                  <UserAvatar v-else :src="post.authorAvatarUrl" :name="post.authorName" size="md" />

                  <div class="post-byline__identity">
                    <p class="post-byline__line">
                      <BrowseLink v-if="authorRoute" class="post-byline__name" :to="authorRoute" :data-tip="post.authorName">{{ post.authorName || '同学' }}</BrowseLink>
                      <strong v-else :data-tip="post.authorName">{{ post.authorName || '同学' }}</strong>
                      <BadgeCheck
                        v-if="authorProfile?.verified"
                        :size="16"
                        class="post-byline__verified"
                        role="img"
                        aria-label="已实名"
                      />
                    </p>
                    <time v-if="post.createdAt" :datetime="post.createdAt" :data-tip="formatDateTime(post.createdAt)" class="tabular">
                      {{ formatRelativeTime(post.createdAt) }}
                    </time>
                  </div>

                  <div v-if="authorId && !owner" class="post-byline__actions">
                    <el-button
                      :type="authorProfile?.followedByCurrentUser ? 'default' : 'primary'"
                      :loading="followBusy"
                      :disabled="loadingAuthor"
                      @click="toggleFollow"
                    >
                      {{ authorProfile?.mutualFollow ? '互相关注' : authorProfile?.followedByCurrentUser ? '已关注' : '关注' }}
                    </el-button>
                    <ChatStartButton :peer-id="post.authorId" :context="chatContext" size="default" />
                  </div>
                </div>
                <h2 class="post-article__title">{{ post.title }}</h2>
              </header>

              <div class="post-article__body">
                <div class="preserve-lines post-article__text">{{ post.content }}</div>
                <div v-if="images.length" ref="gallery" class="post-gallery" :class="{ 'post-gallery--single': images.length === 1 }">
                  <PostGallery :key="post.id" :images="images" :title="post.title"
                    :lazy="!route.query.reply && route.hash !== '#post-replies'" />
                </div>
              </div>

              <footer class="post-article__foot">
                <div v-if="post.tags?.length" class="browse-tags" aria-label="帖子话题">
                  <router-link v-for="tag in post.tags" :key="tag" class="topic-link" :to="{ name: 'home', query: { view: 'posts', tag } }">#{{ tag }}</router-link>
                </div>
                <div class="post-article__actions">
                  <template v-if="publicPost">
                    <button
                      type="button"
                      class="post-foot-action"
                      :class="{ 'is-active': data?.likedByCurrentUser }"
                      :aria-pressed="Boolean(data?.likedByCurrentUser)"
                      :aria-label="`点赞，当前 ${post.likeCount ?? 0}`"
                      :data-tip="data?.likedByCurrentUser ? '取消点赞' : '点赞'"
                      :disabled="busy"
                      @click="toggle('LIKE')"
                    >
                      <ThumbsUp :size="16" :fill="data?.likedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                      <span class="tabular">{{ post.likeCount ?? 0 }}</span>
                    </button>
                    <button
                      type="button"
                      class="post-foot-action"
                      :class="{ 'is-active': data?.markedByCurrentUser }"
                      :aria-pressed="Boolean(data?.markedByCurrentUser)"
                      :aria-label="`收藏，当前 ${post.markCount ?? 0}`"
                      :data-tip="data?.markedByCurrentUser ? '取消收藏' : '收藏'"
                      :disabled="busy"
                      @click="toggle('MARK')"
                    >
                      <Star :size="16" :fill="data?.markedByCurrentUser ? 'currentColor' : 'none'" aria-hidden="true" />
                      <span class="tabular">{{ post.markCount ?? 0 }}</span>
                    </button>
                    <button
                      type="button" class="post-foot-action" :aria-label="`评论，当前 ${post.replyCount ?? 0}`"
                      data-tip="查看评论" @click="locateComment()"
                    >
                      <MessageSquare :size="16" aria-hidden="true" />
                      <span class="tabular">{{ post.replyCount ?? 0 }}</span>
                    </button>
                    <router-link v-if="data?.markedByCurrentUser" class="action-link" :to="{ name: 'marked-posts' }">我的收藏</router-link>
                  </template>

                  <ReportButton v-if="!owner && publicPost" target-type="POST" :target-id="post.id" :summary="post.title" />

                  <el-dropdown v-if="owner" trigger="click" placement="bottom-end" @command="handlePostCommand">
                    <el-button link class="post-more-btn" :disabled="busy" aria-label="帖子操作" data-tip="帖子操作">
                      <MoreHorizontal :size="16" aria-hidden="true" />
                    </el-button>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item v-if="canEdit" command="edit">编辑帖子</el-dropdown-item>
                        <el-dropdown-item v-if="post.status === 'PUBLISHED'" command="toggle-open">关闭评论</el-dropdown-item>
                        <el-dropdown-item command="delete" divided>
                          <span class="is-danger">删除帖子</span>
                        </el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                </div>
              </footer>
            </article>

            <PostReplies ref="replies"
              v-if="post.id && (publicPost || post.replyCount)"
              :key="post.id" :post="post" :pinned-reply="data?.pinnedReply"
              @changed="reload" @locate="locateComment"
            >
              <template v-if="owner" #closed>
                <el-button link type="primary" :loading="busy" @click="changeOpenStatus">恢复评论</el-button>
              </template>
            </PostReplies>
          </div>
        </LoadState>
      </div>

      <aside class="focus-rail" aria-label="社区热议">
        <RecommendationsPanel :exclude="[id]" />
      </aside>
    </div>

  </section>
</template>

<style scoped>
/* 正文、配图、话题、操作条与评论区共用同一内边距，阅读列只保留一个左边界 */
.detail-stack {
  --reading-pad: 28px;
}

@media (min-width: 901px) {
  .focus-shell {
    grid-template-columns: minmax(0, 760px) minmax(0, 260px);
    justify-content: center;
  }
}

@media (min-width: 901px) and (max-width: 1180px) {
  .focus-shell {
    grid-template-columns: minmax(0, 760px);
  }
}

.detail-stack {
  display: grid;
  gap: 16px;
}

.post-article__head {
  display: grid;
  gap: 16px;
  padding: 0 var(--reading-pad);
}

.post-article__title {
  margin: 0;
  font-size: clamp(1.3rem, 2.2vw, 1.6rem);
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.015em;
  overflow-wrap: anywhere;
}

.post-byline {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px 12px;
}

.post-byline .user-avatar {
  width: 48px;
  height: 48px;
  font-size: 1.1875rem;
}

.post-byline__avatar {
  display: inline-flex;
  border-radius: var(--radius-avatar);
  transition: opacity var(--transition-fast);
}

.post-byline__avatar:hover {
  opacity: 0.85;
}

.post-byline__identity {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.post-byline__line {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  min-width: 0;
}

.post-byline__name,
.post-byline__line strong {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: var(--font-size-lg);
  font-weight: 650;
  line-height: 24px;
  color: var(--color-text);
}

a.post-byline__name:hover {
  color: var(--color-brand);
}

.post-byline__verified {
  color: var(--color-brand);
  flex-shrink: 0;
}

.post-byline time {
  justify-self: start;
  font-size: 0.8125rem;
  line-height: 19px;
  color: var(--color-text-muted);
}

.post-byline__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.post-article__body {
  display: grid;
  gap: 16px;
  padding: 16px var(--reading-pad) 18px;
}

.post-article__text {
  font-size: var(--font-size-base);
  line-height: 1.8;
  color: var(--color-text);
}

.post-gallery {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 8px;
}

.post-gallery--single {
  grid-template-columns: minmax(0, 1fr);
  justify-items: start;
}

.post-gallery :deep(.gallery-image) {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}

.post-gallery--single :deep(.gallery-image) {
  width: auto;
  max-width: 100%;
  aspect-ratio: auto;
  max-height: 460px;
}

.post-article__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 12px var(--reading-pad) 14px;
}

.post-article__actions {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-inline-start: auto;
}

/* 图标已经表达含义，只跟数字；固定最小宽度，数字变化时三个位置不跳动 */
.post-foot-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-width: 46px;
  padding: 5px 8px;
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.post-article__actions :deep(.el-button) {
  margin-inline-start: 8px;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

.post-article__actions :deep(.el-button:hover) {
  color: var(--color-brand);
}

.post-more-btn {
  color: var(--color-text-muted);
}

.is-danger {
  color: var(--color-danger-text);
}


.post-foot-action:hover:not(:disabled) {
  color: var(--color-brand);
  background: var(--color-surface-hover);
}

.post-foot-action.is-active {
  color: var(--color-brand);
  font-weight: 600;
}

@media (max-width: 900px) {
  .detail-stack {
    --reading-pad: 16px;
  }

  .focus-main { margin-top: 0; }
  .detail-crumb { padding-inline-start: 6px; margin-bottom: 24px; }
}

@media (max-width: 480px) {
  .post-byline { column-gap: 8px; }
  .post-byline__actions :deep(.el-button) {
    margin: 0;
    padding-inline: 8px;
  }
}

@media (max-width: 374px) {
  .post-byline {
    grid-template-columns: auto minmax(0, 1fr);
  }

  .post-byline__actions {
    grid-column: 2;
  }
}
</style>
