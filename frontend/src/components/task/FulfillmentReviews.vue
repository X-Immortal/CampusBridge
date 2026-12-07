<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { createReview, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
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
  <el-card>
    <template #header>
      <div class="actions">
        履约评价
        <el-button v-if="props.mayReview && !alreadyReviewed && !loading && !error" type="primary" size="small" @click="start">
          提交评价
        </el-button>
      </div>
    </template>
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="暂无评价" @retry="reload">
      <div class="stack">
        <article v-for="review in data" :key="review.id">
          <div class="actions">
            <span v-if="review.revieweeRole">对{{ fulfillmentRoles[review.revieweeRole] }}的评价</span>
            <el-rate :model-value="review.rating ?? 0" disabled />
            <small class="muted">{{ formatDateTime(review.createdAt) }}</small>
          </div>
          <div v-if="review.comment" class="preserve-lines">{{ review.comment }}</div>
        </article>
      </div>
    </LoadState>
    <el-dialog
      v-model="open" title="评价本次履约" style="width: min(92vw, 520px)"
      :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy" destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
        <el-form-item label="评分" prop="rating"><el-rate v-model="form.rating" /></el-form-item>
        <el-form-item label="评语" prop="comment">
          <el-input v-model="form.comment" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <div class="actions">
          <el-button :disabled="busy" @click="open = false">取消</el-button>
          <el-button type="primary" native-type="submit" :loading="busy">提交</el-button>
        </div>
      </el-form>
    </el-dialog>
  </el-card>
</template>
