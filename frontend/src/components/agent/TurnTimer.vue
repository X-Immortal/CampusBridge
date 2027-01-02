<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
import type { TurnTimer } from '@/composables/agent/turns'
import RunActivity from './RunActivity.vue'

const props = defineProps<{ timer: TurnTimer; expanded: boolean; running: boolean }>()
defineEmits<{ toggle: [] }>()
const now = ref(Date.now())
const ticking = computed(() => props.timer.duration == null && !props.timer.collapsible)
watch(ticking, (active, _, cleanup) => {
  if (!active) return
  const interval = window.setInterval(() => { now.value = Date.now() }, 1000)
  cleanup(() => clearInterval(interval))
}, { immediate: true })
const elapsed = computed(() => {
  const seconds = Math.floor((props.timer.duration ?? now.value - Date.parse(props.timer.start)) / 1000)
  if (seconds < 1) return ''
  const parts = []
  if (seconds >= 3600) parts.push(Math.floor(seconds / 3600) + ' 小时')
  if (seconds >= 60) parts.push(Math.floor(seconds / 60) % 60 + ' 分')
  parts.push(seconds % 60 + ' 秒')
  return parts.join(' ')
})
const label = computed(() => {
  if (props.timer.collapsible && props.timer.duration == null) return '工作过程'
  return elapsed.value ? '已工作 ' + elapsed.value : '用时不到 1 秒'
})
</script>

<template>
  <button v-if="timer.collapsible" type="button" class="timer muted" :aria-expanded="expanded" @click="$emit('toggle')">
    {{ label }}<ChevronRight :size="15" aria-hidden="true" />
  </button>
  <span v-else-if="running" class="timer muted">
    <RunActivity />
    <span v-if="elapsed">{{ elapsed }}</span>
  </span>
  <span v-else class="timer muted">{{ label }}</span>
</template>

<style scoped>
.timer:not(:last-child) { margin-bottom: -10px; }
.timer { align-self: flex-start; display: inline-flex; align-items: center; gap: 8px; font-variant-numeric: tabular-nums; }
button.timer { padding: 0; background: transparent; border: 0; cursor: pointer; }
button.timer:hover { color: var(--color-brand); }
button[aria-expanded="true"] svg { transform: rotate(90deg); }
@media (prefers-reduced-motion: no-preference) {
  button.timer svg { transition: transform 180ms ease-out; }
}
</style>
