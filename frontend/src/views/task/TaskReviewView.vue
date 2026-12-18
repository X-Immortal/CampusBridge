<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { createReview, getTaskDetail, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { taskActions, collaborationPeer } from '@/composables/task/taskState'
import { isCollaborationLocation } from '@/composables/task/taskOverview'
import TaskPage from '@/components/task/TaskPage.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskByline from '@/components/task/TaskByline.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const taskLink = computed(() => ({ name: 'task-detail', params: { taskId: id.value } }))
const { data, loading, error, load } = useRequest<{
  detail: Schema<'TaskDetailView'>
  reviewed: boolean
}>()
const peer = computed(() => data.value && collaborationPeer(data.value.detail))
const { busy, run } = useAction()
const formRef = ref<FormInstance>()
const form = ref<Pick<Schema<'CreateReviewRequest'>, 'rating' | 'comment'>>({ rating: 0, comment: '' })
const rules = computed<FormRules>(() => ({
  rating: [{ type: 'integer', min: 1, max: 5, required: true, message: '请选择 1～5 星' }],
  comment: [{ required: form.value.rating > 0 && form.value.rating < 3, whitespace: true, message: '请填写差评原因' }]
}))
useUnsavedChanges(() => !!form.value.rating || !!form.value.comment?.trim(), () => busy.value)

function reload() {
  const taskId = id.value
  return load(async () => {
    const detail = await getTaskDetail(taskId)
    if (!taskActions(detail).review) {
      throw new Error('协作完成后，双方才可以互相评价。')
    }
    const reviews = await listReviews(taskId)
    return { detail, reviewed: reviews.some(review => review.reviewerId === session.identity?.id) }
  })
}

function returnToTask() {
  const back = router.options.history.state.back
  if (typeof back === 'string' && isCollaborationLocation(router.resolve(back), id.value)) router.back()
  else void router.replace(taskLink.value)
}

async function submit() {
  const taskId = data.value?.detail.id
  if (!taskId || data.value?.reviewed || !await formRef.value?.validate().catch(() => false)) return
  const body = { rating: form.value.rating, comment: form.value.comment?.trim() || undefined }
  if (await run(() => createReview(taskId, body), '评价已提交')) {
    form.value = { rating: 0, comment: '' }
    returnToTask()
  }
}

watch([id, () => session.identity?.id], () => {
  form.value = { rating: 0, comment: '' }
  void reload()
}, { immediate: true })
</script>

<template>
  <TaskPage title="评价" :fallback="taskLink" back-label="本次协作">
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="data" class="task-article">
        <h1>{{ data.detail.title }}</h1>
        <TaskByline v-if="peer" :role="peer.role" :name="peer.name" :user-id="peer.id" :reputation="peer.reputation" />
        <p v-if="data.reviewed">你已评价过本次协作。<router-link class="action-link" :to="taskLink">查看评价</router-link></p>
        <el-form v-else ref="formRef" :model="form" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
          <el-form-item label="这次合作怎么样？" prop="rating">
            <el-rate v-model="form.rating" size="large" show-text :texts="['很不满意', '不满意', '一般', '满意', '很满意']" />
          </el-form-item>
          <el-form-item :label="form.rating > 0 && form.rating < 3 ? '差评原因' : '评语（选填）'" prop="comment">
            <el-input v-model="form.comment" type="textarea" :rows="5" maxlength="500" show-word-limit placeholder="这次合作中，对方有哪些做得好或可以改进的地方？" />
          </el-form-item>
          <p class="muted">评价提交后不能修改，请勿留下联系方式。</p>
          <div class="actions">
            <el-button :disabled="busy" @click="returnToTask">取消</el-button>
            <el-button type="primary" native-type="submit" :loading="busy">提交评价</el-button>
          </div>
        </el-form>
      </article>
    </LoadState>
  </TaskPage>
</template>

<style scoped>
.task-article { max-width: 720px; }
.task-article h1 { margin-bottom: 20px; }
p { margin: 10px 0 20px; }
.el-form { margin-top: 24px; padding-top: 22px; border-top: 1px solid var(--color-border-soft); }
.actions { justify-content: flex-end; }
</style>
