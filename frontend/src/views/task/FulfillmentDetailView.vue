<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { AlarmClock, FileText, Lock } from '@lucide/vue'
import { getFulfillmentDetail, getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentActions, automaticAcceptanceAt, fulfillmentPeer, settlementNote } from '@/composables/task/taskState'
import { disputeRulings } from '@/constants/governance'
import { fulfillmentStatuses } from '@/constants/task'
import ReportButton from '@/components/report/ReportButton.vue'
import TaskFrame from '@/components/task/TaskFrame.vue'
import LoadState from '@/components/shared/LoadState.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import FulfillmentActions from '@/components/task/FulfillmentActions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import FulfillmentReviews from '@/components/task/FulfillmentReviews.vue'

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
const peer = computed(() => fulfillment.value && fulfillmentPeer(fulfillment.value, task.value, session.identity?.id))
const controls = ref<InstanceType<typeof FulfillmentActions>>()
const latest = computed(() => data.value?.submissions?.[0]?.proof)
const statusText = computed(() => {
  const status = fulfillment.value?.status
  if (status === 'IN_PROGRESS') {
    if (latest.value?.rejectedAt) return isRequester.value ? '等对方补交' : '待我补交'
    return isRequester.value ? '等对方交付' : '待我交付'
  }
  if (status === 'PENDING_CONFIRMATION') return isRequester.value ? '待我验收' : '等对方验收'
  return status && fulfillmentStatuses[status]
})

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  const requesterName = fulfillment.value?.requesterName ?? task.value?.requesterName
  const providerName = fulfillment.value?.providerName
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
  if (status === 'PENDING_CONFIRMATION') return 2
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
    <nav class="detail-crumb" aria-label="协作导航">
      <BackLink :fallback="{ name: 'my-tasks' }" label="我的任务" />
      <span class="muted">本次协作</span>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <TaskFrame
        v-if="fulfillment" :key="id" :task="task ?? taskSummary" :peer="peer" :status="statusText"
        :tone="mayReview ? 'done' : dispute ? 'dispute' : 'waiting'"
        :reward-note="settlementNote(taskSummary, fulfillment.status)"
      >
        <template #facts>
          <span>{{ formatDateTime(fulfillment.acceptedAt) }} 接单</span>
        </template>
        <template #rail>
          <section>
            <router-link v-if="taskSummary?.id" class="paper-action" :to="{ name: 'task-detail', params: { taskId: taskSummary.id } }">
              <FileText :size="15" /> 查看原任务
            </router-link>
            <el-button v-if="controls?.actions.dispute" link type="warning" :disabled="controls.busy" @click="controls.openDispute">发起争议</el-button>
            <el-button v-if="controls?.actions.withdraw" link type="danger" :disabled="controls.busy" @click="controls.withdraw">退出接单</el-button>
            <div class="actions">
              <ReportButton v-if="peer?.id" :fulfillment-id="id" target-type="USER" :target-id="peer.id" label="举报对方" />
              <ReportButton v-if="!isRequester && taskSummary?.id" :fulfillment-id="id" target-type="TASK" :target-id="taskSummary.id" label="举报任务" />
            </div>
          </section>
        </template>

        <el-steps v-if="!isAbnormalEnd && !dispute" :active="stepIndex" finish-status="success" simple>
          <el-step title="已接单" />
          <el-step :title="stepIndex > 1 ? '已交付' : latest?.rejectedAt ? '补交' : '执行与交付'" />
          <el-step :title="mayReview ? '已完成' : '验收与完成'" />
        </el-steps>
        <section v-if="dispute?.id" class="dispute-info">
          <h2>{{ dispute.ruling ? disputeRulings[dispute.ruling] : '自动验收和结算已暂停' }}</h2>
          <p class="preserve-lines">{{ dispute.reason }}</p>
          <router-link class="action-link" :to="{ name: 'dispute-detail', params: { disputeId: dispute.id } }">
            {{ dispute.status === 'OPEN' ? '查看争议与补证' : '查看裁决' }}
          </router-link>
        </section>
        <section v-if="mayReview">
          <h2>{{ formatDateTime(fulfillment.completedAt ?? fulfillment.closedAt) }} 完成协作</h2>
          <p>{{ taskSummary?.rewardType === 'ONLINE' ? '托管报酬已结算给接单者。' : '' }}双方可各评价一次。</p>
        </section>
        <section v-else-if="isAbnormalEnd">
          <h2>{{ fulfillment.status === 'WITHDRAWN' ? '接单者已退出' : '本次协作已终止' }}</h2>
          <p v-if="fulfillment.withdrawReason" class="preserve-lines">退出原因 · {{ fulfillment.withdrawReason }}</p>
          <p>{{ settlementNote(taskSummary, fulfillment.status) }} 本次协作不能互评。</p>
        </section>
        <FulfillmentReviews
          v-if="fulfillment.taskId && mayReview" :task-id="fulfillment.taskId"
          :fulfillment-id="id" :may-review="mayReview"
        />

        <el-alert v-if="taskError" type="error" :title="taskError" :closable="false">
          <el-button v-if="taskSummary?.id" link @click="loadTaskDetail(() => getTaskDetail(taskSummary!.id!))">重试加载任务说明</el-button>
        </el-alert>
        <section v-if="task?.completionStandard">
          <h2>交付标准</h2>
          <p class="preserve-lines">{{ task.completionStandard }}</p>
          <p v-if="task.requiresProof" class="muted">建议附上交付图片</p>
        </section>
        <section v-if="data?.routeHint" class="route-callout" :class="{ secondary: fulfillment.status !== 'IN_PROGRESS' }">
          <strong><Lock :size="14" /> 路线与交付私密提示</strong>
          <p class="preserve-lines">{{ data.routeHint }}</p>
        </section>
        <CompletionSubmissions
          v-if="latest" :submissions="data?.submissions?.slice(0, 1)" show-authors :user-names="userNames" class="latest"
          title="完成说明"
        />
        <FulfillmentActions
          ref="controls" :fulfillment="fulfillment" :proof="latest"
          :reward-type="taskSummary?.rewardType" @updated="afterUpdate"
        />
        <div v-if="fulfillment.status === 'PENDING_CONFIRMATION'" class="timer">
          <AlarmClock :size="16" />
          {{ autoAcceptAt ? formatDateTime(autoAcceptAt) + ' 起仍未处理，系统将自动验收。' : '提交满 24 小时后提醒发布者，提醒后再过 24 小时仍未处理，系统将自动验收。' }}
        </div>
        <section v-if="task?.description" class="secondary">
          <h2>任务说明</h2><p class="preserve-lines">{{ task.description }}</p>
        </section>
        <CompletionSubmissions
          v-if="(data?.submissions?.length ?? 0) > 1" :submissions="data?.submissions?.slice(1)"
          show-authors :user-names="userNames" title="此前提交"
        />
        <FulfillmentHistory class="secondary" :history="data?.history" show-authors :user-names="userNames" />
      </TaskFrame>
    </LoadState>
  </section>
</template>

<style scoped>
.secondary { order: 1; }
.timer { display: flex; align-items: center; gap: 8px; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.timer svg { flex: none; color: var(--color-warning-text); }
.task-frame :deep(.task-body .latest) { padding: 16px; border: 1px solid var(--color-border); border-radius: 10px; }
.dispute-info { display: grid; gap: 6px; }
.actions { justify-content: center; }
</style>
