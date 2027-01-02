<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { announceChange } from '@/composables/tabChanges'
import { useBrowsing } from '@/stores/browsing'
import HelpTip from '@/components/shared/HelpTip.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { cancelTask, getTaskDetail, listApplications } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useAction, useRequest } from '@/composables/useRequest'
import { usePageTitle } from '@/composables/usePageTitle'
import {
  campusTimestamp,
  formatDateTime,
  formatDeadlineMoment,
  formatDeadlineStatus,
  formatRelativeTime
} from '@/composables/presentation'
import { canEditTask, settlementNote } from '@/composables/task/taskState'
import { cancellationReasons, taskCategories, taskStatuses } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import UnavailableContent from '@/components/shared/UnavailableContent.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FulfillmentPanel from '@/components/task/FulfillmentPanel.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskAgreement from '@/components/task/TaskAgreement.vue'
import TaskByline from '@/components/task/TaskByline.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{ taskId: string; embedded?: boolean }>()
const emit = defineEmits<{ loaded: [] }>()
const route = useRoute()
const router = useRouter()
const browsing = useBrowsing()
const id = computed(() => props.taskId)
const showNavigation = computed(() => !props.embedded && (!browsing.wide || route.name === 'task-candidates'))
const { data: task, loading, error, notFound, load } = useRequest<Schema<'TaskDetailView'>>()
usePageTitle(() => props.embedded ? undefined : task.value?.title)
const owner = computed(() => task.value?.myRole === 'REQUESTER')
const collaborating = computed(() => !!task.value?.myRole && !!task.value.providerId)
const canRepost = computed(() => owner.value && ['REJECTED', 'CANCELLED', 'COMPLETED'].includes(task.value?.status ?? ''))
const applicationMessage = ref('')
const { data: candidates, loading: looking, error: candidateError, load: loadCandidates } = useRequest<Schema<'TaskCandidateView'>[]>()
const canSeeCandidates = computed(() => owner.value && task.value?.matchingMode === 'APPLICATION')
const count = computed(() => task.value?.candidateCount ?? 0)

const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))

const recruiting = computed(() => task.value?.status === 'OPEN' && campusTimestamp(task.value.deadline) > now.value)
const choosing = computed(() => canSeeCandidates.value && recruiting.value)
const editable = computed(() => task.value && canEditTask(task.value, now.value))

const stateBadge = computed<{ label: string; tone: 'brand' | 'info' | 'success' | 'warning' | 'danger' | 'muted' } | undefined>(() => {
  const status = task.value?.status
  if (!status) return undefined
  if (status === 'OPEN') {
    return recruiting.value
      ? { label: '招募中', tone: 'brand' }
      : { label: '招募已截止', tone: 'warning' }
  }
  switch (status) {
    case 'IN_PROGRESS': return { label: '进行中', tone: 'info' }
    case 'COMPLETED': return { label: '已完成', tone: 'success' }
    case 'PENDING_REVIEW': return { label: '待审核，暂未公开', tone: 'warning' }
    case 'REJECTED': return { label: '未通过审核', tone: 'danger' }
    case 'CANCELLED': return { label: '已取消', tone: 'muted' }
    case 'PENDING_CONFIRMATION': return { label: '待验收', tone: 'info' }
    case 'DISPUTED': return { label: '平台处理中', tone: 'warning' }
    default: return { label: taskStatuses[status], tone: 'muted' }
  }
})

const recruitCountdown = computed(() => task.value?.deadline ? formatDeadlineStatus(task.value.deadline, now.value) : undefined)

const statusNotice = computed<{ tone: 'warning' | 'danger'; text: string } | undefined>(() => {
  const current = task.value
  if (!current) return undefined
  if ((current.status === 'OPEN' || current.status === 'PENDING_REVIEW') && campusTimestamp(current.deadline) <= now.value) {
    return { tone: 'warning', text: '招募已截止，系统将自动取消未接单的任务。' }
  }
  if (current.status === 'REJECTED' && current.rejectionReason) {
    return { tone: 'danger', text: current.rejectionReason }
  }
  return undefined
})

const refundResult = computed(() => {
  const current = task.value
  return owner.value && current?.escrowStatus === 'REFUNDED' ? settlementNote(current) : undefined
})

const overview = useTaskOverviewStore()
const { busy, run } = useAction()

