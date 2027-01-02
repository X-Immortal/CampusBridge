<script setup lang="ts">
import { computed } from 'vue'
import { ImageNode, type ImageNodeProps } from 'markstream-vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import { imagePath } from '@/composables/agent/imageReference'

defineOptions({ inheritAttrs: false })
const props = defineProps<Pick<ImageNodeProps, 'node'>>()
const src = computed(() => imagePath(props.node.src))
</script>

<template>
  <span v-if="node.loading">{{ node.alt }}</span>
  <BusinessImage v-else-if="src" :src="src" :alt="node.alt || '业务图片'" fit="contain" class="inline-image" />
  <span v-else-if="/^cb:/i.test(node.src)">{{ node.alt || '图片不可用' }}</span>
  <ImageNode v-else :node="node" v-bind="$attrs" />
</template>

<style scoped>
.inline-image { max-width: min(100%, 420px); border-radius: var(--radius-control); vertical-align: middle; }
.inline-image :deep(img) { display: block; max-height: min(45dvh, 360px); }
</style>
