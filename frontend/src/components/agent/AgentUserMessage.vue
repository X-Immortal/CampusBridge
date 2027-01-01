<script setup lang="ts">
import type { AgentSchema } from '@/api/agent'
import AgentReferences from './AgentReferences.vue'

defineProps<{ content?: AgentSchema<'MessageItem'>['content']; references?: AgentSchema<'BusinessReference'>[] }>()
</script>

<template>
  <article class="user">
    <AgentReferences v-if="references?.length" :items="references" />
    <slot>
      <span v-if="typeof content === 'string'" class="text">{{ content }}</span>
      <template v-else>
        <template v-for="(part, i) of content" :key="i">
          <span v-if="part.type === 'text'" class="text">{{ part.text }}</span>
          <el-image v-else-if="part.source.type === 'data'" fit="cover" alt="对话图片" preview-teleported
            :src="'data:' + part.source.mimeType + ';base64,' + part.source.value"
            :preview-src-list="['data:' + part.source.mimeType + ';base64,' + part.source.value]" />
        </template>
      </template>
    </slot>
  </article>
</template>

<style scoped>
.user { align-self: flex-end; max-width: 88%; padding: 10px 16px; border-radius: var(--radius-bubble-out); background: var(--color-brand-soft); overflow-wrap: anywhere; }
.text { display: block; white-space: pre-wrap; }
.el-image { width: 120px; height: 100px; margin: 4px; border-radius: var(--radius-control); }
</style>
