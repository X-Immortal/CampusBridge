<script setup lang="ts">
import ActionWarning from '@/components/shared/ActionWarning.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import { computed, nextTick, ref, toRef, useTemplateRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, FileText, History, CircleDot } from '@lucide/vue'
import { listReviews } from '@/api/task'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineMoment, noticeTime, campusTimestamp } from '@/composables/presentation'
import { cancellationReasons, taskCategories } from '@/constants/task'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useRequest } from '@/composables/useRequest'
import { collaborationStage, collaborationTiming, pendingRelease, taskActions, collaborationPeer, releaseEffect, settlementNote, disputePause } from '@/composables/task/taskState'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import TaskReviewForm from './TaskReviewForm.vue'
import CollaborationDispute from '@/components/task/CollaborationDispute.vue'
import TaskAgreement from './TaskAgreement.vue'
import TaskByline from './TaskByline.vue'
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
const props = defineProps<{ task: Schema<'TaskDetailView'>; now: number }>()
const emit = defineEmits<{ updated: [] }>()
const now = toRef(props, 'now')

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
    case 'FROZEN': return isRequester.value ? '已冻结' : '已托管'
    default: return '查看约定'
  }
})
const negotiations = ref<InstanceType<typeof FulfillmentNegotiations>>()
const composing = ref(false)
const expanded = ref<'history' | 'terms'>()
const detailsBar = ref<HTMLElement>()
const peerInfo = useTemplateRef('peerInfo')
const paymentInfo = useTemplateRef('paymentInfo')

async function toggleDetails(section: 'history' | 'terms') {
  expanded.value = expanded.value === section ? undefined : section
  if (!expanded.value) return
  await nextTick()
  detailsBar.value?.scrollIntoView({ block: 'nearest' })
}

watch(id, () => { expanded.value = undefined })
const { data: reviews, error: reviewError, load: loadReviews } = useRequest<Schema<'ReviewView'>[]>()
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

watch(() => composing.value || controls.value?.returning || controls.value?.hasReason, (editing, _, onCleanup) => {
  if (!editing) return
  overview.editingDelivery = true
  onCleanup(() => { overview.editingDelivery = false })
}, { flush: 'sync' })

