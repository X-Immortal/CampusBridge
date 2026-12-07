<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { getFulfillmentDetail } from '@/api/task'
import type { Schema } from '@/api/types'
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

function reload() {
  return load(() => getFulfillmentDetail(id.value))
}

watch([id, () => session.identity?.id], reload, { immediate: true })
</script>

<template>
  <section class="stack">
    <nav class="detail-crumb" aria-label="履约导航">
      <router-link class="crumb-back" :to="{ name: 'my-fulfillments' }">
        <ArrowLeft :size="14" aria-hidden="true" />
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
                <span class="mono muted">履约 #{{ fulfillment.id }}</span>
                <h1 class="section-title">{{ task?.title || '履约详情' }}</h1>
              </header>
              <el-descriptions :column="1" border>
                <el-descriptions-item label="发布者"><TaskParticipant :user-id="fulfillment.requesterId" /></el-descriptions-item>
                <el-descriptions-item label="接单者"><TaskParticipant :user-id="fulfillment.providerId" /></el-descriptions-item>
                <el-descriptions-item label="接单时间"><span class="mono">{{ formatDateTime(fulfillment.acceptedAt) }}</span></el-descriptions-item>
                <el-descriptions-item v-if="fulfillment.completedAt" label="完成时间"><span class="mono">{{ formatDateTime(fulfillment.completedAt) }}</span></el-descriptions-item>
                <el-descriptions-item v-if="fulfillment.withdrawReason" label="退出原因">
                  <div class="preserve-lines">{{ fulfillment.withdrawReason }}</div>
                </el-descriptions-item>
                <el-descriptions-item v-if="data?.routeHint" label="路线与交付提示">
                  <div class="preserve-lines">{{ data.routeHint }}</div>
                </el-descriptions-item>
              </el-descriptions>
            </div>
          </el-card>

          <el-card v-if="dispute?.id" header="关联争议">
            <div class="stack">
              <div class="actions">
                <router-link class="link-title" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">争议 #{{ dispute.id }}</router-link>
                <DisplayLabel :value="dispute.status" :labels="disputeStatuses" />
                <DisplayLabel :value="dispute.ruling" :labels="disputeRulings" />
              </div>
              <div class="preserve-lines">{{ dispute.reason }}</div>
            </div>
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
          <el-card header="当前进度与操作">
            <div class="rail-body">
              <div class="actions">
                <DisplayLabel :value="fulfillment.status" :labels="fulfillmentStatuses" />
                <DisplayLabel :value="task?.status" :labels="taskStatuses" />
              </div>
              <div class="rail-divider" />
              <FulfillmentActions :fulfillment="fulfillment" @updated="reload" />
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
  grid-template-columns: minmax(0, 1fr) 310px;
  gap: 20px;
  align-items: start;
}

.detail-main {
  min-width: 0;
}

.fulfillment-head {
  display: grid;
  gap: 4px;
}

.detail-rail {
  position: sticky;
  top: 78px;
}

.rail-body {
  display: grid;
  gap: 14px;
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
