<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, FileText, History, Maximize2 } from '@lucide/vue'
import { getFulfillmentDetail, getTaskDetail, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineMoment, noticeTime, campusTimestamp } from '@/composables/presentation'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { automaticAcceptanceAt, collaborationStage, collaborationTiming, deliveryCancellation, fulfillmentActions, fulfillmentPeer, releaseEffect, settlementNote } from '@/composables/task/taskState'
import TaskRowHeader, { type TaskRowProps } from './TaskRowHeader.vue'
import CollaborationDispute from '@/components/task/CollaborationDispute.vue'
import FulfillmentTerms from '@/components/task/FulfillmentTerms.vue'
import TaskExcerpt from '@/components/task/TaskExcerpt.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import DeliveryForm from '@/components/task/DeliveryForm.vue'
import DeliveryReceipt from '@/components/task/DeliveryReceipt.vue'
import DisputeEvidenceAction from '@/components/task/DisputeEvidenceAction.vue'
import NegotiationSummary from '@/components/task/NegotiationSummary.vue'
import FulfillmentCredit from '@/components/task/FulfillmentCredit.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FulfillmentNegotiations from '@/components/task/FulfillmentNegotiations.vue'
import FulfillmentActions from '@/components/task/FulfillmentActions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import FulfillmentReviews from '@/components/task/FulfillmentReviews.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const props = defineProps<{ id: number; row?: TaskRowProps }>()
const id = computed(() => props.id)
const { data, loading, error, load } = useRequest<Schema<'FulfillmentDetailView'>>()
const { data: taskDetail, error: taskError, load: loadTaskDetail } = useRequest<Schema<'TaskListItemView'>>()
const fulfillment = computed(() => data.value?.fulfillment)
const taskSummary = computed(() => data.value?.task)
const task = computed(() => taskDetail.value?.id === taskSummary.value?.id ? taskDetail.value : undefined)
const dispute = computed(() => data.value?.dispute)
const permissions = computed(() => fulfillment.value && fulfillmentActions(fulfillment.value, session.identity?.id))
const mayReview = computed(() => permissions.value?.review)
const fromTask = computed(() => {
  const back = router.options.history.state.back
  return !props.row && typeof back === 'string' && !!taskSummary.value?.id && router.resolve(back).path === '/tasks/' + taskSummary.value.id
})
const isRequester = computed(() => !!session.identity && fulfillment.value?.requesterId === session.identity.id)
const peer = computed(() => fulfillment.value && fulfillmentPeer(fulfillment.value, task.value, session.identity?.id))
const controls = ref<InstanceType<typeof FulfillmentActions>>()
const latest = computed(() => data.value?.submissions?.[0]?.proof)
const remainingReturns = computed(() => Math.max(0, 2 - (data.value?.submissions?.filter(item => item.proof?.rejectedAt).length ?? 0)))
const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))
const cancellation = computed(() => deliveryCancellation(fulfillment.value?.deliveryDeadline, now.value))
const cancelling = computed(() => fulfillment.value?.status === 'IN_PROGRESS'
  && !!cancellation.value && campusTimestamp(cancellation.value) <= now.value)
