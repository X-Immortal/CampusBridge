<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { confirmCompletion, openDispute, rejectCompletion } from '@/api/task'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'
import { taskActions, resubmissionDeadline } from '@/composables/task/taskState'
import { formatDateTime } from '@/composables/presentation'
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
let rejectReason = ''

const pendingProof = computed<Schema<'ConfirmCompletionRequest'> | undefined>(() => {
  const { proof, task } = props
  if (!task.id || !proof?.id || proof.taskId !== task.id || proof.rejectedAt) return
  return { proofId: proof.id }
})

async function submitAction(request: () => Promise<unknown>) {
  try {
    await request()
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) {
      const message = dispute.value ? '任务状态已变化，请核对最新进度。' : '任务或凭证已变化，请核对最新交付。'
      dispute.value = false
      rejectReason = ''
      emit('updated')
      throw new Error(message)
    }
    throw error
  }
}

async function confirm() {
  const taskId = props.task.id
  const target = pendingProof.value
  if (!taskId || !target) return
  try {
    await ElMessageBox.confirm(props.task.rewardType === 'ONLINE' ? '确认后任务完成，托管报酬将结算给接单者。' : '确认后任务完成，双方可互相评价。', '确认交付', {
      type: 'info', confirmButtonText: '确认验收', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => submitAction(() => confirmCompletion(taskId, target)), props.task.rewardType === 'ONLINE' ? '已验收并结算报酬' : '任务已验收完成')) emit('updated')
}

async function reject() {
  const taskId = props.task.id
  const target = pendingProof.value
  if (!taskId || !target || !props.remainingReturns) return
  const due = formatDateTime(resubmissionDeadline(props.task.deliveryDeadline))
  try {
    const result = await ElMessageBox.prompt(
      '还可退回 ' + props.remainingReturns + ' 次。现在退回，补交截止约为 ' + due + '。请说明需要补交的内容。',
      '退回补交',
      {
        inputType: 'textarea', inputValue: rejectReason,
        confirmButtonText: '确认退回', cancelButtonText: '取消',
        inputValidator: value => !!value?.trim() && value.trim().length <= 300 || '请输入 1～300 字原因'
      }
    )
    rejectReason = result.value.trim()
  } catch {
    return
  }
  const request = () => submitAction(() => rejectCompletion(taskId, { ...target, reason: rejectReason }))
  if (await run(request, '已退回交付，等待接单者补交')) {
    rejectReason = ''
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
  actions, busy,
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
    <template v-else>
      <el-button v-if="remainingReturns" :disabled="busy" @click="reject">退回补交</el-button>
      <el-button v-else :disabled="busy" @click="dispute = true">发起争议</el-button>
      <el-button type="primary" :loading="busy" @click="confirm">确认验收</el-button>
    </template>
  </template>
  <TextAndImagesDialog v-model="dispute" title="发起争议" submit-label="提交争议" notice="提交后暂停自动验收与结算，由管理员作出最终裁决。" label="争议原因" :limit="500" :busy="busy" @submit="startDispute" />
</template>
