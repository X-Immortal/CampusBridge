<script setup lang="ts">
import { NodeViewWrapper, type NodeViewProps } from '@tiptap/vue-3'
import { X } from '@lucide/vue'
import { useFilePreviews } from '@/composables/useFilePreviews'

const props = defineProps<NodeViewProps>()
const previews = useFilePreviews(() => [props.node.attrs.item])
</script>

<template>
  <NodeViewWrapper as="span" contenteditable="false" data-drag-handle class="draft-image">
    <img :src="previews[0]" alt="待发送图片" draggable="false" />
    <button type="button" aria-label="移除图片" @mousedown.prevent @click="deleteNode(); editor.view.focus()">
      <X :size="13" />
    </button>
  </NodeViewWrapper>
</template>

<style scoped>
.draft-image {
  display: inline-flex;
  position: relative;
  vertical-align: middle;
  margin: 3px;
  cursor: grab;
  border-radius: 7px;
}
.draft-image:active { cursor: grabbing; }
.draft-image.ProseMirror-selectednode { outline: 2px solid var(--color-brand); outline-offset: 1px; }
img { height: 56px; min-width: 36px; max-width: 100px; object-fit: cover; border-radius: inherit; }
button {
  position: absolute;
  top: 3px;
  right: 3px;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  color: white;
  background: rgb(0 0 0 / 55%);
}
@media (hover: hover) {
  .draft-image:not(:hover, :focus-within) button { opacity: 0; }
}
</style>