const timeout = computed(() => data.value?.history?.some(item => item.eventType === 'DELIVERY_TIMEOUT_CANCELLED'))
const stage = computed(() => data.value && collaborationStage(data.value, session.identity?.id, now.value))
const working = computed(() => fulfillment.value?.status === 'IN_PROGRESS')
const checking = computed(() => fulfillment.value?.status === 'PENDING_CONFIRMATION')
const ended = computed(() => ['COMPLETED', 'TERMINATED', 'WITHDRAWN'].includes(fulfillment.value?.status ?? ''))
const timing = computed(() => data.value && collaborationTiming(data.value, session.identity?.id, now.value))
const tone = computed(() => {
  if (mayReview.value) return 'done'
  if (ended.value) return 'closed'
  if (dispute.value || (working.value && cancellation.value)) return 'warning'
  if (pending.value) return pending.value.initiatorId === session.identity?.id ? 'waiting' : 'pending'
  return permissions.value?.submit || permissions.value?.confirm ? 'pending' : 'waiting'
})
const pending = computed(() => working.value && !cancelling.value ? data.value?.negotiations?.find(item => item.status === 'PENDING') : undefined)
const release = computed(() => data.value?.negotiations?.find(item => item.kind === 'RELEASE' && item.status === 'ACCEPTED'))
const previous = computed(() => data.value?.negotiations?.find(item => item.id === Number(route.query.negotiation) && item.status !== 'PENDING' && item !== release.value))
const evidence = computed(() => data.value?.history?.filter(item => item.eventType === 'DISPUTE_EVIDENCE_ADDED').at(-1))
const settlement = computed(() => settlementNote(taskSummary.value, fulfillment.value?.status))
const paymentStatus = computed(() => {
  if (!settlement.value) return '查看约定'
  if (fulfillment.value?.status === 'COMPLETED') return '已结算'
  return ended.value ? '已退回' : '已托管'
})
const negotiations = ref<InstanceType<typeof FulfillmentNegotiations>>()
const composing = ref(false)
const historyOpen = ref(false)
const { data: reviews, loading: loadingReviews, error: reviewError, load: loadReviews } = useRequest<Schema<'ReviewView'>[]>()
const reviewed = computed(() => reviews.value?.some(item => item.reviewerId === session.identity?.id))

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

function author(user?: number) {
  if (user === session.identity?.id) return '我'
  return user && userNames.value[user] || '对方'
}

const panel = ref<HTMLElement>()
const overview = useTaskOverviewStore()

watch(composing, (editing, _, onCleanup) => {
  if (!props.row || !editing) return
  overview.editingDelivery = true
  onCleanup(() => { overview.editingDelivery = false })
}, { flush: 'sync' })

watch(fulfillment, (record, previousRecord) => {
  if (!props.row || !record || previousRecord) return
  const link = panel.value?.querySelector<HTMLElement>('.card-link')
  if (document.activeElement === document.body) link?.focus({ preventScroll: true })
  panel.value?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })

function afterUpdate() {
  composing.value = false
  void reload()
  void overview.refresh()
}

function reload() {
  return load(() => getFulfillmentDetail(id.value))
}

function reloadReviews() {
  const taskId = fulfillment.value?.taskId
  if (taskId) void loadReviews(() => listReviews(taskId, { fulfillmentId: id.value }))
}

watch([id, () => session.identity?.id], () => {
  historyOpen.value = false
  composing.value = false
  data.value = undefined
  void reload()
}, { immediate: true })
watch(() => overview.revision, () => {
  if (props.row && !loading.value) void reload()
})
watch(fulfillment, () => {
  if (mayReview.value) reloadReviews()
  else reviews.value = undefined
})
watch(() => taskSummary.value?.id, taskId => {
  taskDetail.value = undefined
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
}, { immediate: true })
</script>

