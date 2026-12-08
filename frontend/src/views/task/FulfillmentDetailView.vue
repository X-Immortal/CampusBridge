<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Lock, Scale } from '@lucide/vue'
import { getFulfillmentDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentActions } from '@/composables/task/taskState'
import { disputeRulings, disputeStatuses } from '@/constants/governance'
import { fulfillmentStatuses, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import FulfillmentActions from '@/components/task/FulfillmentActions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import FulfillmentReviews from '@/components/task/FulfillmentReviews.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'

const route = useRoute()
const session = useSessionStore()
const id = computed(() => Number(route.params.fulfillmentId))
const { data, loading, error, load } = useRequest<Schema<'FulfillmentDetailView'>>()
const fulfillment = computed(() => data.value?.fulfillment)
const task = computed(() => data.value?.task)
const dispute = computed(() => data.value?.dispute)
const mayReview = computed(() => !!fulfillment.value && fulfillmentActions(fulfillment.value, session.identity?.id).review)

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

function reload() {
  return load(() => getFulfillmentDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <nav class="detail-crumb" aria-label="履约导航">
      <router-link class="crumb-back" :to="{ name: 'my-fulfillments' }">
        <ArrowLeft :size="15" aria-hidden="true" />
        返回我的履约
      </router-link>
      <router-link v-if="task?.id && !loading && !error" class="crumb-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
        查看原任务
      </router-link>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="fulfillment" class="detail-split">
        <div class="detail-main stack">
          <el-card>
            <div class="stack">
              <header class="fulfillment-head">
                <div class="actions">
                  <DisplayLabel :value="fulfillment.status" :labels="fulfillmentStatuses" />
                  <DisplayLabel :value="task?.status" :labels="taskStatuses" :dot="false" />
                  <span class="muted tabular">履约 #{{ fulfillment.id }}</span>
                </div>
                <h1 class="section-title">{{ task?.title || '履约详情' }}</h1>
              </header>

              <el-steps
                v-if="!isAbnormalEnd"
                :active="stepIndex"
                finish-status="success"
                :process-status="fulfillment.status === 'DISPUTED' ? 'error' : 'process'"
                simple
                class="fulfillment-steps"
              >
                <el-step title="已接单" />
                <el-step :title="fulfillment.status === 'DISPUTED' ? '争议处理中' : '执行与交付'" />
                <el-step title="验收与结算" />
              </el-steps>

              <div class="participants-grid">
                <div class="participant-box">
                  <span class="participant-box__role">发布者</span>
                  <TaskParticipant :user-id="fulfillment.requesterId" />
                </div>
                <div class="participant-box">
                  <span class="participant-box__role">接单者</span>
                  <TaskParticipant :user-id="fulfillment.providerId" />
                </div>
              </div>

              <el-descriptions :column="2" border>
                <el-descriptions-item label="接单时间">
                  <span class="tabular">{{ formatDateTime(fulfillment.acceptedAt) }}</span>
                </el-descriptions-item>
                <el-descriptions-item v-if="fulfillment.completedAt" label="完成时间">
                  <span class="tabular">{{ formatDateTime(fulfillment.completedAt) }}</span>
                </el-descriptions-item>
                <el-descriptions-item v-if="fulfillment.withdrawReason" label="退出原因" :span="2">
                  <div class="preserve-lines">{{ fulfillment.withdrawReason }}</div>
                </el-descriptions-item>
              </el-descriptions>

              <div v-if="data?.routeHint" class="route-callout">
                <div class="route-callout__head">
                  <Lock :size="14" aria-hidden="true" />
                  <strong>路线与交付提示</strong>
                </div>
                <p class="preserve-lines route-callout__body">{{ data.routeHint }}</p>
              </div>
            </div>
          </el-card>

          <el-card v-if="dispute?.id" class="dispute-card">
            <div class="dispute-card__head">
              <div class="actions">
                <Scale :size="16" class="dispute-card__icon" aria-hidden="true" />
                <strong>关联履约争议 #{{ dispute.id }}</strong>
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
                <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
              </div>
              <router-link class="action-link" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">
                查看争议与补证
                <ArrowRight :size="14" aria-hidden="true" />
              </router-link>
            </div>
            <p class="preserve-lines dispute-card__reason">{{ dispute.reason }}</p>
          </el-card>

          <CompletionSubmissions :submissions="data?.submissions" />
          <FulfillmentHistory :history="data?.history" />
          <FulfillmentReviews
            v-if="fulfillment.taskId && (fulfillment.status === 'COMPLETED' || fulfillment.status === 'DISPUTE_COMPLETED')"
            :task-id="fulfillment.taskId"
            :fulfillment-id="id"
            :may-review="mayReview"
          />
        </div>

        <aside class="detail-rail" aria-label="履约状态与操作">
          <el-card header="当前操作">
            <div class="rail-body">
              <div class="rail-state-row">
                <span class="muted">履约状态</span>
                <DisplayLabel :value="fulfillment.status" :labels="fulfillmentStatuses" />
              </div>
              <FulfillmentActions :fulfillment="fulfillment" @updated="reload" />
            </div>
          </el-card>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.fulfillment-head {
  display: grid;
  gap: 8px;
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
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
}

.participant-box__role {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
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

.rail-body {
  display: grid;
  gap: 14px;
}

.rail-state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}
</style>
