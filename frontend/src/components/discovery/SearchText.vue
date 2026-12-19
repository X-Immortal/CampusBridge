<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ text: string; keyword?: string }>()
const parts = computed(() => {
  if (!props.keyword) return [props.text]
  const literal = props.keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return props.text.split(new RegExp('(' + literal + ')', 'iu'))
})
</script>

<template>
  <span v-if="keyword">
    <template v-for="(part, index) in parts" :key="index">
      <mark v-if="index % 2">{{ part }}</mark><template v-else>{{ part }}</template>
    </template>
  </span>
  <template v-else>{{ text }}</template>
</template>

<style scoped>
mark { color: var(--color-brand); background: var(--color-brand-soft); border-radius: 3px; }
</style>