<template>
  <div ref="panel" role="region" class="collaboration" :class="{ inline: row }" aria-label="本次协作">
    <TaskRowHeader v-if="row && (!data || error)" v-bind="row" :toggle-id="id" expanded />
    <LoadState :loading="loading && !data" :error="error" @retry="reload">
      <template v-if="fulfillment && data && taskSummary">
        <TaskRowHeader :to="row?.to" :toggle-id="row && id" :expanded="!!row" :title="taskSummary.title"
          :peer-name="peer?.name" :peer-id="peer?.id" :progress="stage" :tone="tone"
          :deadline="timing?.deadline" :time="timing?.time ?? row?.time">
          <div v-if="peer?.id" class="peer card-control">
            <router-link :to="{ name: 'user-profile', params: { userId: peer.id } }">
              {{ isRequester ? '接单人' : '发布人' }} {{ peer.name }}
            </router-link>
            <ChatStartButton v-if="taskSummary.id" :peer-id="peer.id" :context="{ type: 'TASK', id: taskSummary.id }" link />
          </div>
          <el-popover v-if="settlement || taskSummary.rewardDescription" trigger="click" placement="bottom-end" :width="238">
            <template #reference>
              <button class="payment card-control" type="button" aria-label="查看报酬明细">
                <TaskReward :type="taskSummary.rewardType" :amount="taskSummary.rewardAmount" />
                {{ paymentStatus }} <ChevronDown :size="13" />
              </button>
            </template>
            <strong>{{ settlement || '线下报酬约定' }}</strong>
            <p v-if="taskSummary.rewardDescription" class="preserve-lines">{{ taskSummary.rewardDescription }}</p>
            <p v-else-if="!ended">完成后结算给接单者。发起争议后，结算暂停至平台裁决。</p>
            <router-link v-if="settlement" class="action-link" :to="{ name: 'points' }">查看积分明细</router-link>
          </el-popover>
          <TaskReward v-else :type="taskSummary.rewardType" :amount="taskSummary.rewardAmount" />
        </TaskRowHeader>

        <div class="content">
          <el-alert v-if="taskError" type="error" :title="taskError" :closable="false">
            <el-button v-if="taskSummary.id" link @click="loadTaskDetail(() => getTaskDetail(taskSummary!.id!))">重试加载任务说明</el-button>
          </el-alert>
          <NegotiationSummary v-if="previous" :item="previous" :initiator="author(previous.initiatorId)" class="inset" />
          <section v-if="cancelling" class="decision">
            <p>系统正在取消任务，取消后可在这里查看结果。</p>
            <el-button v-if="!composing" @click="afterUpdate">刷新进度</el-button>
          </section>
          <p v-else-if="working && cancellation" class="overdue">已过交付时间。<template v-if="pending">{{ formatDateTime(cancellation) }} 前未提交将自动取消。</template>自动取消前仍可交付或协商。</p>

          <section v-if="working && !cancelling" v-show="pending" class="negotiation inset">
            <template v-if="pending">
              <NegotiationSummary :item="pending" :initiator="author(pending.initiatorId)" />
              <p v-if="pending.kind === 'RELEASE'">请先核对实物交接。招募截止为 {{ formatDateTime(taskSummary.deadline) }}。现在同意将{{ releaseEffect(taskSummary, now) }}，双方信用不变，本次不能互评。</p>
            </template>
            <div v-if="permissions?.negotiate && !composing" class="decision">
              <span v-if="pending" class="muted">
                <template v-if="pending.kind === 'RELEASE'">答复前仍需在 {{ formatDateTime(fulfillment.deliveryDeadline) }} 前交付。</template>
                <template v-else>同意前仍按原期限交付。</template>
                提交凭证或发起争议后，申请失效。
              </span>
              <div class="actions">
                <FulfillmentNegotiations ref="negotiations" :task="taskSummary" :fulfillment="fulfillment"
                  :now="now" :pending="pending" @updated="afterUpdate" />
              </div>
            </div>
          </section>
          <section v-if="working && latest?.rejectedAt" class="revision">
            <h2>退回原因</h2>
            <TaskExcerpt v-if="latest.rejectReason" :text="latest.rejectReason" label="退回原因" />
          </section>
          <FulfillmentTerms v-if="working" :task="task" :summary="taskSummary" :hint="data.routeHint"
            :folded="!!pending || !!latest?.rejectedAt" />
          <DeliveryForm v-if="composing && working && fulfillment.taskId" class="inset" :expired="cancelling"
            :pending="!!pending" :task-id="fulfillment.taskId" :requires-proof="task?.requiresProof"
            :revision="!!latest?.rejectedAt" @cancel="composing = false" @submitted="afterUpdate" />

          <div v-if="(working || checking) && !cancelling && !composing" v-show="checking || permissions?.submit" :class="{ inset: checking }" class="review">
            <section v-if="checking" class="comparison">
              <DeliveryReceipt v-if="data.submissions?.length" :submissions="data.submissions" :compact="false" :expanded="false" />
              <div class="criteria">
                <h2 v-if="task?.completionStandard">验收要求</h2>
                <TaskExcerpt v-if="task?.completionStandard" :text="task.completionStandard" label="验收要求" />
                <span v-if="latest?.deliveryDeadline" class="muted">约定 {{ formatDeadlineMoment(latest.deliveryDeadline) }} 前交付</span>
              </div>
            </section>
            <p v-if="checking && isRequester && !remainingReturns" class="muted">已退回两次，可验收或发起争议。</p>
            <div class="decision">
              <details v-if="checking">
                <summary>{{ autoAcceptAt ? formatDateTime(autoAcceptAt) + ' 起自动验收' : '自动验收规则' }}</summary>
                <p class="muted">提交满 24 小时提醒发布者，提醒后再过 24 小时仍未处理将自动验收。</p>
              </details>
              <div class="actions">
                <FulfillmentActions ref="controls" :fulfillment="fulfillment" :proof="latest" :remaining-returns="remainingReturns"
                  :negotiating="!!pending" :reward-type="taskSummary.rewardType" @compose="composing = true" @updated="afterUpdate" />
              </div>
            </div>
          </div>

          <CollaborationDispute v-if="dispute?.id" :dispute="dispute" :evidence="evidence" :author="author" />
          <div v-if="dispute?.id && dispute.status === 'OPEN'" class="decision">
            <p class="muted">{{ formatDateTime(dispute.createdAt) }} 发起争议。自动取消、自动验收和结算已暂停。</p>
            <DisputeEvidenceAction v-if="peer" :dispute-id="dispute.id" @updated="afterUpdate" />
          </div>
          <section v-if="ended" class="outcome">
            <template v-if="!dispute && !mayReview">
              <h2>{{ timeout ? '交付超时，任务已取消' : fulfillment.status === 'WITHDRAWN' ? '本次协作已解除' : '本次协作已终止' }}</h2>
              <TaskExcerpt v-if="release?.reason" :text="release.reason" label="解除原因" />
              <p v-if="fulfillment.withdrawReason" class="preserve-lines">退出原因 · {{ fulfillment.withdrawReason }}</p>
              <p v-if="fulfillment.closedAt" class="muted">{{ formatDateTime(fulfillment.closedAt) }} 结束</p>
            </template>
            <p v-if="fulfillment.status === 'WITHDRAWN' && !fulfillment.withdrawReason">解除时{{ releaseEffect(taskSummary, campusTimestamp(fulfillment.closedAt)) }}，双方信用不变。</p>
            <div class="decision">
              <div class="actions muted">
                <time v-if="mayReview" :datetime="fulfillment.completedAt ?? fulfillment.closedAt">
                  {{ noticeTime(fulfillment.completedAt ?? fulfillment.closedAt) }} {{ dispute?.ruling ? '裁决完成' : '完成协作' }}
                </time>
                <span v-if="settlement && mayReview">{{ isRequester ? '已向' + (peer?.name || '接单者') + '结算 ' + taskSummary.rewardAmount + ' 积分' : taskSummary.rewardAmount + ' 积分已到账' }}</span>
                <span v-else-if="settlement">{{ settlement }}</span>
                <span v-if="timeout">双方信用不变。</span>
                <FulfillmentCredit v-if="!timeout && !release" :fulfillment-id="id" :dispute-id="dispute?.id" />
                <span v-if="!mayReview">本次协作不能互评。</span>
              </div>
              <el-alert v-if="reviewError" type="error" :title="reviewError" :closable="false">
                <el-button link @click="reloadReviews">重试加载评价</el-button>
              </el-alert>
              <el-button v-else-if="mayReview && !reviewed && !loadingReviews && reviews" type="primary"
                @click="router.push({ name: 'fulfillment-review', params: { fulfillmentId: id } })">去评价</el-button>
            </div>
            <FulfillmentReviews v-if="mayReview && reviews?.length" :items="reviews" />
          </section>
          <DeliveryReceipt v-if="!checking && data.submissions?.length" compact :submissions="data.submissions"
            :expanded="route.query.focus === 'delivery' || (route.query.focus === 'revision' && !working)" />
          <details v-if="!working && !ended && data.routeHint">
            <summary>私密交付提示</summary>
            <p class="preserve-lines">{{ data.routeHint }}</p>
          </details>

          <footer>
            <router-link v-if="taskSummary.id && !fromTask" :to="{ name: 'task-detail', params: { taskId: taskSummary.id } }">
              <FileText :size="15" />原任务
            </router-link>
            <button type="button" :aria-expanded="historyOpen" @click="historyOpen = !historyOpen">
              <History :size="15" />{{ historyOpen ? '收起记录' : '进度记录' }}
            </button>
            <TaskOptions v-if="peer?.id" label="更多协作操作" :user-id="peer.id" :task-id="!isRequester ? taskSummary.id : undefined">
              <el-dropdown-item v-if="row" :icon="Maximize2" @click="router.push({ name: 'fulfillment-detail', params: { fulfillmentId: id } })">单独查看</el-dropdown-item>
              <el-dropdown-item v-if="negotiations?.canExtend && !pending" :disabled="negotiations.busy" @click="negotiations.openExtend()">申请延期</el-dropdown-item>
              <el-dropdown-item v-if="negotiations && !pending" :disabled="negotiations.busy" @click="negotiations.openRelease()">申请解除合作</el-dropdown-item>
              <el-dropdown-item v-if="controls?.actions.dispute" :disabled="controls.busy" @click="controls.openDispute()">发起争议</el-dropdown-item>
            </TaskOptions>
          </footer>
          <section v-if="historyOpen" class="inset">
            <details v-if="ended && data.routeHint">
              <summary>私密交付提示</summary>
              <p class="preserve-lines">{{ data.routeHint }}</p>
            </details>
            <FulfillmentHistory :negotiations="data.negotiations" :history="data.history" show-authors :user-names="userNames" />
          </section>
        </div>
      </template>
    </LoadState>
  </div>
