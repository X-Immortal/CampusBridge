<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { acceptReply, createReply, listReplies } from '@/api/community'
import type { Schema } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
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
  form.value?.$el.scrollIntoView({ block: 'nearest' })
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
  <section class="stack">
    <h2 class="section-title">回复</h2>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="暂无回复" @retry="reload">
      <el-card v-for="row in data?.items" :key="row.id" shadow="never">
        <div class="stack">
          <div class="actions">
            <router-link v-if="row.authorId && router.hasRoute('user-profile')" :to="{ name: 'user-profile', params: { userId: row.authorId } }">{{ row.authorName || '同学' }}</router-link>
            <strong v-else>{{ row.authorName || '同学' }}</strong>
            <el-tag v-if="row.id === acceptedReplyId" type="success">已采纳</el-tag>
            <span v-if="row.parentReplyId" class="muted">回复 #{{ row.parentReplyId }}</span>
            <time v-if="row.createdAt" :datetime="row.createdAt" class="muted">{{ formatDateTime(row.createdAt) }}</time>
          </div>
          <div class="preserve-lines">{{ row.content }}</div>
          <div v-if="publicPost" class="actions">
            <el-button v-if="session.identity && post.status === 'PUBLISHED'" link type="primary" @click="selectParent(row)">回复</el-button>
            <el-button v-if="owner && row.id !== acceptedReplyId" link type="primary" :loading="busy" @click="accept(row.id)">采纳</el-button>
            <ReportButton v-if="session.identity?.id !== row.authorId" target-type="REPLY" :target-id="row.id" />
          </div>
        </div>
      </el-card>
      <PagePagination v-model="page" :total="data?.total" :size="pageSize" />
    </LoadState>
    <el-card v-if="post.status === 'PUBLISHED'" shadow="never">
      <el-form v-if="session.identity" ref="form" :model="reply" :rules="rules" label-position="top" @submit.prevent="saveReply">
        <el-form-item v-if="reply.parentReplyId">
          <el-tag closable @close="reply.parentReplyId = undefined">回复 {{ parentAuthor }}</el-tag>
        </el-form-item>
        <el-form-item label="发表回复" prop="content">
          <el-input v-model="reply.content" type="textarea" maxlength="2000" :rows="3" show-word-limit />
        </el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy">发表</el-button>
      </el-form>
      <router-link v-else-if="router.hasRoute('login')" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后回复</router-link>
    </el-card>
  </section>
</template>
