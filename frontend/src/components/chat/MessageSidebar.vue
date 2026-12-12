<script setup lang="ts">
import { computed, reactive } from 'vue'

const sizes = {
  messages: { min: 244, initial: 300, max: 380 },
  notifications: { min: 168, initial: 186, max: 344 }
}
type Channel = keyof typeof sizes
const props = defineProps<{ channel: Channel }>()
const storageKey = (channel: Channel) => 'campusbridge.sidebar.' + channel

function savedWidth(channel: Channel) {
  const { min, initial, max } = sizes[channel]
  try {
    const saved = Number(localStorage.getItem(storageKey(channel)))
    if (saved >= min && saved <= max) return saved
  } catch { /* 浏览器可能禁用本地存储。 */ }
  return initial
}

const widths = reactive({ messages: savedWidth('messages'), notifications: savedWidth('notifications') })
const limits = computed(() => sizes[props.channel])
const width = computed(() => widths[props.channel])
let startX = 0
let startWidth = 0

function resize(value: number) {
  widths[props.channel] = Math.max(limits.value.min, Math.min(limits.value.max, Math.round(value)))
}

function saveWidth() {
  try { localStorage.setItem(storageKey(props.channel), String(width.value)) } catch { /* 本次仍可调宽。 */ }
}

function startDrag(event: PointerEvent) {
  if (!event.isPrimary || event.button !== 0) return
  const handle = event.currentTarget as HTMLElement
  handle.setPointerCapture(event.pointerId)
  startX = event.clientX
  startWidth = width.value
}

function drag(event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  if (handle.hasPointerCapture(event.pointerId)) resize(startWidth + event.clientX - startX)
}

function setWidth(value: number) {
  resize(value)
  saveWidth()
}
</script>

<template>
  <aside class="thread-sidebar" :style="{ '--sidebar-width': width + 'px' }">
    <slot name="channels" />
    <div class="sidebar-content">
      <slot />
    </div>
    <div
      role="separator" class="sidebar-divider" tabindex="0" aria-orientation="vertical"
      :aria-label="channel === 'messages' ? '调整会话列表宽度' : '调整通知分类宽度'"
      :aria-valuemin="limits.min" :aria-valuemax="limits.max" :aria-valuenow="width"
      title="拖动调整宽度，双击恢复默认"
      @pointerdown.prevent="startDrag" @pointermove="drag" @lostpointercapture="saveWidth"
      @keydown.left.prevent="setWidth(width - 10)" @keydown.right.prevent="setWidth(width + 10)"
      @keydown.home.prevent="setWidth(limits.min)" @keydown.end.prevent="setWidth(limits.max)"
      @dblclick="setWidth(limits.initial)"
    ></div>
  </aside>
</template>

<style scoped>
.thread-sidebar {
  position: relative;
  display: flex;
  min-height: 0;
  background: #fdfdff;
}
.sidebar-content {
  display: flex;
  flex-direction: column;
  min-height: 0;
  width: var(--sidebar-width);
}
.sidebar-divider {
  position: absolute;
  z-index: 2;
  inset: 0 -10px 0 auto;
  width: 12px;
  cursor: col-resize;
  touch-action: none;
  user-select: none;
}
.sidebar-divider::before {
  content: '';
  position: absolute;
  inset: 0 auto 0 1px;
  width: 1px;
  background: var(--color-divider);
}
.sidebar-divider:is(:hover, :active, :focus-visible)::before { width: 2px; background: var(--color-brand-light-5); }
@media (max-width: 1023px) {
  .thread-sidebar { flex-direction: column; }
  .sidebar-content { flex: 1; }
}
@media (max-width: 780px) {
  .sidebar-content { width: auto; flex: auto; }
  .sidebar-divider { display: none; }
}
</style>
