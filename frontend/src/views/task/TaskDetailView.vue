<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import { deadlineInFuture } from '@/composables/task/taskState'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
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

function reload() {
  return load(() => getTaskDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <nav class="detail-crumb" aria-label="任务导航">
      <router-link class="crumb-back" :to="{ name: 'tasks' }">
        <ArrowLeft :size="14" aria-hidden="true" />
        返回任务大厅
      </router-link>
      <router-link v-if="session.identity" class="crumb-link" :to="{ name: 'my-tasks' }">我的任务</router-link>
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

        <aside class="detail-rail" aria-label="任务状态与操作">
          <el-card header="任务状态与操作">
            <div class="rail-body">
              <div class="rail-reward">
                <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
                <DisplayLabel :value="task.status" :labels="taskStatuses" />
              </div>

              <dl class="rail-meta">
                <div>
                  <dt>品类</dt>
                  <dd><DisplayLabel :value="task.category" :labels="taskCategories" /></dd>
                </div>
                <div>
                  <dt>接单方式</dt>
                  <dd><DisplayLabel :value="task.matchingMode" :labels="matchingModes" /></dd>
                </div>
                <div>
                  <dt>校区</dt>
                  <dd>{{ task.campus || '—' }}</dd>
                </div>
                <div>
                  <dt>招募截止</dt>
                  <dd class="mono">{{ formatDateTime(task.deadline) }}</dd>
                </div>
              </dl>

              <div class="rail-divider" />

              <TaskMatchingActions :task="task" @updated="reload" />

              <div class="actions">
                <ChatStartButton :peer-id="chatPeer" :context="{ type: 'TASK', id }" />
                <ReportButton v-if="!owner" target-type="TASK" :target-id="id" />
              </div>
            </div>
          </el-card>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.detail-crumb {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: var(--font-size-sm);
}

.crumb-back {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: var(--color-text);
}

.crumb-back:hover,
.crumb-link:hover {
  color: var(--color-brand);
}

.crumb-link {
  color: var(--color-text-muted);
}

.detail-split {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
  align-items: start;
}

.detail-main {
  min-width: 0;
}

.detail-rail {
  position: sticky;
  top: 78px;
}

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

.rail-meta {
  display: grid;
  gap: 8px;
  margin: 0;
  font-size: var(--font-size-sm);
}

.rail-meta > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.rail-meta dt {
  color: var(--color-text-muted);
}

.rail-meta dd {
  margin: 0;
  font-weight: 500;
  text-align: right;
}

.rail-divider {
  border-top: 1px dashed var(--color-border);
}

@media (max-width: 900px) {
  .detail-split {
    grid-template-columns: 1fr;
  }

  .detail-rail {
    position: static;
    order: -1;
  }
}
</style>
