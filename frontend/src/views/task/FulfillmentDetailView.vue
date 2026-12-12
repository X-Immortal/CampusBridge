<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight, Lock, Scale } from '@lucide/vue'
import { getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentActions, automaticAcceptanceAt } from '@/composables/task/taskState'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { fulfillmentStatuses } from '@/constants/task'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import FulfillmentActions from '@/components/task/FulfillmentActions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import FulfillmentReviews from '@/components/task/FulfillmentReviews.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.fulfillmentId))
const { data, loading, error, load } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const fulfillment = computed(() => data.value?.fulfillment)
const taskSummary = computed(() => data.value?.task)
const task = computed(() => taskDetail.value?.id === taskSummary.value?.id ? taskDetail.value : undefined)
const dispute = computed(() => data.value?.dispute)
const mayReview = computed(() => !!fulfillment.value && fulfillmentActions(fulfillment.value, session.identity?.id).review)
const isRequester = computed(() => !!session.identity && fulfillment.value?.requesterId === session.identity.id)
const peerId = computed(() => isRequester.value ? fulfillment.value?.providerId : fulfillment.value?.requesterId)

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  const requesterName = fulfillment.value?.requesterName ?? task.value?.requesterName
  const providerName = fulfillment.value?.providerName ?? task.value?.providerName
  if (fulfillment.value?.requesterId && requesterName) {
    map[fulfillment.value.requesterId] = requesterName
  }
  if (fulfillment.value?.providerId && providerName) {
    map[fulfillment.value.providerId] = providerName
  }
  return map
})

const autoAcceptAt = computed(() => fulfillment.value ? automaticAcceptanceAt(fulfillment.value) : undefined)

const stepIndex = computed(() => {
  const status = fulfillment.value?.status
  if (status === 'IN_PROGRESS') return 1
  if (status === 'PENDING_CONFIRMATION' || status === 'DISPUTED') return 2
  if (status === 'COMPLETED' || status === 'DISPUTE_COMPLETED') return 3
  return 1
})

const isAbnormalEnd = computed(() => {
  const status = fulfillment.value?.status
  return status === 'WITHDRAWN'
    || status === 'TERMINATED_PROVIDER_BREACH'
    || status === 'TERMINATED_REQUESTER_BREACH'
})

const overview = useTaskOverviewStore()

function afterUpdate() {
  void overview.refresh()
  void reload()
}

