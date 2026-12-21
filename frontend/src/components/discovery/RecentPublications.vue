<script setup lang="ts">
import { refreshOnChange } from '@/composables/tabChanges'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
import { listUserPosts, publicTasks } from '@/api/account'
import { formatRelativeTime } from '@/composables/presentation'
import { useRequest } from '@/composables/useRequest'

const props = defineProps<{ userId: number }>()

async function recent(id: number) {
  const query = { page: 1, size: 2 }
  const [posts, tasks] = await Promise.all([listUserPosts(id, query), publicTasks(id, query)])
  return [
    ...(posts.items ?? []).map(post => ({
      key: 'post-' + post.id, type: '帖子', title: post.title, date: post.createdAt,
      to: { name: 'post-detail', params: { postId: post.id } }
    })),
    ...(tasks.items ?? []).map(task => ({
      key: 'task-' + task.id, type: '任务', title: task.title, date: task.createdAt,
      to: { name: 'task-detail', params: { taskId: task.id } }
    }))
  ].sort((a, b) => Date.parse(b.date ?? '') - Date.parse(a.date ?? '')).slice(0, 2)
}

const { data: entries, load } = useRequest<Awaited<ReturnType<typeof recent>>>()
const reload = () => load(() => recent(props.userId))
watch(() => props.userId, reload, { immediate: true })
refreshOnChange(change => {
  if (change.kind === 'post') return !!entries.value?.some(row => row.key === 'post-' + change.postId)
  if (change.kind === 'task') return !!entries.value?.some(row => row.key === 'task-' + change.taskId)
  return false
}, reload)
</script>

<template>
  <section v-if="entries?.length" class="publications">
    <header>
      <h2>最近发布</h2>
      <BrowseLink :to="{ name: 'user-profile', params: { userId } }">查看主页 <ChevronRight :size="14" /></BrowseLink>
    </header>
    <BrowseLink v-for="entry in entries" :key="entry.key" class="entry" :to="entry.to">
      <span class="muted">{{ entry.type }}</span>
      <span class="title">{{ entry.title }}</span>
      <time v-if="entry.date" :datetime="entry.date" class="muted">{{ formatRelativeTime(entry.date) }}</time>
    </BrowseLink>
  </section>
</template>

<style scoped>
header, a { display: flex; align-items: center; gap: 6px; }
header { justify-content: space-between; padding: 18px 0 8px; }
h2 { margin: 0; font-size: var(--font-size-base); }
header a { color: var(--color-text-secondary); }
a { font-size: var(--font-size-sm); }
a:hover { color: var(--color-brand); }
.entry { padding: 14px 0; gap: 12px; white-space: nowrap; }
.entry + .entry { border-top: 1px solid var(--color-border-soft); }
.title { flex: 1; text-overflow: ellipsis; overflow: hidden; }
</style>
