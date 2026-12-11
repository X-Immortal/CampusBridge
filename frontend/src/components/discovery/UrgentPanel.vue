<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ArrowUpRight } from '@lucide/vue'
import { listTasks } from '@/api/task'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDeadlineStatus } from '@/composables/presentation'
import TaskReward from '@/components/task/TaskReward.vue'

/** 右栏的“即将截止”：24 小时内到期的求助，提醒路过的人现在就能帮。 */
const urgent = ref<Schema<'TaskListItemView'>[]>([])
const loading = ref(true)

onMounted(async () => {
  try {
    const page = await listTasks({ sortBy: 'DEADLINE_ASC', size: 16 })
    const now = Date.now()
    urgent.value = (page.items ?? [])
      .filter(task => {
        const deadline = campusTimestamp(task.deadline)
        return task.status === 'OPEN' && !Number.isNaN(deadline) && deadline > now && deadline - now <= 86_400_000
      })
      .slice(0, 4)
  } catch {
    urgent.value = []
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <section v-if="urgent.length || loading" class="paper-surface urgent" aria-label="即将截止的求助">
    <header class="urgent__head">
      <h2>即将截止</h2>
      <router-link :to="{ name: 'home', query: { view: 'tasks' } }">全部 <ArrowUpRight :size="13" aria-hidden="true" /></router-link>
    </header>

    <ul v-if="urgent.length" class="urgent__list">
      <li v-for="task in urgent" :key="task.id">
        <router-link
          v-if="task.id"
          class="urgent__item"
          :to="{ name: 'task-detail', params: { taskId: task.id } }"
        >
          <span class="urgent__time tabular">{{ formatDeadlineStatus(task.deadline).text }}</span>
          <span class="urgent__name">{{ task.title }}</span>
          <span class="urgent__meta">
            <span>{{ task.campus || '校内' }}</span>
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
          </span>
        </router-link>
      </li>
    </ul>
    <p v-else class="muted urgent__empty">{{ loading ? '正在读取' : '24 小时内没有到期的求助' }}</p>
  </section>
</template>

<style scoped>
.urgent {
  display: grid;
  gap: 10px;
  padding: 14px 14px 12px;
}

.urgent__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.urgent__head h2 {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}

.urgent__head a {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.urgent__head a:hover {
  color: var(--color-brand);
}

.urgent__list {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.urgent__item {
  display: grid;
  gap: 3px;
  padding: 8px 8px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.urgent__item:hover {
  background: var(--color-surface-hover);
}

.urgent__time {
  font-size: var(--font-size-xs);
  font-weight: 650;
  color: var(--color-warning-text);
}

.urgent__name {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
  font-weight: 600;
  line-height: 1.45;
  color: var(--color-text);
  transition: color var(--transition-fast);
}

.urgent__item:hover .urgent__name {
  color: var(--color-brand);
}

.urgent__meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.urgent__meta :deep(.reward-text--paid strong) {
  font-size: 0.9rem;
}

.urgent__empty {
  margin: 0;
  font-size: var(--font-size-xs);
}
</style>
