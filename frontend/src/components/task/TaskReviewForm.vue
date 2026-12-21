<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { createReview } from '@/api/task'
import { useAction } from '@/composables/useRequest'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'

const props = defineProps<{ taskId: number; cancelable?: boolean }>()
const emit = defineEmits<{ updated: []; cancel: [] }>()
const { busy, run } = useAction()
const formRef = ref<FormInstance>()
const form = ref<Pick<Schema<'CreateReviewRequest'>, 'rating' | 'comment'>>({ rating: 0, comment: '' })
const needsReason = computed(() => form.value.rating > 0 && form.value.rating < 3)
const rules = computed<FormRules>(() => ({
  rating: [{ type: 'integer', min: 1, max: 5, required: true, message: '请选择 1～5 星' }],
  comment: needsReason.value ? [{ required: true, whitespace: true, message: '请填写差评原因' }] : []
}))
const editing = () => !!form.value.rating || !!form.value.comment?.trim()
useUnsavedChanges(editing, () => busy.value)
useTaskOverviewStore().deferWhileEditing(editing)

async function submit() {
  const taskId = props.taskId
  if (!taskId || !await formRef.value?.validate().catch(() => false)) return
  const body = { rating: form.value.rating, comment: form.value.comment?.trim() || undefined }
  if (await run(() => createReview(taskId, body), '评价已提交')) {
    announceChange({ kind: 'task', taskId, action: 'reviewed' })
    form.value = { rating: 0, comment: '' }
    emit('updated')
  }
}
</script>

<template>
  <el-form
    ref="formRef" :model="form" :rules="rules" :validate-on-rule-change="false"
    :disabled="busy" label-position="top" @submit.prevent="submit"
  >
    <el-form-item label="这次合作怎么样？" prop="rating">
      <el-rate
        v-model="form.rating" size="large" show-text :texts="['很不满意', '不满意', '一般', '满意', '很满意']"
        @change="formRef?.clearValidate('comment')"
      />
      <HelpTip label="合作评价" text="评价会显示在对方的主页上。请通过私信交换联系方式。" />
    </el-form-item>
    <el-form-item :label="needsReason ? '差评原因' : '评语'" prop="comment">
      <LimitedInput v-model="form.comment" :aria-required="needsReason" type="textarea" :rows="3" maxlength="500" />
    </el-form-item>
    <div class="actions">
      <ActionWarning>评价提交后不能修改。</ActionWarning>
      <div class="actions">
        <el-button v-if="cancelable" :disabled="busy" @click="$emit('cancel')">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="busy">提交评价</el-button>
      </div>
    </div>
  </el-form>
</template>

<style scoped>
.el-form { padding-top: 18px; border-top: 1px solid var(--color-divider); }
.actions { justify-content: flex-end; }
</style>
