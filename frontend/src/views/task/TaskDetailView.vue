<script setup lang="ts">
import ReviewReason from '@/components/shared/ReviewReason.vue'
import { ElMessageBox } from 'element-plus'
import { isCollaborationLocation, canExpandCollaboration } from '@/composables/task/taskOverview'
import TaskPage from '@/components/task/TaskPage.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Clock3, MapPin } from '@lucide/vue'
import { cancelTask, getTaskDetail, listApplications } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import { campusTimestamp, formatDeadlineMoment } from '@/composables/presentation'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import TaskReward from '@/components/task/TaskReward.vue'
import TaskByline from '@/components/task/TaskByline.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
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
const previousRoute = computed(() => {
  void route.fullPath
  const back = router.options.history.state.back
  return typeof back === 'string' ? router.resolve(back) : undefined
})
const fromOrder = computed(() => previousRoute.value && isCollaborationLocation(previousRoute.value, task.value?.currentFulfillmentId))
const showOriginal = computed(() => candidatesPage.value && canSeeCandidates.value
  && previousRoute.value && previousRoute.value.path !== '/tasks/' + id.value)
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
const { busy, run } = useAction()
const choosing = computed(() => candidatesPage.value && canSeeCandidates.value)

async function cancel() {
  const id = task.value?.id
  if (!id || !task.value || !owner.value) return
  try {
    await ElMessageBox.confirm(task.value.rewardType === 'ONLINE' ? '取消后退回托管的 ' + task.value.rewardAmount + ' 积分，不扣信用分。' : '取消后将停止招募或审核，不扣信用分。', '取消任务', {
      type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '保留任务'
    })
  } catch {
    return
  }
  if (await run(() => cancelTask(id), '任务已取消')) afterUpdate()
}

function afterUpdate() {
  void overview.refresh()
  void reload()
}

function reloadCandidates() {
  return loadCandidates(() => listApplications(id.value))
}

function reload() {
  task.value = undefined
  candidates.value = undefined
  return load(() => getTaskDetail(id.value))
}

async function selected() {
  const original = id.value
  void overview.refresh()
  await reload()
  const fulfillmentId = task.value?.currentFulfillmentId
  if (id.value === original && fulfillmentId && candidatesPage.value) {
    const fromList = previousRoute.value?.name === 'my-tasks'
    await router.replace(fromList && canExpandCollaboration()
      ? { name: 'my-tasks', query: { collaboration: String(fulfillmentId) } }
      : { name: 'fulfillment-detail', params: { fulfillmentId } })
  }
}

watch([id, () => session.identity?.id], reload, { immediate: true })
watch([task, candidatesPage], ([current, viewingList]) => {
  if (current && canSeeCandidates.value && (viewingList || recruiting.value)) void reloadCandidates()
})
</script>

