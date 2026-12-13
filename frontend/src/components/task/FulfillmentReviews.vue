<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { createReview, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { fulfillmentRoles } from '@/constants/task'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{ taskId: number; fulfillmentId: number; mayReview: boolean }>()
const session = useSessionStore()
const { data, loading, error, load } = useRequest<Schema<'ReviewView'>[]>()
const { busy, run } = useAction()
const open = ref(false)
const formRef = ref<FormInstance>()
const form = ref<Pick<Schema<'CreateReviewRequest'>, 'rating' | 'comment'>>({ rating: 0, comment: '' })
const rules = computed<FormRules>(() => ({
  rating: [{ type: 'integer', min: 1, max: 5, required: true, message: '请选择 1～5 星' }],
  comment: [{ required: form.value.rating > 0 && form.value.rating < 3, whitespace: true, message: '请填写差评原因' }]
}))
const { confirmDiscard } = useUnsavedChanges(() => open.value && (!!form.value.rating || !!form.value.comment?.trim()), () => open.value && busy.value)
async function close(done?: () => void) { if (await confirmDiscard()) { open.value = false; done?.() } }
const alreadyReviewed = computed(() => data.value?.some(review => review.reviewerId === session.identity?.id))

function reload() {
  return load(() => listReviews(props.taskId, { fulfillmentId: props.fulfillmentId }))
}

function start() {
  form.value = { rating: 0, comment: '' }
  open.value = true
}

async function submit() {
  if (!await formRef.value?.validate().catch(() => false)) return
  const body = { rating: form.value.rating, comment: form.value.comment?.trim() || undefined, fulfillmentId: props.fulfillmentId }
  if (await run(() => createReview(props.taskId, body), '评价已提交')) {
    open.value = false
    await reload()
  }
}

watch(() => [props.taskId, props.fulfillmentId], reload, { immediate: true })
</script>

<template>
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
      <h2>履约评价</h2>
      <el-button v-if="props.mayReview && !alreadyReviewed && !loading && !error" type="primary" size="small" @click="start">
        提交评价
      </el-button>
    </header>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <p v-if="!data?.length" class="muted">暂无履约评价</p>
      <div v-else class="review-list">
        <article v-for="review in data" :key="review.id" class="review-item">
          <div class="review-item__head">
            <div class="actions">
              <strong v-if="review.revieweeRole">对{{ fulfillmentRoles[review.revieweeRole] }}的评价</strong>
              <el-rate :model-value="review.rating ?? 0" disabled show-score />
            </div>
            <time v-if="review.createdAt" :datetime="review.createdAt" class="muted tabular">{{ formatDateTime(review.createdAt) }}</time>
          </div>
          <p v-if="review.comment" class="preserve-lines review-item__comment">{{ review.comment }}</p>
        </article>
      </div>
    </LoadState>

    <el-dialog
      v-model="open" append-to-body title="评价本次履约" width="min(92vw, 520px)"
      :close-on-click-modal="false" :before-close="close" :close-on-press-escape="!busy" :show-close="!busy" destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
        <el-form-item label="评分" prop="rating"><el-rate v-model="form.rating" show-text :texts="['很不满意', '不满意', '一般', '满意', '很满意']" /></el-form-item>
        <p class="dialog-consequence">评价提交后不可修改。请通过站内私信联系，评语中勿留联系方式。</p>
        <el-form-item :label="form.rating > 0 && form.rating < 3 ? '差评原因' : '评语（选填）'" prop="comment">
          <el-input v-model="form.comment" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <div class="actions">
          <el-button type="primary" native-type="submit" :loading="busy">提交评价</el-button>
          <el-button :disabled="busy" @click="close()">取消</el-button>
        </div>
      </el-form>
    </el-dialog>
  </section>
</template>

<style scoped>
.review-list {
  display: grid;
}

.review-item {
  display: grid;
  gap: 8px;
  padding: 12px 0;
}

.review-item:first-child {
  padding-top: 0;
}

.review-item:last-child {
  padding-bottom: 0;
}

.review-item + .review-item {
  border-top: 1px solid var(--color-border-soft);
}

.review-item__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.review-item__comment {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.65;
  color: var(--color-text);
}
</style>
