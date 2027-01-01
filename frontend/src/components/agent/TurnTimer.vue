<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
import type { TurnTimer } from '@/composables/agent/turns'

const props = defineProps<{ timer: TurnTimer; expanded: boolean }>()
defineEmits<{ toggle: [] }>()
const now = ref(Date.now())
watch(() => props.timer.duration, (duration, _, cleanup) => {
  if (duration != null) return
  const interval = window.setInterval(() => { now.value = Date.now() }, 1000)
  cleanup(() => clearInterval(interval))
}, { immediate: true })
const label = computed(() => {
  const ms = props.timer.duration ?? Math.max(0, now.value - Date.parse(props.timer.start))
  if (ms < 1000) return props.timer.duration == null ? '正在处理…' : '用时不到 1 秒'
  return '已工作 ' + Math.floor(ms / 1000) + ' 秒'
})
</script>

<template>
  <button v-if="timer.collapsible" type="button" class="timer muted" :aria-expanded="expanded" @click="$emit('toggle')">
    {{ label }}<ChevronRight :size="15" aria-hidden="true" />
  </button>
  <span v-else class="timer muted">{{ label }}</span>
</template>

<style scoped>
.timer:not(:last-child) { margin-bottom: -10px; }
.timer { align-self: flex-start; display: inline-flex; align-items: center; gap: 4px; font-variant-numeric: tabular-nums; }
button.timer { padding: 0; background: transparent; border: 0; cursor: pointer; }
button.timer:hover { color: var(--color-brand); }
button[aria-expanded="true"] svg { transform: rotate(90deg); }
</style>
