<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { createReview } from '@/api/task'
import { useAction } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'

const props = defineProps<{ taskId: number; cancelable?: boolean }>()
const emit = defineEmits<{ updated: []; cancel: [] }>()
const { busy, run } = useAction()
const formRef = ref<FormInstance>()
const form = ref<Pick<Schema<'CreateReviewRequest'>, 'rating' | 'comment'>>({ rating: 0, comment: '' })
const rules = computed<FormRules>(() => ({
  rating: [{ type: 'integer', min: 1, max: 5, required: true, message: '请选择 1～5 星' }],
  comment: [{ required: form.value.rating > 0 && form.value.rating < 3, whitespace: true, message: '请填写差评原因' }]
}))
useUnsavedChanges(() => !!form.value.rating || !!form.value.comment?.trim(), () => busy.value)

async function submit() {
  const taskId = props.taskId
  if (!taskId || !await formRef.value?.validate().catch(() => false)) return
  const body = { rating: form.value.rating, comment: form.value.comment?.trim() || undefined }
  if (await run(() => createReview(taskId, body), '评价已提交')) {
    form.value = { rating: 0, comment: '' }
    emit('updated')
  }
}
</script>

<template>
  <el-form ref="formRef" :model="form" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="submit">
    <el-form-item label="这次合作怎么样？" prop="rating">
      <el-rate v-model="form.rating" size="large" show-text :texts="['很不满意', '不满意', '一般', '满意', '很满意']" />
    </el-form-item>
    <el-form-item :label="form.rating > 0 && form.rating < 3 ? '差评原因' : '评语（选填）'" prop="comment">
      <LimitedInput v-model="form.comment" type="textarea" :rows="3" maxlength="500" placeholder="这次合作中，对方有哪些做得好或可以改进的地方？" />
    </el-form-item>
    <p class="muted">评价提交后不能修改。请勿留联系方式，可通过私信沟通。</p>
    <div class="actions">
      <el-button v-if="cancelable" :disabled="busy" @click="$emit('cancel')">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="busy">提交评价</el-button>
    </div>
  </el-form>
</template>

<style scoped>
.el-form { padding-top: 18px; border-top: 1px solid var(--color-divider); }
.muted { margin: 0 0 12px; }
.actions { justify-content: flex-end; }
</style>
