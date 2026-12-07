<script setup lang="ts">
import { ElMessageBox } from 'element-plus'

const props = defineProps<{ busy: boolean; reasonLimit: number }>()
const emit = defineEmits<{ approve: []; reject: [reason: string] }>()

async function approve() {
  const confirmed = await ElMessageBox.confirm('确认通过本次审核？', '通过审核', {
    confirmButtonText: '通过'
  }).then(() => true, () => false)
  if (confirmed) emit('approve')
}

async function reject() {
  const reason = await ElMessageBox.prompt('驳回原因会通知提交人。', '驳回审核', {
    inputType: 'textarea',
    inputValidator: (value: string) => {
      const text = value?.trim()
      if (!text) return '请填写驳回原因'
      return text.length <= props.reasonLimit || `原因最多 ${props.reasonLimit} 字`
    },
    confirmButtonText: '驳回'
  }).then(result => result.value.trim(), () => undefined)
  if (reason) emit('reject', reason)
}
</script>

<template>
  <div class="actions">
    <el-button type="primary" :disabled="busy" @click="approve">通过</el-button>
    <el-button type="danger" plain :disabled="busy" @click="reject">驳回</el-button>
  </div>
</template>
