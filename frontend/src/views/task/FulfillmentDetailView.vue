<script setup lang="ts">
import BackLink from '@/components/shared/BackLink.vue'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowUpRight, CheckCircle2, ClipboardCheck, Clock3, Ellipsis, History, Scale, CircleMinus } from '@lucide/vue'
import { getFulfillmentDetail, getTaskDetail, listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime, campusTimestamp } from '@/composables/presentation'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { automaticAcceptanceAt, collaborationStage, deliveryCancellation, fulfillmentActions, fulfillmentPeer, releaseEffect, settlementNote } from '@/composables/task/taskState'
import CollaborationDispute from '@/components/task/CollaborationDispute.vue'
import FulfillmentTerms from '@/components/task/FulfillmentTerms.vue'
import TaskExcerpt from '@/components/task/TaskExcerpt.vue'
import ReportButton from '@/components/report/ReportButton.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import TaskParticipant from '@/components/task/TaskParticipant.vue'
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
const id = computed(() => Number(route.params.fulfillmentId))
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
  return typeof back === 'string' && !!taskSummary.value?.id && router.resolve(back).path === '/tasks/' + taskSummary.value.id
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
const showDelivery = computed(() => checking.value || (mayReview.value && !dispute.value && route.query.focus !== 'reviews'))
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
const reportUser = ref<InstanceType<typeof ReportButton>>()
const reportTask = ref<InstanceType<typeof ReportButton>>()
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

const overview = useTaskOverviewStore()

