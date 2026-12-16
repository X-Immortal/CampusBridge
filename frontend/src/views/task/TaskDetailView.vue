<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  BadgeCheck,
  CheckCircle2,
  Clock3,
  Lock,
  MapPin,
  ShieldCheck,
  Star
} from '@lucide/vue'
import { cancelTask, getTaskDetail, listApplications } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import {
  campusTimestamp,
  formatDateTime,
  formatDeadlineMoment,
  formatDeadlineStatus,
  formatRelativeTime
} from '@/composables/presentation'
import { canExpandCollaboration, isCollaborationLocation } from '@/composables/task/taskOverview'
import { taskCategories, taskStatuses } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import LoadState from '@/components/shared/LoadState.vue'
import ReviewReason from '@/components/shared/ReviewReason.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskFulfillmentLinks from '@/components/task/TaskFulfillmentLinks.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import TaskPage from '@/components/task/TaskPage.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const route = useRoute()
const router = useRouter()
const candidatesPage = computed(() => route.name === 'task-candidates')
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskListItemView'>>()
const owner = computed(() => !!session.identity && task.value?.requesterId === session.identity.id)
const participant = computed(() => owner.value || (!!session.identity && task.value?.providerId === session.identity.id))
const { data: candidates, loading: looking, error: candidateError, load: loadCandidates } = useRequest<Schema<'TaskCandidateView'>[]>()
const canSeeCandidates = computed(() => owner.value && task.value?.matchingMode === 'APPLICATION')
const count = computed(() => candidates.value?.filter(item => item.status === 'PENDING' && item.verified).length ?? 0)
const previousRoute = computed(() => {
  void route.fullPath
  const back = router.options.history.state.back
  return typeof back === 'string' ? router.resolve(back) : undefined
})
const fromOrder = computed(() => previousRoute.value && isCollaborationLocation(previousRoute.value, task.value?.currentFulfillmentId))
const showOriginal = computed(() => candidatesPage.value && canSeeCandidates.value
  && previousRoute.value && previousRoute.value.path !== '/tasks/' + id.value)

const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))

const recruiting = computed(() => task.value?.status === 'OPEN' && campusTimestamp(task.value.deadline) > now.value)
const choosing = computed(() => candidatesPage.value && canSeeCandidates.value)

const stateBadge = computed<{ label: string; tone: 'brand' | 'info' | 'success' | 'warning' | 'danger' | 'muted' } | undefined>(() => {
  const status = task.value?.status
  if (!status) return undefined
  if (status === 'OPEN') {
    return recruiting.value
      ? { label: '招募中', tone: 'brand' }
      : { label: '招募已截止', tone: 'warning' }
  }
  switch (status) {
    case 'IN_PROGRESS': return { label: '进行中', tone: 'info' }
    case 'COMPLETED': return { label: '已完成', tone: 'success' }
    case 'PENDING_REVIEW': return { label: '待审核', tone: 'warning' }
    case 'REJECTED': return { label: '未通过审核', tone: 'danger' }
    case 'CANCELLED': return { label: '已取消', tone: 'muted' }
    case 'TERMINATED': return { label: '已终止', tone: 'muted' }
    default: return { label: taskStatuses[status], tone: 'muted' }
  }
})

const originText = computed(() => [task.value?.campus, task.value?.location].filter(Boolean).join(' · '))
const hasLocation = computed(() => Boolean(originText.value || task.value?.deliveryLocation))
const hasTerms = computed(() => hasLocation.value || Boolean(task.value?.deliveryDeadline))
const recruitCountdown = computed(() => task.value?.deadline ? formatDeadlineStatus(task.value.deadline, now.value) : undefined)

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  const online = owner.value && task.value?.rewardType === 'ONLINE'
  const frozen = online ? `托管的 ${task.value?.rewardAmount} 积分仍在冻结中。` : ''
  const refund = online ? '托管积分已退回可用余额。' : ''
  switch (task.value?.status) {
    case 'OPEN':
      if (recruiting.value) return undefined
      return {
        tone: 'warning',
        text: '招募已截止。' + (owner.value
          ? `${frozen}系统发出提醒满 24 小时后，仍未接单的任务将自动取消。${online ? '取消时退回积分。' : ''}`
          : '')
      }
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: `任务已提交审核，暂未公开。可在“我的任务 · 我发布的”查看结果。${frozen}` }
    case 'REJECTED':
      return { tone: 'danger', text: `任务未通过审核。${refund}可用“再发一个类似任务”修改后重新提交。` }
    case 'CANCELLED':
      return { tone: 'info', text: `任务已取消。${refund}` }
    case 'TERMINATED':
      return { tone: 'info', text: '该任务已终止，不再继续履约或招募。' }
    default:
      return undefined
  }
})

