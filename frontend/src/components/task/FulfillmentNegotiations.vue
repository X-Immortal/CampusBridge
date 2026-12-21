<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import DeadlinePicker from './DeadlinePicker.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { ApiError } from '@/api/http'
import { extendTask, handleNegotiation, proposeNegotiation } from '@/api/task'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import { deliveryLimit, deliveryTimeError, releaseEffect } from '@/composables/task/taskState'
import FormDialog from '@/components/shared/FormDialog.vue'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

type Decision = Schema<'HandleNegotiationRequest'>
const props = defineProps<{
  task: Schema<'TaskDetailView'>
  pending?: Schema<'NegotiationView'>
  now: number
}>()
const emit = defineEmits<{ updated: [] }>()
const session = useSessionStore()
const { busy, run } = useAction()
const limit = computed(() => deliveryLimit(props.task.createdAt))
const canExtend = computed(() => props.task.myRole === 'REQUESTER' && Math.max(props.now, campusTimestamp(props.task.deliveryDeadline))
  < Math.floor(limit.value / 60_000) * 60_000)
const releaseNote = computed(() => '如有物品需要归还，请先确认已交接。双方同意后，' + releaseEffect(props.task))
const mode = ref<'EXTEND' | 'RELEASE' | 'REJECT'>()
const reason = ref('')
const proposed = ref<string>()
const error = ref('')
const labels = { EXTEND: '延长交付期限', RELEASE: '申请取消任务', REJECT: '拒绝申请' }
const submitLabels = { EXTEND: '确认延期', RELEASE: '提交申请', REJECT: '确认拒绝' }
const help = {
  EXTEND: '确认后立即生效。',
  RELEASE: '申请 24 小时内有效。对方同意前，交付截止时间不变。提交完成说明或申请平台介入后，取消申请会失效。',
  REJECT: undefined
}
const title = computed(() => mode.value ? labels[mode.value] : '')

watch(() => props.pending?.id, () => { mode.value = undefined })

function open(value: NonNullable<typeof mode.value>) {
  reason.value = ''
  proposed.value = undefined
  error.value = ''
  mode.value = value
}

async function update(action: () => Promise<unknown>, message: string) {
  const taskId = props.task.id
  if (await run(async () => {
    try {
      await action()
      if (taskId) announceChange({ kind: 'task', taskId, action: 'updated' })
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 409) {
        mode.value = undefined
        emit('updated')
      }
      throw cause
    }
  }, message)) {
    mode.value = undefined
    emit('updated')
  }
}

async function decide(action: Decision['action']) {
  const taskId = props.task.id
  const request = props.pending
  if (!taskId || !request?.id) return
  if (action === 'ACCEPT') {
    try {
      await ElMessageBox.confirm(releaseNote.value, '同意取消任务', {
        confirmButtonText: '确认取消任务', cancelButtonText: '返回'
      })
    } catch {
      return
    }
  }
  const data: Decision = { action, rejectionReason: action === 'REJECT' ? reason.value.trim() || undefined : undefined }
  await update(() => handleNegotiation(taskId, request.id!, data), {
    ACCEPT: '任务已取消', WITHDRAW: '已撤回申请', REJECT: '已拒绝申请'
  }[action])
}

function submit() {
  const { id, deliveryDeadline, createdAt } = props.task
  if (!id || !mode.value) return
  if (mode.value === 'REJECT') return decide('REJECT')
  if (mode.value === 'EXTEND') {
    const next = proposed.value
    error.value = deliveryTimeError(next, deliveryDeadline, createdAt) ?? ''
    if (!next || error.value || !canExtend.value) return
    return update(() => extendTask(id, { deliveryDeadline: next }), '交付期限已延长')
  }
  const input = reason.value.trim()
  if (!input) {
    error.value = '请填写取消原因'
    return
  }
  return update(() => proposeNegotiation(id, { reason: input }), '已申请取消任务，等待对方答复')
}

defineExpose({ busy, canExtend, mode, openExtend: () => open('EXTEND'), openRelease: () => open('RELEASE') })
</script>

<template>
  <template v-if="pending">
    <el-button v-if="pending.initiatorId === session.identity?.id" :disabled="busy" @click="decide('WITHDRAW')">撤回申请</el-button>
    <template v-else>
      <el-button :disabled="busy" @click="open('REJECT')">拒绝</el-button>
      <el-button type="primary" :loading="busy" @click="decide('ACCEPT')">同意取消任务</el-button>
    </template>
  </template>
  <FormDialog
    v-slot="{ formId }" :model-value="!!mode" @update:model-value="mode = undefined"
    :title="title" width="min(94vw, 480px)" :busy="busy" :dirty="!!reason.trim() || !!proposed"
    :help="mode && help[mode]" :warning="mode === 'RELEASE' ? '对方同意后，' + releaseEffect(task) : undefined"
    :cancel-label="mode === 'RELEASE' ? '返回' : '取消'" :submit-label="mode ? submitLabels[mode] : ''"
  >
    <el-form hide-required-asterisk :id="formId" label-position="top" :disabled="busy" @submit.prevent="submit">
      <template v-if="mode === 'EXTEND'">
        <dl class="deadlines tabular">
          <dt>原截止时间</dt>
          <dd>{{ formatDateTime(task.deliveryDeadline) }}</dd>
          <dt>最晚可延至</dt>
          <dd>{{ formatDateTime(new Date(limit).toISOString()) }}</dd>
        </dl>
        <el-form-item label="新的截止时间（北京时间）" required>
          <DeadlinePicker v-model="proposed" aria-label="新的截止时间（北京时间），必填"
            :disabled-date="(date: Date) => date.getTime() > limit || date.getTime() + 86400000 <= Math.max(now, campusTimestamp(task.deliveryDeadline))" />
        </el-form-item>
      </template>
      <el-form-item v-if="mode !== 'EXTEND'" :label="mode === 'REJECT' ? '拒绝理由' : '取消原因'" :required="mode !== 'REJECT'">
        <LimitedInput v-model="reason" :aria-required="mode !== 'REJECT'" type="textarea" :rows="3" maxlength="300" />
      </el-form-item>
      <p v-if="error" role="alert">{{ error }}</p>
    </el-form>
  </FormDialog>
</template>

<style scoped>
.deadlines { display: grid; grid-template-columns: auto 1fr; gap: 8px 16px; margin: 0 0 18px; }
.deadlines dt { color: var(--color-text-secondary); }
.deadlines dd { margin: 0; }
.el-form :deep(.el-date-editor) { width: 100%; }
.el-form p { line-height: 1.6; margin: 0 0 16px; }
[role=alert] { color: var(--el-color-danger); }
</style>
