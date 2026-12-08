<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { Award, CornerUpLeft } from '@lucide/vue'
import { acceptReply, createReply, listReplies } from '@/api/community'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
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

function selectParent(row: Schema<'ReplyView'>) {
  reply.parentReplyId = row.id
  parentAuthor.value = row.authorName || `回复 #${row.id}`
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
  <el-card>
    <template #header>
      <div class="replies-head">
        <span>全部回复</span>
        <span class="muted tabular">{{ data?.total ?? 0 }} 条</span>
      </div>
    </template>

    <div class="stack">
      <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="还没有回复，来写第一条讨论吧" @retry="reload">
        <div class="reply-list">
          <article
            v-for="row in data?.items"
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
                <span v-if="row.parentReplyId" class="reply-quote tabular">
                  <CornerUpLeft :size="12" aria-hidden="true" />
                  回复 #{{ row.parentReplyId }}
                </span>
              </div>
              <time v-if="row.createdAt" :datetime="row.createdAt" class="muted tabular">{{ formatDateTime(row.createdAt) }}</time>
            </div>

            <div class="preserve-lines reply-item__content">{{ row.content }}</div>

            <div v-if="publicPost" class="reply-item__actions">
              <el-button v-if="session.identity && post.status === 'PUBLISHED'" link type="primary" size="small" @click="selectParent(row)">
                回复
              </el-button>
              <el-button v-if="owner && row.id !== acceptedReplyId" link type="success" size="small" :loading="busy" @click="accept(row.id)">
                采纳为最佳
              </el-button>
              <ReportButton v-if="session.identity?.id !== row.authorId" target-type="REPLY" :target-id="row.id" />
            </div>
          </article>
        </div>
        <PagePagination v-model="page" :total="data?.total" :size="pageSize" />
      </LoadState>

      <div v-if="post.status === 'PUBLISHED'" class="reply-composer">
        <el-form v-if="session.identity" ref="form" :model="reply" :rules="rules" label-position="top" @submit.prevent="saveReply">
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
        <div v-else-if="router.hasRoute('login')" class="reply-login-prompt">
          <span class="muted">登录后即可参与帖子回复与互动</span>
          <router-link :to="{ name: 'login', query: { redirect: route.fullPath } }">
            <el-button type="primary" size="small">前往登录</el-button>
          </router-link>
        </div>
      </div>
    </div>
  </el-card>
</template>

<style scoped>
.replies-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.reply-list {
  display: grid;
}

.reply-item {
  display: grid;
  gap: 8px;
  padding: 14px 4px;
}

.reply-item:first-child {
  padding-top: 0;
}

.reply-item + .reply-item {
  border-top: 1px solid var(--color-border-soft);
}

.reply-item--accepted {
  padding: 14px;
  margin-inline: -6px;
  border-radius: var(--radius-control);
  background: var(--color-success-bg);
}

.reply-item__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.reply-item__author {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.reply-quote {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.reply-item__content {
  padding-left: 32px;
  font-size: var(--font-size-sm);
  line-height: 1.7;
  color: var(--color-text);
}

.reply-item__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-left: 32px;
}

.reply-composer {
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.reply-composer__quote {
  margin-bottom: 10px;
}

.reply-composer__foot {
  display: flex;
  justify-content: flex-end;
}

.reply-login-prompt {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}
</style>