const rewardNote = computed(() => {
  const current = task.value
  if (!current) return ''
  if (current.rewardType === 'ONLINE') {
    if (owner.value && (current.status === 'OPEN' || current.status === 'PENDING_REVIEW')) {
      return current.rewardAmount != null ? `站内积分托管 · 已冻结 ${current.rewardAmount} 积分` : '站内积分托管'
    }
    return '站内积分托管，验收后结算'
  }
  if (current.rewardType === 'OFFLINE') return '线下协商结清，无平台托管'
  return '校园无偿互助，无需结算报酬'
})

const collaborationHint = computed(() => {
  const status = task.value?.status
  if (status === 'IN_PROGRESS') {
    return owner.value
      ? '查看交付进展、协商期限或确认验收'
      : '查看私密交付提示与约定，完成后提交凭证'
  }
  return '查看交付记录、结算结果与双方评价'
})

const unavailableText = computed(() => {
  switch (task.value?.status) {
    case 'IN_PROGRESS': return '该任务已有同学接单，正在进行中。'
    case 'COMPLETED': return '该任务已完成。'
    case 'CANCELLED': return '该任务已取消，不再接受接单。'
    case 'TERMINATED': return '该任务已终止。'
    case 'OPEN': return '招募时间已截止，当前不可接单。'
    default: return '当前状态不可接单。'
  }
})

const counterpart = computed(() => {
  const current = task.value
  if (!current) return undefined
  if (!owner.value && current.requesterId) {
    const summary = current.requesterReputation?.reviewSummary
    return {
      roleLabel: '发布者',
      userId: current.requesterId,
      name: current.requesterName || `用户 ${current.requesterId}`,
      reputation: current.requesterReputation,
      completed: summary?.requesterCompletedCount ?? 0,
      completedLabel: '发单',
      ratings: summary?.requesterReviewCount ?? 0,
      positiveRate: summary?.requesterPositiveRate
    }
  }
  if (owner.value && current.providerId) {
    const summary = current.providerReputation?.reviewSummary
    return {
      roleLabel: '接单者',
      userId: current.providerId,
      name: current.providerName || `用户 ${current.providerId}`,
      reputation: current.providerReputation,
      completed: summary?.providerCompletedCount ?? 0,
      completedLabel: '接单',
      ratings: summary?.providerReviewCount ?? 0,
      positiveRate: summary?.providerPositiveRate
    }
  }
  return undefined
})

const ownerWaitingNote = computed(() => {
  if (!task.value) return ''
  if (task.value.status === 'PENDING_REVIEW') return '审核通过后将公开展示给同学'
  if (recruiting.value) return task.value.matchingMode === 'APPLICATION' ? '选中申请人后将在此显示对接人' : '有同学接单后将在此显示对接人'
  return '可在“我的任务 · 我发布的”统一管理'
})

const overview = useTaskOverviewStore()
const { busy, run } = useAction()

async function cancel() {
  const taskId = task.value?.id
  if (!taskId || !task.value || !owner.value) return
  try {
    await ElMessageBox.confirm(
      task.value.rewardType === 'ONLINE'
        ? `取消后退回托管的 ${task.value.rewardAmount} 积分，不扣信用分。`
        : '取消后将停止招募或审核，不扣信用分。',
      task.value.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消任务',
      { type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '保留任务' }
    )
  } catch {
    return
  }
  if (await run(() => cancelTask(taskId), '任务已取消')) afterUpdate()
}

function afterUpdate() {
  void overview.refresh()
  void reload()
}

function reloadCandidates() {
  return loadCandidates(() => listApplications(id.value))
}

function reload() {
  task.value = undefined
  candidates.value = undefined
  return load(() => getTaskDetail(id.value))
}