function afterUpdate() {
  composing.value = false
  void overview.refresh()
  void reload()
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
watch(fulfillment, () => {
  reviews.value = undefined
  if (mayReview.value) reloadReviews()
})
watch(() => taskSummary.value?.id, taskId => {
  taskDetail.value = undefined
  if (taskId) void loadTaskDetail(() => getTaskDetail(taskId))
}, { immediate: true })
</script>

<template>
  <section class="page-narrow stack">
    <nav class="detail-crumb" aria-label="协作导航">
      <BackLink :fallback="{ name: 'my-tasks' }" label="我的任务" />
      <span class="muted">本次协作</span>
      <div v-if="fulfillment && !loading && !error" class="actions tools">
        <el-button link :icon="History" @click="historyOpen = true">进度记录</el-button>
        <el-dropdown v-if="peer?.id" trigger="click">
          <el-button text circle :icon="Ellipsis" aria-label="更多协作操作" />
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-if="negotiations && !pending" :disabled="negotiations.busy" @click="negotiations.openRelease()">申请解除合作</el-dropdown-item>
              <el-dropdown-item v-if="controls?.actions.dispute" :disabled="controls.busy" @click="controls.openDispute()">发起争议</el-dropdown-item>
              <el-dropdown-item :divided="!!controls?.actions.dispute" @click="reportUser?.open()">举报对方</el-dropdown-item>
              <el-dropdown-item v-if="!isRequester && taskSummary?.id" @click="reportTask?.open()">举报任务</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <ReportButton v-if="peer?.id" ref="reportUser" hide-trigger :fulfillment-id="id" target-type="USER" :target-id="peer.id" />
        <ReportButton v-if="!isRequester && taskSummary?.id" ref="reportTask" hide-trigger :fulfillment-id="id" target-type="TASK" :target-id="taskSummary.id" />
      </div>
    </nav>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="fulfillment && data && taskSummary" :key="id" class="paper-surface collaboration">
        <header class="heading">
          <div>
            <h1>{{ taskSummary.title }}</h1>
            <router-link v-if="taskSummary.id && !fromTask" class="original" :to="{ name: 'task-detail', params: { taskId: taskSummary.id } }">
              原任务 <ArrowUpRight :size="14" />
            </router-link>
          </div>
          <el-popover v-if="settlement || taskSummary.rewardDescription" trigger="click" placement="bottom-end" :width="238">
            <template #reference>
              <button class="payment" type="button" aria-label="查看报酬明细">
                <TaskReward :type="taskSummary.rewardType" :amount="taskSummary.rewardAmount" />
                <span>{{ paymentStatus }} <ArrowUpRight :size="13" /></span>
              </button>
            </template>
            <strong>{{ settlement || '线下报酬约定' }}</strong>
            <p v-if="taskSummary.rewardDescription" class="preserve-lines">{{ taskSummary.rewardDescription }}</p>
            <p v-else-if="!ended">完成后结算给接单者。发起争议后，结算暂停至平台裁决。</p>
            <router-link v-if="settlement" class="action-link" :to="{ name: 'points' }">查看积分明细</router-link>
          </el-popover>
          <TaskReward v-else :type="taskSummary.rewardType" :amount="taskSummary.rewardAmount" />
        </header>

        <div class="body">
          <div class="stage" :class="{ done: mayReview, warning: dispute?.status === 'OPEN' || cancelling }">
            <CheckCircle2 v-if="mayReview" />
            <CircleMinus v-else-if="ended" />
            <Scale v-else-if="dispute" />
            <ClipboardCheck v-else-if="checking" />
            <Clock3 v-else />
            <h2>{{ stage }}</h2>
          </div>
          <div class="content">
            <div v-if="peer" class="partner">
              <TaskParticipant :role="peer.role" :user-id="peer.id" :name="peer.name" />
              <ChatStartButton v-if="taskSummary.id" :peer-id="peer.id" :context="{ type: 'TASK', id: taskSummary.id }" link />
            </div>

            <NegotiationSummary v-if="pending" :item="pending" :initiator="author(pending.initiatorId)" />
            <section v-if="working && latest?.rejectedAt" class="revision">
              <h2>退回原因</h2>
              <TaskExcerpt v-if="latest.rejectReason" :text="latest.rejectReason" label="退回原因" />
            </section>
            <CollaborationDispute v-if="dispute?.id" :dispute="dispute" :evidence="evidence" :author="author" />
            <section v-else-if="ended && !mayReview" class="outcome">
              <h2>{{ timeout ? '交付超时，任务已取消' : fulfillment.status === 'WITHDRAWN' ? '本次协作已解除' : '本次协作已终止' }}</h2>
              <TaskExcerpt v-if="release?.reason" :text="release.reason" label="解除原因" />
              <p v-if="fulfillment.withdrawReason" class="preserve-lines">退出原因 · {{ fulfillment.withdrawReason }}</p>
              <p v-if="fulfillment.closedAt" class="muted">{{ formatDateTime(fulfillment.closedAt) }} 结束</p>
            </section>

            <el-alert v-if="taskError" type="error" :title="taskError" :closable="false">
              <el-button v-if="taskSummary.id" link @click="loadTaskDetail(() => getTaskDetail(taskSummary!.id!))">重试加载任务说明</el-button>
            </el-alert>
            <FulfillmentTerms v-if="working && (!composing || cancelling)" :task="task" :summary="taskSummary" :hint="data.routeHint"
              :folded="!!pending || !!latest?.rejectedAt" />
            <DeliveryForm v-if="composing && fulfillment.taskId" :expired="cancelling" :pending="!!pending" :task-id="fulfillment.taskId" :requires-proof="task?.requiresProof"
              :revision="!!latest?.rejectedAt" @cancel="composing = false" @submitted="afterUpdate" />
            <DeliveryReceipt v-if="data.submissions?.length" :submissions="data.submissions"
              :compact="!showDelivery" :completed="mayReview"
              :expanded="route.query.focus === 'delivery' || (route.query.focus === 'revision' && !working)" />
            <details v-if="!working && data.routeHint">
              <summary>私密交付提示</summary>
              <p class="preserve-lines">{{ data.routeHint }}</p>
            </details>

            <NegotiationSummary v-if="previous" :item="previous" :initiator="author(previous.initiatorId)" class="divided" />
            <FulfillmentReviews v-if="mayReview && reviews?.length" class="divided" :items="reviews" />
          </div>

          <aside>
            <template v-if="cancelling">
              <p>交付逾期已满 7 天，系统正在取消任务。</p>
              <el-button v-if="!composing" @click="afterUpdate">刷新进度</el-button>
            </template>
            <template v-else-if="working">
              <template v-if="pending">
                <p v-if="pending.kind === 'RELEASE'">请先核对实物交接。招募截止为 {{ formatDateTime(taskSummary.deadline) }}。现在同意将{{ releaseEffect(taskSummary, now) }}，双方信用不变，本次不能互评。</p>
                <p v-if="pending.kind === 'RELEASE'">答复前仍需在 {{ formatDateTime(fulfillment.deliveryDeadline) }} 前交付。</p>
                <p v-else>同意后按新时间交付，答复前原期限有效。</p>
                <p class="muted">提交交付凭证或发起争议后，申请自动失效。</p>
              </template>
              <template v-else>
                <h3>{{ latest?.rejectedAt ? '补交' : '交付' }}截止</h3>
                <strong class="due">{{ formatDateTime(fulfillment.deliveryDeadline) }}</strong>
                <p v-if="!isRequester && task?.requiresProof" class="muted">建议附上交付图片，方便对方验收。</p>
                <p v-else-if="isRequester" class="muted">对方提交后，你会收到验收通知。</p>
              </template>
              <p v-if="cancellation" class="overdue">已逾期，{{ formatDateTime(cancellation) }} 前未提交将自动取消。期间仍可交付或协商。</p>
            </template>
            <template v-else-if="checking">
              <section v-if="task?.completionStandard">
                <h3>验收要求</h3>
                <TaskExcerpt :text="task.completionStandard" label="验收要求" />
              </section>
              <span v-if="latest?.deliveryDeadline" class="muted">本轮截止 {{ formatDateTime(latest.deliveryDeadline) }}</span>
              <details class="rule">
                <summary>{{ autoAcceptAt ? formatDateTime(autoAcceptAt) + ' 起自动验收' : '自动验收规则' }}</summary>
                <p class="muted">提交满 24 小时提醒发布者，提醒后再过 24 小时仍未处理将自动验收。</p>
              </details>
              <p v-if="isRequester && !remainingReturns">已退回两次，可验收或发起争议。</p>
            </template>
            <template v-else-if="dispute?.status === 'OPEN'">
              <p class="muted">{{ formatDateTime(dispute.createdAt) }} 发起争议</p>
              <p>自动取消、验收和结算已暂停。裁决前可补充说明和图片。</p>
              <DisputeEvidenceAction v-if="dispute.id && peer" :dispute-id="dispute.id" @updated="afterUpdate" />
            </template>
            <template v-else-if="ended">
              <p v-if="mayReview" class="muted">{{ formatDateTime(fulfillment.completedAt ?? fulfillment.closedAt) }} 完成协作</p>
              <p v-if="fulfillment.status === 'WITHDRAWN' && !fulfillment.withdrawReason">解除时{{ releaseEffect(taskSummary, campusTimestamp(fulfillment.closedAt)) }}，双方信用不变。</p>
              <p v-if="settlement">{{ settlement }}</p>
              <p v-if="timeout">双方信用不变。</p>
              <FulfillmentCredit v-if="!timeout && !release" :fulfillment-id="id" :dispute-id="dispute?.id" />
              <p v-if="!mayReview" class="muted">本次协作不能互评。</p>
              <el-alert v-else-if="reviewError" type="error" :title="reviewError" :closable="false">
                <el-button link @click="reloadReviews">重试加载评价</el-button>
              </el-alert>
              <p v-else-if="reviewed" class="muted">已评价</p>
              <router-link v-else-if="!loadingReviews && reviews" class="paper-action paper-action--primary evaluate"
                :to="{ name: 'fulfillment-review', params: { fulfillmentId: id } }">去评价</router-link>
            </template>
            <FulfillmentTerms v-if="working && composing && !cancelling" :task="task" :summary="taskSummary" :hint="data.routeHint" :folded="false" />
            <div v-if="(working || checking) && !cancelling && !composing" class="actions decisions">
              <FulfillmentNegotiations v-if="permissions?.negotiate" ref="negotiations" :task="taskSummary" :fulfillment="fulfillment"
                :now="now" :pending="pending" @updated="afterUpdate" />
              <FulfillmentActions ref="controls" :fulfillment="fulfillment" :proof="latest" :remaining-returns="remainingReturns"
                :negotiating="!!pending" :reward-type="taskSummary.rewardType" @compose="composing = true" @updated="afterUpdate" />
            </div>
          </aside>
        </div>
        <el-dialog v-model="historyOpen" title="进度记录" append-to-body destroy-on-close width="min(94vw, 620px)">
          <FulfillmentHistory :negotiations="data.negotiations" :history="data.history" show-authors :user-names="userNames" />
        </el-dialog>
      </article>
    </LoadState>
  </section>
</template>

<style scoped>
.tools { margin-left: auto; }
.collaboration { --space: clamp(20px, 3vw, 32px); border: 0; overflow: hidden; overflow-wrap: anywhere; }
.heading, .partner { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.heading { padding: 24px var(--space); border-bottom: 1px solid var(--color-border-soft); }
h1, h2, h3, p { margin: 0; }
h1 { font-size: clamp(18px, 2vw, 22px); line-height: 1.45; }
h2 { font-size: 16px; }
h3 { font-size: var(--font-size-sm); color: var(--color-text-secondary); }
p { line-height: 1.75; }
.original, .payment span { display: inline-flex; align-items: center; gap: 4px; }
.original, .payment > span:last-child { margin-top: 6px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.payment { display: grid; justify-items: end; padding: 0; border: 0; cursor: pointer; background: none; white-space: nowrap; font: inherit; }
.original:hover, .payment:hover > span:last-child { color: var(--color-brand); }
.body { display: grid; grid-template-columns: minmax(0, 5fr) minmax(310px, 3fr); grid-template-rows: auto 1fr; }
.content { grid-column: 1; grid-row: 1/3; display: grid; grid-template-columns: minmax(0,1fr); align-content: start; gap: 26px; padding: var(--space); }
.partner :deep(.participant-card) { align-items: center; }
.partner :deep(.el-button) { flex: none; }
.revision, .outcome { display: grid; gap: 9px; }
.content .divided { border-top: 1px solid var(--color-border-soft); padding-top: 20px; }
summary { cursor: pointer; color: var(--color-text-secondary); }
.stage, aside { grid-column: 2; background: color-mix(in srgb, var(--color-brand) 4%, var(--color-surface)); }
.stage { grid-row: 1; display: flex; align-items: center; gap: 10px; color: var(--color-brand); padding: var(--space) var(--space) 0; }
.stage h2 { font-size: 19px; }
.stage.done { color: var(--color-success-text); }
.stage.warning, .overdue, .revision h2 { color: var(--color-warning-text); }
aside { padding: 20px var(--space) var(--space); display: flex; flex-direction: column; align-items: flex-start; gap: 12px; min-width: 0; }
aside section > h3 + * { margin-top: 6px; }
aside .muted { font-size: var(--font-size-sm); line-height: 1.7; }
.due { margin-top: -6px; font-size: 17px; }
.decisions { margin-top: auto; width: 100%; padding-top: 12px; }
.decisions:empty { display: none; }
.decisions :deep(.el-button) { flex: 1 1 auto; margin: 0; height: 38px; }
.evaluate { margin-top: auto; width: 100%; justify-content: center; }
@media (max-width: 740px) {
  .body { display: flex; flex-direction: column; }
  .stage { background: transparent; padding-top: 18px; }
  .stage h2 { font-size: 17px; }
  .heading { padding-block: 18px; align-items: start; }
  .content { gap: 18px; }
  aside { padding-block: 18px; gap: 10px; }
  .detail-crumb, .tools { gap: 5px; }
  .detail-crumb :deep(.crumb-back) { padding-inline: 0; }
}
</style>
