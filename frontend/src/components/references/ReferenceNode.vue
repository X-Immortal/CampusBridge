<script setup lang="ts">
import { NodeViewWrapper, type NodeViewProps } from '@tiptap/vue-3'
import BusinessReference from '@/components/references/BusinessReference.vue'

defineProps<NodeViewProps>()
</script>

<template>
  <NodeViewWrapper as="span" contenteditable="false">
    <BusinessReference :item="node.attrs.item" removable @remove="deleteNode(); editor.view.focus()" />
  </NodeViewWrapper>
</template>
