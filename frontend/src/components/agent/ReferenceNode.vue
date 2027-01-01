<script setup lang="ts">
import { NodeViewWrapper, type NodeViewProps } from '@tiptap/vue-3'
import AgentReference from './AgentReference.vue'

defineProps<NodeViewProps>()
</script>

<template>
  <NodeViewWrapper as="span" contenteditable="false">
    <AgentReference :item="node.attrs.item" removable @remove="deleteNode(); editor.view.focus()" />
  </NodeViewWrapper>
</template>
