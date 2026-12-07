<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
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
    <nav class="nav-links" aria-label="履约导航">
      <router-link :to="{ name: 'my-fulfillments' }">我的履约</router-link>
      <router-link v-if="task?.id && !loading && !error" :to="{ name: 'task-detail', params: { taskId: task.id } }">查看任务</router-link>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <template v-if="fulfillment">
        <el-card>
          <div class="stack">
            <header>
              <h1 class="section-title">{{ task?.title || '履约详情' }} · 履约 #{{ fulfillment.id }}</h1>
              <div class="actions">
                <DisplayLabel :value="fulfillment.status" :labels="fulfillmentStatuses" />
                <DisplayLabel :value="task?.status" :labels="taskStatuses" />
              </div>
            </header>
            <el-descriptions :column="1" border>
              <el-descriptions-item label="发布者"><TaskParticipant :user-id="fulfillment.requesterId" /></el-descriptions-item>
              <el-descriptions-item label="接单者"><TaskParticipant :user-id="fulfillment.providerId" /></el-descriptions-item>
              <el-descriptions-item label="接单时间">{{ formatDateTime(fulfillment.acceptedAt) }}</el-descriptions-item>
              <el-descriptions-item v-if="fulfillment.completedAt" label="完成时间">{{ formatDateTime(fulfillment.completedAt) }}</el-descriptions-item>
              <el-descriptions-item v-if="fulfillment.withdrawReason" label="退出原因">
                <div class="preserve-lines">{{ fulfillment.withdrawReason }}</div>
              </el-descriptions-item>
              <el-descriptions-item v-if="data?.routeHint" label="路线与交付提示">
                <div class="preserve-lines">{{ data.routeHint }}</div>
              </el-descriptions-item>
            </el-descriptions>
            <FulfillmentActions :fulfillment="fulfillment" @updated="reload" />
          </div>
        </el-card>
        <el-card v-if="dispute?.id">
          <template #header>关联争议</template>
          <div class="stack">
            <div class="actions">
              <router-link :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">争议 #{{ dispute.id }}</router-link>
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
          :task-id="fulfillment.taskId" :fulfillment-id="id" :may-review="mayReview"
        />
      </template>
    </LoadState>
  </section>
</template>