async function cancel(rewrite = false) {
  const current = task.value
  if (!current?.id || !owner.value) return
  const taskId = current.id
  const withdraw = current.status === 'PENDING_REVIEW'
  const refund = current.escrowStatus === 'FROZEN' ? `${current.rewardAmount} 积分将退回你的账户。` : ''
  try {
    await ElMessageBox.confirm(
      '原任务将取消。' + refund + (rewrite ? '内容会复制到新任务中，退出编辑也无法恢复原任务。' : ''),
      withdraw ? '撤回待审任务' : '取消招募',
      { type: 'warning', confirmButtonText: rewrite ? '撤回并重新编辑' : withdraw ? '确认撤回' : '取消招募', cancelButtonText: '保留任务' }
    )
  } catch {
    return
  }
  const ok = await run(() => cancelTask(taskId), '任务已取消')
  if (ok) announceChange({ kind: 'task', taskId, action: 'updated' })
  if (id.value !== taskId) return
  if (ok && rewrite) {
    void overview.refresh()
    await router.push({ name: 'task-repost', params: { taskId } })
  } else afterUpdate()
}

function afterUpdate() {
  void overview.refresh()
}

function reloadCandidates() {
  return loadCandidates(() => listApplications(id.value))
}

function reload() {
  return load(() => getTaskDetail(id.value))
}

watch(() => overview.revision, reload, { immediate: true })
overview.deferWhileEditing(() => !!applicationMessage.value.trim())
watch(task, () => {
  if (choosing.value) void reloadCandidates()
  else emit('loaded')
})
watch(candidates, () => emit('loaded'))
</script>

