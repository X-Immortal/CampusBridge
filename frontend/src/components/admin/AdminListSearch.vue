<script setup lang="ts">
import { ref } from 'vue'
import { Search } from '@lucide/vue'

defineProps<{ label: string }>()
const emit = defineEmits<{ search: [keyword?: string] }>()
const input = ref('')
</script>

<template>
  <form role="search" @submit.prevent="emit('search', input.trim() || undefined)">
    <el-input v-model="input" size="small" :placeholder="label + '…'" :aria-label="label" clearable @clear="emit('search')">
      <template #prefix><Search :size="14" aria-hidden="true" /></template>
    </el-input>
  </form>
</template>

<style scoped>
form { width: 210px; max-width: 100%; }
</style>
