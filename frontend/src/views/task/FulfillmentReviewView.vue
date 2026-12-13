<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { createReview, getFulfillmentDetail, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { fulfillmentActions, fulfillmentPeer } from '@/composables/task/taskState'
import BackLink from '@/components/shared/BackLink.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const id = computed(() => Number(route.params.fulfillmentId))
const order = computed(() => ({ name: 'fulfillment-detail', params: { fulfillmentId: id.value } }))
const { data, loading, error, load } = useRequest<{
  detail: Schema<'FulfillmentDetailView'>
  reviewed: boolean
}>()
const peer = computed(() => data.value?.detail.fulfillment && fulfillmentPeer(data.value.detail.fulfillment, undefined, session.identity?.id))
const { busy, run } = useAction()
const formRef = ref<FormInstance>()
const form = ref<Pick<Schema<'CreateReviewRequest'>, 'rating' | 'comment'>>({ rating: 0, comment: '' })
const rules = computed<FormRules>(() => ({
  rating: [{ type: 'integer', min: 1, max: 5, required: true, message: '请选择 1～5 星' }],
  comment: [{ required: form.value.rating > 0 && form.value.rating < 3, whitespace: true, message: '请填写差评原因' }]
}))
useUnsavedChanges(() => !!form.value.rating || !!form.value.comment?.trim(), () => busy.value)

function reload() {
  const fulfillmentId = id.value
  return load(async () => {
    const detail = await getFulfillmentDetail(fulfillmentId)
    const record = detail.fulfillment
    if (!record?.taskId || !fulfillmentActions(record, session.identity?.id).review) {
      throw new Error('协作完成后，双方才可以互相评价。')
    }
    const reviews = await listReviews(record.taskId, { fulfillmentId })
    return { detail, reviewed: reviews.some(review => review.reviewerId === session.identity?.id) }
  })
}

function returnToOrder() {
  const back = router.options.history.state.back
  if (typeof back === 'string' && router.resolve(back).path === router.resolve(order.value).path) router.back()
  else void router.replace(order.value)
}

async function submit() {
  const taskId = data.value?.detail.fulfillment?.taskId
  if (!taskId || data.value?.reviewed || !await formRef.value?.validate().catch(() => false)) return
  const body = { rating: form.value.rating, comment: form.value.comment?.trim() || undefined, fulfillmentId: id.value }
  if (await run(() => createReview(taskId, body), '评价已提交')) {
    form.value = { rating: 0, comment: '' }
    returnToOrder()
  }
}

watch([id, () => session.identity?.id], () => {
  form.value = { rating: 0, comment: '' }
  void reload()
}, { immediate: true })
</script>

<template>
  <section class="page-article stack">
    <nav class="detail-crumb">
      <BackLink :fallback="order" label="本次协作" />
      <span class="muted">评价</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="data" class="paper-surface">
        <h1>评价本次协作</h1>
        <p class="muted">{{ data.detail.task?.title }}</p>
        <TaskParticipant v-if="peer" :role="peer.role" :name="peer.name" :user-id="peer.id" />
        <p v-if="data.reviewed">你已评价过本次协作。<router-link class="action-link" :to="order">查看评价</router-link></p>
        <el-form v-else ref="formRef" :model="form" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
          <el-form-item label="评分" prop="rating">
            <el-rate v-model="form.rating" size="large" show-text :texts="['很不满意', '不满意', '一般', '满意', '很满意']" />
          </el-form-item>
          <el-form-item :label="form.rating > 0 && form.rating < 3 ? '差评原因' : '评语（选填）'" prop="comment">
            <el-input v-model="form.comment" type="textarea" :rows="5" maxlength="500" show-word-limit placeholder="这次合作中，对方有哪些做得好或可以改进的地方？" />
          </el-form-item>
          <p class="muted">评价提交后不能修改，请勿留下联系方式。</p>
          <div class="actions">
            <el-button :disabled="busy" @click="returnToOrder">取消</el-button>
            <el-button type="primary" native-type="submit" :loading="busy">提交评价</el-button>
          </div>
        </el-form>
      </article>
    </LoadState>
  </section>
</template>

<style scoped>
.page-article { max-width: 680px; }
article { padding: clamp(20px, 4vw, 36px); overflow-wrap: anywhere; }
h1 { font-size: 22px; margin: 0; }
p { margin: 10px 0 20px; }
.el-form { margin-top: 24px; padding-top: 22px; border-top: 1px solid var(--color-border-soft); }
.actions { justify-content: flex-end; }
</style>
