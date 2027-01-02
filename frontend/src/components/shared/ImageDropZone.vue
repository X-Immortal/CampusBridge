<script setup lang="ts">
import { ref } from 'vue'
import { Images } from '@lucide/vue'

const props = defineProps<{ disabled?: boolean }>()
const emit = defineEmits<{ files: [files: FileList, event: DragEvent] }>()
const draggingFiles = ref(false)

function dragOver(event: DragEvent) {
  if (!event.dataTransfer?.types.includes('Files')) return
  event.preventDefault()
  draggingFiles.value = !props.disabled
  event.dataTransfer.dropEffect = draggingFiles.value ? 'copy' : 'none'
}

function dragLeave(event: DragEvent) {
  if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) draggingFiles.value = false
}

function drop(event: DragEvent) {
  draggingFiles.value = false
  if (!event.dataTransfer?.files.length) return
  event.preventDefault()
  if (!props.disabled) emit('files', event.dataTransfer.files, event)
}
</script>

<template>
  <div class="image-drop-zone" @dragenter="dragOver" @dragover="dragOver"
    @dragleave="dragLeave" @drop.capture="drop" @dragend="draggingFiles = false">
    <div v-if="draggingFiles" class="image-drop" role="status">
      <Images :size="48" :stroke-width="1.6" aria-hidden="true" />
      <strong>松开添加图片</strong>
      <span>支持 PNG、JPEG 和 WebP，每张不超过 5 MB</span>
    </div>
    <slot />
  </div>
</template>

<style scoped>
.image-drop-zone { position: relative; }
.image-drop {
  position: absolute;
  inset: 0;
  z-index: 1;
  pointer-events: none;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: color-mix(in srgb, var(--color-surface) 85%, transparent);
  backdrop-filter: blur(3px);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
.image-drop svg { color: var(--color-brand); margin-bottom: 6px; }
.image-drop strong { font-size: var(--font-size-xl); color: var(--color-text); }
</style>
