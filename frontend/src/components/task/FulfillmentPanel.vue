<script setup lang="ts">
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, FileText, History, Maximize2 } from '@lucide/vue'
import { listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineMoment, noticeTime, campusTimestamp } from '@/composables/presentation'
import { cancellationReasons } from '@/constants/task'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { collaborationStage, collaborationTiming, pendingRelease, taskActions, collaborationPeer, releaseEffect, settlementNote } from '@/composables/task/taskState'
import TaskRowHeader, { type TaskRowProps } from './TaskRowHeader.vue'
import CollaborationDispute from '@/components/task/CollaborationDispute.vue'
import FulfillmentTerms from '@/components/task/FulfillmentTerms.vue'
import TaskExcerpt from '@/components/task/TaskExcerpt.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import DeliveryForm from '@/components/task/DeliveryForm.vue'
import CompletionSubmissions from '@/components/task/CompletionSubmissions.vue'
import DeliveryReceipt from '@/components/task/DeliveryReceipt.vue'
import DisputeEvidenceAction from '@/components/task/DisputeEvidenceAction.vue'
import NegotiationSummary from '@/components/task/NegotiationSummary.vue'
import FulfillmentNegotiations from '@/components/task/FulfillmentNegotiations.vue'
import FulfillmentActions from '@/components/task/FulfillmentActions.vue'
import FulfillmentHistory from '@/components/task/FulfillmentHistory.vue'
import FulfillmentReviews from '@/components/task/FulfillmentReviews.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const props = defineProps<{ task: Schema<'TaskDetailView'>; row?: TaskRowProps }>()
const emit = defineEmits<{ updated: [] }>()
const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))

const id = computed(() => props.task.id)
const dispute = computed(() => props.task.dispute)
const permissions = computed(() => taskActions(props.task, now.value))
const mayReview = computed(() => permissions.value.review)
const isRequester = computed(() => props.task.myRole === 'REQUESTER')
const peer = computed(() => collaborationPeer(props.task))
const controls = ref<InstanceType<typeof FulfillmentActions>>()
const latest = computed(() => props.task.submissions?.[0]?.proof)
const linkedSubmission = computed(() => props.task.submissions?.find(item => item.proof?.id === Number(route.query.proof)))
const remainingReturns = computed(() => Math.max(0, 2 - (props.task.submissions?.filter(item => item.proof?.rejectedAt).length ?? 0)))
const working = computed(() => props.task.status === 'IN_PROGRESS')
const checking = computed(() => props.task.status === 'PENDING_CONFIRMATION')
const ended = computed(() => props.task.status === 'COMPLETED' || props.task.status === 'CANCELLED')
const elapsed = computed(() => (working.value || checking.value) && !permissions.value.dispute)
const overdue = computed(() => working.value && campusTimestamp(props.task.deliveryDeadline) < now.value)
const stage = computed(() => collaborationStage(props.task, session.identity?.id, now.value))
const timing = computed(() => collaborationTiming(props.task, session.identity?.id, now.value))
const pending = computed(() => pendingRelease(props.task, now.value))
const release = computed(() => props.task.negotiations?.find(item => item.status === 'ACCEPTED'))
const previous = computed(() => props.task.negotiations?.find(item => item.id === Number(route.query.negotiation) && item.status !== 'PENDING'))
const evidence = computed(() => props.task.history?.filter(item => item.eventType === 'DISPUTE_EVIDENCE_ADDED').at(-1))
const settlement = computed(() => settlementNote(props.task))
const paymentStatus = computed(() => {
  switch (props.task.escrowStatus) {
    case 'SETTLED': return '已结算'
    case 'REFUNDED': return '已退回'
    case 'FROZEN': return '已托管'
    default: return '查看约定'
  }
})
const tone = computed(() => {
  if (mayReview.value) return 'done'
  if (ended.value) return 'closed'
  if (dispute.value || overdue.value) return 'warning'
  if (pending.value) return pending.value.initiatorId === session.identity?.id ? 'waiting' : 'pending'
  return permissions.value.submit || permissions.value.confirm ? 'pending' : 'waiting'
})
const negotiations = ref<InstanceType<typeof FulfillmentNegotiations>>()
const composing = ref(false)
const historyOpen = ref(false)
const { data: reviews, loading: loadingReviews, error: reviewError, load: loadReviews } = useRequest<Schema<'ReviewView'>[]>()
const reviewed = computed(() => reviews.value?.some(item => item.reviewerId === session.identity?.id))

const userNames = computed<Record<number, string>>(() => {
  const map: Record<number, string> = {}
  const { requesterId, requesterName, providerId, providerName } = props.task
  if (requesterId && requesterName) map[requesterId] = requesterName
  if (providerId && providerName) map[providerId] = providerName
  return map
})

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

onMounted(() => {
  if (!props.row) {
    if (route.hash === '#collaboration') panel.value?.scrollIntoView({ block: 'start' })
    return
  }
  const link = panel.value?.querySelector<HTMLElement>('.card-link')
  if (document.activeElement === document.body) link?.focus({ preventScroll: true })
  panel.value?.scrollIntoView({ block: 'nearest' })
})

