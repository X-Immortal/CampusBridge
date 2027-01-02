<script setup lang="ts">
import { computed, ref } from 'vue'
import { X, ZoomIn } from '@lucide/vue'
import type { Picture } from '@/composables/agent/input'

const pictures = defineModel<Picture[]>({ required: true })
const emit = defineEmits<{ copy: [event: ClipboardEvent, index: number]; focusEditor: [] }>()
const sources = computed(() => pictures.value.map(({ source }) => 'data:' + source.mimeType + ';base64,' + source.value))
const preview = ref<number>()
const dragging = ref(-1)
const target = ref(-1)

function remove(index: number) {
  pictures.value = pictures.value.filter((_, i) => i !== index)
  emit('focusEditor')
}

function start(event: DragEvent, index: number) {
  if (!event.dataTransfer) return
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('application/x-campusbridge-picture', String(index))
  dragging.value = index
}

function move(index: number) {
  const from = dragging.value
  if (from < 0 || from === index) return
  const next = pictures.value.slice()
  const [picture] = next.splice(from, 1)
  next.splice(index, 0, picture)
  pictures.value = next
  emit('focusEditor')
}
</script>

<template>
  <div class="pictures" @click.self="emit('focusEditor')" @dragend="dragging = target = -1">
    <div v-for="(src, index) of sources" :key="index" class="picture"
      :class="{ moving: dragging === index, before: target === index && index < dragging, after: target === index && index > dragging }"
      @dragover.prevent="dragging >= 0 && (target = index)" @dragleave="target = -1" @drop.prevent="move(index)">
      <button type="button" class="thumb" draggable="true" :aria-label="'图片 ' + (index + 1)"
        @dragstart="start($event, index)" @dblclick="preview = index" @keydown.enter.prevent="preview = index"
        @keydown.delete.prevent="remove(index)" @copy="emit('copy', $event, index)" @cut="emit('copy', $event, index)">
        <img :src="src" alt="待发送图片" draggable="false" />
      </button>
      <button type="button" class="zoom" :aria-label="'预览图片 ' + (index + 1)" @click="preview = index"><ZoomIn :size="14" /></button>
      <button type="button" class="remove" :aria-label="'移除图片 ' + (index + 1)" @click="remove(index)"><X :size="14" /></button>
    </div>
    <el-image-viewer v-if="preview !== undefined" :url-list="sources" :initial-index="preview" teleported @close="preview = undefined" />
  </div>
</template>

<style scoped>
.pictures { display: flex; gap: 10px; padding: 4px 4px 14px; overflow-x: auto; }
.picture { flex: none; position: relative; }
button { display: grid; place-items: center; border: none; padding: 0; color: inherit; }
.thumb {
  display: block;
  width: min(122px, 16.5dvh, 26vw);
  aspect-ratio: 1;
  overflow: hidden;
  border-radius: 14px;
  background: var(--color-surface-subtle);
  border: var(--card-border);
  cursor: grab;
}
.thumb:focus { outline: 2px solid var(--color-brand); outline-offset: 1px; }
.thumb img { display: block; width: 100%; height: 100%; object-fit: cover; pointer-events: none; }
.moving { opacity: .5; }
.before::before, .after::after { content: ''; position: absolute; inset-block: 6px; width: 2px; background: var(--color-brand); }
.before::before { left: -4px; }
.after::after { right: -4px; }
.zoom, .remove { position: absolute; right: 5px; background: var(--color-surface); border-radius: var(--radius-pill); padding: 4px; box-shadow: var(--shadow-sm); }
.zoom { bottom: 5px; }
.remove { top: 5px; }
@media (hover: hover) {
  .picture:not(:hover, :focus-within) :is(.zoom, .remove) { opacity: 0; }
}
@media (max-height: 630px), (max-width: 780px) {
  .pictures { padding-bottom: 6px; }
}
</style>