watch([panel, () => route.fullPath, () => !!reviews.value?.length], () => {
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
  <div ref="panel" class="collaboration">
    <header class="heading">
      <el-popover v-if="peer" ref="peerInfo" trigger="click" placement="bottom-start" :width="280">
        <template #reference>
          <button class="peer" type="button" @keydown.esc="peerInfo?.hide()" :aria-label="'查看' + peer.name + '的用户信息'">
            <ChatAvatar :user-id="peer.id" :name="peer.name" />
          </button>
        </template>
        <TaskByline @keydown.esc="peerInfo?.hide()" :role="peer.role" :user-id="peer.id" :name="peer.name" :reputation="peer.reputation" />
      </el-popover>
      <div class="subject">
        <h1>{{ task.title }}</h1>
        <div class="meta">
          <template v-if="peer?.id">
            <router-link :to="{ name: 'user-profile', params: { userId: peer.id } }">
              {{ isRequester ? '接单人' : '发布人' }} {{ peer.name }}
            </router-link>
            <ChatStartButton v-if="task.id" :peer-id="peer.id" :context="{ type: 'TASK', id: task.id }" link />
          </template>
          <el-popover v-if="settlement || task.rewardDescription" ref="paymentInfo" trigger="click" placement="bottom-end" :width="238">
            <template #reference>
              <button class="payment" type="button" @keydown.esc="paymentInfo?.hide()" aria-label="查看报酬明细">
                <TaskReward :type="task.rewardType" :amount="task.rewardAmount" />
                {{ paymentStatus }} <ChevronDown :size="13" />
              </button>
            </template>
            <strong>{{ settlement || '线下报酬约定' }}</strong>
            <p v-if="task.rewardDescription" class="preserve-lines">{{ task.rewardDescription }}</p>
            <router-link v-if="settlement" class="action-link" @keydown.esc="paymentInfo?.hide()" :to="{ name: 'points' }">查看积分明细</router-link>
          </el-popover>
          <TaskReward v-else :type="task.rewardType" :amount="task.rewardAmount" />
        </div>
      </div>
      <div class="progress">
        <strong>
          <CircleDot :size="14" />{{ stage }}
          <HelpTip v-if="dispute?.status === 'OPEN'" label="平台处理期间" :text="disputePause(task)" />
        </strong>
        <span v-if="timing.deadline || timing.time" class="tabular"
          :title="timing.time ? formatDateTime(latest?.submittedAt) : undefined">{{ timing.deadline || timing.time }}</span>
        <time v-else-if="mayReview && task.completedAt" :datetime="task.completedAt" :title="formatDateTime(task.completedAt)">
          {{ noticeTime(task.completedAt) }}{{ dispute?.ruling ? ' 平台已处理' : '' }}
        </time>
      </div>
    </header>
    <div class="content">
      <NegotiationSummary v-if="previous" data-notice-target :item="previous" :initiator="author(previous.initiatorId)" class="inset" />
      <section v-if="elapsed" class="decision">
        <p>{{ working ? '交付逾期已满 24 小时，等待系统取消。' : '已到自动验收时间，等待系统处理。' }}</p>
        <el-button v-if="!composing" @click="afterUpdate">刷新进度</el-button>
      </section>
      <ActionWarning v-else-if="overdue">
        已逾期。<template v-if="pending">{{ formatDeadlineMoment(task.cancellationAt) }} 前未提交，任务将自动取消。</template>
        <template v-else>{{ isRequester ? '你仍可以延长交付时间。' : '自动取消前仍可提交。' }}</template>
      </ActionWarning>
      <section v-if="permissions.negotiate" v-show="pending" class="negotiation inset">
        <template v-if="pending">
          <NegotiationSummary :item="pending" :data-notice-target="pending.id === Number(route.query.negotiation) || undefined" :initiator="author(pending.initiatorId)" />
          <p v-if="!overdue">交付截止 {{ formatDeadlineMoment(task.deliveryDeadline) }}</p>
          <ActionWarning v-if="!composing">同意后，{{ releaseEffect(task) }}</ActionWarning>
        </template>
        <div v-if="!composing" class="actions">
          <FulfillmentNegotiations ref="negotiations" :task="task" :now="now" :pending="pending" @updated="afterUpdate" />
        </div>
      </section>
      <section v-if="working && latest?.rejectedAt" class="revision">
        <h2>退回原因</h2>
        <TaskExcerpt v-if="latest.rejectReason" :text="latest.rejectReason" label="退回原因" />
      </section>
      <TaskAgreement v-if="working" :task="task" working
        :folded="!!pending || !!latest?.rejectedAt" />
      <DeliveryForm v-if="composing && working && task.id" class="inset" :expired="elapsed"
        :pending="!!pending" :task-id="task.id" :requires-proof="task.requiresProof"
        :revision="!!latest?.rejectedAt" @cancel="composing = false" @updated="afterUpdate" />

      <div v-if="(working || checking) && !composing" v-show="checking || permissions?.submit" class="review">
        <section v-if="checking" class="comparison" :data-notice-target="latest?.id === Number(route.query.proof) || undefined">
          <DeliveryReceipt v-if="task.submissions?.length" :submissions="task.submissions" :compact="false" :expanded="false" />
          <div class="criteria inset">
            <h2 v-if="task.completionStandard">验收要求</h2>
            <TaskExcerpt v-if="task.completionStandard" :text="task.completionStandard" label="验收要求" />
            <span v-if="latest?.deliveryDeadline" class="muted">约定 {{ formatDeadlineMoment(latest.deliveryDeadline) }} 前交付</span>
          </div>
        </section>
        <ActionWarning v-if="checking && isRequester && !remainingReturns">已用完两次退回机会。</ActionWarning>
        <div class="decision">
          <div v-if="checking">
            {{ task.autoConfirmAt ? formatDateTime(task.autoConfirmAt) + ' 自动验收' : '自动验收规则' }}<HelpTip
              label="自动验收" text="提交 24 小时后提醒发布人。48 小时内未处理，系统会自动验收。"
            />
          </div>
          <div class="actions" :class="{ 'is-returning': controls?.returning }">
            <FulfillmentActions ref="controls" :task="task" :now="now" :proof="latest" :remaining-returns="remainingReturns"
              :negotiating="!!pending" @compose="composing = true" @updated="afterUpdate" />
          </div>
        </div>
      </div>

      <CollaborationDispute v-if="dispute?.id" :dispute="dispute" :evidence="evidence" :author="author" />
      <div v-if="dispute?.id && dispute.status === 'OPEN' && peer" class="evidence-actions">
        <DisputeEvidenceAction :dispute-id="dispute.id" @updated="afterUpdate" />
      </div>
      <section v-if="ended" class="outcome">
        <template v-if="!dispute && !mayReview">
          <h2 v-if="task.cancellationReason">{{ cancellationReasons[task.cancellationReason] }}</h2>
          <TaskExcerpt v-if="release?.reason && !previous" :text="release.reason" label="取消原因" />
          <p v-if="task.cancelledAt" class="muted">{{ formatDateTime(task.cancelledAt) }} 结束</p>
        </template>
        <p v-if="settlement && (!mayReview || dispute)">{{ settlement }}</p>
        <el-alert v-if="reviewError" type="error" :title="reviewError" :closable="false">
          <el-button link @click="reloadReviews">重新加载评价</el-button>
        </el-alert>
        <TaskReviewForm v-if="id && mayReview && !reviewed && reviews && !reviewError" :task-id="id" @updated="afterUpdate" />
        <FulfillmentReviews v-if="mayReview && reviews?.length" :items="reviews" :data-notice-target="route.query.focus === 'reviews' || undefined" />
      </section>
      <DeliveryReceipt v-if="!checking && task.submissions?.length" compact :submissions="task.submissions"
        :expanded="!!linkedSubmission" />
      <CompletionSubmissions v-else-if="checking && linkedSubmission && linkedSubmission.proof !== latest"
        title="通知对应的提交记录" :submissions="[linkedSubmission]" />
      <details v-if="!working && task.routeHint && (task.status !== 'CANCELLED' || isRequester)" class="private">
        <summary>私密提示</summary>
        <p class="preserve-lines">{{ task.routeHint }}</p>
      </details>

      <footer ref="detailsBar">
        <button v-if="!working" type="button" :aria-expanded="expanded === 'terms'" @click="toggleDetails('terms')">
          <FileText :size="15" />{{ expanded === 'terms' ? '收起约定' : '原任务约定' }}
        </button>
        <button type="button" :aria-expanded="expanded === 'history'" @click="toggleDetails('history')">
          <History :size="15" />{{ expanded === 'history' ? '收起记录' : '任务进度' }}
        </button>
        <TaskOptions v-if="peer?.id" label="更多任务操作" :user-id="peer.id" :user-name="peer.name" :task-title="task.title" :task-id="!isRequester ? task.id : undefined">
          <el-dropdown-item v-if="isRequester && ended" @click="router.push({ name: 'task-repost', params: { taskId: id } })">再发类似任务</el-dropdown-item>
          <el-dropdown-item v-if="negotiations && permissions.extend" :disabled="negotiations.busy || !negotiations.canExtend" @click="negotiations.openExtend()">{{ negotiations.canExtend ? '延长交付期限' : '已达延期上限' }}</el-dropdown-item>
          <el-dropdown-item v-if="negotiations && !pending" :disabled="negotiations.busy" @click="negotiations.openRelease()">申请取消任务</el-dropdown-item>
          <el-dropdown-item v-if="controls?.actions.dispute" :disabled="controls.busy" @click="controls.openDispute()">申请平台介入</el-dropdown-item>
        </TaskOptions>
      </footer>
      <section v-if="expanded === 'terms' && !working" class="inset agreement">
        <h2>原任务约定</h2>
        <p class="muted">{{ task.category && taskCategories[task.category] }} · {{ formatDateTime(task.createdAt) }} 发布</p>
        <p class="preserve-lines">{{ task.description }}</p>
        <p v-if="task.rewardDescription" class="preserve-lines">报酬约定 · {{ task.rewardDescription }}</p>
        <p>{{ [task.campus, task.location, task.deliveryLocation].filter(Boolean).join(' · ') }}</p>
        <p v-if="!checking && task.completionStandard" class="preserve-lines">验收要求 · {{ task.completionStandard }}</p>
        <p v-if="task.requiresProof" class="muted">交付时建议附图</p>
        <p v-if="!checking && task.deliveryDeadline" class="muted">约定 {{ formatDateTime(task.deliveryDeadline) }} 前交付</p>
      </section>
      <section v-else-if="expanded === 'history'" class="inset">
        <FulfillmentHistory :negotiations="task.negotiations" :history="task.history" show-authors :user-names="userNames" />
      </section>
    </div>
  </div>
</template>
<style scoped>
.collaboration { container-type: inline-size; overflow-wrap: anywhere; }
.heading {
  display: flex; gap: 14px 16px; align-items: flex-start;
  padding-bottom: 24px; border-bottom: 1px solid var(--color-divider); margin-bottom: 22px;
}
.peer { padding: 0; background: none; border: 0; border-radius: 50%; }
.heading .chat-avatar { --chat-avatar-size: 44px; margin-top: 4px; }
.subject { flex: 1; min-width: 0; }
h1 { font-size: 1.375rem; margin: 0; line-height: 1.4; }
.meta, .progress { margin-top: 5px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.meta { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 10px; }
.meta :deep(.el-button), .meta a:hover, .payment:hover { color: var(--color-brand); font-size: inherit; }
.meta :deep(.reward-text), .meta :deep(.reward-text strong) { font-size: inherit; font-weight: inherit; color: inherit; }
.payment::before { content: ''; height: 11px; margin: 0 8px 0 2px; border-left: 1px solid var(--color-border); }
.progress { display: grid; justify-items: end; gap: 6px; }
.progress strong { display: flex; align-items: center; gap: 6px; color: var(--color-brand); }
.content, .revision, .outcome, .criteria, .review, .negotiation {
  display: grid; grid-template-columns: minmax(0,1fr); align-content: start; gap: 8px;
}
.content, .review { gap: 20px; }
.inset { background: var(--color-surface-subtle); padding: 16px 18px; border-radius: 9px; }
.negotiation.inset { gap: 16px; }
h2, p { margin: 0; }
h2 { font-size: var(--font-size-base); }
p { line-height: 1.75; }
.payment, footer, footer button { display: flex; align-items: center; gap: 6px; }
.payment, footer button { padding: 0; background: none; border: 0; font: inherit; color: inherit; }
.revision h2 { color: var(--color-warning-text); }
.decision { display: flex; flex-wrap: wrap; gap: 12px; justify-content: space-between; align-items: center; }
.decision > .actions:last-child { margin-left: auto; justify-content: flex-end; }
.decision > .actions.is-returning { flex-basis: 100%; min-width: 0; }
.evidence-actions { text-align: right; }
.evidence-actions :deep(.el-button), .decision .actions :deep(.el-button) { height: 34px; margin-left: 0; }
.outcome { gap: 16px; }
.comparison { display: grid; grid-template-columns: minmax(0,1fr); gap: 20px; }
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
footer { scroll-margin-block: var(--header-offset, 60px) 100px; gap: 8px; font-size: var(--font-size-sm); color: var(--color-text-muted); }
footer button { padding: 4px 6px; border-radius: var(--radius-sm); }
footer > :first-child { margin-left: -6px; }
footer :deep(.el-dropdown) { margin-left: auto; }
footer button[aria-expanded="true"], footer button:hover { background: var(--color-surface-hover); color: var(--color-brand); }
footer, .private { border-top: 1px solid var(--color-divider); padding-top: 14px; }
.agreement p { margin-top: 8px; }
@container (max-width: 560px) {
  .heading { flex-wrap: wrap; padding-bottom: 14px; gap: 8px 12px; margin-bottom: 16px; }
  .heading .chat-avatar { --chat-avatar-size: 36px; }
  h1 { font-size: 1.125rem; }
  .progress { display: flex; justify-content: space-between; width: 100%; flex-wrap: wrap; }
  .content { font-size: .875rem; gap: 14px; }
  .inset { padding: 12px; }
  footer { gap: 2px; }
}
</style>
