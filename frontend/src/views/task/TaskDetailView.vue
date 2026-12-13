<script setup lang="ts">
import ReviewReason from '@/components/shared/ReviewReason.vue'
import BackLink from '@/components/shared/BackLink.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Clock3, Lock, MapPin } from '@lucide/vue'
import { getTaskDetail, listApplications } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { campusTimestamp, formatDeadlineMoment } from '@/composables/presentation'
import { matchingModes, taskStatuses } from '@/constants/task'
import TaskReward from '@/components/task/TaskReward.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'

const route = useRoute()
const router = useRouter()
const candidatesPage = computed(() => route.name === 'task-candidates')
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskListItemView'>>()
const owner = computed(() => !!session.identity && task.value?.requesterId === session.identity.id)
const participant = computed(() => owner.value || (!!session.identity && task.value?.providerId === session.identity.id))
const { data: candidates, loading: looking, error: candidateError, load: loadCandidates } = useRequest<Schema<'TaskCandidateView'>[]>()
const canSeeCandidates = computed(() => owner.value && task.value?.matchingMode === 'APPLICATION')
const count = computed(() => candidates.value?.filter(item => item.status === 'PENDING' && item.verified).length ?? 0)
const previousPath = computed(() => {
  void route.fullPath
  const back = router.options.history.state.back
  return typeof back === 'string' ? router.resolve(back).path : undefined
})
const fromOrder = computed(() => previousPath.value === '/fulfillments/' + task.value?.currentFulfillmentId)
const showOriginal = computed(() => candidatesPage.value && canSeeCandidates.value
  && previousPath.value && previousPath.value !== '/tasks/' + id.value)
const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))
const recruiting = computed(() => task.value?.status === 'OPEN' && campusTimestamp(task.value.deadline) > now.value)
const status = computed(() => {
  if (task.value?.status === 'OPEN' && !recruiting.value) return '招募已截止'
  return task.value?.status && taskStatuses[task.value.status]
})

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  const online = owner.value && task.value?.rewardType === 'ONLINE'
  const frozen = online ? '托管的 ' + task.value?.rewardAmount + ' 积分仍在冻结中。' : ''
  const refund = online ? '托管积分已退回可用余额。' : ''
  switch (task.value?.status) {
    case 'OPEN':
      if (recruiting.value) return undefined
      return { tone: 'warning', text: '招募已截止。' + (owner.value ? frozen + '系统发出提醒满 24 小时后，仍未接单的任务将自动取消。' + (online ? '取消时退回积分。' : '') : '') }
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: '任务已提交审核，暂未公开。可在“我的任务 · 我发布的”查看结果。' + frozen }
    case 'REJECTED':
      return { tone: 'danger', text: '任务未通过审核。' + refund + '可用“再发一个类似任务”修改后重新提交。' }
    case 'CANCELLED':
      return { tone: 'info', text: '任务已取消。' + refund }
    case 'TERMINATED':
      return { tone: 'info', text: '该任务已终止，不再继续履约或招募。' }
    default:
      return undefined
  }
})

const overview = useTaskOverviewStore()

function afterUpdate() {
  void overview.refresh()
  void reload()
}

function reloadCandidates() {
  return loadCandidates(() => listApplications(id.value))
}

async function reload() {
  task.value = undefined
  candidates.value = undefined
  await load(() => getTaskDetail(id.value))
  if (canSeeCandidates.value) void reloadCandidates()
}

