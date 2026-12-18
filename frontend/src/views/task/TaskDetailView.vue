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
  ShieldCheck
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
import { canEditTask, settlementNote } from '@/composables/task/taskState'
import { cancellationReasons, taskCategories, taskStatuses } from '@/constants/task'
import BackLink from '@/components/shared/BackLink.vue'
import LoadState from '@/components/shared/LoadState.vue'
import FulfillmentPanel from '@/components/task/FulfillmentPanel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'
import TaskCandidates from '@/components/task/TaskCandidates.vue'
import TaskMatchingActions from '@/components/task/TaskMatchingActions.vue'
import TaskOptions from '@/components/task/TaskOptions.vue'
import TaskPage from '@/components/task/TaskPage.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const route = useRoute()
const router = useRouter()
const candidatesPage = computed(() => route.name === 'task-candidates')
const session = useSessionStore()
const id = computed(() => Number(route.params.taskId))
const { data: task, loading, error, load } = useRequest<Schema<'TaskDetailView'>>()
const owner = computed(() => task.value?.myRole === 'REQUESTER')
const collaborating = computed(() => !!task.value?.myRole && !!task.value.providerId)
const canRepost = computed(() => owner.value && ['REJECTED', 'CANCELLED', 'COMPLETED'].includes(task.value?.status ?? ''))
const applicationMessage = ref('')
const { data: candidates, loading: looking, error: candidateError, load: loadCandidates } = useRequest<Schema<'TaskCandidateView'>[]>()
const canSeeCandidates = computed(() => owner.value && task.value?.matchingMode === 'APPLICATION')
const count = computed(() => task.value?.candidateCount ?? 0)
const previousRoute = computed(() => {
  void route.fullPath
  const back = router.options.history.state.back
  return typeof back === 'string' ? router.resolve(back) : undefined
})
const showOriginal = computed(() => candidatesPage.value && canSeeCandidates.value
  && previousRoute.value && previousRoute.value.path !== '/tasks/' + id.value)

const now = ref(Date.now())
const timer = setInterval(() => { now.value = Date.now() }, 1000)
onScopeDispose(() => clearInterval(timer))

const recruiting = computed(() => task.value?.status === 'OPEN' && campusTimestamp(task.value.deadline) > now.value)
const choosing = computed(() => candidatesPage.value && canSeeCandidates.value && recruiting.value)
const editable = computed(() => task.value && canEditTask(task.value, now.value))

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
    case 'PENDING_CONFIRMATION': return { label: '待验收', tone: 'info' }
    case 'DISPUTED': return { label: '争议中', tone: 'warning' }
    default: return { label: taskStatuses[status], tone: 'muted' }
  }
})

const originText = computed(() => [task.value?.campus, task.value?.location].filter(Boolean).join(' · '))
const hasLocation = computed(() => Boolean(originText.value || task.value?.deliveryLocation))
const hasTerms = computed(() => hasLocation.value || Boolean(task.value?.deliveryDeadline))
const recruitCountdown = computed(() => task.value?.deadline ? formatDeadlineStatus(task.value.deadline, now.value) : undefined)

const statusNotice = computed<{ tone: 'warning' | 'danger' | 'info'; text: string } | undefined>(() => {
  const current = task.value
  if (!current) return undefined
  if ((current.status === 'OPEN' || current.status === 'PENDING_REVIEW') && campusTimestamp(current.deadline) <= now.value) {
    return { tone: 'warning', text: '招募已截止，系统将自动取消未接单的任务。' }
  }
  switch (current.status) {
    case 'PENDING_REVIEW':
      return { tone: 'warning', text: '任务已提交审核，暂未公开。可在“我的任务 · 我发布的”查看结果。' }
    case 'REJECTED':
      return { tone: 'danger', text: current.rejectionReason || '任务未通过审核。' }
    case 'CANCELLED':
      if (!collaborating.value) return { tone: 'info', text: current.cancellationReason ? cancellationReasons[current.cancellationReason] : '任务已取消。' }
  }
  return undefined
})

const rewardNote = computed(() => {
  const current = task.value
  if (!current) return ''
  if (current.rewardType === 'ONLINE') {
    return settlementNote(current) ?? '站内积分托管'
  }
  if (current.rewardType === 'OFFLINE') return '线下协商结清，无平台托管'
  return '校园无偿互助，无需结算报酬'
})

const unavailableText = computed(() => {
  switch (task.value?.status) {
    case 'IN_PROGRESS': return '该任务已有同学接单，正在进行中。'
    case 'COMPLETED': return '该任务已完成。'
    case 'CANCELLED': return '该任务已取消，不再接受接单。'
    case 'OPEN': return '招募时间已截止，当前不可接单。'
    default: return '当前状态不可接单。'
  }
})

