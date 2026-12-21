<script setup lang="ts">
import { computed } from 'vue'
import { Star, ThumbsUp } from '@lucide/vue'
import type { Schema } from '@/api/types'

const props = defineProps<{
  kind: Schema<'CreatePostInteractionRequest'>['type']
  active: boolean | undefined
  count: number
  size: number
}>()
const label = computed(() => props.kind === 'LIKE' ? '点赞' : '收藏')
</script>

<template>
  <button
    type="button"
    :class="{ 'is-active': active }"
    :aria-pressed="active"
    :aria-label="label + '，当前 ' + count"
    :data-tip="active ? '取消' + label : label"
  >
    <component :is="kind === 'LIKE' ? ThumbsUp : Star" :size="size" :fill="active ? 'currentColor' : 'none'" aria-hidden="true" />
    <span class="tabular">{{ count }}</span>
  </button>
</template>
