<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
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
    <router-link :to="{ name: 'posts' }">返回社区广场</router-link>
    <LoadState :loading="loading && !post" :error="error" :empty="!post" @retry="reload">
      <template v-if="post">
        <el-card shadow="never">
          <div class="stack">
            <h1 class="section-title">{{ post.title }}</h1>
            <div class="actions">
              <DisplayLabel :value="post.category" :labels="postCategories" />
              <DisplayLabel :value="post.status" :labels="postStatuses" />
              <router-link v-if="post.authorId && router.hasRoute('user-profile')" :to="{ name: 'user-profile', params: { userId: post.authorId } }">{{ post.authorName || '同学' }}</router-link>
              <span v-else class="muted">{{ post.authorName }}</span>
              <time v-if="post.createdAt" :datetime="post.createdAt" class="muted">{{ formatDateTime(post.createdAt) }}</time>
            </div>
            <div class="preserve-lines">{{ post.content }}</div>
            <div v-if="data?.images?.length" class="actions">
              <BusinessImage v-for="image in data.images" :key="image.id" :src="image.fileUrl" :alt="image.fileName || '帖子图片'" class="business-thumbnail" />
            </div>
            <div class="actions">
              <template v-if="publicPost">
                <el-button :type="data?.likedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('LIKE')">
                  {{ data?.likedByCurrentUser ? '取消点赞' : '点赞' }} {{ post.likeCount ?? 0 }}
                </el-button>
                <el-button :type="data?.markedByCurrentUser ? 'primary' : undefined" :loading="busy" @click="toggle('MARK')">
                  {{ data?.markedByCurrentUser ? '取消收藏' : '收藏' }} {{ post.markCount ?? 0 }}
                </el-button>
                <ChatStartButton v-if="!owner" :peer-id="post.authorId" :context="chatContext" />
                <ReportButton v-if="!owner" target-type="POST" :target-id="post.id" />
              </template>
              <el-button v-if="canEdit" @click="editing = true">编辑</el-button>
              <el-button v-if="owner && publicPost" :loading="busy" @click="changeOpenStatus">{{ post.status === 'CLOSED' ? '重新开放' : '关闭帖子' }}</el-button>
              <el-button v-if="owner" link type="danger" :loading="busy" @click="remove">删除</el-button>
            </div>
          </div>
        </el-card>
        <el-card v-if="data?.acceptedReply" shadow="never">
          <div class="stack">
            <div class="actions"><el-tag type="success">已采纳回复</el-tag><strong>{{ data.acceptedReply.authorName }}</strong></div>
            <div class="preserve-lines">{{ data.acceptedReply.content }}</div>
          </div>
        </el-card>
        <PostReplies v-if="post.id" :key="post.id" :post="post" :accepted-reply-id="data?.acceptedReplyId" @changed="reload" />
        <PostEditorDialog v-if="canEdit" v-model="editing" :post="post" @saved="reload" />
      </template>
    </LoadState>
  </section>
</template>
