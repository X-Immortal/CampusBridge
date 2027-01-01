<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { LinkNode, type LinkNodeProps } from 'markstream-vue'
import { namedReference, parseReferenceLink } from '@/composables/agent/references'
import AgentReference from './AgentReference.vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<Pick<LinkNodeProps, 'node' | 'indexKey'>>()
const reference = computed(() => {
  const item = parseReferenceLink(props.node.href)
  return item && namedReference(item, props.node.text)
})
const router = useRouter()
const businessPage = computed(() => {
  const { href } = props.node
  if (!URL.canParse(href, location.href)) return
  const url = new URL(href, location.href)
  if (url.origin !== location.origin) return
  const { name, params, query, hash } = router.resolve(url.pathname + url.search + url.hash)
  const kinds = { 'task-detail': '任务', 'post-detail': '帖子', 'user-profile': '同学' }
  if (name !== 'task-detail' && name !== 'post-detail' && name !== 'user-profile') return
  return { to: { name, params, query, hash }, tip: kinds[name] + ' · ' + props.node.text }
})
</script>

<template>
  <span v-if="node.loading">{{ node.text }}</span>
  <AgentReference v-else-if="reference" :item="reference" />
  <span v-else-if="/^cb:/i.test(node.href)">{{ node.text }}</span>
  <BrowseLink v-else-if="businessPage" :to="businessPage.to" :data-tip="businessPage.tip" data-tip-class="agent-link-tip">{{ node.text }}</BrowseLink>
  <LinkNode v-else :node="node" :index-key="indexKey" v-bind="$attrs" />
</template>

<style>
.markstream-vue .tooltip-element,
.el-popper.el-tooltip.agent-link-tip {
  max-width: min(28rem, 85vw);
  padding: 5px 12px;
  border: 1px solid var(--color-border);
  border-radius: 1.1rem;
  background: var(--color-surface-elevated);
  color: var(--color-text);
  box-shadow: var(--shadow-sm);
  font: 600 var(--font-size-sm)/1.4 var(--font-sans);
  overflow-wrap: anywhere;
}
.markstream-vue .tooltip-element .tooltip-arrow,
.agent-link-tip .el-popper__arrow { display: none; }
</style>
