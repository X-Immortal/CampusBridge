<script setup lang="ts">
import { onScopeDispose, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

// 列表里所有的简短提示共用一个浮层，不给每行的时间和操作各挂一个组件。
let anchor: Element | undefined
// 只把定位信息交给浮层，避免覆盖菜单按钮自身的 aria-expanded 和 aria-controls。
const reference = shallowRef<{ getBoundingClientRect: () => DOMRect }>()
const content = ref('')
let timer: ReturnType<typeof setTimeout> | undefined

function hide() {
  clearTimeout(timer)
  content.value = ''
  anchor = undefined
  reference.value = undefined
}

function enter(event: PointerEvent | FocusEvent) {
  if (event instanceof PointerEvent && event.pointerType !== 'mouse') return
  if (!(event.target instanceof Element)) return
  if (event.type === 'focusin' && !event.target.matches(':focus-visible')) return
  const el = event.target.closest('[data-tip]')
  if (!el || el === anchor || el.matches(':disabled, [aria-expanded="true"]')) return
  hide()
  anchor = el
  reference.value = { getBoundingClientRect: () => el.getBoundingClientRect() }
  timer = setTimeout(() => {
    const text = el.getAttribute('data-tip')?.trim() || el.textContent?.trim()
    if (!el.isConnected || !text || el.matches('[aria-expanded="true"]')) return
    if (text === el.textContent?.trim() && el.scrollWidth <= el.clientWidth && el.scrollHeight <= el.clientHeight) return
    content.value = text
  }, 350)
}

function leave({ relatedTarget }: PointerEvent | FocusEvent) {
  if (relatedTarget instanceof Node && anchor?.contains(relatedTarget)) return
  hide()
}

const controller = new AbortController()
const options = { signal: controller.signal, capture: true }
document.addEventListener('pointerover', enter, options)
document.addEventListener('pointerout', leave, options)
document.addEventListener('focusin', enter, options)
document.addEventListener('focusout', leave, options)
document.addEventListener('pointerdown', hide, options)
document.addEventListener('scroll', hide, options)
document.addEventListener('keydown', event => { if (event.key === 'Escape') hide() }, options)
const route = useRoute()
watch(() => route.fullPath, hide)
onScopeDispose(() => {
  controller.abort()
  hide()
})
</script>

<template>
  <el-tooltip
    v-if="reference" virtual-triggering :virtual-ref="reference" :visible="!!content"
    :content="content" effect="light" placement="top" :enterable="false"
    :popper-class="anchor?.getAttribute('data-tip-class') ?? ''"
    :popper-style="{ maxWidth: 'min(320px, 85vw)', overflowWrap: 'anywhere' }"
  />
</template>
