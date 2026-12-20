<script setup lang="ts">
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
  const text = description.value.trim()
  if (!text || props.expired) return
  await run(async () => {
    try {
      await submitCompletion(props.taskId, { description: text }, files.value)
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 409) {
        emit('updated')
        throw new Error('任务状态已变化，请核对最新交付记录。')
      }
      throw cause
    }
    emit('updated')
  }, '交付已提交，等待对方验收')
}

async function cancel() {
  if (await confirmDiscard()) emit('cancel')
}
</script>

<template>
  <form ref="editor" @submit.prevent="submit">
    <label for="delivery-description">{{ revision ? '补交说明' : '交付说明' }}</label>
    <LimitedInput id="delivery-description" v-model="description" type="textarea" :disabled="busy" :rows="4" maxlength="1000"
      :placeholder="revision ? '说明本次补充了哪些内容' : '说明完成情况，方便对方验收'" />
    <span class="muted">{{ requiresProof ? '建议附上交付图片' : '添加图片（选填）' }}，最多 9 张</span>
    <ImagePicker v-model="files" :limit="9" :disabled="busy" />
    <span v-if="pending" class="muted">交付后，尚未答复的申请会失效。</span>
    <div class="actions">
      <el-button :disabled="busy" @click="cancel">取消</el-button>
      <el-button type="primary" native-type="submit" :loading="busy" :disabled="expired || !description.trim()">{{ revision ? '重新提交' : '提交交付' }}</el-button>
    </div>
  </form>
</template>

<style scoped>
form { display: grid; min-width: 0; gap: 12px; scroll-margin: 80px; }
label { font-weight: 600; }
.actions { justify-content: flex-end; }
</style>