</template>
<style scoped>
.collaboration { container-type: inline-size; overflow-wrap: anywhere; }
.content, .revision, .outcome, .criteria, .review, .negotiation {
  display: grid; grid-template-columns: minmax(0,1fr); align-content: start; gap: 8px;
}
.content { gap: 16px; }
.inline { scroll-margin: calc(var(--header-offset, 60px) + 12px) 0 32px; }
.inline .content { margin: 0 28px 0 60px; }
.inset { background: var(--color-surface-subtle); padding: 16px 18px; border-radius: 9px; }
.inline .inset { background: var(--color-surface); }
.negotiation.inset, .review.inset { gap: 16px; }
h2, p { margin: 0; }
h2 { font-size: var(--font-size-base); }
p { line-height: 1.75; }
.peer, .payment, footer, footer a, footer button { display: flex; align-items: center; gap: 6px; }
.payment, footer button { padding: 0; background: none; border: 0; font: inherit; color: inherit; }
.peer :deep(.el-button), .peer a:hover, .payment:hover { color: var(--color-brand); font-size: inherit; }
.overdue, .revision h2 { color: var(--color-warning-text); }
.decision { display: flex; flex-wrap: wrap; gap: 12px; justify-content: space-between; align-items: center; }
.decision > .actions:last-child { margin-left: auto; justify-content: flex-end; }
.decision > .muted { flex: 1 1 260px; }
.decision > :deep(.el-button), .decision .actions :deep(.el-button) { height: 34px; margin-left: 0; }
.outcome { gap: 16px; }
.comparison { display: grid; grid-template-columns: minmax(0,1.3fr) minmax(0,1fr); gap: 24px; }
.comparison ~ .decision { border-top: 1px solid var(--color-divider); padding-top: 14px; }
.content :deep(summary) {
  cursor: pointer; display: flex; align-items: center; gap: 6px; font-size: var(--font-size-sm);
  color: var(--color-text-secondary); list-style: none; width: fit-content;
}
.content :deep(summary::-webkit-details-marker) { display: none; }
.content :deep(summary::before) { display: none; }
.content :deep(summary::after) {
  content: ''; flex: none; width: 6px; height: 6px; margin: -3px 3px 0;
  border-right: 1.5px solid; border-bottom: 1.5px solid; transform: rotate(45deg);
}
.content :deep(details[open] > summary::after) { transform: rotate(-135deg); margin-top: 3px; }
details p { margin-top: 6px; }
footer { gap: 8px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
footer a, footer button { padding: 4px 6px; border-radius: var(--radius-sm); }
footer > :first-child { margin-left: -6px; }
footer :deep(.el-dropdown) { margin-left: auto; margin-right: -6px; }
footer a:hover, footer button:hover { background: var(--color-surface-hover); color: var(--color-brand); }
.collaboration:not(.inline) footer { border-top: 1px solid var(--color-divider); padding-top: 12px; }
@container (max-width: 710px) {
  .inline .content { margin-right: 0; }
  .comparison { grid-template-columns: minmax(0,1fr); gap: 16px; }
}
@container (max-width: 560px) {
  .inline .content { margin: 0; }
  .content { font-size: .875rem; gap: 12px; }
  .inset { padding: 12px; }
  footer { gap: 2px; }
}
</style>
