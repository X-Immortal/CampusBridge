<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeft, Award, Bookmark, ThumbsUp } from '@lucide/vue'
import { cancelInteraction, closePost, createInteraction, deletePost, getPostDetail, reopenPost } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import PostEditorDialog from '@/components/community/PostEditorDialog.vue'
import PostReplies from '@/components/community/PostReplies.vue'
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

watch([id, () => session.sessionVersion], () => {
  data.value = undefined
  editing.value = false
  void reload()
}, { immediate: true })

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
      <router-link class="crumb-back" :to="{ name: 'posts' }">
        <ArrowLeft :size="15" aria-hidden="true" /> 返回校园社区
      </router-link>
    </nav>

    <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
      <div v-if="post" class="detail-columns">
        <article class="paper-surface post-article detail-reading">
          <header class="post-article__head">
            <h1>{{ post.title }}</h1>
            <div class="post-article__byline">
              <UserAvatar :name="post.authorName" size="sm" />
              <router-link v-if="post.authorId" class="link-title" :to="{ name: 'user-profile', params: { userId: post.authorId } }">
                {{ post.authorName || '同学' }}
              </router-link>
              <strong v-else>{{ post.authorName || '同学' }}</strong>
              <time v-if="post.createdAt" :datetime="post.createdAt" class="muted tabular">{{ formatDateTime(post.createdAt) }}</time>
            </div>
          </header>
          <div class="post-article__body">
            <div class="preserve-lines prose-text">{{ post.content }}</div>
            <div v-if="data?.images?.length" class="post-gallery">
              <BusinessImage v-for="image in data.images" :key="image.id" :src="image.fileUrl"
                :alt="image.fileName || '帖子图片'" class="post-gallery__img"
              />
            </div>
            <div v-if="post.tags.length" class="browse-tags" aria-label="帖子话题">
              <router-link v-for="tag in post.tags" :key="tag" class="topic-pill" :to="{ name: 'posts', query: { tag } }">#{{ tag }}</router-link>
            </div>
          </div>
          <footer v-if="publicPost" class="post-article__foot">
            <button type="button" class="quiet-control" :aria-pressed="Boolean(data?.likedByCurrentUser)" :disabled="busy" @click="toggle('LIKE')">
              <ThumbsUp :size="15" aria-hidden="true" /> {{ data?.likedByCurrentUser ? '已赞' : '点赞' }}
              <span class="tabular">{{ post.likeCount ?? 0 }}</span>
            </button>
            <button type="button" class="quiet-control" :aria-pressed="Boolean(data?.markedByCurrentUser)" :disabled="busy" @click="toggle('MARK')">
              <Bookmark :size="15" aria-hidden="true" /> {{ data?.markedByCurrentUser ? '已收藏' : '收藏' }}
              <span class="tabular">{{ post.markCount ?? 0 }}</span>
            </button>
          </footer>
        </article>

        <aside class="browse-rail detail-operations" aria-label="帖子状态和操作">
          <section class="paper-surface post-operations">
            <h2>讨论状态</h2>
            <div class="post-operations__status">
              <DisplayLabel v-if="post.status" :value="post.status" :labels="postStatuses" />
              <a v-if="post.id" class="action-link" href="#post-replies">{{ post.replyCount ?? 0 }} 条回复</a>
            </div>
            <div v-if="owner || publicPost" class="post-operations__actions">
              <template v-if="owner">
                <button v-if="canEdit" type="button" class="quiet-control" @click="editing = true">编辑</button>
                <button v-if="publicPost" type="button" class="quiet-control" :disabled="busy" @click="changeOpenStatus">
                  {{ post.status === 'CLOSED' ? '重新开放' : '关闭讨论' }}
                </button>
                <el-button link type="danger" size="small" :disabled="busy" @click="remove">删除</el-button>
              </template>
              <template v-else>
                <ChatStartButton :peer-id="post.authorId" :context="chatContext" size="small" link />
                <ReportButton target-type="POST" :target-id="post.id" />
              </template>
            </div>
          </section>
        </aside>

        <div class="detail-follow stack">
          <section v-if="data?.acceptedReply" class="paper-surface accepted-box">
            <h2><Award :size="16" aria-hidden="true" /> 已采纳的回复</h2>
            <strong>{{ data.acceptedReply.authorName || '同学' }}</strong>
            <div class="preserve-lines prose-text">{{ data.acceptedReply.content }}</div>
          </section>
          <PostReplies v-if="post.id" :key="post.id" :post="post" :accepted-reply-id="data?.acceptedReplyId" @changed="reload" />
        </div>
      </div>
      <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" @saved="reload" />
    </LoadState>
  </section>
</template>

<style scoped>
.post-article__head, .post-article__body, .post-article__foot { padding-inline: clamp(16px, 3vw, 34px); }
.post-article__head { display: grid; gap: 12px; padding-top: 24px; }
.post-article h1 { margin: 0; font-size: clamp(1.35rem, 2.8vw, 2rem); line-height: 1.25; overflow-wrap: anywhere; }
.post-article__byline, .post-article__foot, .post-operations__status, .post-operations__actions {
  display: flex; align-items: center; flex-wrap: wrap; gap: 8px 12px;
}
.post-article__byline time { font-size: var(--font-size-sm); }
.post-article__body { display: grid; gap: 16px; padding-block: 20px; }
.post-gallery { display: grid; grid-template-columns: repeat(auto-fill, minmax(120px, 1fr)); gap: 10px; }
.post-gallery__img { width: 100%; aspect-ratio: 4 / 3; border-radius: var(--radius-card); }
.post-article__foot { padding-block: 12px; border-top: 1px solid var(--color-border-soft); }
.post-article__foot button[aria-pressed='true'] { background: var(--color-brand-soft); border-color: var(--color-brand-border); color: var(--color-brand); }
.accepted-box, .post-operations { display: grid; gap: 10px; padding: 16px 18px; }
.accepted-box h2, .post-operations h2 { margin: 0; display: flex; align-items: center; gap: 7px; font-size: var(--font-size-base); }
.accepted-box h2 { color: var(--color-success-text); }
.post-operations__status { justify-content: space-between; font-size: var(--font-size-sm); }
.post-operations__actions { padding-top: 8px; border-top: 1px solid var(--color-border-soft); }
.post-operations__actions :deep(.el-button + .el-button) { margin-left: 0; }
</style>
