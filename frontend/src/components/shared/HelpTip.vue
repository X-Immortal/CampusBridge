<script setup lang="ts">
import { ref, watch } from 'vue'
import { CircleHelp } from '@lucide/vue'

defineProps<{ label: string; text: string }>()
const trigger = ref<HTMLButtonElement>()
const visible = ref(false)
let hideTimer: ReturnType<typeof setTimeout> | undefined

function show() {
  clearTimeout(hideTimer)
  visible.value = true
}

function close() {
  clearTimeout(hideTimer)
  visible.value = false
}

function activate(event: MouseEvent) {
  if (visible.value && event instanceof PointerEvent && event.pointerType === 'touch') close()
  else show()
}

function leave(event: PointerEvent) {
  if (event.pointerType === 'mouse' && !trigger.value?.matches(':focus-visible')) {
    hideTimer = setTimeout(close, 150)
  }
}

watch(visible, (open, _, cleanup) => {
  if (!open) return
  function outside(event: PointerEvent) {
    if (!trigger.value?.contains(event.target as Node)) close()
  }
  function escape(event: KeyboardEvent) {
    if (event.key !== 'Escape') return
    event.stopPropagation()
    close()
  }
  document.addEventListener('pointerdown', outside, true)
  document.addEventListener('keydown', escape, true)
  cleanup(() => {
    clearTimeout(hideTimer)
    document.removeEventListener('pointerdown', outside, true)
    document.removeEventListener('keydown', escape, true)
  })
})
</script>

<template>
  <el-tooltip :visible="visible" placement="top" effect="light" :popper-style="{ maxWidth: 'min(280px, 85vw)' }">
    <template #content>
      <span @pointerenter="show" @pointerleave="leave">{{ text }}</span>
    </template>
    <button
      ref="trigger"
      type="button"
      class="help-tip"
      :aria-label="label + '说明'"
      @pointerenter="$event.pointerType === 'mouse' && show()"
      @pointerleave="leave"
      @focus="trigger?.matches(':focus-visible') && show()"
      @blur="close"
      @click.stop.prevent="activate"
    >
      <CircleHelp :size="15" aria-hidden="true" />
    </button>
  </el-tooltip>
</template>

<style scoped>
.help-tip {
  display: inline-grid;
  place-items: center;
  vertical-align: middle;
  width: 24px;
  height: 24px;
  margin: -4px -4px -4px 0;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: help;
}
.help-tip:hover, .help-tip:focus-visible { color: var(--color-brand); }
.help-tip:focus-visible { outline: 2px solid currentColor; }
</style>
