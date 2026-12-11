<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ArrowUpRight, CircleCheck } from '@lucide/vue'
import { listMyTasks } from '@/api/account'
import type { Schema } from '@/api/types'
import { formatDeadlineStatus } from '@/composables/presentation'
import { useSessionStore } from '@/stores/session'

/** 求助视图右栏：只列登录者正在推进的任务，按“要处理的先后”排序，不重复主列表。 */
const session = useSessionStore()
const items = ref<Schema<'TaskListItemView'>[]>([])
const loading = ref(false)
const error = ref('')

const activeStatuses = ['IN_PROGRESS', 'PENDING_REVIEW', 'OPEN'] as const
const statusLabels: Record<(typeof activeStatuses)[number], string> = {
  IN_PROGRESS: '进行中',
  PENDING_REVIEW: '待审核',
  OPEN: '招募中'
}

async function load() {
  if (!session.identity) {
    items.value = []
    return
  }
  loading.value = true
  error.value = ''
  try {
    const pages = await Promise.all(activeStatuses.map(status =>
      listMyTasks({ status, sortBy: 'DEADLINE_ASC', size: 4 })
    ))
    items.value = pages.flatMap(page => page.items ?? []).slice(0, 6)
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '读取失败'
  } finally {
    loading.value = false
  }
}

watch(() => session.identity?.id, () => { void load() })
onMounted(() => { void load() })
</script>

<template>
  <section class="paper-surface mine-rail" aria-label="我的任务">
    <div class="mine-rail__head">
      <h2>我的任务</h2>
      <router-link :to="{ name: 'my-tasks' }">
        全部 <ArrowUpRight :size="13" aria-hidden="true" />
      </router-link>
    </div>

    <ul v-if="items.length" class="mine-rail__list">
      <li v-for="task in items" :key="task.id">
        <router-link
          v-if="task.id"
          class="mine-rail__row"
          :to="{ name: 'task-detail', params: { taskId: task.id } }"
        >
          <span class="mine-rail__title">{{ task.title }}</span>
          <small class="mine-rail__meta">
            <span
              class="mine-rail__status"
              :class="{ 'is-live': task.status === 'IN_PROGRESS', 'is-wait': task.status === 'PENDING_REVIEW' }"
            >
              {{ statusLabels[task.status as keyof typeof statusLabels] ?? '招募中' }}
            </span>
            <span class="tabular">{{ formatDeadlineStatus(task.deadline).text }}</span>
          </small>
        </router-link>
      </li>
    </ul>

    <p v-else-if="loading" class="mine-rail__hint">正在读取</p>
    <p v-else-if="error" class="mine-rail__hint">{{ error }}</p>
    <p v-else class="mine-rail__hint mine-rail__hint--empty">
      <CircleCheck :size="15" aria-hidden="true" />
      没有在推进的任务
    </p>
  </section>
</template>

<style scoped>
.mine-rail {
  padding: 14px 16px 10px;
}

.mine-rail__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 8px;
}

.mine-rail__head h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
}

.mine-rail__head a {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.mine-rail__head a:hover {
  color: var(--color-brand);
}

.mine-rail__list {
  display: grid;
  margin: 0;
  padding: 0;
  list-style: none;
}

.mine-rail__row {
  display: grid;
  gap: 3px;
  padding: 9px 8px;
  margin-inline: -8px;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast);
}

.mine-rail__row:hover {
  background: var(--color-surface-hover);
}

.mine-rail__title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}

.mine-rail__row:hover .mine-rail__title {
  color: var(--color-brand);
}

.mine-rail__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.mine-rail__status {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.mine-rail__status.is-live {
  color: var(--color-brand);
}

.mine-rail__status.is-wait {
  color: var(--color-warning-text);
}

.mine-rail__hint {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 2px 0 8px;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}
</style>
