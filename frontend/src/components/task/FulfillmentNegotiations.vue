<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import type { Schema } from '@/api/types'
import { ApiError } from '@/api/http'
import { handleNegotiation, proposeNegotiation } from '@/api/task'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import { deliveryLimit, deliveryTimeError, fulfillmentActions, releaseEffect } from '@/composables/task/taskState'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import NegotiationSummary from './NegotiationSummary.vue'

type Proposal = Schema<'ProposeNegotiationRequest'>
type Decision = Schema<'HandleNegotiationRequest'>
const props = defineProps<{
  fulfillment: Schema<'TaskFulfillmentView'>
  task: Schema<'PublicTaskSummary'>
  items?: Schema<'NegotiationView'>[]
  now: number
}>()
const emit = defineEmits<{ updated: [] }>()
const route = useRoute()
const session = useSessionStore()
const { busy, run } = useAction()
const active = computed(() => fulfillmentActions(props.fulfillment, session.identity?.id).negotiate)
const pending = computed(() => props.items?.find(item => item.status === 'PENDING'))
const selected = computed(() => props.items?.find(item => item.id === Number(route.query.negotiation) && item.status !== 'PENDING'))
const limit = computed(() => deliveryLimit(props.task.createdAt))
const canExtend = computed(() => Math.max(props.now, campusTimestamp(props.fulfillment.deliveryDeadline))
  < Math.floor(limit.value / 60_000) * 60_000)
const releaseNote = computed(() => '请先核对实物交接。招募截止为 ' + formatDateTime(props.task.deadline)
  + '，现在同意将' + releaseEffect(props.task, props.now) + '。双方信用不变，本次不能互评。')
const mode = ref<Proposal['kind'] | 'REJECT'>()
const reason = ref('')
const proposed = ref<string>()
const error = ref('')
const labels = { EXTEND: '申请延期', RELEASE: '申请解除合作', REJECT: '拒绝申请' }
const title = computed(() => mode.value ? labels[mode.value] : '')

watch(() => pending.value?.id, () => { mode.value = undefined })

watch(() => pending.value?.expiresAt, (expiry, _, onCleanup) => {
  if (!expiry) return
  const timeout = window.setTimeout(() => emit('updated'), Math.max(1000, campusTimestamp(expiry) - Date.now() + 1000))
  onCleanup(() => window.clearTimeout(timeout))
}, { immediate: true })

function open(value: NonNullable<typeof mode.value>) {
  reason.value = ''
  proposed.value = undefined
  error.value = ''
  mode.value = value
}

async function update(action: () => Promise<unknown>, message: string) {
  if (await run(async () => {
    try {
      await action()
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
  const { taskId, id } = props.fulfillment
  const request = pending.value
  if (!taskId || !id || !request?.id) return
  if (action === 'ACCEPT') {
    const message = request.kind === 'EXTEND'
      ? '同意后，交付截止将改为 ' + formatDateTime(request.proposedDeadline) + '。'
      : releaseNote.value
    try {
      await ElMessageBox.confirm(message, request.kind === 'EXTEND' ? '同意延期' : '同意解除合作', {
        confirmButtonText: '确认同意', cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  const data: Decision = { action, rejectionReason: action === 'REJECT' ? reason.value.trim() || undefined : undefined }
  await update(() => handleNegotiation(taskId, id, request.id!, data), {
    ACCEPT: '已同意申请', WITHDRAW: '已撤回申请', REJECT: '已拒绝申请'
  }[action])
}

function submit() {
  const { taskId, id, deliveryDeadline } = props.fulfillment
  const kind = mode.value
  if (!taskId || !id || !kind) return
  if (kind === 'REJECT') return decide('REJECT')
  const input = reason.value.trim()
  error.value = kind === 'EXTEND' ? deliveryTimeError(proposed.value, deliveryDeadline, props.task.createdAt) ?? '' : ''
  if (!error.value && !input) error.value = '请填写申请原因'
  if (error.value) return
  const data: Proposal = { kind, reason: input, proposedDeadline: kind === 'EXTEND' ? proposed.value : undefined }
  return update(() => proposeNegotiation(taskId, id, data), '已发出申请，等待对方答复')
}

function initiator(user?: number) {
  if (user === session.identity?.id) return '我'
  return user === props.fulfillment.requesterId ? props.fulfillment.requesterName || '发布者' : props.fulfillment.providerName || '接单者'
}
</script>

<template>
  <section v-if="selected" class="negotiation">
    <NegotiationSummary :item="selected" :initiator="initiator(selected.initiatorId)" />
  </section>
  <section v-if="active && pending" class="negotiation">
    <NegotiationSummary :item="pending" :initiator="initiator(pending.initiatorId)" />
    <p v-if="pending.kind === 'RELEASE'">{{ releaseNote }}</p>
    <p class="muted">答复前仍按原期限交付。提交凭证或发起争议后，申请自动失效。</p>
    <div class="actions">
      <el-button v-if="pending.initiatorId === session.identity?.id" :disabled="busy" @click="decide('WITHDRAW')">撤回申请</el-button>
      <template v-else>
        <el-button type="primary" :loading="busy" @click="decide('ACCEPT')">同意{{ pending.kind === 'EXTEND' ? '延期' : '解除合作' }}</el-button>
        <el-button :disabled="busy" @click="open('REJECT')">拒绝</el-button>
      </template>
    </div>
  </section>
  <div v-else-if="active" class="actions">
    <el-button v-if="canExtend" plain @click="open('EXTEND')">申请延期</el-button>
    <el-button plain @click="open('RELEASE')">申请解除合作</el-button>
  </div>
  <el-dialog :model-value="!!mode" :title="title" width="min(94vw, 480px)" append-to-body destroy-on-close
    :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy" @close="mode = undefined">
    <el-form label-position="top" :disabled="busy" @submit.prevent="submit">
      <template v-if="mode === 'EXTEND'">
        <p>当前截止 {{ formatDateTime(fulfillment.deliveryDeadline) }}，最晚可延至 {{ formatDateTime(new Date(limit).toISOString()) }}。</p>
        <el-form-item label="提议的交付截止（北京时间）" required>
          <el-date-picker v-model="proposed" type="datetime" format="YYYY-MM-DD HH:mm" value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择新的交付时间" :disabled-date="(date: Date) => date.getTime() > limit || date.getTime() + 86400000 <= Math.max(now, campusTimestamp(fulfillment.deliveryDeadline))" />
        </el-form-item>
      </template>
      <p v-else-if="mode === 'RELEASE'">{{ releaseNote }}</p>
      <el-form-item :label="mode === 'REJECT' ? '拒绝理由（选填）' : '申请原因'" :required="mode !== 'REJECT'">
        <el-input v-model="reason" type="textarea" :rows="3" maxlength="300" show-word-limit />
      </el-form-item>
      <p v-if="mode !== 'REJECT'" class="muted">申请最多保留 24 小时{{ mode === 'EXTEND' ? '，提议时间更早时以该时间为准' : '' }}。对方同意前，原约定继续有效。</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="actions">
        <el-button @click="mode = undefined">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="busy">{{ mode === 'REJECT' ? '确认拒绝' : '提交申请' }}</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>

<style scoped>
.negotiation { display: grid; gap: 10px; padding: 16px; background: var(--el-color-primary-light-9); border-radius: 10px; }
.el-form p { line-height: 1.6; margin: 0 0 16px; }
[role=alert] { color: var(--el-color-danger); }
.el-form .actions { justify-content: flex-end; }
</style>
