<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listTasks } from '@/api/task'
import type { Schema } from '@/api/types'
import { campusTimestamp, formatDeadlineStatus } from '@/composables/presentation'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import TaskReward from '@/components/task/TaskReward.vue'

const route = useRoute()
const router = useRouter()
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

/* 发现页只挑 24 小时内截止的求助，作为时间线之外的“现在就能帮”入口 */
const urgent = ref<Schema<'TaskListItemView'>[]>([])
const urgentKeys = computed(() => urgent.value.map(task => `TASK-${task.id}`))

onMounted(async () => {
  try {
    const page = await listTasks({ sortBy: 'DEADLINE_ASC', size: 12 })
    const now = Date.now()
    urgent.value = (page.items ?? [])
      .filter(task => {
        const deadline = campusTimestamp(task.deadline)
        return task.status === 'OPEN' && !Number.isNaN(deadline) && deadline > now && deadline - now <= 86_400_000
      })
      .slice(0, 3)
  } catch {
    urgent.value = []
  }
})
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">发现</h1>

    <div class="discovery-shell">
      <ContentFeed lead :exclude="urgentKeys" @topic="toggleTopic">
        <template #after-lead>
        <section v-if="urgent.length" class="urgent" aria-label="即将截止的求助">
          <h2 class="urgent__head">即将截止</h2>
          <ul class="urgent__list">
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
        </section>
        </template>
      </ContentFeed>
    </div>
  </section>
</template>

<style scoped>
/* 发现页是全站唯一按时间排的页面，单列时间线，不带左右栏 */
.discovery-shell {
  width: min(100%, 1180px);
  margin-inline: auto;
  min-width: 0;
}

.urgent {
  margin: 0 0 26px;
  padding: 16px 18px 14px;
  border-radius: var(--radius-card);
  background: var(--color-surface-hover);
}

.urgent__head {
  margin: 0 0 10px;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.urgent__list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.urgent__item {
  display: grid;
  gap: 4px;
  min-width: 0;
  padding: 10px 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface);
  transition: background-color var(--transition-fast), box-shadow var(--transition-fast);
}

.urgent__item:hover {
  box-shadow: var(--shadow-card-hover);
}

.urgent__time {
  font-size: var(--font-size-xs);
  font-weight: 700;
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
}

.urgent__item:hover .urgent__name {
  color: var(--color-brand);
}

.urgent__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.urgent__meta :deep(.reward-text--paid strong) {
  font-size: 1rem;
}

@media (max-width: 900px) {
  .urgent {
    margin-bottom: 22px;
    padding: 14px 12px 12px;
  }

  .urgent__list {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .urgent__list::-webkit-scrollbar {
    display: none;
  }

  .urgent__list li {
    flex: 0 0 200px;
  }
}
</style>