function reload() {
  return load(() => getFulfillmentDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
watch(() => taskSummary.value?.id, taskId => {
  taskDetail.value = undefined
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
}, { immediate: true })
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="履约导航">
      <BackLink :fallback="{ name: 'my-tasks' }" label="我的任务" />
      <router-link v-if="taskSummary?.id && !loading && !error" class="crumb-link" :to="{ name: 'task-detail', params: { taskId: taskSummary.id } }">
        任务说明
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="fulfillment" class="detail-columns">
        <article class="paper-surface detail-reading fulfill-doc">
          <header class="fulfill-doc__head">
            <div class="actions">
              <DisplayLabel :value="fulfillment.status" :labels="fulfillmentStatuses" />
              <span class="muted tabular">接单记录 #{{ fulfillment.id }}</span>
            </div>
            <h1 class="section-title">{{ taskSummary?.title || '履约详情' }}</h1>
          </header>

          <div class="fulfill-doc__body">
            <el-steps
              v-if="!isAbnormalEnd"
              :active="stepIndex"
              finish-status="success"
              process-status="process"
              simple
              class="fulfillment-steps"
            >
              <el-step title="已接单" />
              <el-step title="执行与交付" />
              <el-step :title="fulfillment.status === 'DISPUTED' ? '争议处理' : '验收与完成'" />
            </el-steps>

            <el-alert v-if="fulfillment.status === 'PENDING_CONFIRMATION'" type="warning" :closable="false" show-icon
              :title="autoAcceptAt ? `${formatDateTime(autoAcceptAt)} 起自动验收` : (isRequester ? '请对照交付标准验收' : '等待发布者验收')"
              :description="autoAcceptAt ? '到时仍未处理，将自动完成任务。' : '提交满 24 小时提醒，提醒满 24 小时自动验收。'" />
            <div v-if="task?.completionStandard" class="doc-section">
              <h2 class="doc-section__label">交付标准</h2>
              <p class="preserve-lines prose-text doc-section__text">{{ task.completionStandard }}</p>
            </div>

            <p v-if="fulfillment.status === 'DISPUTED'" class="status-banner status-banner--warning">
              自动验收和结算已暂停。
              <router-link v-if="dispute?.id" class="action-link" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">查看争议与补证</router-link>
            </p>
            <p v-if="mayReview" class="status-banner status-banner--info">
              {{ taskSummary?.rewardType === 'ONLINE' ? '托管报酬已结算给接单者。' : '本次协作已完成。' }}双方可各评价一次。
            </p>
            <p v-else-if="isAbnormalEnd && fulfillment.status !== 'WITHDRAWN'" class="status-banner status-banner--warning">
              本次协作已终止。{{ taskSummary?.rewardType === 'ONLINE' ? '托管积分已退回发布者。' : '' }}双方不能互评。
            </p>
            <CompletionSubmissions v-if="data?.submissions?.length" :submissions="data.submissions" show-authors :user-names="userNames" />

            <div class="participants-grid">
              <div class="participant-box">
                <span class="participant-box__role">发布者</span>
                <TaskParticipant
                  :user-id="fulfillment.requesterId"
                  :name="fulfillment.requesterName ?? task?.requesterName"
                  :reputation="task?.requesterReputation"
                />
              </div>
              <div class="participant-box">
                <span class="participant-box__role">接单者</span>
                <TaskParticipant
                  :user-id="fulfillment.providerId"
                  :name="fulfillment.providerName ?? task?.providerName"
                  :reputation="fulfillment.providerId === task?.providerId ? task?.providerReputation : undefined"
                />
              </div>
            </div>

            <el-alert v-if="taskError" type="error" :title="taskError" :closable="false">
              <el-button v-if="taskSummary?.id" link @click="loadTaskDetail(() => getTaskDetail(taskSummary!.id!))">重试加载任务说明</el-button>
            </el-alert>
            <div v-if="task?.description" class="doc-section">
              <h2 class="doc-section__label">任务说明</h2>
              <p class="preserve-lines prose-text doc-section__text">{{ task.description }}</p>
            </div>

            <dl class="meta-grid tabular">
              <div class="meta-item">
                <dt>接单时间</dt>
                <dd>{{ formatDateTime(fulfillment.acceptedAt) }}</dd>
              </div>
              <div v-if="fulfillment.completedAt" class="meta-item">
                <dt>完成时间</dt>
                <dd>{{ formatDateTime(fulfillment.completedAt) }}</dd>
              </div>
              <div v-if="task?.campus || task?.location" class="meta-item">
                <dt>任务地点</dt>
                <dd>{{ [task.campus, task.location].filter(Boolean).join(' · ') }}</dd>
              </div>
              <div v-if="task?.deliveryLocation" class="meta-item">
                <dt>送达地点</dt>
                <dd>{{ task.deliveryLocation }}</dd>
              </div>
              <div v-if="taskSummary?.deadline" class="meta-item">
                <dt>招募截止</dt>
                <dd>{{ formatDateTime(taskSummary.deadline) }}</dd>
              </div>
              <div v-if="fulfillment.withdrawReason" class="meta-item meta-item--full">
                <dt>退出原因</dt>
                <dd class="preserve-lines">{{ fulfillment.withdrawReason }}</dd>
              </div>
            </dl>

            <div v-if="data?.routeHint" class="route-callout">
              <div class="route-callout__head">
                <Lock :size="14" aria-hidden="true" />
                <strong>路线与交付提示</strong>
              </div>
              <p class="preserve-lines route-callout__body">{{ data.routeHint }}</p>
            </div>
          </div>
        </article>

        <aside class="browse-rail" aria-label="履约状态与操作">
          <section class="paper-surface side-panel">
            <div v-if="taskSummary" class="side-panel__section">
              <span class="side-panel__label">任务报酬</span>
              <TaskReward :type="task?.rewardType ?? taskSummary.rewardType" :amount="task?.rewardAmount" :description="task?.rewardDescription" large />
            </div>

            <div class="side-panel__section">
              <FulfillmentActions
                :key="fulfillment.id"
                :fulfillment="fulfillment"
                :proof="data?.submissions?.[0]?.proof"
                :reward-type="taskSummary?.rewardType"
                @updated="afterUpdate"
              />
            </div>

            <div v-if="peerId || (!isRequester && taskSummary?.id)" class="side-panel__foot">
              <ChatStartButton :peer-id="peerId" :context="taskSummary?.id ? { type: 'TASK', id: taskSummary.id } : undefined" size="small" link />
              <div class="actions">
                <ReportButton :fulfillment-id="id" v-if="peerId" target-type="USER" :target-id="peerId" label="举报对方" />
                <ReportButton :fulfillment-id="id" v-if="!isRequester && taskSummary?.id" target-type="TASK" :target-id="taskSummary.id" label="举报任务" />
              </div>
            </div>
          </section>
        </aside>

        <div class="detail-follow stack">
          <section v-if="dispute?.id" class="paper-surface dispute-card">
            <div class="dispute-card__head">
              <div class="actions">
                <Scale :size="16" class="dispute-card__icon" aria-hidden="true" />
                <strong>关联履约争议 #{{ dispute.id }}</strong>
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
                <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
              </div>
              <router-link class="action-link" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">
                {{ dispute.status === 'OPEN' ? '查看争议与补证' : '查看裁决' }}
                <ArrowRight :size="14" aria-hidden="true" />
              </router-link>
            </div>
            <p class="preserve-lines dispute-card__reason">{{ dispute.reason }}</p>
          </section>

          <FulfillmentHistory :history="data?.history" show-authors :user-names="userNames" />
          <FulfillmentReviews
            v-if="fulfillment.taskId && (fulfillment.status === 'COMPLETED' || fulfillment.status === 'DISPUTE_COMPLETED')"
            :task-id="fulfillment.taskId"
            :fulfillment-id="id"
            :may-review="mayReview"
          />
        </div>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.fulfill-doc__head {
  display: grid;
  gap: 10px;
  padding: 22px clamp(18px, 3vw, 28px) 18px;

}

.fulfill-doc__body {
  display: grid;
  gap: 18px;
  padding: 20px clamp(18px, 3vw, 28px) 24px;
}

.fulfillment-steps {
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
}

.participants-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 12px;
}

.participant-box {
  display: grid;
  gap: 8px;
  padding: 12px 0;
}

.participant-box__role {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.doc-section {
  display: grid;
  gap: 6px;
}

.doc-section__label {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.doc-section__text {
  margin: 0;
  font-size: var(--font-size-sm);
}

.meta-grid {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 20px;
  padding-top: 14px;

}

.meta-item {
  display: grid;
  gap: 3px;
}

.meta-item--full {
  grid-column: 1 / -1;
}

.meta-item dt {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.meta-item dd {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  font-weight: 500;
}

.route-callout {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  background: var(--color-brand-soft);
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-control);
}

.route-callout__head {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  color: var(--color-brand);
}

.route-callout__body {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.65;
}

.dispute-card {
  padding: 16px 20px;
  border-color: var(--color-danger-border);
  background: var(--color-danger-bg);
}

.dispute-card__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.dispute-card__icon {
  color: var(--color-danger);
}

.dispute-card__reason {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.side-panel {
  display: grid;
}

.side-panel__section {
  display: grid;
  gap: 12px;
  padding: 18px 20px;
}


.side-panel__label {
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.rail-state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.side-panel__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 20px;

}

@media (max-width: 640px) {
  .meta-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 600px) {
  .fulfillment-steps { padding: 14px 8px; }
  .fulfillment-steps :deep(.el-step.is-simple) { flex-direction: column; gap: 7px; }
  .fulfillment-steps :deep(.el-step__head) { padding-right: 0; }
  .fulfillment-steps :deep(.el-step__main) { justify-content: center; }
  .fulfillment-steps :deep(.el-step__title) { max-width: none; white-space: nowrap; font-size: var(--font-size-xs); }
  .fulfillment-steps :deep(.el-step__arrow) { display: none; }
}
</style>
