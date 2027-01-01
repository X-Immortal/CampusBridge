<script setup lang="ts">
import { Copy } from '@lucide/vue'
import { notify } from '@/composables/notify'

const props = defineProps<{ text: string }>()

async function copy() {
  try {
    await navigator.clipboard.writeText(props.text)
    notify('success', '已复制')
  } catch {
    notify('error', '复制失败，请选中文字后复制')
  }
}
</script>

<template>
  <button type="button" aria-label="复制文字" title="复制文字" @click="copy"><Copy :size="16" /></button>
</template>

<style scoped>
button {
  display: grid;
  place-items: center;
  margin-top: 4px;
  padding: 7px;
  background: none;
  color: var(--color-text-muted);
  border: 0;
  border-radius: var(--radius-control);
  transition: opacity var(--transition-fast);
}
button:hover, button:focus-visible { background: var(--color-surface-hover); color: var(--color-text); }
@media (hover: none) { button { padding: 9px; } }
</style>