watch([panel, () => route.fullPath, reviews], () => {
  if (props.row) return
  panel.value?.querySelector('[data-notice-target]')?.scrollIntoView({ block: 'center' })
}, { flush: 'post' })

function afterUpdate() {
  composing.value = false
  emit('updated')
}

function reloadReviews() {
  const taskId = id.value
  if (taskId) void loadReviews(() => listReviews(taskId))
}
watch(() => props.task, () => {
  if (mayReview.value) reloadReviews()
  else reviews.value = undefined
}, { immediate: true })

watch([elapsed, pending], ([expired, current], [wasExpired, old]) => {
  if (composing.value) return
  if ((expired && !wasExpired) || (old && !current && props.task.negotiations?.includes(old))) emit('updated')
})
</script>

<template>
  <div ref="panel" role="region" class="collaboration" :class="{ inline: row }" aria-label="本次协作">
    <TaskRowHeader v-if="row" :to="row.to" :toggle-id="id" expanded :title="task.title"
      :peer-name="peer?.name" :peer-id="peer?.id" :progress="stage" :tone="tone"
      :deadline="timing?.deadline" :time="timing?.time ?? row?.time">
      <div v-if="peer?.id" class="peer card-control">
        <router-link :to="{ name: 'user-profile', params: { userId: peer.id } }">
          {{ isRequester ? '接单人' : '发布人' }} {{ peer.name }}
        </router-link>
        <ChatStartButton v-if="task.id" :peer-id="peer.id" :context="{ type: 'TASK', id: task.id }" link />
      </div>
      <el-popover v-if="settlement || task.rewardDescription" trigger="click" placement="bottom-end" :width="238">
        <template #reference>
          <button class="payment card-control" type="button" aria-label="查看报酬明细">
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" />
            {{ paymentStatus }} <ChevronDown :size="13" />
          </button>
        </template>
        <strong>{{ settlement || '线下报酬约定' }}</strong>
        <p v-if="task.rewardDescription" class="preserve-lines">{{ task.rewardDescription }}</p>
        <p v-else-if="!ended">完成后结算给接单者。发起争议后，结算暂停至平台裁决。</p>
        <router-link v-if="settlement" class="action-link" :to="{ name: 'points' }">查看积分明细</router-link>
      </el-popover>
      <TaskReward v-else :type="task.rewardType" :amount="task.rewardAmount" />
    </TaskRowHeader>

    <div v-else class="decision">
      <h2>{{ stage }}</h2>
      <span class="tabular">{{ timing.deadline || timing.time }}</span>
    </div>
    <div class="content">
      <NegotiationSummary v-if="previous" data-notice-target :item="previous" :initiator="author(previous.initiatorId)" class="inset" />
      <section v-if="elapsed" class="decision">
        <p>{{ working ? '交付逾期已满 24 小时，等待系统取消。' : '已到自动验收时间，等待系统处理。' }}</p>
        <el-button v-if="!composing" @click="afterUpdate">刷新进度</el-button>
      </section>
      <p v-else-if="overdue" class="overdue">已过交付时间。{{ formatDateTime(task.cancellationAt) }} 前未提交将自动取消。自动取消前仍可交付、延期或协商解除。</p>
      <section v-if="permissions.negotiate" v-show="pending" class="negotiation inset">
        <template v-if="pending">
          <NegotiationSummary :item="pending" :data-notice-target="pending.id === Number(route.query.negotiation) || undefined" :initiator="author(pending.initiatorId)" />
          <p>请先核对实物交接。同意后将{{ releaseEffect(task) }}，双方不能互评。</p>
          <p class="muted">交付截止为 {{ formatDateTime(task.deliveryDeadline) }}。提交凭证或发起争议后，申请失效。</p>
        </template>
        <div v-if="!composing" class="actions">
          <FulfillmentNegotiations ref="negotiations" :task="task" :now="now" :pending="pending" @updated="afterUpdate" />
        </div>
      </section>
      <section v-if="working && latest?.rejectedAt" class="revision">
        <h2>退回原因</h2>
        <TaskExcerpt v-if="latest.rejectReason" :text="latest.rejectReason" label="退回原因" />
      </section>
      <FulfillmentTerms v-if="working && row" :task="task"
        :folded="!!pending || !!latest?.rejectedAt" />
      <DeliveryForm v-if="composing && working && task.id" class="inset" :expired="elapsed"
        :pending="!!pending" :task-id="task.id" :requires-proof="task.requiresProof"
        :revision="!!latest?.rejectedAt" @cancel="composing = false" @updated="afterUpdate" />

      <div v-if="(working || checking) && !composing" v-show="checking || permissions?.submit" :class="{ inset: checking }" class="review">
        <section v-if="checking" class="comparison" :data-notice-target="latest?.id === Number(route.query.proof) || undefined">
          <DeliveryReceipt v-if="task.submissions?.length" :submissions="task.submissions" :compact="false" :expanded="false" />
          <div class="criteria">
            <h2 v-if="task.completionStandard">验收要求</h2>
            <TaskExcerpt v-if="task.completionStandard" :text="task.completionStandard" label="验收要求" />
            <span v-if="latest?.deliveryDeadline" class="muted">约定 {{ formatDeadlineMoment(latest.deliveryDeadline) }} 前交付</span>
          </div>
        </section>
        <p v-if="checking && isRequester && !remainingReturns" class="muted">已退回两次，可验收或发起争议。</p>
        <div class="decision">
          <details v-if="checking">
            <summary>{{ task.autoConfirmAt ? formatDateTime(task.autoConfirmAt) + ' 自动验收' : '自动验收规则' }}</summary>
            <p class="muted">提交满 24 小时提醒发布者，提交满 48 小时仍未处理将自动验收。</p>
          </details>
          <div class="actions">
            <FulfillmentActions ref="controls" :task="task" :now="now" :proof="latest" :remaining-returns="remainingReturns"
              :negotiating="!!pending" @compose="composing = true" @updated="afterUpdate" />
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
          <h2>{{ task.cancellationReason ? cancellationReasons[task.cancellationReason] : '任务已取消' }}</h2>
          <TaskExcerpt v-if="release?.reason && !previous" :text="release.reason" label="解除原因" />
          <p v-if="task.cancelledAt" class="muted">{{ formatDateTime(task.cancelledAt) }} 结束</p>
        </template>
        <div class="decision">
          <div class="actions muted">
            <time v-if="mayReview" :datetime="task.completedAt">
              {{ noticeTime(task.completedAt) }} {{ dispute?.ruling ? '裁决完成' : '完成协作' }}
            </time>
            <span v-if="settlement">{{ settlement }}</span>
            <span v-if="!mayReview">本次协作不能互评。</span>
          </div>
          <el-alert v-if="reviewError" type="error" :title="reviewError" :closable="false">
            <el-button link @click="reloadReviews">重试加载评价</el-button>
          </el-alert>
          <el-button v-else-if="mayReview && !reviewed && !loadingReviews && reviews" type="primary"
            @click="router.push({ name: 'task-review', params: { taskId: id } })">去评价</el-button>
        </div>
        <FulfillmentReviews v-if="mayReview && reviews?.length" :items="reviews" :data-notice-target="route.query.focus === 'reviews' || undefined" />
      </section>
      <DeliveryReceipt v-if="!checking && task.submissions?.length" compact :submissions="task.submissions"
        :expanded="!!linkedSubmission" />
      <CompletionSubmissions v-else-if="checking && linkedSubmission && linkedSubmission.proof !== latest"
        title="通知中的历史凭证" :submissions="[linkedSubmission]" />
      <details v-if="row && !working && !ended && task.routeHint">
        <summary>私密交付提示</summary>
        <p class="preserve-lines">{{ task.routeHint }}</p>
      </details>

      <footer>
        <router-link v-if="row && task.id" :to="{ name: 'task-detail', params: { taskId: task.id } }">
          <FileText :size="15" />原任务
        </router-link>
        <button type="button" :aria-expanded="historyOpen" @click="historyOpen = !historyOpen">
          <History :size="15" />{{ historyOpen ? '收起记录' : '进度记录' }}
        </button>
        <TaskOptions v-if="peer?.id" label="更多协作操作" :user-id="peer.id" :task-id="!isRequester ? task.id : undefined">
          <el-dropdown-item v-if="row" :icon="Maximize2" @click="router.push({ name: 'task-detail', params: { taskId: id } })">单独查看</el-dropdown-item>
          <el-dropdown-item v-if="negotiations && permissions.extend" :disabled="negotiations.busy || !negotiations.canExtend" @click="negotiations.openExtend()">{{ negotiations.canExtend ? '延长交付期限' : '已达延期上限' }}</el-dropdown-item>
          <el-dropdown-item v-if="negotiations && !pending" :disabled="negotiations.busy" @click="negotiations.openRelease()">申请解除合作</el-dropdown-item>
          <el-dropdown-item v-if="controls?.actions.dispute" :disabled="controls.busy" @click="controls.openDispute()">发起争议</el-dropdown-item>
        </TaskOptions>
      </footer>
      <section v-if="historyOpen" class="inset">
        <details v-if="row && ended && task.routeHint">
          <summary>私密交付提示</summary>
          <p class="preserve-lines">{{ task.routeHint }}</p>
        </details>
        <FulfillmentHistory :negotiations="task.negotiations" :history="task.history" show-authors :user-names="userNames" />
      </section>
    </div>
  </div>
</template>
<style scoped>
.collaboration { container-type: inline-size; overflow-wrap: anywhere; }
.collaboration:not(.inline) {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px solid var(--color-divider);
  scroll-margin-top: calc(var(--header-offset, 60px) + 16px);
}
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
