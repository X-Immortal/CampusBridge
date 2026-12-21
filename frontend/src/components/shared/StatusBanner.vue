<script setup lang="ts">
import { CircleAlert, Info, TriangleAlert } from '@lucide/vue'

const icons = { warning: TriangleAlert, danger: CircleAlert, info: Info }
defineProps<{ tone: keyof typeof icons; text?: string }>()
</script>

<template>
  <div class="status-banner" :class="tone" :role="tone === 'info' ? 'status' : 'alert'">
    <component :is="icons[tone]" :size="17" aria-hidden="true" />
    <div class="content">
      <span v-if="text">{{ text }}</span>
      <slot />
    </div>
  </div>
</template>

<style scoped>
.status-banner {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  width: 100%;
  padding: 12px 16px;
  border-radius: var(--radius-card);
  font-size: var(--font-size-sm);
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.status-banner > svg { flex: none; margin-top: calc(.8em - 8.5px); }
.content {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
}
.content :deep(p) { margin: 0; }
.content :deep(.el-button.is-link) { color: inherit; text-decoration: underline; text-underline-offset: 3px; }
.warning { background: var(--color-warning-bg); color: var(--color-warning-text); }
.danger { background: var(--color-danger-bg); color: var(--color-danger-text); }
.info { background: var(--color-info-bg); color: var(--color-info-text); }
</style>