<template>
  <UnavailableContent v-if="notFound" heading="这个任务已不可见" />
  <article v-else class="task-detail" :class="{ embedded }">
    <nav v-if="showNavigation" class="detail-bar" aria-label="任务导航">
      <BackLink v-if="task?.myRole || route.name === 'task-candidates'" :fallback="{ name: 'my-tasks' }" label="我的任务" />
      <BackLink v-else :fallback="{ name: 'discovery', query: { tab: 'tasks' } }" label="找任务" />
      <TaskOptions v-if="task && !owner && !collaborating" label="更多任务操作" :task-id="id" :task-title="task.title" :user-id="task.requesterId" :user-name="task.requesterName" user-label="举报发布人" />
    </nav>
    <LoadState skeleton="article" :loading="loading && !task" :error="error" @retry="reload">
      <FulfillmentPanel v-if="task && collaborating" :task="task" :now="now" @updated="afterUpdate" />
      <div v-else-if="task" class="reading">
        <header class="task-header">
          <div>
            <h1 class="task-title">{{ task.title }}</h1>
            <div class="task-meta">
              <span v-if="stateBadge" class="state-pill" :class="`state-pill--${stateBadge.tone}`">
                <span class="state-pill__dot" aria-hidden="true" />
                {{ stateBadge.label }}
              </span>
              <span v-if="task.status === 'CANCELLED' && task.cancellationReason">{{ cancellationReasons[task.cancellationReason] }}</span>
              <span v-if="task.category" class="category-chip">{{ taskCategories[task.category] }}</span>
              <time
                v-if="task.createdAt"
                :datetime="task.createdAt"
                :data-tip="`发布于 ${formatDateTime(task.createdAt)}`"
                class="meta-time tabular"
              >
                {{ formatRelativeTime(task.createdAt) }}发布
              </time>
              <AskAgent :label="task.title" :reference="{ type: 'task', taskId: id, termsVersion: task.termsVersion }" />
            </div>
          </div>
          <div class="reward">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" />
          </div>
        </header>
        <StatusBanner v-if="statusNotice" :tone="statusNotice.tone" :text="statusNotice.text" />
        <p v-if="refundResult">{{ refundResult }}</p>
        <div v-if="recruiting || owner && (canRepost || task.status === 'PENDING_REVIEW')" class="recruit">
          <div v-if="recruiting" class="dates tabular">
            <span>
              {{ task.matchingMode === 'DIRECT_ACCEPT' ? '直接接单' : owner ? '由我选人' : '需申请' }}
              <HelpTip v-if="choosing && count" label="修改任务" text="已有同学申请接单。如需修改，请取消招募后重新发布。" />
            </span>
            <span v-if="task.deadline">{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
            <span v-if="recruitCountdown?.urgent && !recruitCountdown.expired" class="urgent">{{ recruitCountdown.text }}</span>
          </div>
          <div v-if="owner" class="actions">
            <router-link v-if="editable" class="action-link" :to="{ name: 'task-edit', params: { taskId: id } }">编辑任务</router-link>
            <router-link v-if="canRepost" class="action-link" :to="{ name: 'task-repost', params: { taskId: id } }">
              {{ task.status === 'REJECTED' ? '修改后重新发布' : '再发类似任务' }}
            </router-link>
            <el-button v-if="task.status === 'PENDING_REVIEW'" :loading="busy" @click="cancel(true)">撤回并重新编辑</el-button>
            <TaskOptions v-if="recruiting || task.status === 'PENDING_REVIEW'" label="更多任务操作">
              <el-dropdown-item :disabled="busy" @click="cancel()">
                {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
              </el-dropdown-item>
            </TaskOptions>
          </div>
        </div>
        <LoadState skeleton="people" v-if="choosing" :loading="looking && !candidates" :error="candidateError" @retry="reloadCandidates">
          <TaskCandidates :task-id="id" :terms-version="task.termsVersion" :recruiting="recruiting"
            :items="candidates ?? []" @selected="afterUpdate" @refresh="afterUpdate" />
        </LoadState>
        <TaskAgreement :task="task" :folded="choosing && !!count" />
        <template v-if="!owner">
          <TaskByline class="requester" role="REQUESTER" public-task :user-id="task.requesterId"
            :name="task.requesterName" :reputation="task.requesterReputation">
            <ChatStartButton :peer-id="task.requesterId" :source="{ type: 'task', taskId: id }" />
            <TaskOptions v-if="!showNavigation" label="更多任务操作" :task-id="id" :task-title="task.title" :user-id="task.requesterId" :user-name="task.requesterName" user-label="举报发布人" />
          </TaskByline>
          <TaskMatchingActions v-model:message="applicationMessage" :task="task" :recruiting="recruiting" @updated="afterUpdate" />
        </template>
      </div>
    </LoadState>
  </article>
</template>

<style scoped>
.task-detail { min-width: 0; overflow-wrap: anywhere; container-type: inline-size; }
.detail-bar, .task-header, .recruit, .dates {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px 18px;
}
.detail-bar { margin-bottom: 20px; }
.detail-bar :deep(.crumb-back) { margin-left: -8px; }
.reading { display: grid; grid-template-columns: minmax(0,1fr); gap: 24px; }
.reading p { margin: 0; }
.task-header { align-items: start; }
.task-header > div:first-child { min-width: 0; }
.task-meta { margin-top: 9px; }
.reward { flex: none; max-width: 38%; text-align: right; font-size: var(--font-size-sm); color: var(--color-text-muted); }
.reward :deep(.reward-text) { display: block; font-size: 1rem; }
.reward :deep(.reward-text strong) { font-size: 1.7rem; }
.recruit, .dates { flex-wrap: wrap; font-size: var(--font-size-sm); }
.dates { justify-content: start; color: var(--color-text-secondary); }
.urgent { color: var(--color-warning-text); }
.requester { border-top: 1px solid var(--color-divider); padding: 24px 0 0; }
.task-detail :deep(.ask-agent:not(:hover)) { color: var(--color-text-muted); }
.embedded .reward :deep(.reward-text strong) { font-size: 1.375rem; }
.embedded .task-title { font-size: 1.375rem; }
.embedded .reading { gap: 18px; }

.task-title {
  margin: 0;
  font-size: clamp(1.375rem, 2.2vw, 1.625rem);
  font-weight: 750;
  line-height: 1.35;
  letter-spacing: -0.025em;
  color: var(--color-text);
  text-wrap: balance;
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 10px;
  font-size: var(--font-size-xs);
}

.state-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-weight: 650;
  line-height: 1.4;
}

.state-pill__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.state-pill--brand {
  color: var(--color-brand);
  background: var(--color-brand-soft);
}

.state-pill--info {
  color: var(--color-info-text);
  background: var(--color-info-bg);
}

.state-pill--success {
  color: var(--color-success-text);
  background: var(--color-success-bg);
}

.state-pill--warning {
  color: var(--color-warning-text);
  background: var(--color-warning-bg);
}

.state-pill--danger {
  color: var(--color-danger-text);
  background: var(--color-danger-bg);
}

.state-pill--muted {
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
}

.category-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-weight: 600;
  line-height: 1.4;
}

.meta-time {
  color: var(--color-text-muted);
  margin-left: 2px;
}

@container (max-width: 560px) {
  .detail-bar { margin-bottom: 14px; }
  .reading { gap: 16px; }
  .requester { padding-top: 16px; }
  .task-header { flex-wrap: wrap; }
  .task-title { font-size: 1.25rem; text-wrap: wrap; }
  .reward { max-width: 100%; display: flex; flex-wrap: wrap; align-items: center; gap: 4px 10px; text-align: left; }
  .reward :deep(.reward-text strong) { font-size: 1.25rem; }
}
</style>
