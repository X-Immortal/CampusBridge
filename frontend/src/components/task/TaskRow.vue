<script setup lang="ts">
import { computed } from 'vue'
import { Clock3, MapPin } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDateTime, formatDeadlineMoment, formatDeadlineStatus } from '@/composables/presentation'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskReward from '@/components/task/TaskReward.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

/** 任务大厅返回完整字段；发现页等混合流只带得出其中的一部分，缺省时对应信息不渲染。 */
export interface TaskRowItem {
  id?: number
  title?: string
  description?: string
  category?: string
  matchingMode?: Schema<'TaskListItemView'>['matchingMode']
  campus?: string
  location?: string
  deadline?: string
  rewardType?: Schema<'TaskListItemView'>['rewardType']
  rewardAmount?: number | null
  rewardDescription?: string | null
  status?: Schema<'TaskListItemView'>['status']
  requesterId?: number
  requesterName?: string
  createdAt?: string
}

const props = withDefaults(defineProps<{
  task: TaskRowItem
  /** 已按截止时间分组时用具体时刻，未分组时用“剩多久”。 */
  relative?: boolean
  /** 个人主页等非大厅场景要标出任务状态。 */
  showStatus?: boolean
  /** 已在该发布者主页上时不再重复显示发布者。 */
  hideAuthor?: boolean
}>(), { relative: false, showStatus: false, hideAuthor: false })

const categoryLabel = computed(() => {
  const value = props.task.category
  return value && Object.hasOwn(taskCategories, value)
    ? taskCategories[value as keyof typeof taskCategories]
    : '互助任务'
})

const place = computed(() => [props.task.campus, props.task.location].filter(Boolean).join(' · '))

const deadline = computed(() => {
  if (!props.task.deadline) return undefined
  if (props.relative) {
    const status = formatDeadlineStatus(props.task.deadline)
    return { text: status.text, urgent: status.urgent || status.expired }
  }
  const instant = campusTimestamp(props.task.deadline)
  const urgent = !Number.isNaN(instant) && instant - Date.now() <= 86_400_000
  return { text: formatDeadlineMoment(props.task.deadline), urgent }
})
</script>

<template>
  <article class="task-row">
    <div class="task-row__reward">
      <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
    </div>

    <div class="task-row__main">
      <h3 class="task-row__title">
        <router-link v-if="task.id" class="card-link" :to="{ name: 'task-detail', params: { taskId: task.id } }">
          {{ task.title || '查看任务' }}
        </router-link>
        <template v-else>{{ task.title }}</template>
      </h3>

      <p v-if="task.description" class="task-row__desc">{{ task.description }}</p>

      <p class="task-row__meta">
        <span>{{ categoryLabel }}</span>
        <span v-if="place" class="task-row__place">
          <MapPin :size="12" aria-hidden="true" />
          {{ place }}
        </span>
        <span v-if="task.matchingMode">{{ matchingModes[task.matchingMode] }}</span>
        <DisplayLabel v-if="showStatus && task.status" :value="task.status" :labels="taskStatuses" />
      </p>
    </div>

    <div class="task-row__side">
      <span
        v-if="deadline"
        class="task-row__deadline tabular"
        :class="{ 'is-urgent': deadline.urgent }"
        :title="formatDateTime(task.deadline)"
      >
        <Clock3 :size="12" aria-hidden="true" />
        {{ deadline.text }}
      </span>
      <router-link
        v-if="task.requesterId && !hideAuthor"
        class="task-row__author card-control"
        :to="{ name: 'user-profile', params: { userId: task.requesterId } }"
      >
        <UserAvatar :name="task.requesterName" size="xs" />
        <span class="task-row__author-name">{{ task.requesterName || '同学' }}</span>
      </router-link>
      <span v-else-if="!hideAuthor" class="task-row__author">
        <UserAvatar :name="task.requesterName" size="xs" />
        <span class="task-row__author-name">{{ task.requesterName || '同学' }}</span>
      </span>
    </div>
  </article>
</template>

<style scoped>
.task-row {
  position: relative;
  display: grid;
  grid-template-columns: 78px minmax(0, 1fr) 122px;
  align-items: center;
  gap: 14px;
  padding: 15px 12px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.task-row + .task-row {
  box-shadow: inset 0 1px 0 var(--list-divider);
}

.task-row:hover {
  background: var(--color-surface-hover);
}

.task-row__reward {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  min-width: 0;
  text-align: right;
}

.task-row__reward :deep(.reward-text--paid strong) {
  font-size: 1.42rem;
}

.task-row__reward :deep(.reward-text--free),
.task-row__reward :deep(.reward-text--offline) {
  font-size: 0.92rem;
  font-weight: 700;
}

.task-row__main {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.task-row__title {
  margin: 0;
  font-size: 1.02rem;
  font-weight: 650;
  line-height: 1.42;
  letter-spacing: -0.012em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.task-row__title a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  transition: color var(--transition-fast);
}

.task-row:hover .task-row__title a {
  color: var(--color-brand);
}

.task-row__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.task-row__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 12px;
  margin: 1px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.task-row__place {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  min-width: 0;
}

.task-row__side {
  display: grid;
  justify-items: end;
  gap: 3px;
  text-align: right;
}

.task-row__deadline {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
  white-space: nowrap;
}

.task-row__deadline.is-urgent {
  color: var(--color-warning-text);
}

.task-row__author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  max-width: 100%;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.task-row__author-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

a.task-row__author:hover {
  color: var(--color-brand);
}

@media (max-width: 700px) {
  .task-row {
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 6px 12px;
    padding: 14px 10px;
  }

  .task-row__main {
    grid-column: 1 / -1;
    grid-row: 1;
  }

  .task-row__reward {
    grid-column: 1;
    grid-row: 2;
    justify-content: flex-start;
  }

  .task-row__side {
    grid-column: 2;
    grid-row: 2;
  }

  .task-row__desc {
    -webkit-line-clamp: 2;
  }
}
</style>
