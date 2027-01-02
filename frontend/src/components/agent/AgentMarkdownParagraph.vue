<script setup lang="ts">
import { computed, inject } from 'vue'
import { ParagraphNode } from 'markstream-vue'
import { conversationSurfaces, surfaceLinkId } from '@/composables/agent/surface'
import InlineSurface from './InlineSurface.vue'

defineOptions({ inheritAttrs: false })
type Paragraph = InstanceType<typeof ParagraphNode>['$props']['node']
const props = defineProps<{ node: Paragraph }>()
const surfaces = inject(conversationSurfaces)
const item = computed(() => {
  const [link] = props.node.children
  if (props.node.children.length !== 1 || link?.type !== 'link' || link.loading || typeof link.href !== 'string') return
  const id = surfaceLinkId(link.href)
  return id && surfaces?.inline(id)
})
</script>

<template>
  <InlineSurface v-if="item && surfaces" :item="item" :disabled="surfaces.disabled"
    :submitted="surfaces.submitted(item.surfaceId)" @submit="surfaces.submit" />
  <ParagraphNode v-else :node="node" v-bind="$attrs" />
</template>
