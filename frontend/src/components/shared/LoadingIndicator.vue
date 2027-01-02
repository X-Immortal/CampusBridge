<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'

defineProps<{ layout?: 'messages' | 'titles' | 'preferences' | 'document' }>()
</script>

<template>
  <el-skeleton v-if="layout" :class="layout" animated :throttle="200" role="status" aria-label="正在加载">
    <template #template>
      <el-skeleton-item v-for="i in layout === 'titles' ? 6 : 4" :key="i" variant="text" />
    </template>
  </el-skeleton>
  <span v-else class="spinner" role="status" aria-label="正在加载">
    <LoaderCircle :size="17" aria-hidden="true" />
  </span>
</template>

<style scoped>
.el-skeleton {
  --el-skeleton-color: var(--color-surface-active);
  --el-skeleton-to-color: var(--color-surface-hover);
  display: grid;
  gap: 14px;
}
.el-skeleton__item { height: 12px; border-radius: var(--radius-pill); }
.el-skeleton__item:last-child { width: 60%; }
.messages .el-skeleton__item:first-child { justify-self: end; width: 36%; height: 42px; margin-bottom: 28px; }
.messages .el-skeleton__item:nth-child(2) { width: 88%; }
.titles { gap: 28px; padding: 14px 10px; }
.titles .el-skeleton__item:nth-child(odd) { width: 75%; }
.titles .el-skeleton__item:nth-child(3n) { width: 50%; }
.preferences { padding: 8px 0; }
.preferences .el-skeleton__item:nth-child(odd) { width: 6em; height: 15px; }
.preferences .el-skeleton__item:nth-child(3) { margin-top: 28px; }
.preferences .el-skeleton__item:nth-child(even) { width: 74%; }
.document .el-skeleton__item:first-child { width: 42%; height: 18px; margin-bottom: 10px; }
.spinner { display: grid; place-items: center; color: var(--color-text-muted); animation: reveal 100ms 200ms backwards; }
@keyframes reveal { from { opacity: 0; } }
@media (prefers-reduced-motion: no-preference) {
  .spinner svg { animation: spin 1s linear infinite; }
  @keyframes spin { to { transform: rotate(1turn); } }
}
@media (prefers-reduced-motion: reduce) {
  .el-skeleton.is-animated .el-skeleton__item { animation: none; }
}
</style>