async function selected() {
  const original = id.value
  void overview.refresh()
  await reload()
  const fulfillmentId = task.value?.currentFulfillmentId
  if (id.value === original && fulfillmentId && candidatesPage.value) {
    const fromList = previousRoute.value?.name === 'my-tasks'
    await router.replace(fromList && canExpandCollaboration()
      ? { name: 'my-tasks', query: { collaboration: String(fulfillmentId) } }
      : { name: 'fulfillment-detail', params: { fulfillmentId } })
  }
}

watch([id, () => session.identity?.id], reload, { immediate: true })
watch([task, candidatesPage], ([current, viewingList]) => {
  if (current && canSeeCandidates.value && (viewingList || recruiting.value)) void reloadCandidates()
})
</script>

<template>
  <!-- 申请人选择页沿用任务工作区壳子，保持原有切换链路 -->
  <TaskPage
    v-if="choosing"
    title="申请人"
    :fallback="{ name: 'task-detail', params: { taskId: id } }"
    back-label="原任务"
  >
    <template #tools>
      <router-link v-if="showOriginal" class="action-link" :to="{ name: 'task-detail', params: { taskId: id } }">原任务</router-link>
    </template>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <article v-if="task" :key="id" class="task-article candidates-view">
        <header class="task-heading">
          <h1>{{ task.title }}</h1>
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
        </header>
        <div class="candidates-facts tabular">
          <span>{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
          <span v-if="task.deliveryDeadline">{{ formatDeadlineMoment(task.deliveryDeadline) }} 前交付</span>
        </div>
        <LoadState :loading="looking" :error="candidateError" @retry="reloadCandidates">
          <TaskCandidates :task-id="id" :recruiting="recruiting" :items="candidates ?? []" @selected="selected" @refresh="afterUpdate" />
        </LoadState>
        <router-link
          v-if="task.currentFulfillmentId"
          class="action-link"
          :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
        >
          查看本次协作 <ArrowRight :size="15" />
        </router-link>
      </article>
    </LoadState>
  </TaskPage>

  <!-- 任务详情页：回归全站统一纸面，左栏读任务、右栏做决定与对接 -->
  <section v-else class="task-detail-page">
    <nav class="detail-bar" aria-label="任务导航">
      <BackLink :fallback="{ name: 'home', query: { view: 'tasks' } }" label="找任务" />
      <div class="detail-bar__tools">
        <TaskOptions v-if="task" label="更多任务操作" :task-id="owner ? undefined : id">
          <template v-if="owner">
            <el-dropdown-item
              v-if="canSeeCandidates && !recruiting"
              @click="router.push({ name: 'task-candidates', params: { taskId: id } })"
            >
              查看申请记录
            </el-dropdown-item>
            <el-dropdown-item @click="router.push({ name: 'task-repost', params: { taskId: id } })">
              再发一个类似任务
            </el-dropdown-item>
            <el-dropdown-item
              v-if="task.status === 'OPEN' || task.status === 'PENDING_REVIEW'"
              :disabled="busy"
              @click="cancel"
            >
              {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
            </el-dropdown-item>
          </template>
        </TaskOptions>
      </div>
    </nav>

    <LoadState :loading="loading" :error="error" @retry="reload">
      <div v-if="task" :key="id" class="task-layout">
        <!-- 左栏：任务本身 -->
        <article class="task-main">
          <header class="task-header">
            <h1 class="task-title">{{ task.title }}</h1>
            <div class="task-meta">
              <span v-if="stateBadge" class="state-pill" :class="`state-pill--${stateBadge.tone}`">
                <span class="state-pill__dot" aria-hidden="true" />
                {{ stateBadge.label }}
              </span>
              <span v-if="task.category" class="category-chip">{{ taskCategories[task.category] }}</span>
              <time
                v-if="task.createdAt"
                :datetime="task.createdAt"
                :title="`发布于 ${formatDateTime(task.createdAt)}`"
                class="meta-time tabular"
              >
                {{ formatRelativeTime(task.createdAt) }}发布
              </time>
            </div>
          </header>

          <div v-if="statusNotice" class="status-banner" :class="`status-banner--${statusNotice.tone}`">
            <div>
              {{ statusNotice.text }}
              <ReviewReason v-if="owner && task.status === 'REJECTED'" type="TASK" :id="id" />
            </div>
          </div>

          <!-- 硬条件摘要条：只保留“在哪干”和“何时交” -->
          <dl v-if="hasTerms" class="terms-strip">
            <div v-if="hasLocation" class="term-item">
              <dt>
                <MapPin :size="15" aria-hidden="true" />
                <span>{{ task.deliveryLocation ? '路线' : '地点' }}</span>
              </dt>
              <dd>
                <span>{{ originText || task.deliveryLocation }}</span>
                <template v-if="originText && task.deliveryLocation">
                  <ArrowRight :size="14" class="route-arrow" aria-hidden="true" />
                  <span>{{ task.deliveryLocation }}</span>
                </template>
              </dd>
            </div>
            <div v-if="task.deliveryDeadline" class="term-item">
              <dt>
                <Clock3 :size="15" aria-hidden="true" />
                <span>{{ task.currentFulfillmentId ? '原定交付' : '交付截止' }}</span>
              </dt>
              <dd class="tabular" :title="formatDateTime(task.deliveryDeadline)">
                {{ formatDeadlineMoment(task.deliveryDeadline) }} 前
              </dd>
            </div>
          </dl>

          <!-- 任务说明正文 -->
          <div class="task-prose preserve-lines">{{ task.description }}</div>

          <!-- 验收要求：独立边界区块 -->
          <section v-if="task.completionStandard || task.requiresProof" class="acceptance-box">
            <div class="acceptance-box__head">
              <h2>
                <CheckCircle2 :size="16" aria-hidden="true" />
                验收要求
              </h2>
              <span v-if="task.requiresProof" class="proof-tag">建议附图</span>
            </div>
            <p v-if="task.completionStandard" class="preserve-lines">{{ task.completionStandard }}</p>
            <p v-else class="acceptance-box__fallback">交付时需提交完成说明，建议附上现场或成果图片。</p>
          </section>

          <!-- 仅发布者可见的私密提示 -->
          <details v-if="owner && task.routeHint" class="private-hint">
            <summary>
              <Lock :size="14" aria-hidden="true" />
              <span>私密交付提示</span>
              <span class="private-hint__scope">仅发布者与接单者可见</span>
            </summary>
            <p class="preserve-lines">{{ task.routeHint }}</p>
          </details>

          <!-- 过往协作记录 -->
          <TaskFulfillmentLinks v-if="session.identity" :task-id="id" :active-id="task.currentFulfillmentId" />
        </article>

        <!-- 右栏：统一的报酬、行动与人物决策面板 -->
        <aside class="task-rail" aria-label="报酬与操作">
          <div class="decision-panel">
            <!-- 1. 报酬与托管 -->
            <section class="panel-block panel-reward">
              <div class="reward-display">
                <template v-if="task.rewardType === 'ONLINE' && task.rewardAmount != null">
                  <strong class="reward-amount tabular">
                    <span class="reward-amount__symbol">¥</span>{{ task.rewardAmount }}
                  </strong>
                  <span class="reward-trust">
                    <ShieldCheck :size="14" aria-hidden="true" />
                    积分托管
                  </span>
                </template>
                <template v-else-if="task.rewardType === 'OFFLINE'">
                  <strong class="reward-label reward-label--offline">线下协商</strong>
                </template>
                <template v-else>
                  <strong class="reward-label reward-label--free">无偿互助</strong>
                </template>
              </div>
              <p class="reward-note tabular">{{ rewardNote }}</p>
              <p v-if="task.rewardDescription" class="reward-desc preserve-lines">{{ task.rewardDescription }}</p>
            </section>

            <!-- 2. 主行动与招募时限 -->
            <section class="panel-block panel-action">
              <!-- 已有本次协作（发布者或接单者） -->
              <template v-if="participant && task.currentFulfillmentId">
                <button
                  v-if="fromOrder"
                  type="button"
                  class="primary-cta"
                  @click="router.back()"
                >
                  <span>返回本次协作</span>
                  <ArrowRight :size="16" aria-hidden="true" />
                </button>
                <router-link
                  v-else
                  class="primary-cta"
                  :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
                >
                  <span>{{ task.status === 'IN_PROGRESS' ? '进入本次协作' : '查看本次协作' }}</span>
                  <ArrowRight :size="16" aria-hidden="true" />
                </router-link>
                <p class="action-hint">{{ collaborationHint }}</p>
              </template>

              <!-- 招募中：发布者视角 -->
              <template v-else-if="owner && recruiting">
                <template v-if="canSeeCandidates">
                  <router-link
                    :class="count ? 'primary-cta' : 'secondary-cta'"
                    :to="{ name: 'task-candidates', params: { taskId: id } }"
                  >
                    <span>{{ count ? `查看 ${count} 位申请人` : '查看申请人' }}</span>
                    <ArrowRight :size="16" aria-hidden="true" />
                  </router-link>
                </template>
                <div v-else class="waiting-state">
                  <strong>等待同学直接接单</strong>
                  <span>有人接单后将立即开始协作</span>
                </div>
                <p v-if="task.deadline" class="recruit-meta tabular">
                  <span>{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
                  <span v-if="recruitCountdown && !recruitCountdown.expired" :class="{ 'is-urgent': recruitCountdown.urgent }">
                    · {{ recruitCountdown.text }}
                  </span>
                </p>
              </template>

              <!-- 招募中：其他同学 / 游客视角 -->
              <template v-else-if="recruiting">
                <TaskMatchingActions :task="task" :recruiting="recruiting" @updated="afterUpdate" />
                <div class="recruit-guide tabular">
                  <span>{{ task.matchingMode === 'DIRECT_ACCEPT' ? '直接接单，接单即开始' : '需发布者选人确认' }}</span>
                  <span v-if="task.deadline">
                    {{ formatDeadlineMoment(task.deadline) }} 截止<template v-if="recruitCountdown && !recruitCountdown.expired">（<em :class="{ 'is-urgent': recruitCountdown.urgent }">{{ recruitCountdown.text }}</em>）</template>
                  </span>
                </div>
              </template>

              <!-- 非招募中且无当前协作：发布者直接给下一步 -->
              <template v-else-if="owner">
                <div class="owner-fallback-actions">
                  <router-link class="secondary-cta" :to="{ name: 'task-repost', params: { taskId: id } }">
                    再发一个类似任务
                  </router-link>
                  <el-button
                    v-if="task.status === 'OPEN' || task.status === 'PENDING_REVIEW'"
                    class="full-secondary-btn"
                    :loading="busy"
                    @click="cancel"
                  >
                    {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
                  </el-button>
                </div>
              </template>

              <!-- 非招募中且非参与者 -->
              <template v-else>
                <p class="unavailable-note">{{ unavailableText }}</p>
                <TaskMatchingActions :task="task" :recruiting="false" @updated="afterUpdate" />
              </template>
            </section>

            <!-- 3. 关键人物与对接 -->
            <section v-if="counterpart || owner" class="panel-block panel-person">
              <template v-if="counterpart">
                <div class="person-row">
                  <router-link class="person-identity" :to="{ name: 'user-profile', params: { userId: counterpart.userId } }">
                    <UserAvatar :name="counterpart.name" size="md" />
                    <div class="person-info">
                      <div class="person-name-line">
                        <strong>{{ counterpart.name }}</strong>
                        <BadgeCheck
                          v-if="counterpart.reputation?.verified"
                          :size="14"
                          class="verified-icon"
                          aria-label="已实名"
                          role="img"
                        />
                        <span class="person-role">{{ counterpart.roleLabel }}</span>
                      </div>
                      <div v-if="counterpart.reputation" class="person-stats tabular">
                        <span v-if="counterpart.reputation.creditScore != null">
                          信用 {{ counterpart.reputation.creditScore }} 分
                        </span>
                        <span v-if="counterpart.completed > 0">
                          {{ counterpart.completedLabel }} {{ counterpart.completed }} 次
                        </span>
                        <span v-if="counterpart.ratings > 0 && counterpart.positiveRate != null">
                          {{ Math.round(counterpart.positiveRate * 100) }}% 好评
                        </span>
                        <span v-else-if="counterpart.reputation.reviewSummary?.averageRating" class="person-rating">
                          <Star :size="12" aria-hidden="true" />
                          {{ counterpart.reputation.reviewSummary.averageRating.toFixed(1) }}
                        </span>
                      </div>
                    </div>
                  </router-link>
                </div>
                <ChatStartButton
                  :peer-id="counterpart.userId"
                  :context="{ type: 'TASK', id }"
                  class="person-chat-btn"
                />
              </template>

              <!-- 自己发布且尚未有人接单：稳固展示身份归属 -->
              <template v-else-if="owner">
                <div class="self-owner">
                  <UserAvatar :name="task.requesterName || '我'" size="sm" />
                  <div class="self-owner__body">
                    <div class="person-name-line">
                      <strong>{{ task.requesterName || '我' }}</strong>
                      <span class="person-role">由我发布</span>
                    </div>
                    <p class="self-owner__note">{{ ownerWaitingNote }}</p>
                  </div>
                </div>
              </template>
            </section>
          </div>
        </aside>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
/* 申请人模式保留简洁排版 */
.candidates-view {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}

.candidates-facts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}

/* 任务详情页：全站纸面内居中双栏，与发现/帖子详情一致 */
.task-detail-page {
  max-width: 1080px;
  margin-inline: auto;
  overflow-wrap: anywhere;
}

.detail-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.detail-bar :deep(.crumb-back) {
  margin-left: -8px;
}

.detail-bar__tools {
  display: flex;
  align-items: center;
  gap: 6px;
}

.task-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 328px;
  column-gap: clamp(28px, 4.2vw, 52px);
  row-gap: 28px;
  align-items: start;
}

/* 左栏：主阅读流 */
.task-main {
  min-width: 0;
  display: grid;
  gap: 22px;
}

.task-header {
  display: grid;
  gap: 12px;
}

.task-title {
  margin: 0;
  font-size: clamp(1.375rem, 2.2vw, 1.625rem);
  font-weight: 750;
  line-height: 1.35;
  letter-spacing: -0.025em;
  color: var(--color-text);
  text-wrap: balance;
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 10px;
  font-size: var(--font-size-xs);
}

.state-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-weight: 650;
  line-height: 1.4;
}

.state-pill__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.state-pill--brand {
  color: var(--color-brand);
  background: var(--color-brand-soft);
}

.state-pill--info {
  color: var(--color-info-text);
  background: var(--color-info-bg);
}

.state-pill--success {
  color: var(--color-success-text);
  background: var(--color-success-bg);
}

.state-pill--warning {
  color: var(--color-warning-text);
  background: var(--color-warning-bg);
}

.state-pill--danger {
  color: var(--color-danger-text);
  background: var(--color-danger-bg);
}

.state-pill--muted {
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
}

.category-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-weight: 600;
  line-height: 1.4;
}