const counterpart = computed(() => {
  const current = task.value
  if (!current) return undefined
  if (!owner.value && current.requesterId) {
    return {
      roleLabel: '发布者',
      userId: current.requesterId,
      name: current.requesterName || `用户 ${current.requesterId}`,
      reputation: current.requesterReputation,
      completedLabel: '发单'
    }
  }
  if (owner.value && current.providerId) {
    return {
      roleLabel: '接单者',
      userId: current.providerId,
      name: current.providerName || `用户 ${current.providerId}`,
      reputation: current.providerReputation,
      completedLabel: '接单'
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

async function cancel(rewrite = false) {
  const current = task.value
  if (!current?.id || !owner.value) return
  const taskId = current.id
  const withdraw = current.status === 'PENDING_REVIEW'
  const refund = current.escrowStatus === 'FROZEN' ? `托管的 ${current.rewardAmount} 积分将退回。` : ''
  try {
    await ElMessageBox.confirm(
      '原任务将取消。' + refund + (rewrite ? '接下来将预填新任务，退出编辑也不会恢复原任务。' : ''),
      withdraw ? '撤回待审任务' : '取消招募',
      { type: 'warning', confirmButtonText: rewrite ? '撤回并修改' : '确认取消', cancelButtonText: '保留任务' }
    )
  } catch {
    return
  }
  const ok = await run(() => cancelTask(taskId), '任务已取消')
  if (id.value !== taskId) return
  if (ok && rewrite) {
    void overview.refresh()
    await router.push({ name: 'task-repost', params: { taskId } })
  } else afterUpdate()
}

function afterUpdate() {
  void overview.refresh()
  void reload()
}

function reloadCandidates() {
  return loadCandidates(() => listApplications(id.value))
}

function reload() {
  return load(() => getTaskDetail(id.value))
}

async function selected() {
  void overview.refresh()
  await reload()
  if (!candidatesPage.value) return
  if (previousRoute.value?.path === '/tasks/' + id.value) router.back()
  else await router.replace({ name: 'task-detail', params: { taskId: id.value } })
}

watch([id, () => session.identity?.id], () => {
  task.value = undefined
  candidates.value = undefined
  applicationMessage.value = ''
  void reload()
}, { immediate: true })
watch([task, choosing], ([current, viewingList]) => {
  if (current && viewingList) void reloadCandidates()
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
    <LoadState :loading="loading && !task" :error="error" @retry="reload">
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
          <TaskCandidates :task-id="id" :terms-version="task.termsVersion" :recruiting="recruiting" :items="candidates ?? []" @selected="selected" @refresh="afterUpdate" />
        </LoadState>
      </article>
    </LoadState>
  </TaskPage>

  <!-- 任务详情页：回归全站统一纸面，左栏读任务、右栏做决定与对接 -->
  <section v-else class="task-detail-page">
    <nav class="detail-bar" aria-label="任务导航">
      <BackLink v-if="task?.myRole" :fallback="{ name: 'my-tasks' }" label="我的任务" />
      <BackLink v-else :fallback="{ name: 'home', query: { view: 'tasks' } }" label="找任务" />
      <div class="detail-bar__tools">
        <TaskOptions v-if="task && (!owner || canRepost || recruiting || task.status === 'PENDING_REVIEW')" label="更多任务操作" :task-id="owner ? undefined : id">
          <el-dropdown-item v-if="canRepost" @click="router.push({ name: 'task-repost', params: { taskId: id } })">
            再发类似任务
          </el-dropdown-item>
          <el-dropdown-item v-if="owner && (recruiting || task.status === 'PENDING_REVIEW')" :disabled="busy" @click="cancel()">
            {{ task.status === 'PENDING_REVIEW' ? '撤回待审任务' : '取消招募' }}
          </el-dropdown-item>
        </TaskOptions>
      </div>
    </nav>

    <LoadState :loading="loading && !task" :error="error" @retry="reload">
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
                <span>交付截止</span>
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

          <details v-if="task.myRole && task.routeHint" class="private-hint">
            <summary>
              <Lock :size="14" aria-hidden="true" />
              <span>私密交付提示</span>
              <span class="private-hint__scope">请勿公开转发</span>
            </summary>
            <p class="preserve-lines">{{ task.routeHint }}</p>
          </details>

          <FulfillmentPanel v-if="collaborating" id="collaboration" :task="task" @updated="afterUpdate" />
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
              <template v-if="collaborating">
                <router-link class="primary-cta" :to="{ path: route.path, query: route.query, hash: '#collaboration' }" replace>查看协作进展 <ArrowRight :size="16" /></router-link>
                <router-link v-if="task.escrowStatus" class="action-link" :to="{ name: 'points' }">查看积分明细</router-link>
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
                <router-link v-if="editable" class="secondary-cta" :to="{ name: 'task-edit', params: { taskId: id } }">编辑任务</router-link>
                <p v-else-if="count" class="action-hint">已有有效申请。修改约定需先取消任务再另发。</p>
                <p v-if="task.deadline" class="recruit-meta tabular">
                  <span>{{ formatDeadlineMoment(task.deadline) }} 停止招募</span>
                  <span v-if="recruitCountdown && !recruitCountdown.expired" :class="{ 'is-urgent': recruitCountdown.urgent }">
                    · {{ recruitCountdown.text }}
                  </span>
                </p>
              </template>

              <!-- 招募中：其他同学 / 游客视角 -->
              <template v-else-if="recruiting">
                <TaskMatchingActions v-model:message="applicationMessage" :task="task" :recruiting="recruiting" @updated="afterUpdate" />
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
                  <router-link v-if="canRepost" class="secondary-cta" :to="{ name: 'task-repost', params: { taskId: id } }">
                    {{ task.status === 'REJECTED' ? '修改后重新发布' : '再发类似任务' }}
                  </router-link>
                  <el-button v-if="task.status === 'PENDING_REVIEW'" class="full-secondary-btn" :loading="busy" @click="cancel(true)">
                    撤回并修改
                  </el-button>
                </div>
              </template>

              <!-- 非招募中且非参与者 -->
              <template v-else>
                <p class="unavailable-note">{{ unavailableText }}</p>
                <TaskMatchingActions v-model:message="applicationMessage" :task="task" :recruiting="false" @updated="afterUpdate" />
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
                        <span>{{ counterpart.completedLabel }}完成 {{ counterpart.reputation.completedCount ?? 0 }} 次</span>
                        <span v-if="counterpart.reputation.reviewCount">
                          {{ Math.round((counterpart.reputation.positiveRate ?? 0) * 100) }}% 好评（{{ counterpart.reputation.reviewCount }} 条评价）
                        </span>
                        <span v-else>暂无评价</span>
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
