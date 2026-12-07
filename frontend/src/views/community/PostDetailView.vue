<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeft, Bookmark, ThumbsUp } from '@lucide/vue'
import { cancelInteraction, closePost, createInteraction, deletePost, getPostDetail, reopenPost } from '@/api/community'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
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
  const confirmed = await ElMessageBox.confirm('删除后帖子将从社区广场移除。', '删除帖子', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  }).then(() => true, () => false)
  if (confirmed && await run(() => deletePost(id.value), '帖子已删除')) await router.replace({ name: 'posts' })
}
</script>

<template>
  <section class="stack">
    <nav class="detail-crumb" aria-label="帖子导航">
      <router-link class="crumb-back" :to="{ name: 'posts' }">
        <ArrowLeft :size="14" aria-hidden="true" />
        返回校园社区
      </router-link>
    </nav>

    <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
      <div v-if="post" class="detail-split">
        <div class="detail-main stack">
          <el-card>
            <div class="stack">
              <header class="post-article__head">
                <div class="actions">
                  <DisplayLabel :value="post.category" :labels="postCategories" />
                  <DisplayLabel :value="post.status" :labels="postStatuses" />
                  <span v-if="post.id" class="mono muted">#{{ post.id }}</span>
                </div>
                <h1 class="section-title">{{ post.title }}</h1>
                <div class="actions muted">
                  <router-link
                    v-if="post.authorId && router.hasRoute('user-profile')"
                    class="author-link"
                    :to="{ name: 'user-profile', params: { userId: post.authorId } }"
                  >
                    {{ post.authorName || '同学' }}
                  </router-link>
                  <span v-else>{{ post.authorName || '同学' }}</span>
                  <time v-if="post.createdAt" :datetime="post.createdAt" class="mono">{{ formatDateTime(post.createdAt) }}</time>
                </div>
              </header>

              <div class="preserve-lines post-article__body">{{ post.content }}</div>

              <div v-if="data?.images?.length" class="actions">
                <BusinessImage v-for="image in data.images" :key="image.id" :src="image.fileUrl" :alt="image.fileName || '帖子图片'" class="business-thumbnail" />
              </div>
            </div>
          </el-card>

          <el-card v-if="data?.acceptedReply" header="已采纳回复">
            <div class="stack">
              <div class="actions">
                <el-tag type="success">最佳解答</el-tag>
                <strong>{{ data.acceptedReply.authorName }}</strong>
              </div>
              <div class="preserve-lines">{{ data.acceptedReply.content }}</div>
            </div>
          </el-card>

          <PostReplies v-if="post.id" :key="post.id" :post="post" :accepted-reply-id="data?.acceptedReplyId" @changed="reload" />
        </div>

        <aside class="detail-rail" aria-label="帖子互动与管理">
          <el-card header="互动与操作">
            <div class="rail-body">
              <div v-if="publicPost" class="rail-interact">
                <el-button :type="data?.likedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('LIKE')">
                  <ThumbsUp :size="14" style="margin-right: 5px" aria-hidden="true" />
                  {{ data?.likedByCurrentUser ? '已赞' : '点赞' }}
                  <span class="mono" style="margin-left: 5px">{{ post.likeCount ?? 0 }}</span>
                </el-button>
                <el-button :type="data?.markedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('MARK')">
                  <Bookmark :size="14" style="margin-right: 5px" aria-hidden="true" />
                  {{ data?.markedByCurrentUser ? '已收藏' : '收藏' }}
                  <span class="mono" style="margin-left: 5px">{{ post.markCount ?? 0 }}</span>
                </el-button>
              </div>

              <div v-if="publicPost && !owner" class="actions">
                <ChatStartButton :peer-id="post.authorId" :context="chatContext" />
                <ReportButton target-type="POST" :target-id="post.id" />
              </div>

              <template v-if="owner">
                <div class="rail-divider" />
                <div class="actions">
                  <el-button v-if="canEdit" @click="editing = true">编辑</el-button>
                  <el-button v-if="publicPost" :loading="busy" @click="changeOpenStatus">
                    {{ post.status === 'CLOSED' ? '重新开放' : '关闭帖子' }}
                  </el-button>
                  <el-button link type="danger" :loading="busy" @click="remove">删除</el-button>
                </div>
              </template>
            </div>
          </el-card>
        </aside>
      </div>
      <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" @saved="reload" />
    </LoadState>
  </section>
</template>

<style scoped>
.detail-crumb {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: var(--font-size-sm);
}

.crumb-back {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: var(--color-text);
}

.crumb-back:hover {
  color: var(--color-brand);
}

.detail-split {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 290px;
  gap: 20px;
  align-items: start;
}

.detail-main {
  min-width: 0;
}

.post-article__head {
  display: grid;
  gap: 8px;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--color-border);
}

.post-article__body {
  line-height: 1.75;
  color: var(--color-text);
}

.author-link {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.author-link:hover {
  color: var(--color-brand);
}

.detail-rail {
  position: sticky;
  top: 78px;
}

.rail-body {
  display: grid;
  gap: 14px;
}

.rail-interact {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.rail-divider {
  border-top: 1px dashed var(--color-border);
}

@media (max-width: 900px) {
  .detail-split {
    grid-template-columns: 1fr;
  }

  .detail-rail {
    position: static;
  }
}
</style>
