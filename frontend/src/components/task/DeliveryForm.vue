<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { onMounted, ref } from 'vue'
import { ApiError } from '@/api/http'
import { submitCompletion } from '@/api/task'
import { useAction } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import ImagePicker from '@/components/shared/ImagePicker.vue'

const props = defineProps<{ taskId: number; revision: boolean; pending: boolean; expired: boolean; requiresProof?: boolean }>()
const emit = defineEmits<{ cancel: []; updated: [] }>()
const description = ref('')
const files = ref<File[]>([])
const editor = ref<HTMLFormElement>()
const { busy, run } = useAction()
const { confirmDiscard } = useUnsavedChanges(() => !!description.value.trim() || !!files.value.length, () => busy.value)

onMounted(() => {
  editor.value?.querySelector('textarea')?.focus({ preventScroll: true })
  editor.value?.scrollIntoView({ block: 'nearest' })
})

async function submit() {
  const taskId = props.taskId
  const text = description.value.trim()
  if (!text || props.expired) return
  await run(async () => {
    try {
      await submitCompletion(taskId, { description: text }, files.value)
      announceChange({ kind: 'task', taskId, action: 'updated' })
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 409) {
        emit('updated')
        throw new Error('任务状态已更新，请查看最新提交记录。')
      }
      throw cause
    }
    emit('updated')
  }, '已提交，等待对方确认')
}

async function cancel() {
  if (await confirmDiscard()) emit('cancel')
}
</script>

<template>
  <form ref="editor" @submit.prevent="submit">
    <label class="required-label" for="delivery-description">{{ revision ? '补交说明' : '完成说明' }}</label>
    <LimitedInput id="delivery-description" v-model="description" aria-required="true" type="textarea" :disabled="busy" :rows="4" maxlength="1000" />
    <span class="muted">{{ requiresProof ? '建议附图' : '图片' }}（最多 9 张）</span>
    <ImagePicker v-model="files" :limit="9" :disabled="busy" />
    <div class="actions">
      <ActionWarning v-if="pending">提交后，当前的取消申请会失效。</ActionWarning>
      <div class="actions">
        <el-button :disabled="busy" @click="cancel">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="busy" :disabled="expired || !description.trim()">{{ revision ? '重新提交' : '提交' }}</el-button>
      </div>
    </div>
  </form>
</template>

<style scoped>
form { display: grid; min-width: 0; gap: 12px; scroll-margin: 80px; }
label { font-weight: 600; }
.actions { justify-content: flex-end; }
</style>
