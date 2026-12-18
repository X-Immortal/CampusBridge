<script setup lang="ts">
import { computed } from 'vue'
import { ClipboardList, Users } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { taskDestination, taskPeer, taskProgress, taskRecordTime, taskSchedule } from '@/composables/task/taskOverview'
import TaskListRow from './TaskListRow.vue'
import TaskReward from './TaskReward.vue'

const props = defineProps<{ item: Schema<'TaskOverviewItem'>; meta?: (string | undefined)[]; time?: string }>()
const destination = computed(() => {
  const target = taskDestination(props.item.taskId)
  if (!target || !props.item.nextAction || !props.item.peerId) return target
  return { ...target, hash: '#collaboration' }
})
const tone = computed(() => {
  if (props.item.nextAction) return 'pending'
  const status = props.item.taskStatus
  if (status === 'DISPUTED' || status === 'REJECTED') return 'warning'
  if (status === 'COMPLETED') return 'done'
  if (status === 'CANCELLED') return 'closed'
  return 'waiting'
})
const schedule = computed(() => taskSchedule(props.item))
</script>

<template>
  <TaskListRow
    v-if="destination" :to="destination" :title="item.title" :peer-name="item.peerName" :peer-id="item.peerId"
    :expandable="!!item.peerId"
    :applicants="item.nextAction === 'SELECT_PROVIDER' ? item.taskId : undefined"
    :progress="taskProgress(item)" :tone="tone"
    :deadline="schedule.deadline" :time="time ?? taskRecordTime(item.updatedAt)"
  >
    <template #icon>
      <Users v-if="item.candidateCount" :size="19" /><ClipboardList v-else :size="18" />
    </template>
    <span>{{ taskPeer(item) }}</span>
    <span v-if="!item.nextAction && item.candidateCount && item.taskStatus === 'OPEN'">{{ item.candidateCount }} 人待选</span>
    <TaskReward :type="item.rewardType" :amount="item.rewardAmount" :description="item.rewardDescription" />
    <span v-if="schedule.context" class="context" :class="schedule.accent">{{ schedule.context }}</span>
    <span v-for="(part, index) in meta?.filter(Boolean)" :key="index">{{ part }}</span>
  </TaskListRow>
</template>

<style scoped>
.context { color: var(--color-text-muted); }
.warning { color: var(--color-warning-text); }
</style>
