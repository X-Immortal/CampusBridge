<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'

const props = defineProps<{
  as?: 'div' | 'aside'
  name: string
  label: string
  min: number
  initial: number
  max: number
  reserve?: number
  right?: boolean
  disabled?: boolean
}>()

const container = ref<HTMLElement>()
const available = ref(Infinity)
const maximum = computed(() => Math.min(props.max, available.value - (props.reserve ?? 0)))
const split = computed(() => !props.disabled && maximum.value > props.min)
const preferred = ref(props.initial)
const width = computed(() => Math.min(preferred.value, maximum.value))
const storageKey = computed(() => 'campusbridge.sidebar.' + props.name)
const direction = computed(() => props.right ? -1 : 1)

watch(storageKey, key => {
  preferred.value = props.initial
  try {
    const saved = Number(localStorage.getItem(key))
    if (saved >= props.min && saved <= props.max) preferred.value = saved
  } catch { /* 浏览器可能禁用本地存储。 */ }
}, { immediate: true })

let observer: ResizeObserver | undefined
onMounted(() => {
  if (!props.reserve || !container.value) return
  observer = new ResizeObserver(([entry]) => {
    available.value = Math.floor(entry.contentRect.width)
  })
  observer.observe(container.value)
})
onUnmounted(() => observer?.disconnect())

function saveWidth() {
  try { localStorage.setItem(storageKey.value, String(preferred.value)) } catch { /* 本次仍可调宽。 */ }
}

function resize(value: number) {
  preferred.value = Math.max(props.min, Math.min(maximum.value, Math.round(value)))
}

function setWidth(value: number) {
  resize(value)
  saveWidth()
}

function reset() {
  preferred.value = props.initial
  saveWidth()
}

let startX = 0
let startWidth = 0

function startDrag(event: PointerEvent) {
  if (!event.isPrimary || event.button !== 0) return
  const handle = event.currentTarget as HTMLElement
  handle.setPointerCapture(event.pointerId)
  startX = event.clientX
  startWidth = width.value
}

function drag(event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  if (handle.hasPointerCapture(event.pointerId)) resize(startWidth + direction.value * (event.clientX - startX))
}
</script>

<template>
  <component :is="as ?? 'div'" ref="container" class="columns" :class="{ 'is-split': split }"
    :style="split ? { '--pane-width': width + 'px' } : undefined">
    <slot />
    <div
      v-if="split" :key="name" role="separator" class="pane-divider" tabindex="0" aria-orientation="vertical"
      :aria-label="label" :aria-valuemin="min" :aria-valuemax="maximum" :aria-valuenow="width"
      data-tip="拖动调整宽度，双击恢复默认"
      @pointerdown.prevent="startDrag" @pointermove="drag" @lostpointercapture="saveWidth"
      @keydown.left.prevent="setWidth(width - direction * 10)" @keydown.right.prevent="setWidth(width + direction * 10)"
      @keydown.home.prevent="setWidth(min)" @keydown.end.prevent="setWidth(maximum)"
      @dblclick="reset"
    ></div>
  </component>
</template>

<style scoped>
.columns { position: relative; }
.pane-divider {
  position: absolute;
  grid-column: 1 / 2;
  z-index: 2;
  inset: 0 -10px 0 auto;
  width: 12px;
  cursor: col-resize;
  touch-action: none;
  user-select: none;
}
.pane-divider::before {
  content: '';
  position: absolute;
  inset: 0 auto 0 1px;
  width: 1px;
  background: var(--color-divider);
}
.pane-divider:is(:hover, :active, :focus-visible)::before { width: 2px; background: var(--color-brand-light-5); }
</style>