.meta-time {
  color: var(--color-text-muted);
  margin-left: 2px;
}

/* 核心约定摘要条（仅地点/路线与交付时间） */
.terms-strip {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 14px 24px;
  padding: 14px 18px;
  border-radius: var(--radius-card);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
}

.term-item {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.term-item dt {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.term-item dt svg {
  flex: none;
  color: var(--color-text-muted);
}

.term-item dd {
  margin: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-base);
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.45;
}

.route-arrow {
  flex: none;
  color: var(--color-text-muted);
}

/* 任务说明正文 */
.task-prose {
  font-size: 0.96875rem;
  line-height: 1.85;
  color: var(--color-text);
}

/* 验收要求独立浅底块 */
.acceptance-box {
  display: grid;
  gap: 10px;
  padding: 16px 20px;
  border-radius: var(--radius-card);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
}

.acceptance-box__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.acceptance-box__head h2 {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.acceptance-box__head svg {
  color: var(--color-brand);
  flex: none;
}

.proof-tag {
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.acceptance-box p {
  margin: 0;
  font-size: var(--font-size-base);
  line-height: 1.75;
  color: var(--color-text-secondary);
}

.acceptance-box__fallback {
  color: var(--color-text-muted);
}

/* 私密交付提示折叠块 */
.private-hint {
  padding: 12px 16px;
  border-radius: var(--radius-card);
  border: 1px dashed var(--color-border-ink);
  background: var(--color-surface);
}

.private-hint summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  cursor: pointer;
  list-style: none;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
}

.private-hint summary::-webkit-details-marker {
  display: none;
}

.private-hint summary svg {
  color: var(--color-text-muted);
}

.private-hint__scope {
  margin-left: auto;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-muted);
}

.private-hint p {
  margin: 10px 0 0;
  padding-top: 10px;
  border-top: 1px solid var(--color-divider);
  font-size: var(--font-size-sm);
  line-height: 1.75;
  color: var(--color-text);
}

/* 右栏：粘性决策面板 */
.task-rail {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  min-width: 0;
}

.decision-panel {
  border-radius: 14px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  overflow: hidden;
}

.panel-block {
  padding: 18px 20px;
  display: grid;
  gap: 10px;
}

.panel-block + .panel-block {
  border-top: 1px solid var(--color-divider);
}

/* 报酬段 */
.reward-display {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.reward-amount {
  font-size: 1.875rem;
  font-weight: 800;
  line-height: 1.1;
  letter-spacing: -0.03em;
  color: var(--color-brand);
}

.reward-amount__symbol {
  font-size: 0.65em;
  font-weight: 700;
  margin-right: 2px;
}

.reward-trust {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.reward-label {
  font-size: 1.25rem;
  font-weight: 750;
  line-height: 1.25;
  letter-spacing: -0.015em;
}

.reward-label--offline {
  color: var(--color-gold);
}

.reward-label--free {
  color: var(--color-success-text);
}

.reward-note {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.5;
}

.reward-desc {
  margin: 2px 0 0;
  padding-top: 10px;
  border-top: 1px solid var(--color-divider);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.65;
}

/* 主行动段 */
.primary-cta,
.secondary-cta {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  min-height: 40px;
  padding: 0 16px;
  border-radius: var(--radius-control);
  font-size: var(--font-size-base);
  font-weight: 650;
  cursor: pointer;
  transition: background-color var(--transition-fast), border-color var(--transition-fast), color var(--transition-fast);
}

.primary-cta {
  border: 0;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  box-shadow: var(--shadow-btn);
}

.primary-cta:hover {
  background: var(--color-brand-hover);
}

.secondary-cta {
  border: 1px solid var(--color-border-ink);
  background: var(--color-surface);
  color: var(--color-text);
}

.secondary-cta:hover {
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  background: var(--color-brand-soft);
}

.action-hint,
.unavailable-note {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.55;
  color: var(--color-text-muted);
}

.waiting-state {
  display: grid;
  gap: 3px;
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.waiting-state strong {
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.waiting-state span {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.recruit-meta {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.5;
}

.recruit-guide {
  display: grid;
  gap: 3px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.5;
}

.recruit-guide em {
  font-style: normal;
  font-weight: 600;
  color: var(--color-text-secondary);
}

.recruit-meta .is-urgent,
.recruit-guide .is-urgent {
  color: var(--color-warning-text);
  font-weight: 650;
}

.owner-fallback-actions {
  display: grid;
  gap: 8px;
}

.full-secondary-btn {
  width: 100%;
  margin-left: 0;
}

/* 关键人物段 */
.person-row {
  min-width: 0;
}

.person-identity {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  color: var(--color-text);
}

.person-info {
  min-width: 0;
  display: grid;
  gap: 3px;
}

.person-name-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.person-name-line strong {
  font-size: var(--font-size-base);
  font-weight: 650;
  color: var(--color-text);
}

.person-identity:hover strong {
  color: var(--color-brand);
}

.verified-icon {
  color: var(--color-brand);
  flex: none;
}

.person-role {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  font-weight: 500;
}

.person-stats {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.person-rating {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--color-gold);
  font-weight: 600;
}

.person-chat-btn {
  width: 100%;
  background: var(--color-surface);
}

.person-chat-btn:hover {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.self-owner {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.self-owner__body {
  min-width: 0;
  display: grid;
  gap: 3px;
}

.self-owner__note {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.5;
}

@media (max-width: 960px) {
  .task-layout {
    grid-template-columns: minmax(0, 1fr);
    row-gap: 24px;
  }

  .task-rail {
    position: static;
  }
}

@media (max-width: 600px) {
  .detail-bar {
    margin-bottom: 14px;
  }

  .terms-strip {
    padding: 12px 14px;
    gap: 12px;
  }

  .acceptance-box {
    padding: 14px 16px;
  }

  .panel-block {
    padding: 16px;
  }
}
</style>
