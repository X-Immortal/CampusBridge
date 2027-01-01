<script setup lang="ts">
import type { AgentSchema } from '@/api/agent'
import { referenceParts } from '@/composables/agent/references'
import AgentReference from './AgentReference.vue'

defineProps<{ content?: AgentSchema<'MessageItem'>['content'] }>()
</script>

<template>
  <article class="user">
    <slot>
      <template v-for="(part, i) of (typeof content === 'string' ? [{ type: 'text' as const, text: content }] : content)" :key="i">
        <span v-if="part.type === 'text'" class="text">
          <template v-for="(piece, index) in referenceParts(part.text)" :key="index">
            <template v-if="typeof piece === 'string'">{{ piece }}</template>
            <AgentReference v-else :item="piece" />
          </template>
        </span>
        <el-image v-else-if="part.source.type === 'data'" fit="cover" alt="对话图片" preview-teleported
            :src="'data:' + part.source.mimeType + ';base64,' + part.source.value"
            :preview-src-list="['data:' + part.source.mimeType + ';base64,' + part.source.value]" />
      </template>
    </slot>
  </article>
</template>

<style scoped>
.user { align-self: flex-end; max-width: 88%; padding: 10px 16px; border-radius: var(--radius-bubble-out); background: var(--color-brand-soft); overflow-wrap: anywhere; }
.text { display: block; white-space: pre-wrap; }
.el-image { width: 120px; height: 100px; margin: 4px; border-radius: var(--radius-control); }
</style>
