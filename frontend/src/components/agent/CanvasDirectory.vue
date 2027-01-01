<script setup lang="ts">
import { computed } from 'vue'
import { FileText } from '@lucide/vue'
import type { Canvases } from '@/composables/agent/canvases'

const props = defineProps<{ canvases: Canvases }>()
const emit = defineEmits<{ select: [] }>()
const groups = computed(() => {
  const items = [...props.canvases.editors.values()]
  return [
    { label: '已打开', items: items.filter(item => item.open) },
    { label: '已关闭', items: items.filter(item => !item.open) }
  ].filter(group => group.items.length)
})

function select(id: string) {
  props.canvases.select(id)
  emit('select')
}
</script>

<template>
  <nav aria-label="会话画布">
    <section v-for="group in groups" :key="group.label">
      <h3>{{ group.label }}</h3>
      <button v-for="item in group.items" :key="item.id" type="button"
        :aria-current="item.id === canvases.panel.selected" @click="select(item.id)">
        <FileText :size="16" />
        <span>{{ item.title }}</span>
        <small>{{ item.summary }}</small>
      </button>
    </section>
  </nav>
</template>

<style scoped>
nav { overflow: auto; overscroll-behavior: contain; padding: 4px 6px 10px; }
section + section { border-top: 1px solid var(--color-divider); margin-top: 10px; }
h3 { padding: 10px 10px 5px; margin: 0; color: var(--color-text-muted); font-size: var(--font-size-sm); font-weight: 500; }
button {
  display: grid;
  grid-template-columns: 16px 1fr;
  gap: 3px 10px;
  width: 100%;
  padding: 9px 10px;
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: var(--radius-control);
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 1.5;
  overflow-wrap: anywhere;
}
button:hover { background: var(--color-surface-hover); }
button[aria-current="true"] { background: var(--color-brand-soft); color: var(--color-brand); }
svg { margin-top: 3px; }
small { grid-column: 2; font-size: var(--font-size-sm); color: var(--color-text-muted); }
</style>
