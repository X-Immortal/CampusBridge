<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import type { Schema } from '@/api/types'
import { confirmCompletion, openDispute, rejectCompletion, submitCompletion, withdrawProvider } from '@/api/task'
import { useAction } from '@/composables/useRequest'
import { fulfillmentActions } from '@/composables/task/taskState'
import { useSessionStore } from '@/stores/session'
import TextAndImagesDialog from './TextAndImagesDialog.vue'

const props = defineProps<{ fulfillment: Schema<'TaskFulfillmentView'> }>()
const emit = defineEmits<{ updated: [] }>()
const session = useSessionStore()
const router = useRouter()
const { busy, run } = useAction()
const actions = computed(() => fulfillmentActions(props.fulfillment, session.identity?.id))
const hasAnyAction = computed(() => actions.value.submit || actions.value.confirm || actions.value.reject || actions.value.withdraw || actions.value.dispute)
const submission = ref(false)
const dispute = ref(false)

async function submit(description: string, files: File[]) {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  if (await run(() => submitCompletion(taskId, { description }, files), '交付凭证已提交')) {
    submission.value = false
    emit('updated')
  }
}

async function confirm() {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  try {
    await ElMessageBox.confirm('确认验收后将立即完成任务并结算托管积分。', '确认交付', {
      type: 'info', confirmButtonText: '确认验收', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (await run(() => confirmCompletion(taskId), '已确认交付并结算')) emit('updated')
}

async function reasonAction(action: 'reject' | 'withdraw') {
  const taskId = props.fulfillment.taskId
  if (!taskId) return
  const rejecting = action === 'reject'
  let reason: string
  try {
    const result = await ElMessageBox.prompt(
      rejecting ? '请说明需要重交的具体内容。' : '请填写退出原因。接单超过 5 分钟冷静期后退出将扣除 6 信用分。',
      rejecting ? '退回交付凭证' : '退出当前履约',
      {
        type: 'warning',
        inputType: 'textarea',
        confirmButtonText: rejecting ? '确认退回' : '确认退出',
        cancelButtonText: '取消',
        inputValidator: value => !!value?.trim() && value.trim().length <= 300 || '请输入 1～300 字原因'
      }
    )
    reason = result.value.trim()
  } catch {
    return
  }
  const request = () => rejecting ? rejectCompletion(taskId, { reason }) : withdrawProvider(taskId, { reason })
  if (await run(request, rejecting ? '已退回交付，等待接单者重交' : '已退出本次履约')) emit('updated')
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
    <el-button v-if="actions.confirm" type="primary" class="full-btn" :loading="busy" @click="confirm">确认验收完成</el-button>
    <el-button v-if="actions.reject" class="full-btn" :disabled="busy" @click="reasonAction('reject')">退回重交</el-button>
    <el-button v-if="actions.withdraw" type="warning" plain class="full-btn" :disabled="busy" @click="reasonAction('withdraw')">退出履约</el-button>
    <el-button v-if="actions.dispute" type="danger" plain class="full-btn" :disabled="busy" @click="dispute = true">发起履约争议</el-button>
  </div>
  <p v-else class="muted no-action-note">当前状态暂无可执行的操作。</p>
  <TextAndImagesDialog v-model="submission" title="提交交付凭证" label="交付说明" :limit="1000" :busy="busy" @submit="submit" />
  <TextAndImagesDialog v-model="dispute" title="发起履约争议" label="争议原因" :limit="500" :busy="busy" @submit="startDispute" />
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
