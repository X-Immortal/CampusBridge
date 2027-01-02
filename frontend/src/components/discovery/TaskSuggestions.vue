<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, onUnmounted, ref, watch } from 'vue'
import { ArrowUpRight } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Query, Result } from '@/api/types'
import { campusTimestamp, formatDeadlineStatus } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'
import TaskReward from '@/components/task/TaskReward.vue'

const props = defineProps<{
  filters: Query<'listContent'>
  exclude: string[]
  mixed: boolean
}>()
const { data, load } = useRequest<Result<'listContent'>>()
const urgent = computed(() => props.filters.sortBy !== 'DEADLINE')
const now = ref(Date.now())
const timer = window.setInterval(() => { now.value = Date.now() }, 60_000)
onUnmounted(() => window.clearInterval(timer))

function reload() {
  return load(() => listContent({
    ...props.filters,
    itemTypes: ['TASK'],
    sortBy: urgent.value ? 'DEADLINE' : 'CREATED_AT',
    size: 8
  }))
}

watch(() => props.filters, () => {
  data.value = undefined
  void reload()
}, { immediate: true })
refreshOnChange(change => change.kind === 'follow' && !!props.filters.followingOnly ||
  change.kind === 'task' && (change.action === 'published' || !!data.value?.items?.some(item => item.sourceId === change.taskId)), reload)

const tasks = computed(() => data.value?.items?.filter(item => {
  if (!item.sourceId || props.exclude.includes(item.sourceId)) return false
  const remaining = campusTimestamp(item.deadline) - now.value
  return remaining > 0 && (!urgent.value || remaining <= 86_400_000)
}).slice(0, props.mixed ? 2 : 5))
</script>

<template>
  <section v-if="tasks?.length" class="paper-surface suggestions" :aria-label="urgent ? '即将截止' : '最新发布'">
    <header>
      <h2>{{ urgent ? '即将截止' : '最新发布' }}</h2>
      <router-link v-if="mixed" :to="{ name: 'discovery', query: { tab: 'tasks', scope: filters.followingOnly ? 'following' : undefined } }">
        全部 <ArrowUpRight :size="13" aria-hidden="true" />
      </router-link>
    </header>
    <ul>
      <li v-for="task in tasks" :key="task.sourceId">
        <BrowseLink :to="{ name: 'task-detail', params: { taskId: task.sourceId } }">
          <span v-if="urgent" class="suggestions__time tabular">{{ formatDeadlineStatus(task.deadline, now, '招募').text }}</span>
          <span class="suggestions__title">{{ task.title }}</span>
          <span class="suggestions__meta">
            {{ task.campus || '校内' }}
            <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
          </span>
        </BrowseLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.suggestions { padding: 14px 16px 8px; }
header, .suggestions__meta { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
h2 { margin: 0; font-size: var(--font-size-base); }
header a, .suggestions__meta, .suggestions__time { font-size: var(--font-size-xs); color: var(--color-text-muted); }
header a { display: inline-flex; align-items: center; gap: 2px; }
ul { list-style: none; padding: 0; margin: 8px 0 0; }
li + li { border-top: 1px solid var(--color-border-soft); }
li a { display: grid; gap: 5px; padding: 11px 0; }
a:hover { color: var(--color-brand); }
.suggestions__time { color: var(--color-warning-text); }
.suggestions__title {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
  font-weight: 500;
  line-height: 1.6;
}
.suggestions__meta :deep(.reward-text--paid strong) { font-size: 0.9rem; }
</style>