<template>
  <TaskPage :title="choosing ? '申请人' : '任务详情'"
    :fallback="candidatesPage ? { name: 'task-detail', params: { taskId: id } } : { name: 'home', query: { view: 'tasks' } }"
    :back-label="candidatesPage ? '原任务' : '找任务'">
    <template #tools>
      <router-link v-if="showOriginal" class="action-link" :to="{ name: 'task-detail', params: { taskId: id } }">原任务</router-link>
      <TaskOptions v-if="task && !choosing" label="更多任务操作" :task-id="owner ? undefined : id">
        <template v-if="owner">
          <el-dropdown-item v-if="canSeeCandidates && !recruiting" @click="router.push({ name: 'task-candidates', params: { taskId: id } })">申请记录</el-dropdown-item>
          <el-dropdown-item @click="router.push({ name: 'task-repost', params: { taskId: id } })">再发一个类似任务</el-dropdown-item>
          <el-dropdown-item v-if="task.status === 'OPEN' || task.status === 'PENDING_REVIEW'" :disabled="busy" @click="cancel">
            {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
          </el-dropdown-item>
        </template>
      </TaskOptions>
    </template>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="task" :key="id" class="task-article offer">
        <header class="task-heading">
          <h1>{{ task.title }}</h1>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
        </header>

        <template v-if="choosing">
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
          <div class="facts">
            <span v-if="task.category" class="category">{{ taskCategories[task.category] }}</span>
            <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
            <span v-if="task.campus || task.location || task.deliveryLocation">
              <MapPin :size="15" />{{ [task.campus, task.location].filter(Boolean).join(' · ') }}
              <template v-if="task.deliveryLocation"><ArrowRight :size="14" />{{ task.deliveryLocation }}</template>
            </span>
            <span v-if="task.deliveryDeadline"><Clock3 :size="15" />{{ task.currentFulfillmentId ? '原定 ' : '' }}{{ formatDeadlineMoment(task.deliveryDeadline) }} 前交付</span>
            <span v-if="!recruiting && !statusNotice">{{ status }}</span>
          </div>
          <TaskByline v-if="!owner" public-task role="REQUESTER" :user-id="task.requesterId" :name="task.requesterName" :reputation="task.requesterReputation">
            <ChatStartButton :peer-id="task.requesterId" :context="{ type: 'TASK', id }" link />
          </TaskByline>
          <div v-if="statusNotice" class="status-banner" :class="'status-banner--' + statusNotice.tone">
            <div>{{ statusNotice.text }}<ReviewReason v-if="owner && task.status === 'REJECTED'" type="TASK" :id="id" /></div>
          </div>
          <p class="preserve-lines">{{ task.description }}</p>
          <section v-if="task.completionStandard || task.requiresProof">
            <h2>验收要求</h2>
            <p class="preserve-lines">{{ task.completionStandard }}</p>
            <span v-if="task.requiresProof" class="muted">建议附上交付图片</span>
          </section>
          <section v-if="task.rewardDescription">
            <h2>报酬约定</h2>
            <p class="preserve-lines">{{ task.rewardDescription }}</p>
          </section>
          <details v-if="owner && task.routeHint">
            <summary>私密交付提示</summary>
            <p class="preserve-lines">{{ task.routeHint }}</p>
          </details>

          <div v-if="participant && task.currentFulfillmentId" class="decision">
            <span class="muted">{{ owner ? '接单者 ' + task.providerName : '我已接单' }}</span>
            <button v-if="fromOrder" type="button" class="paper-action paper-action--primary" @click="router.back()">本次协作 <ArrowRight :size="15" /></button>
            <router-link v-else class="paper-action paper-action--primary" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }">
              {{ task.status === 'IN_PROGRESS' ? '进入本次协作' : '查看本次协作' }} <ArrowRight :size="15" />
            </router-link>
          </div>
          <div v-if="recruiting || !participant" class="decision">
            <span v-if="recruiting" class="muted">{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
            <router-link v-if="canSeeCandidates" class="paper-action paper-action--primary"
              :to="{ name: 'task-candidates', params: { taskId: id } }">
              {{ count ? '查看 ' + count + ' 位申请人' : '查看申请人' }} <ArrowRight :size="15" />
            </router-link>
            <span v-else-if="owner" class="muted">等待接单</span>
            <TaskMatchingActions v-else :task="task" :recruiting="recruiting" @updated="afterUpdate" />
          </div>
          <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
        </template>
      </article>
    </LoadState>
  </TaskPage>
</template>

<style scoped>
.offer { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px; }
.offer h2 { font-size: var(--font-size-base); margin: 0 0 5px; }
.offer p { margin: 0; line-height: 1.8; }
.offer details p { margin-top: 8px; }
.task-heading :deep(.reward-text--paid) { font-size: var(--font-size-lg); }
.facts, .decision { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 18px; }
.facts { color: var(--color-text-muted); font-size: var(--font-size-sm); }
.facts span { display: inline-flex; align-items: center; gap: 5px; }
.facts .category { color: var(--color-brand); background: var(--color-brand-soft); padding: 1px 8px; border-radius: var(--radius-pill); font-size: var(--font-size-xs); font-weight: 600; }
.facts svg { flex: none; }
.decision { justify-content: space-between; border-top: 1px solid var(--color-divider); padding-top: 20px; }
.decision:empty { display: none; }
@media (max-width: 600px) {
  .offer { gap: 16px; }
  .facts { gap: 8px 14px; font-size: var(--font-size-xs); }
  .facts span:has(svg) { width: 100%; }
  .decision { padding-top: 16px; }
  .decision :deep(.matching-actions) { flex: 1 0 auto; }
}
</style>
