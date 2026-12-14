<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import TaskRowHeader, { type TaskRowProps } from './TaskRowHeader.vue'
import FulfillmentPanel from './FulfillmentPanel.vue'

const props = defineProps<TaskRowProps>()
const route = useRoute()
const id = computed(() => {
  const to = props.to
  if (to && typeof to === 'object' && 'name' in to && to.name === 'fulfillment-detail') return Number(to.params?.fulfillmentId)
  return undefined
})
const expanded = computed(() => !!id.value && route.query.collaboration === String(id.value))

const article = ref<HTMLElement>()
watch(expanded, open => {
  if (!open && route.query.collaboration) return
  article.value?.querySelector<HTMLElement>('.card-link')?.focus({ preventScroll: true })
}, { flush: 'post' })
</script>

<template>
  <article ref="article" class="work-row" :class="{ open: expanded }">
    <FulfillmentPanel v-if="expanded && id" :key="id" :id="id" :row="props" />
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
