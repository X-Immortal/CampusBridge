<script setup lang="ts">
import { TriangleAlert } from '@lucide/vue'
</script>

<template>
  <span class="action-warning">
    <TriangleAlert :size="16" aria-hidden="true" />
    <span><slot /></span>
  </span>
</template>

<style scoped>
.action-warning {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  min-width: 0;
  color: var(--color-warning-text);
  font-size: var(--font-size-sm);
  line-height: 1.5;
  text-align: left;
  overflow-wrap: anywhere;
}
.action-warning svg { flex: none; margin-top: calc(.75em - 8px); }
.actions > .action-warning { margin-right: auto; }
</style>
