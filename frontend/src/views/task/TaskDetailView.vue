<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Clock, ShieldCheck } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime, formatDeadlineStatus } from '@/composables/presentation'
import { deadlineInFuture } from '@/composables/task/taskState'
import { taskStatuses } from '@/constants/task'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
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
  <section class="stack">
    <nav class="detail-crumb" aria-label="任务导航">
      <router-link class="crumb-back" :to="{ name: 'tasks' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回任务大厅
      </router-link>
      <router-link v-if="session.identity" class="crumb-link" :to="{ name: 'my-tasks' }">我的任务工作台</router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="task" class="detail-split">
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

        <aside class="detail-rail" aria-label="报酬与操作">
          <el-card>
            <div class="rail-body">
              <div class="rail-reward">
                <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
                <DisplayLabel :value="task.status" :labels="taskStatuses" />
              </div>

              <p v-if="task.rewardDescription && task.rewardType !== 'OFFLINE'" class="rail-reward-note">
                {{ task.rewardDescription }}
              </p>

              <div class="rail-deadline" :class="{ 'rail-deadline--urgent': deadlineInfo.urgent }">
                <div class="rail-deadline__row">
                  <span class="rail-deadline__label">
                    <Clock :size="14" aria-hidden="true" />
                    招募截止
                  </span>
                  <strong class="tabular">{{ deadlineInfo.text }}</strong>
                </div>
                <span class="rail-deadline__exact tabular">{{ formatDateTime(task.deadline) }}</span>
              </div>

              <TaskMatchingActions :task="task" @updated="reload" />

              <div v-if="chatPeer || !owner" class="rail-secondary">
                <ChatStartButton :peer-id="chatPeer" :context="{ type: 'TASK', id }" />
                <ReportButton v-if="!owner" target-type="TASK" :target-id="id" />
              </div>

              <div v-if="task.rewardType === 'POINTS'" class="escrow-tip">
                <ShieldCheck :size="14" aria-hidden="true" />
                <span>积分由平台托管，履约确认完成后自动结算给接单者。</span>
              </div>
            </div>
          </el-card>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.rail-body {
  display: grid;
  gap: 14px;
}

.rail-reward {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.rail-reward-note {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.rail-deadline {
  display: grid;
  gap: 4px;
  padding: 12px 14px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}

.rail-deadline--urgent {
  background: var(--color-warning-bg);
  color: var(--color-warning-text);
}

.rail-deadline__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: var(--font-size-sm);
}

.rail-deadline__label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.rail-deadline__exact {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.rail-secondary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.escrow-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 10px 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.5;
}

.escrow-tip svg {
  flex-shrink: 0;
  margin-top: 2px;
  color: var(--color-success);
}
</style>
