<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { Award, CornerUpLeft } from '@lucide/vue'
import { acceptReply, createReply, listReplies } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime, formatShortDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ReportButton from '@/components/report/ReportButton.vue'

const props = defineProps<{ post: Schema<'PostView'>; acceptedReplyId?: number }>()
const emit = defineEmits<{ changed: [] }>()
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const owner = computed(() => !!session.identity && session.identity.id === props.post.authorId)
const publicPost = computed(() => props.post.status === 'PUBLISHED' || props.post.status === 'CLOSED')
const page = ref(1)
const pageSize = 20
const form = ref<FormInstance>()
const reply = reactive<Schema<'CreateReplyRequest'>>({ content: '' })
const parentAuthor = ref('')
const rules: FormRules<typeof reply> = { content: [{ required: true, whitespace: true, max: 2000, message: '请填写回复，最多 2000 字' }] }
const { busy, run } = useAction()
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof listReplies>>>()
const reload = () => load(() => listReplies(props.post.id!, { page: page.value, size: pageSize }))
watch(page, reload, { immediate: true })

const replyIndex = computed(() => {
  const map = new Map<number, Schema<'ReplyView'>>()
  for (const item of data.value?.items ?? []) {
    if (item.id) map.set(item.id, item)
  }
  return map
})

function parentLabel(parentId?: number) {
  if (!parentId) return ''
  const target = replyIndex.value.get(parentId)
  return target?.authorName ? `回复 @${target.authorName}` : `回复楼层 #${parentId}`
}

function selectParent(row: Schema<'ReplyView'>) {
  reply.parentReplyId = row.id
  parentAuthor.value = row.authorName || `楼层 #${row.id}`
  form.value?.$el.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

async function saveReply() {
  if (!props.post.id || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    await createReply(props.post.id!, { content: reply.content.trim(), parentReplyId: reply.parentReplyId })
    form.value?.resetFields()
    reply.parentReplyId = undefined
    emit('changed')
    const lastPage = Math.ceil(((data.value?.total ?? 0) + 1) / pageSize)
    if (lastPage === page.value) await reload()
    else page.value = lastPage
  }, '回复已发布')
}

async function accept(id?: number) {
  if (!id || !props.post.id) return
  await run(async () => {
    await acceptReply(props.post.id!, id)
    emit('changed')
  }, '已采纳回复')
}
</script>

<template>
  <section id="post-replies" class="paper-surface replies" aria-labelledby="replies-heading">
    <header class="replies-head">
      <h2 id="replies-heading">全部回复</h2>
      <span class="muted tabular">{{ data?.total ?? 0 }} 条</span>
    </header>
    <p v-if="post.status === 'PUBLISHED' && !session.identity" class="reply-login-prompt">
      想参与讨论？
      <router-link class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后回复</router-link>
    </p>

    <div class="stack">
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="还没有回复，来写第一条讨论吧" @retry="reload">
        <div class="reply-list">
          <article
            v-for="row in data?.items"
            :id="row.id ? `reply-${row.id}` : undefined"
            :key="row.id"
            class="reply-item"
            :class="{ 'reply-item--accepted': row.id === acceptedReplyId }"
          >
            <div class="reply-item__top">
              <div class="reply-item__author">
                <UserAvatar :name="row.authorName" size="xs" />
                <router-link
                  v-if="row.authorId && router.hasRoute('user-profile')"
                  class="link-title"
                  :to="{ name: 'user-profile', params: { userId: row.authorId } }"
                >
                  {{ row.authorName || '同学' }}
                </router-link>
                <strong v-else>{{ row.authorName || '同学' }}</strong>
                <span v-if="row.id === acceptedReplyId" class="cb-badge cb-badge--success">
                  <Award :size="12" aria-hidden="true" />
                  已采纳
                </span>
                <a
                  v-if="row.parentReplyId && replyIndex.has(row.parentReplyId)"
                  :href="`#reply-${row.parentReplyId}`"
                  class="reply-quote reply-quote--link"
                >
                  <CornerUpLeft :size="12" aria-hidden="true" />
                  {{ parentLabel(row.parentReplyId) }}
                </a>
                <span v-else-if="row.parentReplyId" class="reply-quote tabular">
                  <CornerUpLeft :size="12" aria-hidden="true" />
                  {{ parentLabel(row.parentReplyId) }}
                </span>
              </div>
            </div>

            <div class="preserve-lines reply-item__content">{{ row.content }}</div>

            <div class="reply-item__actions">
              <time v-if="row.createdAt" :datetime="row.createdAt" :title="formatDateTime(row.createdAt)" class="muted tabular">
                {{ formatShortDateTime(row.createdAt) }}
              </time>
              <template v-if="publicPost">
                <el-button v-if="session.identity && post.status === 'PUBLISHED'" link size="small" @click="selectParent(row)">回复</el-button>
                <el-button v-if="owner && row.id !== acceptedReplyId" link size="small" :loading="busy" @click="accept(row.id)">采纳</el-button>
                <ReportButton v-if="session.identity?.id !== row.authorId" target-type="REPLY" :target-id="row.id" />
              </template>
            </div>
          </article>
        </div>
        <PagePagination v-model="page" :total="data?.total" :size="pageSize" />
      </LoadState>

      <div v-if="post.status === 'PUBLISHED' && session.identity" class="reply-composer">
        <el-form ref="form" :model="reply" :rules="rules" label-position="top" @submit.prevent="saveReply">
          <div v-if="reply.parentReplyId" class="reply-composer__quote">
            <el-tag closable @close="reply.parentReplyId = undefined">正在回复 {{ parentAuthor }}</el-tag>
          </div>
          <el-form-item label="发表回复" prop="content">
            <el-input
              v-model="reply.content"
              type="textarea"
              maxlength="2000"
              :rows="3"
              show-word-limit
              placeholder="写下你的建议或解答（请勿留下站外联系方式）"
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
.replies { padding: 18px clamp(16px, 3vw, 32px); scroll-margin-top: 100px; }
.replies-head { display: flex; align-items: baseline; gap: 9px; padding-bottom: 12px; border-bottom: 1px solid var(--color-border-soft); }
.replies-head h2 { margin: 0; font-size: var(--font-size-lg); }
.reply-list { display: grid; }
.reply-item { display: grid; gap: 7px; padding-block: 14px; scroll-margin-top: 84px; }
.reply-item + .reply-item { border-top: 1px solid var(--color-border-soft); }
.reply-item__author, .reply-item__actions { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 10px; }
.reply-item__actions { font-size: var(--font-size-sm); }
.reply-item__actions time { white-space: nowrap; }
.reply-item__actions :deep(.el-button) { margin-left: 0; min-height: 28px; }
.reply-quote { display: inline-flex; align-items: center; gap: 4px; font-size: var(--font-size-xs); color: var(--color-text-muted); }
.reply-quote--link:hover { color: var(--color-brand); text-decoration: underline; }
.reply-item__content { font-size: var(--font-size-base); line-height: 1.65; overflow-wrap: anywhere; }
.reply-item__content, .reply-item__actions { padding-inline-start: 30px; }
.reply-composer { padding-top: 16px; border-top: 1px solid var(--color-border-soft); }
.reply-composer__quote { margin-bottom: 8px; }
.reply-composer__foot { display: flex; justify-content: flex-end; }
.reply-login-prompt { display: flex; align-items: baseline; flex-wrap: wrap; gap: 6px; margin: 10px 0 4px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
</style>
