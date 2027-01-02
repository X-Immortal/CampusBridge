<script setup lang="ts">
import { computed } from 'vue'
import AgentImageLink from './AgentImageLink.vue'
import { imagePath } from '@/composables/agent/imageReference'
import { useRouter } from 'vue-router'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { LinkNode, type LinkNodeProps } from 'markstream-vue'
import { namedReference, parseReferenceLink } from '@/composables/references'
import BusinessReference from '@/components/references/BusinessReference.vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<Pick<LinkNodeProps, 'node' | 'indexKey'>>()
const image = computed(() => imagePath(props.node.href))
const reference = computed(() => {
  const item = parseReferenceLink(props.node.href)
  return item && namedReference(item, props.node.text)
})
// Markstream 关闭浮层后仍会把网址写到原生 title。
const vNoTitle = (el: HTMLAnchorElement) => el.removeAttribute('title')
const router = useRouter()
const businessPage = computed(() => {
  const { href } = props.node
  if (!URL.canParse(href, location.href)) return
  const url = new URL(href, location.href)
  if (url.origin !== location.origin) return
  const { name, params, query, hash } = router.resolve(url.pathname + url.search + url.hash)
  if (name !== 'task-detail' && name !== 'post-detail' && name !== 'user-profile') return
  return { name, params, query, hash }
})
</script>

<template>
  <span v-if="node.loading">{{ node.text }}</span>
  <AgentImageLink v-else-if="image" :src="image" :label="node.text || '查看原图'" />
  <BusinessReference v-else-if="reference" :item="reference" />
  <span v-else-if="/^cb:/i.test(node.href)">{{ node.text }}</span>
  <BrowseLink v-else-if="businessPage" :to="businessPage">{{ node.text }}</BrowseLink>
  <LinkNode v-else v-no-title :node="node" :index-key="indexKey" v-bind="$attrs" />
</template>
