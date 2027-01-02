<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { Check, Copy } from '@lucide/vue'
import { notify } from '@/composables/notify'

const props = defineProps<{ text: string }>()

const copied = ref(false)
let timer: ReturnType<typeof setTimeout>
onBeforeUnmount(() => clearTimeout(timer))

async function copy() {
  try {
    await navigator.clipboard.writeText(props.text)
    copied.value = true
    clearTimeout(timer)
    timer = setTimeout(() => { copied.value = false }, 1500)
  } catch {
    notify('error', '复制失败，请选中文字后复制')
  }
}
</script>

<template>
  <button type="button" :aria-label="copied ? '已复制' : '复制文字'" :data-tip="copied ? undefined : '复制文字'" @click="copy">
    <Check v-if="copied" :size="16" />
    <Copy v-else :size="16" />
  </button>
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
