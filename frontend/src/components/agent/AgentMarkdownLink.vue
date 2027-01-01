<script setup lang="ts">
import { computed } from 'vue'
import { LinkNode, type LinkNodeProps } from 'markstream-vue'
import { namedReference, parseReferenceLink } from '@/composables/agent/references'
import AgentReferences from './AgentReferences.vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<Pick<LinkNodeProps, 'node' | 'indexKey'>>()
const reference = computed(() => {
  const item = parseReferenceLink(props.node.href)
  return item && namedReference(item, props.node.text)
})
</script>

<template>
  <span v-if="node.loading">{{ node.text }}</span>
  <AgentReferences v-else-if="reference" :items="[reference]" inline />
  <span v-else-if="/^cb:/i.test(node.href)">{{ node.text }}</span>
  <LinkNode v-else :node="node" :index-key="indexKey" v-bind="$attrs" />
</template>
