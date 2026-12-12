<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatDeadlineStatus } from '@/composables/presentation'
import { deadlineInFuture } from '@/composables/task/taskState'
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
const deadlineInfo = computed(() => formatDeadlineStatus(task.value?.deadline))

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  switch (task.value?.status) {
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: '该任务正在等待管理员内容审核，审核通过后将公开招募。' }
    case 'REJECTED':
      return { tone: 'danger', text: '该任务未通过内容审核，可修改内容后通过“再来一单”重新发布。' }
    case 'CANCELLED':
      return { tone: 'info', text: '任务已取消，招募已结束。' }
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
      <BackLink :fallback="{ name: 'home', query: { view: 'tasks' } }" label="求助" />
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="task" class="stack">
        <div v-if="statusNotice" class="status-banner" :class="`status-banner--${statusNotice.tone}`">
          <span>{{ statusNotice.text }}</span>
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
                <TaskMatchingActions :task="task" @updated="afterUpdate" />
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
              :recruiting="task.status === 'OPEN' && deadlineInFuture(task.deadline)"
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
