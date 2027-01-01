<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange } from '@/composables/tabChanges'
import TaskExcerpt from './TaskExcerpt.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRoute } from 'vue-router'
import type { Result, Schema } from '@/api/types'
import { acceptDirect, createApplication, pageMyApplications, withdrawApplication } from '@/api/task'
import { ApiError } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { applicationStatuses } from '@/constants/task'
import { formatDeadlineMoment } from '@/composables/presentation'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

const props = defineProps<{ task: Schema<'TaskDetailView'>; recruiting: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const route = useRoute()
const session = useSessionStore()
const { busy, run } = useAction()
const { data, loading, error, load } = useRequest<Result<'pageMyApplications'>>()
const applying = ref(false)
const applyMessage = defineModel<string>('message', { required: true })
const applyError = ref('')
const { confirmDiscard } = useUnsavedChanges(() => !!applyMessage.value.trim(), () => busy.value && applying.value)

const ownApplication = computed(() => {
  const item = data.value?.items?.[0]
  return item?.task?.id === props.task.id && item?.application?.applicantId === session.identity?.id
    ? item?.application : undefined
})
const pending = computed(() => ownApplication.value?.status === 'PENDING')
const mayApply = computed(() => (!loading.value || !!data.value) && !error.value && !pending.value && ownApplication.value?.status !== 'ACCEPTED')

function reloadApplications() {
  const taskId = props.task.id
  if (taskId && session.identity && props.task.matchingMode === 'APPLICATION') {
    return load(() => pageMyApplications({ taskId, size: 1 }))
  }
}

function updated(taskId: number) {
  announceChange({ kind: 'task', taskId, action: 'updated' })
  emit('updated')
}

function refreshOnConflict(error: unknown): never {
  if (error instanceof ApiError && (error.status === 403 || error.status === 409)) {
    emit('updated')
    if (error.status === 409) throw new Error('任务或申请已更新，请重新核对任务要求。')
  }
  throw error
}

async function take() {
  const { id, termsVersion } = props.task
  if (!id || !termsVersion || !props.recruiting) return
  const deadline = props.task.deliveryDeadline
  const title = deadline ? '请在 ' + formatDeadlineMoment(deadline) + ' 前交付' : '确认接单？'
  try {
    await ElMessageBox.confirm('接单后任务立即开始，取消任务需要双方同意。', title, {
      confirmButtonText: '立即接单', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (props.task.id !== id || props.task.termsVersion !== termsVersion || !props.recruiting) return
  if (await run(() => acceptDirect(id, { termsVersion }).catch(refreshOnConflict), '已接单')) updated(id)
}

function startApply() {
  applying.value = true
  applyError.value = ''
}

async function cancelApply() {
  if (!await confirmDiscard()) return
  applying.value = false
  applyMessage.value = ''
  applyError.value = ''
}

async function submitApply() {
  const { id, termsVersion } = props.task
  if (!id || !termsVersion || !props.recruiting) return
  const message = applyMessage.value.trim()
  if (!message || message.length > 300) {
    applyError.value = '请输入 1～300 字申请留言'
    return
  }
  applyError.value = ''
  if (await run(() => createApplication(id, { message, termsVersion }).catch(refreshOnConflict), '申请已提交')) {
    applying.value = false
    applyMessage.value = ''
    updated(id)
  }
}

async function withdraw() {
  const id = ownApplication.value?.id
  const taskId = props.task.id
  if (!id || !taskId) return
  if (await run(() => withdrawApplication(id).catch(refreshOnConflict), '申请已撤回')) updated(taskId)
}

watch(() => props.task, (current, previous) => {
  if (previous?.matchingMode !== current.matchingMode) {
    data.value = undefined
    applying.value = !!applyMessage.value && current.matchingMode === 'APPLICATION'
  }
  void reloadApplications()
}, { immediate: true })
</script>

<template>
  <div v-if="recruiting || ownApplication || error || applyMessage" class="matching-actions">
    <template v-if="recruiting">
      <router-link
        v-if="!session.identity"
        class="action-cta action-cta--primary"
        :to="{ name: 'login', query: { redirect: route.fullPath } }"
      >
        登录后{{ task.matchingMode === 'APPLICATION' ? '申请接单' : '直接接单' }}
      </router-link>
      <router-link
        v-else-if="!session.identity.verified"
        :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }"
        class="action-cta action-cta--subtle"
      >
        完成校园实名后可接单
      </router-link>
      <el-button
        v-else-if="task.matchingMode === 'DIRECT_ACCEPT'"
        type="primary" size="large" class="full-btn" :loading="busy" @click="take"
      >直接接单</el-button>
      <template v-else-if="task.matchingMode === 'APPLICATION' && mayApply">
        <el-button
          v-if="!applying"
          type="primary"
          size="large"
          class="full-btn"
          :loading="busy"
          @click="startApply"
        >
          {{ ownApplication ? '重新申请' : '申请接单' }}
        </el-button>
        <form v-else class="apply-box" @submit.prevent="submitApply">
          <div>
            <label for="application-message">申请留言</label>
            <HelpTip label="申请接单" text="可以写下你的时间安排和相关经验。发布人选中你后，任务立即开始。之后取消任务需要双方同意。" />
          </div>
          <LimitedInput
            id="application-message"
            v-model="applyMessage"
            type="textarea"
            :rows="4"
            maxlength="300"
            :disabled="busy"
          />
          <p v-if="applyError" class="apply-box__error">{{ applyError }}</p>
          <div class="apply-box__actions">
            <el-button :disabled="busy" @click="cancelApply">取消</el-button>
            <el-button type="primary" native-type="submit" :loading="busy">提交申请</el-button>
          </div>
        </form>
      </template>
    </template>

    <div v-if="applyMessage && (!recruiting || task.matchingMode !== 'APPLICATION' || !mayApply)" class="application-note">
      <p>未提交的申请留言</p>
      <p class="preserve-lines">{{ applyMessage }}</p>
      <el-button link @click="cancelApply">放弃留言</el-button>
    </div>
    <div v-if="session.identity && ownApplication && (!applying || !mayApply)" class="application-card">
      <div class="application-state">
        <span class="application-state__label">{{ route.name === 'my-tasks' ? '最近一次申请' : '我的申请' }}</span>
        <AskAgent :label="task.title" :reference="{ type: 'application', taskId: task.id, applicationId: ownApplication.id }" />
        <DisplayLabel :value="ownApplication.status" :labels="applicationStatuses" />
      </div>
      <TaskExcerpt v-if="ownApplication.message" :text="ownApplication.message" label="申请留言" :lines="3" />
      <el-popconfirm
        v-if="pending"
        title="确认撤回本次接单申请？" :width="240" hide-icon
        confirm-button-text="撤回"
        cancel-button-text="取消"
        confirm-button-type="danger"
        @confirm="withdraw"
      >
        <template #reference>
          <el-button class="full-btn" :loading="busy">撤回申请</el-button>
        </template>
      </el-popconfirm>
    </div>

    <StatusBanner v-if="error" tone="danger" :text="error">
      <el-button link type="primary" @click="reloadApplications">重试</el-button>
    </StatusBanner>
  </div>
</template>

<style scoped>
.matching-actions {
  display: grid;
  gap: 10px;
  min-width: 0;
  width: 100%;
}

.matching-actions:empty {
  display: none;
}

.full-btn {
  width: 100%;
  margin-left: 0;
}

.action-cta {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  min-height: 40px;
  padding: 0 16px;
  border-radius: var(--radius-control);
  font-size: var(--font-size-base);
  font-weight: 600;
  transition: background-color var(--transition-fast), border-color var(--transition-fast), color var(--transition-fast);
}

.action-cta--primary {
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  box-shadow: var(--shadow-btn);
}

.action-cta--primary:hover {
  background: var(--color-brand-hover);
}

.action-cta--subtle {
  background: var(--color-surface);
  color: var(--color-brand);
  border: 1px solid var(--color-brand-border);
}

.action-cta--subtle:hover {
  background: var(--color-brand-soft);
}

.apply-box {
  min-width: 0;
  display: grid;
  gap: 8px;
}

.apply-box__error {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-danger-text);
}

.apply-box__actions {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 8px;
}

.apply-box__actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.application-card {
  display: grid;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.application-state {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.application-state__label {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}

.application-note p {
  margin: 8px 0 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.65;
}
</style>
