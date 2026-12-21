<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange } from '@/composables/tabChanges'
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { computed, nextTick, ref, useTemplateRef, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { confirmCompletion, openDispute, rejectCompletion } from '@/api/task'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'
import { taskActions, resubmissionDeadline, disputePause } from '@/composables/task/taskState'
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
  const taskId = props.task.id
  try {
    await request()
    if (taskId) announceChange({ kind: 'task', taskId, action: 'updated' })
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) {
      const message = error.code === 'INSUFFICIENT_POINTS' || error.code === 'DISPUTE_ALREADY_EXISTS'
        ? error.message : '任务状态已更新，请查看最新进度。'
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
    ? '验收后任务完成，' + reward + '将转给' + (providerName || '接单人') + '。'
    : '验收后任务完成，双方可互相评价。'
  try {
    await ElMessageBox.confirm(message, '确认验收？', {
      confirmButtonText: '确认验收', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (props.task.id !== taskId || pendingProof.value?.proofId !== target.proofId || !actions.value.confirm) return
  if (await run(() => submitAction(() => confirmCompletion(taskId, target)), rewardType === 'ONLINE' ? '已验收并结算报酬' : '验收通过，任务已完成')) {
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
  if (await run(request, '已退回，等待对方补交')) {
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
  }, '已申请平台介入')
}
defineExpose({
  actions, busy, returning, dispute, hasReason: computed(() => !!rejectReason.value.trim()),
  openDispute: () => { dispute.value = true }
})
</script>

<template>
  <el-button v-if="actions.submit" :type="negotiating ? 'default' : 'primary'" :disabled="busy" @click="emit('compose')">
    {{ proof?.rejectedAt ? '重新提交' : '我已完成' }}
  </el-button>
  <template v-if="actions.confirm">
    <StatusBanner v-if="!pendingProof" tone="warning" text="暂时无法加载这次提交的内容">
      <el-button link @click="emit('updated')">重新加载</el-button>
    </StatusBanner>
    <form v-else-if="returning" ref="editor" class="return-editor" @submit.prevent="reject" @keydown.esc.stop="!busy && toggleReturn()">
      <label for="return-reason">退回原因</label>
      <LimitedInput id="return-reason" v-model="rejectReason" aria-required="true" type="textarea" :rows="3" maxlength="300"
        :disabled="busy" />
      <div class="return-footer">
        <ActionWarning>还可退回 {{ remainingReturns }} 次，补交截止约为 {{ formatDateTime(resubmissionDeadline(task.deliveryDeadline, now)) }}</ActionWarning>
        <div class="actions">
          <el-button :disabled="busy" @click="toggleReturn">收起</el-button>
          <el-button type="primary" :disabled="!rejectReason.trim()" :loading="busy" native-type="submit">确认退回</el-button>
        </div>
      </div>
    </form>
    <template v-else>
      <el-button v-if="remainingReturns" ref="returnButton" :disabled="busy"
        :aria-expanded="returning" @click="toggleReturn">{{ rejectReason.trim() ? '继续填写退回原因' : '退回修改' }}</el-button>
      <el-button v-else :disabled="busy" @click="dispute = true">申请平台介入</el-button>
      <el-button type="primary" :loading="busy" @click="confirm">确认验收</el-button>
    </template>
  </template>
  <TextAndImagesDialog
    v-model="dispute" title="申请平台介入" submit-label="提交申请" label="问题描述"
    :help="'每项任务只能申请一次平台介入。' + disputePause(task) + '平台作出决定前，双方都可以补充材料。'"
    :warning="negotiating ? '提交后，当前的取消申请会失效。' : undefined"
    :limit="500" :busy="busy" @submit="startDispute"
  />
</template>

<style scoped>
.return-editor { display: grid; gap: 10px; width: 100%; min-width: 0; scroll-margin-block: var(--header-offset, 60px) 16px; }
.return-editor label { font-weight: 600; }
.return-footer { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.return-footer .actions { margin-left: auto; }
</style>
