<script setup lang="ts">
defineProps<{ text?: string }>()
</script>

<template>
  <div class="empty-state">
    <p class="empty-state__text"><slot>{{ text ?? '暂无内容' }}</slot></p>
    <slot name="action" />
  </div>
</template>

<style scoped>
.empty-state {
  display: grid;
  justify-items: center;
  gap: 10px;
  padding: 34px 16px;
  text-align: center;
}

.empty-state__text {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}
</style>
