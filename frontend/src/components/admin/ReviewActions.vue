<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { ref, useId } from 'vue'

const props = defineProps<{ busy: boolean; reasonLimit: number }>()
const emit = defineEmits<{ approve: []; reject: [reason: string] }>()

const reasonId = useId()
const reason = defineModel<string>('reason', { default: '' })
const rejecting = ref(!!reason.value)
const error = ref('')

function startReject() {
  rejecting.value = true
  error.value = ''
}

function cancelReject() {
  rejecting.value = false
  reason.value = ''
  error.value = ''
}

function submitReject() {
  const text = reason.value.trim()
  if (!text) {
    error.value = '请填写驳回原因'
    return
  }
  if (text.length > props.reasonLimit) {
    error.value = `原因最多 ${props.reasonLimit} 字`
    return
  }
  error.value = ''
  emit('reject', text)
}
</script>

<template>
  <div class="review-actions">
    <div v-if="!rejecting" class="actions">
      <el-popconfirm
        title="确认通过本次审核？" :width="220" hide-icon
        confirm-button-text="通过"
        cancel-button-text="取消"
        @confirm="emit('approve')"
      >
        <template #reference>
          <el-button type="primary" :loading="busy">通过</el-button>
        </template>
      </el-popconfirm>
      <el-button type="danger" plain :disabled="busy" @click="startReject">驳回</el-button>
    </div>

    <form v-else class="reject-box" @submit.prevent="submitReject">
      <label :for="reasonId">驳回原因（提交人可见）</label>
      <LimitedInput
        :id="reasonId"
        v-model="reason"
        aria-required="true"
        type="textarea"
        :rows="2"
        :maxlength="reasonLimit"
        :disabled="busy"
      />
      <p v-if="error" class="reject-box__error">{{ error }}</p>
      <div class="actions">
        <el-button :disabled="busy" @click="cancelReject">取消</el-button>
        <el-button type="danger" native-type="submit" :loading="busy">确认驳回</el-button>
      </div>
    </form>
  </div>
</template>

<style scoped>
.review-actions {
  display: grid;
  gap: 10px;
}

.reject-box {
  display: grid;
  gap: 8px;
  padding: 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
}

.reject-box .actions { justify-content: flex-end; }

.reject-box__error {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-danger-text);
}
</style>
