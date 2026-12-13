<script setup lang="ts">
import { computed } from 'vue'
import { ChevronRight, ClipboardList, Users } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { taskActions, taskDestination, taskProgress, taskRoles, taskTimeLimit } from '@/composables/task/taskOverview'
import TaskListRow from './TaskListRow.vue'
import TaskReward from './TaskReward.vue'

const props = defineProps<{ item: Schema<'TaskOverviewItem'>; showRole?: boolean; meta?: (string | undefined)[] }>()
const destination = computed(() => {
  const { disputeId, fulfillmentStatus, taskId, fulfillmentId } = props.item
  if (disputeId && fulfillmentStatus === 'DISPUTED') return { name: 'dispute-detail', params: { disputeId } }
  return taskDestination(taskId, fulfillmentId)
})
</script>

<template>
  <TaskListRow
    v-if="destination" :to="destination" :title="item.title" :peer-name="item.peerName" :peer-id="item.peerId"
  >
    <template #icon>
      <Users v-if="item.candidateCount" :size="18" /><ClipboardList v-else :size="18" />
    </template>
    <span v-if="showRole && item.myRole">{{ taskRoles[item.myRole] }}</span>
    <span v-if="item.peerName && (item.fulfillmentStatus !== 'IN_PROGRESS' || item.nextAction)">{{ item.peerName }}</span>
    <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
    <span v-if="item.nextAction">{{ taskProgress(item) }}</span>
    <span v-for="part in meta?.filter(Boolean)" :key="part">{{ part }}</span>
    <span v-if="taskTimeLimit(item)" class="limit">{{ taskTimeLimit(item) }}</span>
    <span v-else-if="item.updatedAt">{{ formatRelativeTime(item.updatedAt) }}</span>
    <template #actions>
      <span v-if="item.nextAction" class="next">{{ taskActions[item.nextAction] }}</span>
      <span v-else class="progress">
        {{ item.disputeId && item.fulfillmentStatus === 'DISPUTED' ? '查看争议' : taskProgress(item) }}
        <ChevronRight :size="15" />
      </span>
    </template>
  </TaskListRow>
</template>

<style scoped>
.limit { color: var(--color-warning-text); }
.next {
  display: inline-grid;
  place-items: center;
  color: var(--color-brand);
  background: var(--color-brand-soft);
  min-width: 86px;
  font-weight: 600;
  padding: 6px 10px;
  border-radius: 7px;
}
.work-row:hover .next { color: white; background: var(--color-brand); }
</style>
