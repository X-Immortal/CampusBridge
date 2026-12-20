<script setup lang="ts">
import { computed, nextTick, ref, useTemplateRef, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { confirmCompletion, openDispute, rejectCompletion } from '@/api/task'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'
import { taskActions, resubmissionDeadline } from '@/composables/task/taskState'
import { formatDateTime } from '@/composables/presentation'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import TextAndImagesDialog from './TextAndImagesDialog.vue'

const props = defineProps<{
  task: Schema<'TaskDetailView'>
  now: number
  remainingReturns: number
  negotiating: boolean
  proof?: Schema<'CompletionProofView'>
}>()
const emit = defineEmits<{ updated: []; compose: [] }>()
const { busy, run } = useAction()
const actions = computed(() => taskActions(props.task, props.now))
const dispute = ref(false)
const returning = ref(false)
const rejectReason = ref('')
const editor = ref<HTMLFormElement>()
const returnButton = useTemplateRef('returnButton')
useUnsavedChanges(() => !!rejectReason.value.trim(), () => busy.value)

const pendingProof = computed<Schema<'ConfirmCompletionRequest'> | undefined>(() => {
  const { proof, task } = props
  if (!task.id || !proof?.id || proof.taskId !== task.id || proof.rejectedAt) return
  return { proofId: proof.id }
})

function resetReturn() {
  returning.value = false
  rejectReason.value = ''
}

watch([() => props.task.id, () => pendingProof.value?.proofId, () => actions.value.confirm], resetReturn)

async function toggleReturn() {
  returning.value = !returning.value
  await nextTick()
  if (returning.value) {
    editor.value?.querySelector('textarea')?.focus({ preventScroll: true })
    editor.value?.scrollIntoView({ block: 'nearest' })
  } else {
    returnButton.value?.ref?.focus()
  }
}

async function submitAction(request: () => Promise<unknown>) {
  try {
    await request()
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) {
      const message = dispute.value ? '任务状态已变化，请核对最新进度。' : '任务或凭证已变化，请核对最新交付。'
      dispute.value = false
      emit('updated')
      throw new Error(message)
    }
    throw error
  }
}

async function confirm() {
  const taskId = props.task.id
  const target = pendingProof.value
  if (!taskId || !target || !actions.value.confirm) return
  const { rewardType, rewardAmount, providerName } = props.task
  const reward = rewardAmount == null ? '托管报酬' : rewardAmount + ' 积分'
  const message = rewardType === 'ONLINE'
    ? '验收后任务完成，' + reward + '将结算给' + (providerName || '接单者') + '。'
    : '验收后任务完成，双方可互相评价。'
  try {
    await ElMessageBox.confirm(message, '确认验收？', {
      confirmButtonText: '确认验收', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (props.task.id !== taskId || pendingProof.value?.proofId !== target.proofId || !actions.value.confirm) return
  if (await run(() => submitAction(() => confirmCompletion(taskId, target)), rewardType === 'ONLINE' ? '已验收并结算报酬' : '任务已验收完成')) {
    resetReturn()
    emit('updated')
  }
}

async function reject() {
  const taskId = props.task.id
  const target = pendingProof.value
  const reason = rejectReason.value.trim()
  if (!taskId || !target || !actions.value.confirm || !props.remainingReturns || !reason) return
  const request = () => submitAction(() => rejectCompletion(taskId, { ...target, reason }))
  if (await run(request, '已退回交付，等待接单者补交')) {
    resetReturn()
    emit('updated')
  }
}

async function startDispute(reason: string, files: File[]) {
  const taskId = props.task.id
  if (!taskId) return
  await run(async () => {
    await submitAction(() => openDispute(taskId, { reason }, files))
    dispute.value = false
    emit('updated')
  }, '已发起履约争议')
}
defineExpose({
  actions, busy, returning, hasReason: computed(() => !!rejectReason.value.trim()),
  openDispute: () => { dispute.value = true }
})
</script>

<template>
  <el-button v-if="actions.submit" :type="negotiating ? 'default' : 'primary'" :disabled="busy" @click="emit('compose')">
    {{ proof?.rejectedAt ? '重新提交' : '提交交付说明' }}
  </el-button>
  <template v-if="actions.confirm">
    <el-alert v-if="!pendingProof" type="warning" :closable="false" title="未能读取待验凭证">
      <el-button link @click="emit('updated')">重新加载</el-button>
    </el-alert>
    <form v-else-if="returning" ref="editor" class="return-editor" @submit.prevent="reject" @keydown.esc.stop="!busy && toggleReturn()">
      <label for="return-reason">退回原因</label>
      <LimitedInput id="return-reason" v-model="rejectReason" type="textarea" :rows="3" maxlength="300"
        placeholder="说明哪些地方需要补交或修改" :disabled="busy" />
      <div class="return-footer">
        <span class="muted">还可退回 {{ remainingReturns }} 次，补交截止约为 {{ formatDateTime(resubmissionDeadline(task.deliveryDeadline, now)) }}</span>
        <div class="actions">
          <el-button :disabled="busy" @click="toggleReturn">收起</el-button>
          <el-button type="primary" :disabled="!rejectReason.trim()" :loading="busy" native-type="submit">确认退回</el-button>
        </div>
      </div>
    </form>
    <template v-else>
      <el-button v-if="remainingReturns" ref="returnButton" :disabled="busy"
        :aria-expanded="returning" @click="toggleReturn">{{ rejectReason.trim() ? '继续填写退回原因' : '退回补交' }}</el-button>
      <el-button v-else :disabled="busy" @click="dispute = true">发起争议</el-button>
      <el-button type="primary" :loading="busy" @click="confirm">确认验收</el-button>
    </template>
  </template>
  <TextAndImagesDialog v-model="dispute" title="发起争议" submit-label="提交争议" notice="提交后暂停自动验收与结算，由管理员作出最终裁决。" label="争议原因" :limit="500" :busy="busy" @submit="startDispute" />
</template>

<style scoped>
.return-editor { display: grid; gap: 10px; width: 100%; min-width: 0; scroll-margin-block: var(--header-offset, 60px) 16px; }
.return-editor label { font-weight: 600; }
.return-footer { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.return-footer span { font-size: var(--font-size-sm); }
.return-footer .actions { margin-left: auto; }
</style>
