<script setup lang="ts">
import { CircleAlert, Info, X } from '@lucide/vue'

withDefaults(defineProps<{ text: string; tone?: 'error' | 'warning' | 'info'; dismissible?: boolean }>(), { tone: 'error' })
defineEmits<{ dismiss: [] }>()
</script>

<template>
  <div class="notice" :class="tone" :role="tone === 'info' ? 'status' : 'alert'">
    <Info v-if="tone === 'info'" :size="15" aria-hidden="true" />
    <CircleAlert v-else :size="16" aria-hidden="true" />
    <span>{{ text }}</span>
    <slot />
    <button v-if="dismissible" type="button" aria-label="关闭提示" @click="$emit('dismiss')"><X :size="15" /></button>
  </div>
</template>

<style scoped>
.notice {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
  overflow-wrap: anywhere;
}
svg, button, :slotted(button) { flex: none; }
.error > svg { color: var(--color-danger); }
.warning > svg { color: var(--color-warning); }
button, :slotted(button) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 30px;
  padding: 4px 9px;
  border: 0;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-brand);
  font-size: inherit;
}
button { margin-left: auto; padding: 7px; color: var(--color-text-muted); }
button:hover, :slotted(button:hover:not(:disabled)) { background: var(--color-surface-hover); }
</style>
