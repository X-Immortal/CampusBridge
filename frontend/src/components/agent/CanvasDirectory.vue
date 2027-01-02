<script setup lang="ts">
import { FileText } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'

const props = defineProps<{ thread: Conversation }>()
const emit = defineEmits<{ select: [] }>()
const { directory, panel, switchCanvas } = props.thread.canvases

function select(id: string) {
  emit('select')
  void switchCanvas(id)
}
</script>

<template>
  <nav aria-label="会话画布">
    <button v-for="item in directory.values()" :key="item.surfaceId" type="button"
      :aria-current="item.surfaceId === panel.editor?.id" :disabled="item.surfaceId !== panel.editor?.id && !thread.controls.canEdit"
      @click="select(item.surfaceId)">
      <FileText :size="16" />
      <span>{{ item.title }}</span>
      <small v-if="item.surfaceId === panel.editor?.id">当前</small>
      <small class="summary">{{ item.summary }}</small>
    </button>
  </nav>
</template>

<style scoped>
nav { overflow: auto; overscroll-behavior: contain; padding: 6px; }
button {
  display: grid;
  grid-template-columns: 16px 1fr auto;
  gap: 3px 10px;
  align-items: baseline;
  width: 100%;
  padding: 10px;
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: var(--radius-control);
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 1.5;
  overflow-wrap: anywhere;
}
button:hover:not(:disabled) { background: var(--color-surface-hover); }
button[aria-current="true"] { background: var(--color-brand-soft); color: var(--color-brand); }
button:disabled { opacity: .65; }
svg { align-self: start; margin-top: 3px; }
small { font-size: var(--font-size-xs); }
.summary { grid-column: 2 / -1; font-size: var(--font-size-sm); color: var(--color-text-muted); }
</style>
