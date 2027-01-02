<script setup lang="ts">
import { computed, inject } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { formResult, formSurfaceId } from '@/composables/agent/form'
import { conversationSurfaces } from '@/composables/agent/surface'

const props = defineProps<{ payload: AgentSchema<'FormReply'>['payload'] }>()
const surfaces = inject(conversationSurfaces)
const reply = computed(() => {
  const id = formSurfaceId(props.payload)
  return formResult(props.payload, id ? surfaces?.inline(id) : undefined)
})
</script>

<template>
  <dl v-if="reply.answers.length">
    <template v-for="(answer, index) of reply.answers" :key="index">
      <dt v-if="answer.label">{{ answer.label }}</dt>
      <dd :class="{ unlabeled: !answer.label }">{{ answer.text }}</dd>
    </template>
  </dl>
  <span v-if="reply.action">{{ reply.action }}</span>
</template>

<style scoped>
dl {
  display: grid;
  grid-template-columns: fit-content(13em) minmax(0, 1fr);
  align-items: baseline;
  gap: 5px 18px;
  margin: 0;
}
dt { color: var(--color-text-muted); font-size: var(--font-size-sm); }
dd { margin: 0; white-space: pre-wrap; }
.unlabeled { grid-column: 1 / -1; }
dl + span { display: block; margin-top: 6px; }
@container (max-width: 520px) {
  dl { grid-template-columns: minmax(0, 1fr); gap: 0; }
  dd + dt, dd + dd { margin-top: 6px; }
}
</style>
