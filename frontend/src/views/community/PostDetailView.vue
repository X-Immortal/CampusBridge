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
import { postCategories, postStatuses } from '@/constants/community'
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
  <section class="page-article stack">
    <nav class="detail-crumb" aria-label="帖子导航">
      <router-link class="crumb-back" :to="{ name: 'posts' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回校园社区
      </router-link>
    </nav>

    <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
      <div v-if="post" class="stack">
        <article class="paper-list post-article">
          <header class="post-article__head">
            <div class="post-article__kicker">
              <span v-if="post.category" class="post-article__category">{{ postCategories[post.category] }}</span>
              <DisplayLabel v-if="post.status && post.status !== 'PUBLISHED'" :value="post.status" :labels="postStatuses" />
            </div>

            <h1 class="post-article__title">{{ post.title }}</h1>

            <div class="post-article__byline">
              <div class="post-article__author">
                <UserAvatar :name="post.authorName" size="sm" />
                <div class="post-article__author-meta">
                  <router-link
                    v-if="post.authorId && router.hasRoute('user-profile')"
                    class="link-title"
                    :to="{ name: 'user-profile', params: { userId: post.authorId } }"
                  >
                    {{ post.authorName || '同学' }}
                  </router-link>
                  <strong v-else>{{ post.authorName || '同学' }}</strong>
                  <time v-if="post.createdAt" :datetime="post.createdAt" class="post-article__time tabular">
                    {{ formatDateTime(post.createdAt) }}
                  </time>
                </div>
              </div>

              <div class="post-article__manage">
                <template v-if="owner">
                  <el-button v-if="canEdit" link size="small" @click="editing = true">编辑</el-button>
                  <el-button v-if="publicPost" link size="small" :loading="busy" @click="changeOpenStatus">
                    {{ post.status === 'CLOSED' ? '重新开放' : '关闭讨论' }}
                  </el-button>
                  <el-button link type="danger" size="small" :loading="busy" @click="remove">删除</el-button>
                </template>
                <template v-else-if="publicPost">
                  <ChatStartButton :peer-id="post.authorId" :context="chatContext" size="small" link />
                  <ReportButton target-type="POST" :target-id="post.id" />
                </template>
              </div>
            </div>
          </header>

          <div class="post-article__body">
            <div class="preserve-lines prose-text">{{ post.content }}</div>

            <div v-if="data?.images?.length" class="post-gallery">
              <BusinessImage
                v-for="image in data.images"
                :key="image.id"
                :src="image.fileUrl"
                :alt="image.fileName || '帖子图片'"
                class="post-gallery__img"
              />
            </div>
          </div>

          <footer v-if="publicPost" class="post-article__foot">
            <el-button size="small" :type="data?.likedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('LIKE')">
              <ThumbsUp :size="14" style="margin-right: 5px" aria-hidden="true" />
              {{ data?.likedByCurrentUser ? '已赞' : '点赞' }}
              <span class="tabular" style="margin-left: 5px">{{ post.likeCount ?? 0 }}</span>
            </el-button>
            <el-button size="small" :type="data?.markedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('MARK')">
              <Bookmark :size="14" style="margin-right: 5px" aria-hidden="true" />
              {{ data?.markedByCurrentUser ? '已收藏' : '收藏' }}
              <span class="tabular" style="margin-left: 5px">{{ post.markCount ?? 0 }}</span>
            </el-button>
          </footer>
        </article>

        <section v-if="data?.acceptedReply" class="paper-list accepted-box">
          <div class="accepted-box__head">
            <span class="cb-badge cb-badge--success">
              <Award :size="12" aria-hidden="true" />
              已采纳最佳解答
            </span>
            <strong>{{ data.acceptedReply.authorName || '同学' }}</strong>
          </div>
          <div class="preserve-lines prose-text">{{ data.acceptedReply.content }}</div>
        </section>

        <PostReplies v-if="post.id" :key="post.id" :post="post" :accepted-reply-id="data?.acceptedReplyId" @changed="reload" />
      </div>
      <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" @saved="reload" />
    </LoadState>
  </section>
</template>

<style scoped>
.post-article__head {
  display: grid;
  gap: 12px;
  padding: 24px 28px 18px;
  border-bottom: 1px solid var(--color-border-soft);
}

.post-article__kicker {
  display: flex;
  align-items: center;
  gap: 8px;
}

.post-article__category {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.post-article__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--color-text);
}

.post-article__byline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.post-article__author {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.post-article__author-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
}

.post-article__time {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.post-article__manage {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.post-article__body {
  display: grid;
  gap: 18px;
  padding: 22px 28px;
}

.post-gallery {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(156px, 1fr));
  gap: 10px;
}

.post-gallery__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border);
  overflow: hidden;
  background: var(--color-surface-subtle);
}

.post-article__foot {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 28px;
  background: var(--color-surface-subtle);
  border-top: 1px solid var(--color-border-soft);
}

.accepted-box {
  display: grid;
  gap: 10px;
  padding: 18px 24px;
}

.accepted-box__head {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: var(--font-size-sm);
}

@media (max-width: 640px) {
  .post-article__head,
  .post-article__body,
  .post-article__foot {
    padding-inline: 18px;
  }
}
</style>
