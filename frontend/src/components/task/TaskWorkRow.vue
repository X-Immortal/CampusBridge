<script setup lang="ts">
import { computed } from 'vue'
import { ChevronRight, ClipboardList, Users } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { taskActions, taskDestination, taskProgress, taskRoles, taskTimeLimit } from '@/composables/task/taskOverview'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import TaskReward from './TaskReward.vue'

const props = defineProps<{ item: Schema<'TaskOverviewItem'>; showRole?: boolean; meta?: (string | undefined)[] }>()
const destination = computed(() => {
  const { disputeId, fulfillmentStatus, taskId, fulfillmentId } = props.item
  if (disputeId && fulfillmentStatus === 'DISPUTED') return { name: 'dispute-detail', params: { disputeId } }
  return taskDestination(taskId, fulfillmentId)
})
</script>

<template>
  <router-link v-if="destination" class="work-row" :to="destination">
    <ChatAvatar v-if="item.peerName" :name="item.peerName" :user-id="item.peerId" />
    <span v-else class="row-icon">
      <Users v-if="item.candidateCount" :size="18" /><ClipboardList v-else :size="18" />
    </span>
    <div class="work-info">
      <strong>{{ item.title }}</strong>
      <div class="work-meta">
        <span v-if="showRole && item.myRole">{{ taskRoles[item.myRole] }}</span>
        <span v-if="item.peerName && (item.fulfillmentStatus !== 'IN_PROGRESS' || item.nextAction)">{{ item.peerName }}</span>
        <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
        <span v-if="item.nextAction">{{ taskProgress(item) }}</span>
        <span v-for="part in meta?.filter(Boolean)" :key="part">{{ part }}</span>
        <span v-if="taskTimeLimit(item)" class="limit">{{ taskTimeLimit(item) }}</span>
        <span v-else-if="item.updatedAt">{{ formatRelativeTime(item.updatedAt) }}</span>
      </div>
    </div>
    <span v-if="item.nextAction" class="next">{{ taskActions[item.nextAction] }}</span>
    <span v-else class="progress">{{ item.disputeId && item.fulfillmentStatus === 'DISPUTED' ? '查看争议' : taskProgress(item) }} <ChevronRight :size="15" /></span>
  </router-link>
</template>

<style scoped>
.work-row {
  --chat-avatar-size: 40px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 15px;
  padding: 15px 8px;
  margin-inline: -8px;
  color: var(--color-text);
  font-size: .96rem;
}
.work-row + .work-row { border-top: 1px solid var(--color-border-soft); }
.work-row:hover { background: var(--color-surface-hover); }
.work-row:hover strong { color: var(--color-brand); }
.work-info { overflow-wrap: anywhere; }
.work-meta, .progress { display: flex; align-items: center; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.work-meta { margin-top: 5px; flex-wrap: wrap; gap: 3px 12px; }
.work-meta :deep(.reward-text), .work-meta :deep(strong) { font: inherit; color: inherit; }
.limit { color: var(--color-warning-text); }
.progress { gap: 4px; max-width: 12em; overflow-wrap: anywhere; }
.row-icon, .next { display: inline-grid; place-items: center; color: var(--color-brand); background: var(--color-brand-soft); }
.row-icon { width: var(--chat-avatar-size); aspect-ratio: 1; border-radius: 50%; }
.next { min-width: 86px; font-size: var(--font-size-sm); font-weight: 600; padding: 6px 10px; border-radius: 7px; }
.work-row:hover .next { color: white; background: var(--color-brand); }
@media (max-width: 600px) {
  .work-row { --chat-avatar-size: 32px; gap: 8px; align-items: start; }
  .progress { max-width: 7.6em; text-align: end; font-size: var(--font-size-xs); }
  .next { min-width: auto; padding: 5px 8px; }
  .progress svg { flex: none; }
  .work-meta { gap: 2px 8px; font-size: var(--font-size-xs); }
}
</style>
