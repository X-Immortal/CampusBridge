<script setup lang="ts">
import { computed } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { referenceLabel, referenceParts } from '@/composables/references'
import AgentCopyButton from './AgentCopyButton.vue'
import BusinessReference from '@/components/references/BusinessReference.vue'

const props = defineProps<{ content?: AgentSchema<'MessageItem'>['content'] }>()

const text = computed(() => typeof props.content === 'string' ? props.content
  : props.content?.map(part => part.type === 'text' ? part.text : '').join('') ?? '')
const parts = computed(() => referenceParts(text.value))
const readable = computed(() => parts.value.map(part => typeof part === 'string' ? part : referenceLabel(part)).join(''))
const sources = computed(() => {
  if (!Array.isArray(props.content)) return []
  return props.content.flatMap(part => part.type === 'image' && part.source.type === 'data'
    ? ['data:' + part.source.mimeType + ';base64,' + part.source.value] : [])
})
</script>

<template>
  <article class="user">
    <div v-if="sources.length" class="photos">
      <el-image v-for="(src, index) in sources" :key="index" :src="src" fit="cover" alt="对话图片"
        :initial-index="index" :preview-src-list="sources" preview-teleported />
    </div>
    <div v-if="text || $slots.default" class="bubble">
      <slot>
        <span class="text">
          <template v-for="(piece, index) in parts" :key="index">
            <template v-if="typeof piece === 'string'">{{ piece }}</template>
            <BusinessReference v-else :item="piece" />
          </template>
        </span>
      </slot>
    </div>
    <AgentCopyButton v-if="readable" class="copy" :text="readable" />
  </article>
</template>

<style scoped>
.user { align-self: flex-end; display: flex; flex-direction: column; align-items: flex-end; max-width: 88%; min-width: 0; }
.photos { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 8px; max-width: 100%; }
.el-image { width: min(80px, 22vw); aspect-ratio: 1; border-radius: var(--radius-control); background: var(--color-surface-subtle); }
.photos + .bubble { margin-top: 8px; }
.bubble { max-width: 100%; padding: 10px 16px; border-radius: 23px; background: var(--color-brand-soft); overflow-wrap: anywhere; }
.text { display: block; white-space: pre-wrap; }
@media (hover: hover) {
  .user:not(:hover, :focus-within) .copy { opacity: 0; pointer-events: none; }
}
</style>
