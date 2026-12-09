<script setup lang="ts">
import { computed } from 'vue'
import { useSessionStore } from '@/stores/session'
import { ArrowRight, Clock3, MapPin } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime, formatDeadlineStatus, formatRelativeTime } from '@/composables/presentation'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import TaskReward from '@/components/task/TaskReward.vue'

export interface TaskCardItem {
  id?: number
  title?: string
  description?: string
  category?: string
  matchingMode?: Schema<'TaskView'>['matchingMode']
  status?: Schema<'TaskView'>['status']
  campus?: string
  location?: string
  deadline?: string
  rewardType?: Schema<'TaskView'>['rewardType']
  rewardAmount?: number | null
  rewardDescription?: string | null
  providerId?: number | null
  requesterId?: number
  requesterName?: string
  currentFulfillmentId?: number | null
  createdAt?: string
}

const props = defineProps<{
  task: TaskCardItem
  showStatus?: boolean
}>()

const session = useSessionStore()
const canOpenProgress = computed(() => !!session.identity && [props.task.requesterId, props.task.providerId].includes(session.identity.id))

const categoryLabel = computed(() => {
  const value = props.task.category
  return value && Object.hasOwn(taskCategories, value)
    ? taskCategories[value as keyof typeof taskCategories]
    : '互助任务'
})

const deadline = computed(() => props.task.deadline ? formatDeadlineStatus(props.task.deadline) : undefined)
const place = computed(() => [props.task.campus, props.task.location].filter(Boolean).join(' · '))
</script>

<template>
  <article class="paper-surface task-card">
    <div class="task-card__top">
      <div class="task-card__main">
        <h2 class="task-card__title">
          <router-link v-if="task.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
            {{ task.title || '查看任务' }}
          </router-link>
          <template v-else>{{ task.title }}</template>
        </h2>

        <p v-if="task.description" class="task-card__desc">{{ task.description }}</p>
      </div>

      <div class="task-card__bounty">
        <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
      </div>
    </div>

    <div class="task-card__metadata">
      <span class="task-card__category">{{ categoryLabel }}</span>
      <span v-if="task.matchingMode" class="task-card__mode">{{ matchingModes[task.matchingMode] }}</span>
      <DisplayLabel v-if="showStatus && task.status" :value="task.status" :labels="taskStatuses" />
    </div>

    <div v-if="place || deadline" class="task-card__facts">
      <span v-if="place" class="task-card__fact">
        <MapPin :size="14" aria-hidden="true" />
        <span>{{ place }}</span>
      </span>
      <span
        v-if="deadline"
        class="task-card__fact"
        :class="{ 'is-urgent': deadline.urgent }"
        :title="formatDateTime(task.deadline)"
      >
        <Clock3 :size="14" aria-hidden="true" />
        <span>{{ deadline.text }}</span>
      </span>
    </div>

    <footer class="task-card__foot">
      <router-link
        v-if="task.requesterId"
        class="card-control task-card__author task-card__author--link"
        :to="{ name: 'user-profile', params: { userId: task.requesterId } }"
      >
        <UserAvatar :name="task.requesterName" size="xs" />
        <strong>{{ task.requesterName || '同学' }}</strong>
      </router-link>
      <div v-else class="task-card__author">
        <UserAvatar :name="task.requesterName" size="xs" />
        <strong>{{ task.requesterName || '同学' }}</strong>
      </div>
      <div class="task-card__foot-right">
        <router-link
          v-if="showStatus && task.currentFulfillmentId && canOpenProgress"
          class="card-control action-link task-card__fulfill"
          :to="{ name: 'fulfillment-detail', params: { fulfillmentId: task.currentFulfillmentId } }"
        >
          查看进展 <ArrowRight :size="13" aria-hidden="true" />
        </router-link>
        <time v-else-if="task.createdAt" :datetime="task.createdAt" :title="formatDateTime(task.createdAt)">
          {{ formatRelativeTime(task.createdAt) }}
        </time>
      </div>
    </footer>
  </article>
</template>

<style scoped>
.task-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  padding: 20px;
  border: 0;
  background: var(--color-surface-subtle);
  box-shadow: none;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}

.task-card:hover {
  background: var(--color-surface-hover);
}

.task-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.task-card__main {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.task-card__metadata {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-card__category {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.task-card__mode::before {
  content: '·';
  margin-right: 6px;
  color: var(--color-border);
}

.task-card__title {
  margin: 0;
  font-size: 1.0625rem;
  font-weight: 700;
  line-height: 1.38;
  letter-spacing: -0.01em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.task-card__title a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.task-card:hover .task-card__title a {
  color: var(--color-brand);
}

.task-card__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 1;
  overflow: hidden;
}

.task-card__bounty {
  display: flex;
  align-items: flex-start;
  flex-shrink: 0;
  padding-top: 2px;
}

.task-card__bounty :deep(.reward-text--paid strong) {
  font-size: 1.38rem;
}

.task-card__facts {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 14px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-card__fact {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.task-card__fact.is-urgent {
  color: var(--color-warning-text);
  font-weight: 600;
}

.task-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-card__author {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.task-card__author strong {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.task-card__author--link:hover strong {
  color: var(--color-brand);
}

.task-card__foot-right {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.task-card__fulfill {
  font-size: var(--font-size-xs);
}
</style>
