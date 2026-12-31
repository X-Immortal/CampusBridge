<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import type { AgentSchema } from '@/api/agent'
import { createSurface, type Surface } from '@/composables/agent/surface'
import AgentSurface from './AgentSurface.vue'

const props = defineProps<{ item: Pick<AgentSchema<'SurfaceItem'>, 'operations' | 'surfaceId'>; building: boolean; disabled: boolean; submitted: boolean }>()
const emit = defineEmits<{ submit: [action: AgentSchema<'UserAction'>] }>()
const surface = shallowRef<Surface>()
watch([() => JSON.stringify(props.item.operations), () => props.submitted], (_, __, cleanup) => {
  try {
    const instance = createSurface(props.item.surfaceId, props.item.operations, action => {
      if (!props.disabled && !props.building && !props.submitted) emit('submit', action)
    })
    surface.value = instance
    cleanup(instance.dispose)
  } catch { surface.value = undefined }
}, { immediate: true })
</script>

<template>
  <AgentSurface v-if="surface" :surface="surface" :readonly="building || disabled || submitted" />
  <span v-else class="muted">{{ building ? '正在生成界面…' : '无法显示这份内容，请让助手重新生成' }}</span>
</template>
