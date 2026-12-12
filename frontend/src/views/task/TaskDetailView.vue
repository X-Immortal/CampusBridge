<script setup lang="ts">
import ReviewReason from '@/components/shared/ReviewReason.vue'
import BackLink from '@/components/shared/BackLink.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { campusTimestamp, formatDateTime, formatDeadlineStatus } from '@/composables/presentation'
import { matchingModes } from '@/constants/task'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import LoadState from '@/components/shared/LoadState.vue'
import TaskSummary from '@/components/task/TaskSummary.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskListItemView'>>()
const owner = computed(() => !!session.identity && task.value?.requesterId === session.identity.id)
const participant = computed(() => owner.value || (!!session.identity && task.value?.providerId === session.identity.id))
const chatPeer = computed(() => owner.value ? task.value?.providerId : task.value?.requesterId)
const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))
const recruiting = computed(() => task.value?.status === 'OPEN' && campusTimestamp(task.value.deadline) > now.value)
const deadlineInfo = computed(() => formatDeadlineStatus(task.value?.deadline, now.value))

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
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="task" class="stack">
        <div v-if="statusNotice" class="status-banner" :class="`status-banner--${statusNotice.tone}`">
          <div>
            {{ statusNotice.text }}
            <ReviewReason v-if="owner && task.status === 'REJECTED'" type="TASK" :id="id" />
          </div>
        </div>

        <div class="detail-columns">
          <TaskSummary class="detail-reading" :task="task" />

          <aside class="browse-rail task-side" aria-label="任务属性与操作">
            <div class="paper-surface side-panel">
              <div class="side-panel__reward">
                <h2 class="side-panel__label">任务报酬</h2>
                <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" large />
                <p v-if="task.rewardDescription" class="side-panel__note">
                  {{ task.rewardDescription }}
                </p>
              </div>

              <dl class="spec-list">
                <div class="spec-row">
                  <dt>{{ task.category === 'ERRAND' ? '取件地点' : '地点' }}</dt>
                  <dd>{{ [task.campus, task.location].filter(Boolean).join(' · ') || '—' }}</dd>
                </div>
                <div v-if="task.deliveryLocation" class="spec-row">
                  <dt>送达地点</dt>
                  <dd>{{ task.deliveryLocation }}</dd>
                </div>
                <div class="spec-row">
                  <dt>接单方式</dt>
                  <dd>{{ task.matchingMode ? matchingModes[task.matchingMode] : '—' }}</dd>
                </div>
                <div v-if="task.status === 'OPEN'" class="spec-row">
                  <dt>招募截止</dt>
                  <dd class="tabular">
                    <span :class="{ 'spec-urgent': deadlineInfo.urgent }">{{ deadlineInfo.text }}</span>
                    <div class="spec-sub">{{ formatDateTime(task.deadline) }}</div>
                  </dd>
                </div>
                <div v-if="task.requiresProof" class="spec-row">
                  <dt>交付凭证</dt>
                  <dd>建议附带图片</dd>
                </div>
              </dl>

              <div class="side-panel__actions">
                <router-link
                  v-if="participant && task.currentFulfillmentId"
                  class="paper-action paper-action--primary fulfill-shortcut"
                  :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
                >
                  查看任务进展
                  <ArrowRight :size="15" aria-hidden="true" />
                </router-link>
                <TaskMatchingActions :task="task" :recruiting="recruiting" @updated="afterUpdate" />
              </div>

              <div v-if="chatPeer || !owner" class="side-panel__foot">
                <ChatStartButton :peer-id="chatPeer" :context="{ type: 'TASK', id }" size="small" link />
                <ReportButton v-if="!owner" target-type="TASK" :target-id="id" />
              </div>
            </div>
          </aside>

          <div v-if="session.identity" class="detail-follow stack">
            <TaskCandidates
              v-if="owner && task.matchingMode === 'APPLICATION'"
              :task-id="id"
              :recruiting="recruiting"
              @updated="afterUpdate"
            />
            <TaskFulfillmentLinks :task-id="id" :active-id="task.currentFulfillmentId" />
          </div>
        </div>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.side-panel {
  display: grid;
}

.side-panel__reward {
  display: grid;
  gap: 6px;
  padding: 20px;
  border-bottom: 1px solid var(--color-border-soft);
}

.side-panel__label {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.side-panel__note {
  margin: 2px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.spec-list {
  margin: 0;
  padding: 16px 20px;
  display: grid;
  gap: 11px;
  border-bottom: 1px solid var(--color-border-soft);
  font-size: var(--font-size-sm);
}

.spec-row {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr);
  gap: 12px;
  align-items: baseline;
}

.spec-row dt {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.spec-row dd {
  margin: 0;
  color: var(--color-text);
  font-weight: 500;
  overflow-wrap: anywhere;
}

.spec-urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

.spec-sub {
  margin-top: 2px;
  font-size: var(--font-size-xs);
  font-weight: 400;
  color: var(--color-text-muted);
}

.side-panel__actions {
  display: grid;
  gap: 10px;
  padding: 16px 20px;
}

.fulfill-shortcut {
  width: 100%;
}

.side-panel__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 20px;
  border-top: 1px solid var(--color-border-soft);
}
</style>