async function selected() {
  const original = id.value
  void overview.refresh()
  await reload()
  const fulfillmentId = task.value?.currentFulfillmentId
  if (id.value === original && fulfillmentId && candidatesPage.value) {
    await router.replace({ name: 'fulfillment-detail', params: { fulfillmentId } })
  }
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="page-article stack task-detail">
    <nav class="detail-crumb" aria-label="任务导航">
      <BackLink :fallback="candidatesPage ? { name: 'task-detail', params: { taskId: id } } : { name: 'home', query: { view: 'tasks' } }"
        :label="candidatesPage ? '原任务' : '找任务'" />
      <span class="muted">{{ candidatesPage && canSeeCandidates ? '申请人' : '任务详情' }}</span>
      <template v-if="task">
        <router-link v-if="showOriginal" class="right action-link" :to="{ name: 'task-detail', params: { taskId: id } }">原任务</router-link>
        <TaskMatchingActions v-if="owner && !candidatesPage" class="right" :task="task" :recruiting="recruiting" @updated="afterUpdate" />
        <div v-else-if="!owner" class="right"><ReportButton target-type="TASK" :target-id="id" label="举报任务" /></div>
      </template>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="task" :key="id" class="paper-surface offer">
        <h1>{{ task.title }}</h1>
        <template v-if="candidatesPage && canSeeCandidates">
          <div class="facts">
            <span>{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
            <span v-if="task.deliveryDeadline">{{ formatDeadlineMoment(task.deliveryDeadline) }} 前交付</span>
          </div>
          <LoadState :loading="looking" :error="candidateError" @retry="reloadCandidates">
            <TaskCandidates :task-id="id" :recruiting="recruiting" :items="candidates ?? []" @selected="selected" @refresh="afterUpdate" />
          </LoadState>
          <router-link v-if="task.currentFulfillmentId" class="action-link" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }">
            查看本次协作 <ArrowRight :size="15" />
          </router-link>
        </template>
        <template v-else>
          <div class="facts price">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" large />
            <span v-if="task.matchingMode">{{ task.matchingMode === 'APPLICATION' ? '由发布者选人' : matchingModes[task.matchingMode] }}</span>
            <span v-if="!recruiting && !statusNotice">{{ status }}</span>
          </div>
          <p v-if="task.rewardDescription" class="preserve-lines">{{ task.rewardDescription }}</p>
          <div v-if="statusNotice" class="status-banner" :class="'status-banner--' + statusNotice.tone">
            <div>{{ statusNotice.text }}<ReviewReason v-if="owner && task.status === 'REJECTED'" type="TASK" :id="id" /></div>
          </div>
          <div v-if="participant && task.currentFulfillmentId && !fromOrder" class="facts current">
            <span>{{ owner ? task.providerName : task.requesterName }}</span>
            <router-link class="paper-action paper-action--primary" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }">
              {{ task.status === 'IN_PROGRESS' ? '进入本次协作' : '查看本次协作' }} <ArrowRight :size="15" />
            </router-link>
          </div>
          <div class="facts logistics">
            <span v-if="task.campus || task.location || task.deliveryLocation">
              <MapPin :size="16" />{{ [task.campus, task.location].filter(Boolean).join(' · ') }}
              <template v-if="task.deliveryLocation"><ArrowRight :size="15" />{{ task.deliveryLocation }}</template>
            </span>
            <span v-if="task.deliveryDeadline"><Clock3 :size="16" />{{ formatDeadlineMoment(task.deliveryDeadline) }} 前交付{{ task.currentFulfillmentId ? '（原定）' : '' }}</span>
          </div>
          <p class="preserve-lines">{{ task.description }}</p>
          <section><h2>验收要求</h2><p class="preserve-lines">{{ task.completionStandard }}</p>
            <span v-if="task.requiresProof" class="muted">建议附上交付图片</span>
          </section>
          <details v-if="owner && task.routeHint">
            <summary><Lock :size="14" /> 私密交付提示</summary><p class="preserve-lines">{{ task.routeHint }}</p>
          </details>
          <div v-if="!owner" class="pair divided">
            <TaskParticipant role="REQUESTER" :user-id="task.requesterId" :name="task.requesterName" :reputation="task.requesterReputation" />
            <ChatStartButton :peer-id="task.requesterId" :context="{ type: 'TASK', id }" />
          </div>
          <div v-if="recruiting || canSeeCandidates || !participant" class="pair" :class="{ divided: owner }">
            <span v-if="recruiting" class="muted">{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
            <router-link v-if="canSeeCandidates" class="paper-action" :class="{ 'paper-action--primary': recruiting && count }"
              :to="{ name: 'task-candidates', params: { taskId: id } }">
              {{ recruiting ? count ? count + ' 人申请，去选人' : '查看申请人' : '申请记录' }}
            </router-link>
            <span v-else-if="owner" class="muted">等待接单</span>
            <TaskMatchingActions v-else :task="task" :recruiting="recruiting" @updated="afterUpdate" />
          </div>
          <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
        </template>
      </article>
    </LoadState>
  </section>
</template>

<style scoped>
.task-detail { overflow-wrap: anywhere; }
.detail-crumb .right { margin-left: auto; }
.offer { display: grid; grid-template-columns: minmax(0, 1fr); padding: clamp(18px, 3vw, 34px); gap: 20px; border: none; }
.offer h1, .offer h2, .offer p { margin: 0; }
.offer h1 { font-size: clamp(1.15rem, 2vw, 1.5rem); line-height: 1.45; }
.offer h2 { font-size: 1rem; margin-bottom: 5px; }
.offer p { line-height: 1.8; }
.offer .price { margin-top: -9px; }
.facts, .pair { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 16px; }
.facts { color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.logistics span { display: flex; align-items: center; gap: 7px; }
.logistics svg { flex: none; }
.pair, .current { justify-content: space-between; }
.divided { border-top: 1px solid var(--color-border-soft); padding-top: 18px; }
.pair :deep(.participant-card) { flex: 1 1 230px; }
.pair :deep(.matching-actions) { max-width: 100%; min-width: 0; }
.offer :deep(.task-subsection) { padding: 0; border: 0; }
summary { cursor: pointer; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
@media (max-width: 600px) {
  .offer { gap: 16px; }
  .logistics { display: grid; }
  .pair :deep(.matching-actions) { width: 100%; }
  .pair :deep(.full-btn) { width: 100%; }
}
</style>
