<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'
import { ChevronRight } from '@lucide/vue'
import BackLink from '@/components/shared/BackLink.vue'

defineProps<{ title: string; fallback: RouteLocationRaw; backLabel: string }>()
</script>

<template>
  <section class="task-page">
    <nav class="page-bar" :aria-label="title + '导航'">
      <BackLink :fallback="fallback" :label="backLabel" />
      <ChevronRight class="separator" :size="14" aria-hidden="true" />
      <strong aria-current="page">{{ title }}</strong>
      <div v-if="$slots.tools" class="tools"><slot name="tools" /></div>
    </nav>
    <slot />
  </section>
</template>

<style scoped>
.task-page { overflow-wrap: anywhere; }
.page-bar, .tools { display: flex; align-items: center; gap: 10px; }
.page-bar {
  padding: 14px var(--task-gutter) 6px;
  min-height: 58px;
  font-size: var(--font-size-sm);
}
.page-bar :deep(.crumb-back) { margin-left: -8px; padding-right: 6px; font-weight: 500; }
.page-bar :deep(.crumb-back:hover) { background: var(--color-surface-hover); }
.separator { color: var(--color-text-placeholder); }
.tools { margin-left: auto; }
.tools :deep(.el-dropdown) { margin-right: -6px; }
.tools :deep(.el-button.is-link) { color: var(--color-text-secondary); font-size: inherit; }
.tools :deep(.el-button.is-link:hover) { color: var(--color-brand); }
.task-page :deep(.task-article) {
  width: 100%;
  margin-inline: auto;
  padding: 14px var(--task-gutter) 32px;
  min-width: 0;
}
.task-page :deep(.task-article > h1), .task-page :deep(.task-heading h1) { margin: 0; font-size: var(--font-size-xl); line-height: 1.4; letter-spacing: -.015em; }
.task-page :deep(.task-heading) { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
.task-page :deep(.task-heading > :last-child) { flex: none; }
.task-page :deep(.load-error) { width: auto; margin: var(--task-gutter); }
.task-page :deep(summary) {
  display: flex;
  align-items: center;
  gap: 6px;
  list-style: none;
  width: fit-content;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: var(--font-size-sm);
  line-height: 1.6;
}
.task-page :deep(summary::-webkit-details-marker) { display: none; }
.task-page :deep(summary::before) {
  content: ''; flex: none; width: 6px; height: 6px; margin: 0 4px 0 2px;
  border-right: 1.5px solid; border-bottom: 1.5px solid; transform: rotate(-45deg);
}
.task-page :deep(details[open] > summary::before) { transform: translateY(-1px) rotate(45deg); }
.task-page :deep(summary:hover) { color: var(--color-brand); }
@media (min-width: 881px) {
  .task-page { --task-gutter: 40px; }
}
@media (max-width: 740px) {
  .page-bar { min-height: 50px; padding-block: 8px; gap: 4px; }
  .tools { gap: 6px; }
  .task-page :deep(.task-article) { padding-block: 20px 24px; }
  .task-page :deep(.task-article > h1), .task-page :deep(.task-heading h1) { font-size: 1.15rem; }
}
@media (max-width: 400px) {
  .page-bar { font-size: var(--font-size-xs); }
  .page-bar :deep(.crumb-back) { gap: 4px; padding-right: 0; }
  .page-bar strong, .tools { white-space: nowrap; }
  .tools :deep(.el-button .el-icon + span) { margin-left: 4px; }
}
</style>
