<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useRequest } from '@/composables/useRequest'
import { getTaskDetail } from '@/api/task'
import type { Schema } from '@/api/types'
import { useTaskOverviewStore } from '@/stores/task-overview'
import LoadState from '@/components/shared/LoadState.vue'
import TaskRowHeader, { type TaskRowProps } from './TaskRowHeader.vue'
import FulfillmentPanel from './FulfillmentPanel.vue'

const props = defineProps<TaskRowProps>()
const route = useRoute()
const id = computed(() => {
  const to = props.to
  if (props.expandable && to && typeof to === 'object' && 'name' in to && to.name === 'task-detail') return Number(to.params?.taskId)
  return undefined
})
const expanded = computed(() => !!id.value && route.query.expandedTask === String(id.value))

const overview = useTaskOverviewStore()
const { data, loading, error, load } = useRequest<Schema<'TaskDetailView'>>()
function reload() {
  const taskId = id.value
  if (expanded.value && taskId) void load(() => getTaskDetail(taskId))
}
watch([expanded, id], () => {
  data.value = undefined
  reload()
}, { immediate: true })
watch(() => overview.revision, reload)

const article = ref<HTMLElement>()
watch(expanded, open => {
  if (!open && route.query.expandedTask) return
  article.value?.querySelector<HTMLElement>('.card-link')?.focus({ preventScroll: true })
}, { flush: 'post' })
</script>

<template>
  <article ref="article" class="work-row" :class="{ open: expanded }">
    <template v-if="expanded && id">
      <TaskRowHeader v-if="!data || error" v-bind="props" :toggle-id="id" expanded />
      <LoadState :loading="loading && !data" :error="error" @retry="reload">
        <FulfillmentPanel v-if="data?.myRole && data.providerId" :key="id" :task="data" :row="props" @updated="overview.refresh" />
        <router-link v-else :to="{ name: 'task-detail', params: { taskId: id } }">查看最新任务</router-link>
      </LoadState>
    </template>
    <TaskRowHeader v-else v-bind="props" :toggle-id="id">
      <template #icon><slot name="icon" /></template>
      <slot />
    </TaskRowHeader>
  </article>
</template>

<style scoped>
.work-row + .work-row { border-top: 1px solid var(--color-border-soft); }
.work-row.open {
  margin: 10px -14px 4px;
  padding: 0 14px 16px;
  border: 0;
  border-radius: var(--radius-card);
  background: var(--color-surface-subtle);
}
.open + .work-row { border-color: transparent; }
@media (max-width: 880px) {
  .work-row.open { margin-inline: -8px; padding-inline: 8px; }
}
</style>
