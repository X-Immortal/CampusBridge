<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed } from 'vue'
import type { RouteLocationRaw } from 'vue-router'
import { CheckCircle2, ChevronRight, CircleDot, CircleMinus, Clock3, TriangleAlert } from '@lucide/vue'
import { applicationStatuses, taskCategories } from '@/constants/task'
import { taskPeer, taskProgress, taskRecordTime, taskSchedule, type TaskRecord } from '@/composables/task/taskOverview'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import TaskReward from './TaskReward.vue'

const props = defineProps<{
  record: TaskRecord
  to: RouteLocationRaw
  selected?: boolean
  replace?: boolean
  recent?: boolean
}>()
const item = computed(() => props.record.item)
const application = computed(() => props.record.application)
const schedule = computed(() => taskSchedule(item.value))
const progress = computed(() => {
  const status = application.value?.status
  if (status === 'CANCELLED' && item.value.taskStatus === 'CANCELLED') return '任务已取消'
  return status ? applicationStatuses[status] : taskProgress(item.value)
})
const icons = { pending: CircleDot, waiting: Clock3, done: CheckCircle2, warning: TriangleAlert, closed: CircleMinus }
const tone = computed(() => {
  if (item.value.nextAction) return 'pending'
  const status = application.value?.status ?? item.value.taskStatus
  if (status === 'DISPUTED' || status === 'REJECTED') return 'warning'
  if (status === 'COMPLETED' || status === 'ACCEPTED') return 'done'
  if (status === 'CANCELLED' || status === 'WITHDRAWN') return 'closed'
  return 'waiting'
})
</script>

<template>
  <BrowseLink :to="to" :replace="replace" class="work-row" :class="{ recent, selected }"
    :aria-current="selected ? 'true' : undefined">
    <ChatAvatar v-if="recent" :name="item.peerName || item.title" :user-id="item.peerId" />
    <div class="subject">
      <strong class="title">{{ item.title || '任务暂不可用' }}</strong>
      <div class="meta">
        <span v-if="item.peerName || recent">{{ taskPeer(item) }}</span>
        <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
        <span v-if="application && item.taskStatus && progress !== '任务已取消'">{{ taskProgress(item) }}</span>
        <span v-if="!item.nextAction && item.candidateCount && item.taskStatus === 'OPEN'">{{ item.candidateCount }} 人待选</span>
        <template v-if="recent">
          <span v-if="record.category">{{ taskCategories[record.category] }}</span>
          <span v-if="record.campus">{{ record.campus }}</span>
        </template>
      </div>
      <div v-if="application?.message" class="message preserve-lines">{{ application.message }}</div>
      <div v-else-if="schedule.context && item.nextAction !== 'CONFIRM'" :class="schedule.accent">{{ schedule.context }}</div>
    </div>
    <div class="state">
      <span class="progress" :class="tone"><component :is="icons[tone]" :size="14" />{{ progress }}</span>
      <span class="tabular" :class="{ warning: !application && schedule.deadline }">
        {{ (!application && schedule.deadline) || record.time || taskRecordTime(item.updatedAt) }}
      </span>
    </div>
    <ChevronRight v-if="recent" :size="15" />
  </BrowseLink>
</template>

<style scoped>
.work-row {
  display: grid; gap: 13px; padding: 15px;
  border-radius: 9px; color: var(--color-text-secondary); overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
}
.work-row:hover { background: var(--color-surface-hover); }
.work-row.selected { background: var(--task-selection); }
.work-row:focus-visible { outline-offset: -2px; }
.subject { display: grid; gap: 4px; min-width: 0; }
.title { font-size: 1rem; font-weight: 650; color: var(--color-text); line-height: 1.55; }
.meta, .state, .progress { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 10px; }
.meta :deep(.reward-text), .meta :deep(.reward-text strong) { color: inherit; font-size: inherit; font-weight: inherit; }
.meta :deep(.reward-text:not(:first-child))::before { content: ''; border-left: 1px solid var(--color-border); height: 11px; margin-right: 10px; }
.state { justify-content: space-between; font-size: .8125rem; }
.progress { gap: 6px; }
.pending { color: var(--color-brand); font-weight: 650; }
.warning { color: var(--color-warning-text); }
.done { color: var(--color-success-text); }
.closed { color: var(--color-text-muted); }
.recent {
  --chat-avatar-size: 44px; grid-template-columns: auto minmax(0, 1fr) auto auto; align-items: center;
  gap: 16px;
  border-radius: 0; padding: 24px 0;
}
.recent + .recent { border-block-start: 1px solid var(--color-divider); }
.recent:hover .title { color: var(--color-brand); }
.recent .state { display: grid; justify-items: end; gap: 6px; }
.recent .meta { column-gap: 16px; }
@media (max-width: 880px) {
  .work-row:not(.recent) { padding-inline: 6px; border-radius: 0; }
  .work-row + .work-row { border-block-start: 1px solid var(--color-divider); }
}
@media (max-width: 620px) {
  .recent { --chat-avatar-size: 34px; grid-template-columns: auto minmax(0, 1fr); align-items: start; gap: 10px; padding: 16px 0; }
  .recent .state { grid-column: 2; display: flex; }
  .recent > svg { display: none; }
  .recent .meta { column-gap: 8px; }
}
</style>
