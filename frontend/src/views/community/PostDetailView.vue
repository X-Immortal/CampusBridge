<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Bookmark, MessageSquare, Pin, PinOff, ThumbsUp, UserRound } from '@lucide/vue'
import { cancelInteraction, closePost, createInteraction, deletePost, getPostDetail, reopenPost, unpinReply } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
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
  <section class="browse-page">
    <h1 class="sr-only">{{ post?.title || '帖子详情' }}</h1>

    <div class="focus-shell">
      <nav class="detail-crumb" aria-label="帖子导航">
        <BackLink :fallback="{ name: 'posts' }" label="校园社区" />
      </nav>

      <!-- 左栏：这篇帖子的作者与可做的操作，位置对应社区列表的范围栏 -->
      <aside class="post-side" aria-label="作者与操作">
        <template v-if="post">
          <div class="post-side__author">
            <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="md" />
            <div class="post-side__identity">
              <router-link v-if="post.authorId" class="link-title" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                {{ post.authorName || '同学' }}
              </router-link>
              <strong v-else>{{ post.authorName || '同学' }}</strong>
              <span class="muted tabular">{{ post.replyCount ?? 0 }} 条回复 · {{ post.likeCount ?? 0 }} 赞</span>
            </div>
          </div>

          <div class="post-side__actions">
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

          <span v-if="!owner" class="post-side__report">
            <ReportButton target-type="POST" :target-id="post.id" label="举报这篇帖子" />
          </span>
        </template>
      </aside>

      <div class="focus-main">
        <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
          <div v-if="post" class="detail-stack">
            <div v-if="statusNotice" class="status-banner" :class="`status-banner--${statusNotice.tone}`">
              <span>{{ statusNotice.text }}</span>
            </div>

            <article class="post-article">
              <header class="post-article__head">
                <h2 class="post-article__title">{{ post.title }}</h2>
                <p class="post-article__meta">
                  <router-link v-if="post.authorId" class="post-article__author" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                    <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="xs" />
                    <span>{{ post.authorName || '同学' }}</span>
                  </router-link>
                  <span v-else class="post-article__author">
                    <UserAvatar :src="post.authorAvatarUrl" :name="post.authorName" size="xs" />
                    <span>{{ post.authorName || '同学' }}</span>
                  </span>
                  <time v-if="post.createdAt" :datetime="post.createdAt" :title="formatDateTime(post.createdAt)" class="tabular">
                    {{ formatRelativeTime(post.createdAt) }}
                  </time>
                  <span v-if="post.status" class="post-article__status">
                    <DisplayLabel :value="post.status" :labels="postStatuses" />
                  </span>
                </p>
              </header>

              <div class="post-article__body">
                <div class="preserve-lines post-article__text">{{ post.content }}</div>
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
              </div>

              <footer v-if="post.tags?.length || publicPost" class="post-article__foot">
                <div v-if="post.tags?.length" class="browse-tags" aria-label="帖子话题">
                  <router-link v-for="tag in post.tags" :key="tag" class="topic-link" :to="{ name: 'posts', query: { tag } }">#{{ tag }}#</router-link>
                </div>
                <div v-if="publicPost" class="post-article__actions">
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
              </footer>
            </article>

            <div class="detail-follow">
              <section v-if="data?.pinnedReply" class="paper-surface pinned-box">
                <header class="pinned-box__head">
                  <h3><Pin :size="15" aria-hidden="true" /> 作者置顶回复</h3>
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
        </LoadState>
      </div>

      <aside class="focus-rail" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>

    <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" :existing-images="data?.images" @saved="reload" />
  </section>
</template>

<style scoped>
/* 正文、配图、话题、操作条与回复区共用同一内边距，阅读列只保留一个左边界 */
.detail-stack {
  --reading-pad: 28px;
}

/*
 * 面包屑与内容同列：桌面端落在内容列第一行，阅读区占第二行；
 * 移动端回到常规流，返回键自然排在作者栏与正文之前。
 */
@media (min-width: 901px) {
  .focus-shell {
    grid-template-rows: auto 1fr;
  }

  .detail-crumb {
    grid-column: 2;
    grid-row: 1;
    margin-bottom: 10px;
  }

  .post-side {
    grid-column: 1;
    grid-row: 1 / span 2;
  }

  .focus-main {
    grid-column: 2;
    grid-row: 2;
  }

  .focus-rail {
    grid-column: 3;
    grid-row: 1 / span 2;
  }
}

.detail-stack {
  display: grid;
  gap: 16px;
}

/* 与社区列表的范围栏同形：无底色、无边框，只是本页的作者与操作 */
.post-side {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  align-self: start;
  display: grid;
  gap: 14px;
  min-width: 0;
  padding-top: 4px;
}

.post-side__author {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.post-side__identity {
  display: grid;
  gap: 2px;
  min-width: 0;
  font-size: var(--font-size-sm);
}

.post-side__identity .link-title,
.post-side__identity strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-side__identity .muted {
  font-size: var(--font-size-xs);
}

.post-side__actions {
  display: grid;
  gap: 6px;
}

.post-side__actions .quiet-control {
  justify-content: flex-start;
}

.post-side__report {
  justify-self: start;
  font-size: var(--font-size-xs);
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

.post-article__head {
  display: grid;
  gap: 10px;
  padding: 20px var(--reading-pad) 0;
}

.post-article__title {
  margin: 0;
  font-size: clamp(1.3rem, 2.2vw, 1.6rem);
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.015em;
  overflow-wrap: anywhere;
}

/* 与帖子行的元信息行同一形态：小头像 + 作者 + 时间 + 状态 */
.post-article__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-article__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

a.post-article__author:hover {
  color: var(--color-brand);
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

.post-gallery__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}

.post-gallery__img--single {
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
  gap: 4px;
  margin-inline-start: auto;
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

.detail-follow {
  display: grid;
  gap: 16px;
}

.pinned-box {
  display: grid;
  gap: 10px;
  padding: 14px 28px 16px;
  border-color: var(--color-brand-border);
}

.pinned-box__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 12px;
}

.pinned-box h3 {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-brand);
}

.pinned-box .prose-text {
  max-width: none;
  font-size: var(--font-size-sm);
}

@media (max-width: 900px) {
  .post-side {
    position: static;
    margin-top: 12px;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px 14px;
  }

  .post-side__actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .post-side__report {
    display: none;
  }

  .detail-stack {
    --reading-pad: 16px;
  }

  .post-article__head {
    padding-top: 14px;
  }

  .pinned-box {
    padding-inline: 16px;
  }
}
</style>
