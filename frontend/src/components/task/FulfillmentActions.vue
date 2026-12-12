<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import type { Schema } from '@/api/types'
import { confirmCompletion, openDispute, rejectCompletion, submitCompletion, withdrawProvider } from '@/api/task'
import { ApiError } from '@/api/http'
import { useAction } from '@/composables/useRequest'
import { fulfillmentActions, withdrawalCostsCredit } from '@/composables/task/taskState'
import { useSessionStore } from '@/stores/session'
import TextAndImagesDialog from './TextAndImagesDialog.vue'

const props = defineProps<{
  fulfillment: Schema<'TaskFulfillmentView'>
  proof?: Schema<'CompletionProofView'>
  rewardType?: Schema<'TaskView'>['rewardType']
}>()
const emit = defineEmits<{ updated: [] }>()
const session = useSessionStore()
const router = useRouter()
const { busy, run } = useAction()
const actions = computed(() => fulfillmentActions(props.fulfillment, session.identity?.id))
const hasAnyAction = computed(() => actions.value.submit || actions.value.confirm || actions.value.reject || actions.value.withdraw || actions.value.dispute)
const submission = ref(false)
const dispute = ref(false)
const reasons = { reject: '', withdraw: '' }

async function submit(description: string, files: File[]) {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  if (await run(() => submitCompletion(taskId, { description }, files), '交付凭证已提交')) {
    submission.value = false
    emit('updated')
  }
}

const pendingProof = computed<Schema<'ConfirmCompletionRequest'> | undefined>(() => {
  const { proof, fulfillment } = props
  if (!fulfillment.id || !proof?.id || proof.fulfillmentId !== fulfillment.id || proof.rejectedAt) return
  return { fulfillmentId: fulfillment.id, proofId: proof.id }
})

async function review(request: () => Promise<void>) {
  try {
    await request()
  } catch (error) {
    if (error instanceof ApiError && error.code === 'TASK_STATE_CONFLICT') {
      reasons.reject = ''
      emit('updated')
    }
    throw error
  }
}

async function confirm() {
  const taskId = props.fulfillment.taskId
  const target = pendingProof.value
  if (!taskId || !target) return
  try {
    await ElMessageBox.confirm(props.rewardType === 'ONLINE' ? '确认后任务完成，托管报酬将结算给接单者。' : '确认后任务完成，双方可互相评价。', '确认交付', {
      type: 'info', confirmButtonText: '确认验收', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => review(() => confirmCompletion(taskId, target)), props.rewardType === 'ONLINE' ? '已验收并结算报酬' : '任务已验收完成')) emit('updated')
}

async function reasonAction(action: 'reject' | 'withdraw') {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  const rejecting = action === 'reject'
  const target = pendingProof.value
  if (rejecting && !target) return
  const costsCredit = withdrawalCostsCredit(props.fulfillment.acceptedAt)
  let reason: string
  try {
    const result = await ElMessageBox.prompt(
      rejecting ? '请说明需要重交的具体内容。' : (costsCredit ? '本次退出将扣除 6 信用分。请填写退出原因。' : '目前仍在接单后 5 分钟冷静期内，退出不扣信用分；超过冷静期扣 6 分。'),
      rejecting ? '退回交付凭证' : '退出接单',
      {
        type: 'warning',
        inputType: 'textarea',
        inputValue: reasons[action],
        confirmButtonText: rejecting ? '退回重交' : costsCredit ? '退出并扣 6 分' : '确认退出',
        cancelButtonText: '取消',
        inputValidator: value => !!value?.trim() && value.trim().length <= 300 || '请输入 1～300 字原因'
      }
    )
    reason = result.value.trim()
    reasons[action] = reason
  } catch {
    return
  }
  if (!rejecting && !costsCredit && withdrawalCostsCredit(props.fulfillment.acceptedAt)) {
    const confirmed = await ElMessageBox.confirm('冷静期已结束，本次退出将扣除 6 信用分。', '退出接单', { confirmButtonText: '退出并扣 6 分', cancelButtonText: '继续任务', type: 'warning' }).then(() => true, () => false)
    if (!confirmed) return
  }
  const request = rejecting
    ? () => review(() => rejectCompletion(taskId, { ...target!, reason }))
    : () => withdrawProvider(taskId, { reason })
  if (await run(request, rejecting ? '已退回交付，等待接单者重交' : '已退出本次履约')) {
    reasons[action] = ''
    emit('updated')
  }
}

async function startDispute(reason: string, files: File[]) {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  await run(async () => {
    const result = await openDispute(taskId, { reason }, files)
    dispute.value = false
    if (result.id) await router.push({ name: 'dispute-detail', params: { disputeId: result.id } })
    else emit('updated')
  }, '已发起履约争议')
}
</script>

<template>
  <div v-if="hasAnyAction" class="fulfillment-action-stack">
    <el-button v-if="actions.submit" type="primary" class="full-btn" :loading="busy" @click="submission = true">提交交付凭证</el-button>
    <el-alert v-if="actions.confirm && !pendingProof" type="warning" :closable="false" title="未能读取待验凭证">
      <el-button link @click="emit('updated')">重新加载</el-button>
    </el-alert>
    <el-button v-if="actions.confirm && pendingProof" type="primary" class="full-btn" :loading="busy" @click="confirm">确认验收完成</el-button>
    <el-button v-if="actions.reject && pendingProof" class="full-btn" :disabled="busy" @click="reasonAction('reject')">退回重交</el-button>
    <el-button v-if="actions.withdraw" type="warning" plain class="full-btn" :disabled="busy" @click="reasonAction('withdraw')">退出接单</el-button>
    <el-button v-if="actions.dispute" type="danger" plain class="full-btn" :disabled="busy" @click="dispute = true">申请争议处理</el-button>
  </div>

  <TextAndImagesDialog v-model="submission" title="提交交付凭证" label="交付说明" :limit="1000" :busy="busy" @submit="submit" />
  <TextAndImagesDialog v-model="dispute" title="申请争议处理" notice="提交后暂停自动验收与结算，由管理员作出最终裁决。" label="争议原因" :limit="500" :busy="busy" @submit="startDispute" />
</template>

<style scoped>
.fulfillment-action-stack {
  display: grid;
  gap: 8px;
}

.full-btn {
  width: 100%;
  margin-left: 0;
}

.no-action-note {
  margin: 0;
}
</style>
