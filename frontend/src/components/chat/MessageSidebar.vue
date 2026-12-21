<script setup lang="ts">
import ResizableColumns from '@/components/shared/ResizableColumns.vue'

const sizes = {
  messages: { label: '调整会话列表宽度', min: 244, initial: 300, max: 380 },
  notifications: { label: '调整通知分类宽度', min: 168, initial: 186, max: 344 }
}
defineProps<{ channel: keyof typeof sizes }>()
</script>

<template>
  <ResizableColumns as="aside" class="thread-sidebar" :name="channel" v-bind="sizes[channel]">
    <slot name="channels" />
    <div class="sidebar-content">
      <slot />
    </div>
  </ResizableColumns>
</template>

<style scoped>
.thread-sidebar {
  display: flex;
  min-height: 0;
  background: #fdfdff;
}
.sidebar-content {
  display: flex;
  flex-direction: column;
  min-height: 0;
  width: var(--pane-width);
}
@media (max-width: 1023px) {
  .thread-sidebar { flex-direction: column; }
  .sidebar-content { flex: 1; }
}
@media (max-width: 780px) {
  .sidebar-content { width: auto; flex: auto; }
  .thread-sidebar :deep(.pane-divider) { display: none; }
}
</style>
