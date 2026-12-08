<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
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
const chatPeer = computed(() => owner.value ? task.value?.providerId : task.value?.requesterId)
const deadlineInfo = computed(() => formatDeadlineStatus(task.value?.deadline))

function reload() {
  return load(() => getTaskDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="page-narrow stack">
    <nav class="detail-crumb" aria-label="任务导航">
      <router-link class="crumb-back" :to="{ name: 'tasks' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回任务大厅
      </router-link>
      <router-link v-if="session.identity" class="crumb-link" :to="{ name: 'my-tasks' }">工作台</router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="task" class="task-detail-grid">
        <div class="detail-main stack">
          <TaskSummary :task="task" />
          <TaskCandidates
            v-if="owner && task.matchingMode === 'APPLICATION'"
            :task-id="id"
            :recruiting="task.status === 'OPEN' && deadlineInFuture(task.deadline)"
            @updated="reload"
          />
          <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
        </div>

        <aside class="task-side" aria-label="任务属性与操作">
          <div class="paper-list side-panel">
            <div class="side-panel__reward">
              <span class="side-panel__eyebrow">任务报酬</span>
              <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" large />
              <p v-if="task.rewardDescription && task.rewardType !== 'OFFLINE'" class="side-panel__note">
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
              <div class="spec-row">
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
              <TaskMatchingActions :task="task" @updated="reload" />
            </div>

            <div v-if="chatPeer || !owner" class="side-panel__foot">
              <ChatStartButton :peer-id="chatPeer" :context="{ type: 'TASK', id }" size="small" link />
              <ReportButton v-if="!owner" target-type="TASK" :target-id="id" />
            </div>
          </div>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.task-detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 304px;
  gap: 20px;
  align-items: start;
}

.task-side {
  min-width: 0;
}

.side-panel {
  display: grid;
}

.side-panel__reward {
  display: grid;
  gap: 6px;
  padding: 20px;
  border-bottom: 1px solid var(--color-border-soft);
}

.side-panel__eyebrow {
  font-size: var(--font-size-xs);
  font-weight: 600;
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
  padding: 16px 20px;
}

.side-panel__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 20px;
  background: var(--color-surface-subtle);
  border-top: 1px solid var(--color-border-soft);
}

@media (max-width: 860px) {
  .task-detail-grid {
    grid-template-columns: 1fr;
  }

  .task-side {
    order: -1;
  }
}
</style>
