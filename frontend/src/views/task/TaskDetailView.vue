<script setup lang="ts">
import ReviewReason from '@/components/shared/ReviewReason.vue'
import BackLink from '@/components/shared/BackLink.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight, Lock } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { campusTimestamp, formatDateTime, formatDeadlineMoment } from '@/composables/presentation'
import { matchingModes, taskStatuses } from '@/constants/task'
import TaskFrame from '@/components/task/TaskFrame.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskListItemView'>>()
const owner = computed(() => !!session.identity && task.value?.requesterId === session.identity.id)
const participant = computed(() => owner.value || (!!session.identity && task.value?.providerId === session.identity.id))
const peer = computed(() => owner.value
  ? { role: 'PROVIDER' as const, id: task.value?.providerId, name: task.value?.providerName, reputation: task.value?.providerReputation }
  : { role: 'REQUESTER' as const, id: task.value?.requesterId, name: task.value?.requesterName, reputation: task.value?.requesterReputation })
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

function reload() {
  return load(() => getTaskDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="任务导航">
      <BackLink :fallback="{ name: 'home', query: { view: 'tasks' } }" label="找任务" />
      <span class="muted">任务详情</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <TaskFrame
        v-if="task" :key="id" :task="task" :peer="peer" :status="status"
        :tone="task.status === 'COMPLETED' ? 'done' : statusNotice ? 'waiting' : undefined"
        :reward-note="task.rewardType === 'ONLINE' && task.status === 'OPEN' ? '已托管 ' + task.rewardAmount + ' 积分' : undefined"
      >
        <template #facts>
          <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
          <span v-if="recruiting">{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
          <span v-if="task.deliveryDeadline">{{ formatDeadlineMoment(task.deliveryDeadline) }} 前交付</span>
        </template>
        <template #rail>
          <section>
            <dl>
              <div v-if="task.createdAt"><dt>发布时间</dt><dd>{{ formatDateTime(task.createdAt) }}</dd></div>
              <div v-if="task.deadline"><dt>招募截止</dt><dd>{{ formatDateTime(task.deadline) }}</dd></div>
              <div v-if="task.deliveryDeadline"><dt>交付截止</dt><dd>{{ formatDateTime(task.deliveryDeadline) }}</dd></div>
              <div v-if="task.requiresProof"><dt>交付凭证</dt><dd>建议附图</dd></div>
            </dl>
            <TaskMatchingActions v-if="owner" :task="task" :recruiting="recruiting" @updated="afterUpdate" />
            <ReportButton v-else target-type="TASK" :target-id="id" />
          </section>
        </template>

        <div v-if="statusNotice" class="status-banner" :class="'status-banner--' + statusNotice.tone">
          <div>
            {{ statusNotice.text }}
            <ReviewReason v-if="owner && task.status === 'REJECTED'" type="TASK" :id="id" />
          </div>
        </div>
        <router-link
          v-if="participant && task.currentFulfillmentId" class="paper-action paper-action--primary"
          :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
        >
          查看本次协作 <ArrowRight :size="15" />
        </router-link>
        <TaskCandidates
          v-if="owner && task.matchingMode === 'APPLICATION'" :task-id="id"
          :class="{ past: !recruiting }" :recruiting="recruiting" @updated="afterUpdate"
        />
        <section><h2>任务说明</h2><p class="preserve-lines">{{ task.description }}</p></section>
        <section><h2>交付标准</h2><p class="preserve-lines">{{ task.completionStandard }}</p></section>
        <section v-if="task.routeHint" class="route-callout">
          <strong><Lock :size="14" /> 路线与交付私密提示</strong>
          <p class="preserve-lines">{{ task.routeHint }}</p>
        </section>
        <TaskMatchingActions v-if="!owner" :task="task" :recruiting="recruiting" @updated="afterUpdate" />
        <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
      </TaskFrame>
    </LoadState>
  </section>
</template>

<style scoped>
.past { order: 1; }
dl { display: grid; gap: 10px; margin: 0; }
dl div { display: flex; justify-content: space-between; flex-wrap: wrap; }
dt { color: var(--color-text-secondary); }
dd { margin: 0; }
</style>
